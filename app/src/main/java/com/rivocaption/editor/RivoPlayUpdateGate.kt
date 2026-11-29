package com.rivocaption.editor

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Enforces newer version delivered by Google Play.
 *
 * Play is the only authority for update availability. Never compare against a
 * hardcoded remote version, self-install APKs or block users after a transient
 * Play API error. Offline users remain able to open their existing projects.
 */
internal class RivoPlayUpdateGate(
    private val activity: ComponentActivity,
    private val launcher: ActivityResultLauncher<IntentSenderRequest>,
    private val manager: AppUpdateManager = AppUpdateManagerFactory.create(activity)
) {
    var required by mutableStateOf(false)
        private set
    var immediateAllowed by mutableStateOf(false)
        private set
    var updateVersion by mutableStateOf(0)
        private set
    var status by mutableStateOf("A newer RivoCaption version is available on Google Play.")
        private set

    private val connectivity: ConnectivityManager =
        activity.getSystemService(ConnectivityManager::class.java)
    private var registered = false
    private var activityVisible = false
    private var checking = false
    private var updateFlowRunning = false
    private var autoLaunched = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = notifyNetworkChanged()
        override fun onCapabilitiesChanged(
            network: Network, capabilities: NetworkCapabilities
        ) = notifyNetworkChanged()
        override fun onLost(network: Network) = notifyNetworkChanged()
    }

    fun start() {
        if (!registered) {
            try {
                connectivity.registerDefaultNetworkCallback(networkCallback)
                registered = true
            } catch (error: RuntimeException) {
                Log.w(TAG, "Internet observer unavailable", error)
            }
        }
    }

    fun resume() {
        activityVisible = true
        checkForUpdate()
    }

    fun pause() {
        activityVisible = false
    }

    fun stop() {
        if (registered) {
            runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
            registered = false
        }
    }

    private fun installedFromGooglePlay(): Boolean = runCatching {
        @Suppress("DEPRECATION")
        val installer = if (android.os.Build.VERSION.SDK_INT >= 30)
            activity.packageManager.getInstallSourceInfo(activity.packageName)
                .installingPackageName
        else activity.packageManager.getInstallerPackageName(activity.packageName)
        RivoPlayUpdatePolicy.isPlayInstaller(installer)
    }.getOrDefault(false)

    fun isInternetValidated(): Boolean {
        val active = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(active) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun notifyNetworkChanged() {
        activity.runOnUiThread {
            if (!isInternetValidated()) {
                // User explicitly asked for no offline lock.
                required = false
            } else if (activityVisible) {
                checkForUpdate()
            }
        }
    }

    fun checkForUpdate() {
        if (!activityVisible || !isInternetValidated() ||
            !installedFromGooglePlay()) {
            if (!isInternetValidated() || !installedFromGooglePlay())
                required = false
            return
        }
        if (checking || updateFlowRunning) return
        checking = true
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                checking = false
                if (!isInternetValidated()) {
                    required = false
                    return@addOnSuccessListener
                }
                val availability = info.updateAvailability()
                val isNewer = info.availableVersionCode() > BuildConfig.VERSION_CODE
                val inProgress =
                    availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                val newerAvailable = isNewer &&
                    availability == UpdateAvailability.UPDATE_AVAILABLE
                when {
                    RivoPlayUpdatePolicy.requiresUpdate(
                        validatedOnline = isInternetValidated(),
                        fromGooglePlay = installedFromGooglePlay(),
                        newerVersionAvailable = newerAvailable,
                        playUpdateInProgress = inProgress
                    ) -> {
                        required = true
                        updateVersion = info.availableVersionCode()
                        immediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                        status = if (immediateAllowed || inProgress)
                            "A new version is available. Update via Google Play to continue."
                        else "A new version is available. Open Google Play to update."
                        if (RivoPlayUpdatePolicy.mayLaunchImmediately(
                                required, immediateAllowed || inProgress, autoLaunched)) {
                            autoLaunched = true
                            launchImmediate(info)
                        }
                    }
                    else -> {
                        required = false
                        immediateAllowed = false
                        updateVersion = 0
                        autoLaunched = false
                    }
                }
            }
            .addOnFailureListener { error ->
                checking = false
                // A temporary Play Core error is not proof of a required update.
                Log.w(TAG, "Play update check unavailable; user is not newly blocked", error)
            }
    }

    /** User explicitly clicks Retry; obtain a fresh one-shot AppUpdateInfo. */
    fun updateNow() {
        if (!isInternetValidated() || !installedFromGooglePlay()) {
            required = false
            return
        }
        if (updateFlowRunning || checking) return
        if (!immediateAllowed) {
            openPlayListing()
            return
        }
        checking = true
        manager.appUpdateInfo.addOnSuccessListener { info ->
            checking = false
            if (!isInternetValidated()) {
                required = false
                return@addOnSuccessListener
            }
            if (info.updateAvailability() ==
                    UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ||
                (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    info.availableVersionCode() > BuildConfig.VERSION_CODE)) {
                required = true
                if (info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                    launchImmediate(info)
                } else {
                    immediateAllowed = false
                    openPlayListing()
                }
            } else {
                required = false
                immediateAllowed = false
            }
        }.addOnFailureListener { error ->
            checking = false
            Log.w(TAG, "Immediate update retry failed; opening Play Store", error)
            openPlayListing()
        }
    }

    private fun launchImmediate(info: com.google.android.play.core.appupdate.AppUpdateInfo) {
        if (updateFlowRunning) return
        updateFlowRunning = true
        try {
            val started = manager.startUpdateFlowForResult(
                info, launcher, AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
            )
            if (!started) {
                updateFlowRunning = false
                status = "Google Play could not start the update. Try again."
            }
        } catch (error: Exception) {
            updateFlowRunning = false
            status = "Google Play could not start the update. Open the store to update."
            Log.w(TAG, "Immediate update flow refused", error)
        }
    }

    fun onUpdateResult(resultCode: Int) {
        updateFlowRunning = false
        if (resultCode != Activity.RESULT_OK && isInternetValidated() &&
            installedFromGooglePlay()) {
            required = true
            status = "The update was canceled or interrupted. Update to continue, or exit."
            // Do not loop the Google confirmation UI. User must press Update.
        }
    }

    fun openPlayListing() {
        val packageId = activity.packageName.removeSuffix(".debug")
        val market = Intent(Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$packageId"))
        try {
            activity.startActivity(market)
        } catch (_: ActivityNotFoundException) {
            activity.startActivity(Intent(Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$packageId")))
        }
    }

    companion object { private const val TAG = "RivoPlayUpdate" }
}
