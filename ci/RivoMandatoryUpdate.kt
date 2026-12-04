package com.ribhlab.rivotalk

import android.app.Activity
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

/** Only Play-confirmed newer releases are mandatory while internet is validated.
 * Offline Bluetooth remains usable; ongoing radio sessions are not interrupted.
 * Play check failures fail open; cancellation of a confirmed update does not.
 */
private fun hasInternet(activity: ComponentActivity): Boolean = runCatching {
    val cm = activity.getSystemService(ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return@runCatching false)
        ?: return@runCatching false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}.getOrDefault(false)

private fun openPlayListing(activity: ComponentActivity) {
    val id = activity.packageName
    runCatching {
        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id"))
            .setPackage("com.android.vending"))
    }.onFailure {
        runCatching { activity.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id")))
        }
    }
}

@Composable
fun RivoMandatoryUpdateGate(activity: ComponentActivity, content: @Composable () -> Unit) {
    val manager = remember(activity) {
        runCatching { AppUpdateManagerFactory.create(activity) }.getOrNull()
    }
    val owner = LocalLifecycleOwner.current
    val radio = remember(activity) { SessionHolder.get(activity) }
    val state by radio.state.collectAsState()
    val inCall = state.role != "idle"
    var online by remember { mutableStateOf(hasInternet(activity)) }
    var required by remember { mutableStateOf(false) }
    var immediateAllowed by remember { mutableStateOf(false) }
    var availableCode by remember { mutableIntStateOf(0) }
    var info by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var checkToken by remember { mutableIntStateOf(0) }
    var lastAutoAttempt by remember { mutableIntStateOf(0) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            Log.i("RivoTalkUpdate", "UPDATE_NOT_COMPLETED code=" + result.resultCode)
            info = null // Play AppUpdateInfo is single-use.
            // Keep required=true so cancel is not a bypass.
        }
    }

    fun startImmediate(fresh: AppUpdateInfo): Boolean = runCatching {
        manager?.startUpdateFlowForResult(
            fresh, launcher, AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
        ) ?: false
    }.onFailure {
        Log.w("RivoTalkUpdate", "UPDATE_START_FAILED " + it.javaClass.simpleName)
    }.getOrDefault(false)

    DisposableEffect(activity, owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) checkToken += 1
        }
        owner.lifecycle.addObserver(observer)
        val cm = activity.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                activity.runOnUiThread { checkToken += 1 }
            }
            override fun onLost(network: Network) {
                activity.runOnUiThread { checkToken += 1 }
            }
        }
        val registered = runCatching { cm.registerDefaultNetworkCallback(callback); true }
            .getOrDefault(false)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            if (registered) runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }

    LaunchedEffect(checkToken, manager) {
        online = hasInternet(activity)
        if (!online) {
            required = false
            info = null
            Log.i("RivoTalkUpdate", "OFFLINE_RADIO_ALLOWED")
            return@LaunchedEffect
        }
        if (manager == null) return@LaunchedEffect
        val request = checkToken
        manager.appUpdateInfo.addOnSuccessListener { fetched ->
            if (request != checkToken) return@addOnSuccessListener
            if (!hasInternet(activity)) {
                online = false; required = false; info = null
                return@addOnSuccessListener
            }
            val status = fetched.updateAvailability()
            val needsUpdate = status == UpdateAvailability.UPDATE_AVAILABLE ||
                status == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            if (needsUpdate) {
                required = true
                availableCode = fetched.availableVersionCode()
                immediateAllowed = fetched.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                info = fetched
                if (status == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                    lastAutoAttempt = 0 // Resume interrupted Play update on foreground.
                }
                Log.i("RivoTalkUpdate", "UPDATE_REQUIRED code=" + availableCode)
            } else {
                required = false
                info = null
                Log.i("RivoTalkUpdate", "PLAY_REPORTS_CURRENT")
            }
        }.addOnFailureListener {
            // Never lock users out on a network error or without the Play Store.
            Log.w("RivoTalkUpdate", "PLAY_CHECK_FAILED " + it.javaClass.simpleName)
        }
    }

    LaunchedEffect(online, required, immediateAllowed, info, inCall) {
        val available = info
        if (online && required && !inCall && immediateAllowed && available != null &&
            availableCode != lastAutoAttempt
        ) {
            lastAutoAttempt = availableCode
            if (!startImmediate(available)) info = null
        }
    }

    if (online && required && !inCall) {
        BackHandler { activity.moveTaskToBack(true) }
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.update_required_title),
                    style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.update_required_message),
                    style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        if (manager == null || !immediateAllowed) {
                            openPlayListing(activity)
                        } else {
                            // The previous update info may have been consumed.
                            manager.appUpdateInfo.addOnSuccessListener { fresh ->
                                val available = fresh.updateAvailability() ==
                                    UpdateAvailability.UPDATE_AVAILABLE ||
                                    fresh.updateAvailability() ==
                                    UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                                if (hasInternet(activity) && available &&
                                    fresh.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                                ) {
                                    if (!startImmediate(fresh)) openPlayListing(activity)
                                } else openPlayListing(activity)
                            }.addOnFailureListener { openPlayListing(activity) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.update_now)) }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { openPlayListing(activity) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.update_open_play)) }
                TextButton(onClick = { activity.moveTaskToBack(true) }) {
                    Text(stringResource(R.string.update_close))
                }
            }
        }
    } else {
        // Offline radio or an already-active voice session remains accessible.
        content()
    }
}
