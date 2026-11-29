package com.rivocaption.editor

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

/**
 * Persisted, foreground-capable Whisper MODEL download.
 *
 * All model transfer is owned by WorkManager rather than a Compose screen coroutine.
 * Recreated activities can observe the same work, and a .part file survives a pause/retry.
 * Recognition is intentionally NOT started here: it needs the user-selected video and UI.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class WhisperModelDownloadWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    companion object {
        const val KEY_QUALITY = "whisper_quality"
        const val KEY_PERCENT = "whisper_download_percent"
        private const val CHANNEL_ID = "rivocaption_whisper_downloads"

        fun uniqueName(quality: WhisperQuality) =
            "rivocaption-whisper-" + quality.name.lowercase(java.util.Locale.ROOT)

        fun enqueue(context: Context, quality: WhisperQuality) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<WhisperModelDownloadWorker>()
                .setInputData(workDataOf(KEY_QUALITY to quality.name))
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(uniqueName(quality))
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                uniqueName(quality), ExistingWorkPolicy.KEEP, request
            )
        }

        fun cancel(context: Context, quality: WhisperQuality) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(uniqueName(quality))
        }
    }

    private val quality: WhisperQuality?
        get() = WhisperQuality.entries.firstOrNull {
            it.name == inputData.getString(KEY_QUALITY)
        }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        createForegroundInfo(quality ?: WhisperQuality.BALANCED, 0)

    override suspend fun doWork(): Result {
        val chosen = quality
            ?: return Result.failure(workDataOf("error" to "Unknown speech model"))
        val store = WhisperModelStore(applicationContext)
        if (store.installed(chosen)) {
            return Result.success(workDataOf(KEY_PERCENT to 100))
        }

        try {
            setForeground(createForegroundInfo(chosen, 0))
            var last = -1
            store.install(chosen) { percent ->
                if (percent > last) {
                    last = percent
                    runBlocking {
                        setProgress(workDataOf(KEY_PERCENT to percent))
                        if (percent % 5 == 0 || percent == 100) {
                            setForeground(createForegroundInfo(chosen, percent))
                        }
                    }
                }
            }
            RivoNotifications.post(
                applicationContext,
                6200 + chosen.ordinal,
                "Whisper model ready",
                chosen.label + " is installed. Open RivoCaption to start transcription."
            )
            return Result.success(workDataOf(KEY_PERCENT to 100))
        } catch (cancelled: CancellationException) {
            // WorkManager will mark this operation stopped; .part data is kept.
            throw cancelled
        } catch (error: Exception) {
            val transient = error is IOException ||
                error is java.net.SocketException
            return if (transient && runAttemptCount < 15 && !isStopped) {
                Result.retry()
            } else {
                Result.failure(workDataOf(
                    "error" to (error.message ?: "Download failed").take(240)
                ))
            }
        }
    }

    private fun createForegroundInfo(
        chosen: WhisperQuality, percent: Int
    ): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL_ID, "Whisper model downloads", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background model downloads with transfer progress"
            })
        }
        val cancelIntent: PendingIntent =
            WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            applicationContext,
            4800 + chosen.ordinal,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("RivoCaption • " + chosen.label)
            .setContentText("Downloading in background • " + percent.coerceIn(0, 100) + "%")
            .setProgress(100, percent.coerceIn(0, 100), false)
            .setContentIntent(openPending)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent
            )
            .build()
        val notificationId = 4700 + chosen.ordinal
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else ForegroundInfo(notificationId, notification)
    }
}
