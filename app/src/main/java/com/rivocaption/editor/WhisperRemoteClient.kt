package com.rivocaption.editor

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import androidx.core.content.ContextCompat
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * On cancellation, terminates the dedicated native-ASR process rather than merely
 * cancelling a coroutine that the Whisper JNI implementation cannot interrupt.
 * The Android UI process and its video editor are never killed.
 */
class WhisperRemoteClient(private val context: Context) {
    data class Update(
        val phase: String,
        val percent: Int,
        val remainingMs: Long?,
        val completedAudioMs: Long,
        val totalAudioMs: Long,
        val part: Int,
        val parts: Int
    )

    suspend fun transcribe(
        wav: File,
        model: File,
        language: String,
        onProgress: (Update) -> Unit
    ): List<Caption> = suspendCancellableCoroutine { continuation ->
        val app = context.applicationContext
        val finished = AtomicBoolean(false)
        val bound = AtomicBoolean(false)
        val remote = AtomicReference<Messenger?>(null)
        val unbound = AtomicBoolean(false)

        lateinit var connection: ServiceConnection
        fun cleanup() {
            if (unbound.compareAndSet(false, true) && bound.get()) {
                runCatching { app.unbindService(connection) }
            }
        }
        fun fail(why: String) {
            if (finished.compareAndSet(false, true)) {
                cleanup()
                if (continuation.isActive) {
                    continuation.resumeWithException(IllegalStateException(why))
                }
            }
        }
        val client = Messenger(Handler(Looper.getMainLooper()) { message ->
            if (!finished.get() && continuation.isActive) {
                when (message.what) {
                    WhisperAsrIpc.PROGRESS -> {
                        val data = message.data
                        runCatching {
                            onProgress(
                                Update(
                                    phase = data.getString(WhisperAsrIpc.PHASE)
                                        ?: "Transcribing audio",
                                    percent = data.getInt(WhisperAsrIpc.PERCENT, 0)
                                        .coerceIn(0, 99),
                                    remainingMs = data.getLong(WhisperAsrIpc.REMAINING, -1L)
                                        .takeIf { it > 0L },
                                    completedAudioMs =
                                        data.getLong(WhisperAsrIpc.COMPLETED, 0L),
                                    totalAudioMs = data.getLong(WhisperAsrIpc.TOTAL, 0L),
                                    part = data.getInt(WhisperAsrIpc.PART, 0),
                                    parts = data.getInt(WhisperAsrIpc.PARTS, 0)
                                )
                            )
                        }
                    }
                    WhisperAsrIpc.DONE -> {
                        val path = message.data.getString(WhisperAsrIpc.PATH).orEmpty()
                        try {
                            val file = File(path).canonicalFile
                            require(file.path.startsWith(app.cacheDir.canonicalPath +
                                File.separator) && file.isFile) {
                                "Whisper result file missing"
                            }
                            val captions = try {
                                SubtitleCodec.importSrt(file.readText(Charsets.UTF_8))
                            } finally {
                                file.delete()
                            }
                            if (finished.compareAndSet(false, true)) {
                                cleanup()
                                continuation.resume(captions)
                            }
                        } catch (error: Exception) {
                            fail(error.message ?: "Could not read Whisper captions")
                        }
                    }
                    WhisperAsrIpc.ERROR -> {
                        fail(message.data.getString(WhisperAsrIpc.MESSAGE)
                            ?: "Whisper engine failed")
                    }
                }
            }
            true
        })

        connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                if (!continuation.isActive || finished.get()) return
                try {
                    val worker = Messenger(binder)
                    remote.set(worker)
                    val message = Message.obtain(null, WhisperAsrIpc.START)
                    message.replyTo = client
                    message.data = Bundle().apply {
                        putString(WhisperAsrIpc.MODEL, model.absolutePath)
                        putString(WhisperAsrIpc.AUDIO, wav.absolutePath)
                        putString(WhisperAsrIpc.LANGUAGE, language)
                    }
                    worker.send(message)
                } catch (error: Exception) {
                    fail("Cannot start Whisper: " + (error.message ?: "service error"))
                }
            }
            override fun onServiceDisconnected(name: ComponentName) {
                fail("Whisper process stopped unexpectedly. Try Accurate or Fast, " +
                    "and check available memory.")
            }
            override fun onBindingDied(name: ComponentName) {
                fail("Whisper process connection died; try a smaller model.")
            }
            override fun onNullBinding(name: ComponentName) {
                fail("Whisper service could not connect.")
            }
        }

        continuation.invokeOnCancellation {
            if (finished.compareAndSet(false, true)) {
                val cancel = Message.obtain(null, WhisperAsrIpc.CANCEL)
                val delivered = runCatching { remote.get()?.send(cancel) != null }
                    .getOrDefault(false)
                if (!delivered) {
                    runCatching {
                        app.startService(
                            Intent(app, WhisperRecognitionService::class.java)
                                .setAction(WhisperAsrIpc.ACTION_CANCEL)
                        )
                    }
                }
                cleanup()
            }
        }

        try {
            val intent = Intent(app, WhisperRecognitionService::class.java)
                .setAction(WhisperAsrIpc.ACTION_START)
            ContextCompat.startForegroundService(app, intent)
            val connected = app.bindService(
                intent, connection, Context.BIND_AUTO_CREATE)
            bound.set(connected)
            if (!connected) {
                app.stopService(intent)
                fail("Cannot bind to Whisper recognition process")
            } else if (!continuation.isActive) {
                cleanup()
            }
        } catch (error: Exception) {
            fail("Cannot start Whisper service: " + (error.message ?: "unknown error"))
        }
    }
}
