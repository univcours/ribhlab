package com.rivocaption.editor

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import java.io.IOException

/** Long-lived, resumable speech model download with an ongoing system notification. */
class ModelDownloadWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    companion object {
        const val KEY_MODEL_ID = "model_id"
        const val KEY_PERCENT = "download_percent"
        private const val CHANNEL = "rivocaption_model_downloads"

        fun uniqueName(id: String): String = "rivocaption-model-" + id

        fun enqueue(context: Context, model: SpeechModelSpec) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build()
            val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
                .setInputData(workDataOf(KEY_MODEL_ID to model.id))
                .setConstraints(constraints)
                .addTag(uniqueName(model.id))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                uniqueName(model.id), ExistingWorkPolicy.KEEP, request
            )
        }

        fun cancel(context: Context, model: SpeechModelSpec) {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueName(model.id))
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val model = SpeechCatalog.availableModels.firstOrNull {
            it.id == inputData.getString(KEY_MODEL_ID)
        }
        return foreground(model?.label ?: "Speech model", 0)
    }

    override suspend fun doWork(): Result {
        val model = SpeechCatalog.availableModels.firstOrNull {
            it.id == inputData.getString(KEY_MODEL_ID)
        } ?: return Result.failure(workDataOf("error" to "Unsupported model"))
        try {
            setForeground(foreground(model.label, 0))
            var last = -1
            SpeechModelManager(applicationContext).install(model) { progress ->
                if (progress > last) {
                    last = progress
                    runBlocking {
                        setProgress(workDataOf(KEY_PERCENT to progress))
                        if (progress % 5 == 0 || progress == 100) {
                            setForeground(foreground(model.label, progress))
                        }
                    }
                }
            }
            RivoNotifications.post(applicationContext, 5001 + (model.id.hashCode() and 1023),
                "Speech model ready", model.label + " is installed and available offline.")
            return Result.success(workDataOf(KEY_PERCENT to 100))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return if (runAttemptCount < 5 && error is IOException) {
                Result.retry()
            } else Result.failure(workDataOf(
                "error" to (error.message ?: "Could not download model").take(240)
            ))
        }
    }

    private fun foreground(title: String, progress: Int): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL, "Speech model downloads",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val cancel: PendingIntent =
            WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("RivoCaption • " + title)
            .setContentText("Model download • " + progress + "%")
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress.coerceIn(0, 100), false)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancel)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(2048, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else ForegroundInfo(2048, notification)
    }
}
