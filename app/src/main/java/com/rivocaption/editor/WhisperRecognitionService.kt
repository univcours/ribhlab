package com.rivocaption.editor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperConfig
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Old IPC constants remain for source compatibility with legacy clients.
 * New transcription jobs are started from intents and OWNED by this service,
 * never by a composable scope or a bound Activity.
 */
internal object WhisperAsrIpc {
    const val START = 1
    const val PROGRESS = 2
    const val DONE = 3
    const val ERROR = 4
    const val CANCEL = 5
    const val ACTION_START = "com.rivocaption.editor.WHISPER_START"
    const val ACTION_CANCEL = "com.rivocaption.editor.WHISPER_CANCEL"
    const val ACTION_PAUSE = "com.rivocaption.editor.WHISPER_PAUSE"
    const val ACTION_RESUME = "com.rivocaption.editor.WHISPER_RESUME"
    const val MODEL = "model"
    const val AUDIO = "audio"
    const val LANGUAGE = "language"
    const val PATH = "result_path"
    const val PHASE = "phase"
    const val PERCENT = "percent"
    const val REMAINING = "remaining"
    const val COMPLETED = "completed_ms"
    const val TOTAL = "total_ms"
    const val PART = "part"
    const val PARTS = "parts"
    const val MESSAGE = "message"
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class WhisperRecognitionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tasks by lazy { WhisperTaskStore(applicationContext) }
    private val checkpoints by lazy { WhisperCheckpointStore(applicationContext) }
    private val channel = "rivocaption_whisper_asr"
    private val notificationId = 49031
    @Volatile private var occupied = false
    @Volatile private var pauseRequested = false
    @Volatile private var cancelRequested = false

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "RivoCaption transcription",
                NotificationManager.IMPORTANCE_LOW).apply {
                description = "Background speech transcription, pause and cancel"
            }
        )
    }

    // Binding to Activity is intentionally unsupported: closing UI must never
    // cancel or own the lifetime of the ongoing Whisper decoding.
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            WhisperAsrIpc.ACTION_CANCEL -> {
                cancelRequested = true
                pauseRequested = true
                val job = tasks.read()
                if (job != null) {
                    // Invalidate state before native-process termination.
                    tasks.save(job.copy(state = "CANCELLED", phase = "Transcription cancelled"))
                    checkpoints.discard(job.id)
                }
                if (occupied) Process.killProcess(Process.myPid())
                else stopSelf()
                return START_NOT_STICKY
            }
            WhisperAsrIpc.ACTION_PAUSE -> {
                pauseRequested = true
                tasks.modify { job ->
                    if (job.active()) job.copy(
                        state = if (occupied) "PAUSING" else "PAUSED",
                        phase = if (occupied) "Pausing after the current audio part"
                            else "Paused, ready to resume"
                    ) else job
                }
                if (!occupied) stopSelf()
                else publish()
                return START_NOT_STICKY
            }
            WhisperAsrIpc.ACTION_START, WhisperAsrIpc.ACTION_RESUME -> {
                val job = tasks.read() ?: run { stopSelf(); return START_NOT_STICKY }
                if (job.state in setOf("CANCELLED", "COMPLETED", "COMPLETED_APPLIED")) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                beginForeground(job.phase.ifBlank { "Preparing audio" }, job.percent)
                if (!occupied) {
                    pauseRequested = false
                    cancelRequested = false
                    occupied = true
                    scope.launch { runTask(job.id) }
                } else {
                    // Duplicate starts must not replace the real native decode phase.
                    Log.i("RivoCaptionWhisper", "Ignored duplicate start while decoding")
                    publish()
                }
                return START_NOT_STICKY
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w("RivoCaptionWhisper", "Android media-processing time budget expired")
        tasks.modify { it.copy(state = "INTERRUPTED",
            phase = "Android time limit reached. Resume from the last saved part.") }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
        Process.killProcess(Process.myPid())
    }

    private fun action(action: String, number: Int): PendingIntent =
        PendingIntent.getService(
            this, number, Intent(this, WhisperRecognitionService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun notification(phase: String, progress: Int): Notification {
        val open = PendingIntent.getActivity(
            this, 19, Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("RivoCaption · Transcribing in background")
            .setContentText(phase)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(R.drawable.ic_notification, "Pause",
                action(WhisperAsrIpc.ACTION_PAUSE, 20))
            .addAction(R.drawable.ic_notification, "Cancel",
                action(WhisperAsrIpc.ACTION_CANCEL, 21))
            .setProgress(100, progress.coerceIn(0, 99), false)
            .build()
    }

    private fun beginForeground(phase: String, progress: Int) {
        val note = notification(phase, progress)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
            else ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            startForeground(notificationId, note, type)
        } else startForeground(notificationId, note)
    }

    private fun publish() {
        val state = tasks.read() ?: return
        runCatching {
            getSystemService(NotificationManager::class.java)
                .notify(notificationId, notification(state.phase, state.percent))
        }
    }

    private fun update(
        id: String, state: String, phase: String,
        completed: Long? = null, total: Long? = null,
        remaining: Long? = null
    ) {
        if (cancelRequested) return
        tasks.modify { job ->
            if (job.id != id || job.state == "CANCELLED") job
            else {
                val done = completed ?: job.completedMs
                val size = total ?: job.totalMs
                job.copy(
                    state = state, phase = phase,
                    percent = if (size > 0) ((done * 100L) / size)
                        .toInt().coerceIn(0, if (state == "COMPLETED") 100 else 99)
                        else job.percent,
                    completedMs = done, totalMs = size,
                    // Moving from "Saved part" to "Transcribing part" must not
                    // discard the measured ETA from previously completed chunks.
                    remainingMs = if (state == "RUNNING" && remaining == null)
                        job.remainingMs else remaining
                )
            }
        }
        publish()
    }

    private fun abortIfRequested() {
        if (cancelRequested) throw InterruptedException("Cancelled")
        if (pauseRequested) throw PauseRequested()
    }

    private class PauseRequested : RuntimeException()

    private suspend fun runTask(expectedId: String) {
        val heartbeat = scope.launch {
            while (occupied) {
                delay(4_000)
                if (occupied && !cancelRequested) {
                    tasks.modify { job ->
                        if (job.id == expectedId && job.active()) job.copy()
                        else job
                    }
                }
            }
        }
        try {
            val job = tasks.read() ?: error("Transcription session missing")
            check(job.id == expectedId)
            val modelFile = File(job.modelPath).canonicalFile
            val validModelDir = File(filesDir, "whisper-models").canonicalPath
            require(modelFile.path.startsWith(validModelDir + File.separator) &&
                modelFile.isFile) { "Speech model is unavailable" }
            val quality = WhisperQuality.entries.firstOrNull { it.fileName == modelFile.name }
                ?: error("Unknown Whisper model")
            check(WhisperDevicePolicy.compatible(this, quality)) {
                WhisperDevicePolicy.requirement(quality)
            }
            val video = Uri.parse(job.videoUri)
            val wav = checkpoints.wav(expectedId)
            var audioReady = runCatching {
                WhisperWavChunks.validateAndCountFrames(wav) > 0L
            }.getOrDefault(false)
            if (!audioReady) {
                abortIfRequested()
                update(expectedId, "PREPARING", "Extracting audio")
                val extracted = WhisperVideoAudio.extract(this, video, { percent ->
                    abortIfRequested()
                    tasks.modify { current ->
                        if (current.id == expectedId) current.copy(
                            phase = "Extracting audio · $percent%") else current
                    }
                    if (percent % 5 == 0) publish()
                })
                try {
                    abortIfRequested()
                    val partial = File(wav.parentFile, wav.name + ".partial")
                    extracted.copyTo(partial, overwrite = true)
                    check(partial.renameTo(wav)) { "Could not save extracted audio" }
                    audioReady = true
                } finally {
                    extracted.delete()
                    File(wav.parentFile, wav.name + ".partial").delete()
                }
            }
            check(audioReady) { "Audio extraction failed" }
            abortIfRequested()

            val totalFrames = WhisperWavChunks.validateAndCountFrames(wav)
            val options = WhisperPerformanceOptions(job.skipSilentChunks,
                job.adaptiveThreads, job.chunkSeconds)
            val windows = WhisperWavChunks.plan(totalFrames, options.chunkSeconds)
            val totalMs = totalFrames * 1_000L / WhisperWavChunks.SAMPLE_RATE
            val checkpoint = checkpoints.read(expectedId)
                ?.takeIf { it.completedParts in 0..windows.size }
                ?: WhisperCheckpointStore.Snapshot(0, emptyList())
            val all = ArrayList(checkpoint.captions)
            var position = checkpoint.completedParts
            val decodeStart = SystemClock.elapsedRealtime()
            tasks.modify { current ->
                // ETA from a previous process/session is not evidence about
                // this resumed run; fresh samples will be measured on decode.
                if (current.id == expectedId) current.copy(
                    remainingMs = null, partStartedAtMs = 0L, partIndex = 0
                ) else current
            }
            update(expectedId, "RUNNING",
                "Resuming from saved audio part ${position + 1}/${windows.size}",
                completed = if (position < windows.size) windows[position].coreStartMs
                    else totalMs, total = totalMs)

            if (position < windows.size) {
                update(expectedId, "RUNNING", "Loading " + quality.label + " model",
                    completed = windows[position].coreStartMs, total = totalMs)
                val modelLoadAt = SystemClock.elapsedRealtime()
                Log.i("RivoCaptionWhisper", "Loading verified model: " + quality.name)
                val model = Whisper.loadModel(applicationContext, modelFile.absolutePath)
                Log.i("RivoCaptionWhisper",
                    "Model loaded in " + (SystemClock.elapsedRealtime() - modelLoadAt) + "ms")
                try {
                    while (position < windows.size) {
                        abortIfRequested()
                        val window = windows[position]
                        update(expectedId, "RUNNING",
                            "Transcribing part ${position + 1}/${windows.size}",
                            completed = window.coreStartMs, total = totalMs)
                        tasks.modify { current ->
                            if (current.id == expectedId && current.active()) current.copy(
                                partStartedAtMs = System.currentTimeMillis(),
                                partIndex = position + 1,
                                partCount = windows.size
                            ) else current
                        }
                        val piece = File.createTempFile("rivo-asr-piece-", ".wav", cacheDir)
                        try {
                            if (options.skipSilentChunks &&
                                WhisperSilenceGate.entirelySilent(wav, window)) {
                                // A complete, conservatively silent chunk is checkpointed
                                // exactly like a decoded chunk to preserve resume consistency.
                                checkpoints.save(expectedId,
                                    WhisperCheckpointStore.Snapshot(position + 1, all.toList()))
                                position++
                                tasks.modify { current ->
                                    if (current.id == expectedId && current.active())
                                        current.copy(partStartedAtMs = 0L, partIndex = 0)
                                    else current
                                }
                                update(expectedId, "RUNNING", "Skipped fully silent part $position",
                                    completed = window.coreEndMs, total = totalMs)
                                continue
                            }
                            WhisperWavChunks.writeChunk(wav, piece, window)
                            val decodeAt = SystemClock.elapsedRealtime()
                            val cpuAt = Process.getElapsedCpuTime()
                            Log.i("RivoCaptionWhisper", "Starting actual JNI chunk " +
                                (position + 1) + "/" + windows.size +
                                " durationSec=" + options.chunkSeconds +
                                " threads=" + options.threadCount(
                                    Runtime.getRuntime().availableProcessors()))
                            val decoded = Whisper.transcribe(model, piece.absolutePath,
                                WhisperConfig(
                                    language = job.language.substringBefore('-')
                                        .takeIf { it.isNotBlank() && it != "auto" } ?: "auto",
                                    translate = false,
                                    threads = options.threadCount(
                                        Runtime.getRuntime().availableProcessors()),
                                    maxSegmentLength = 60,
                                    printTimestamps = true
                                ))
                            Log.i("RivoCaptionWhisper", "JNI chunk " + (position + 1) +
                                " completed wallMs=" + (SystemClock.elapsedRealtime() - decodeAt) +
                                " cpuMs=" + (Process.getElapsedCpuTime() - cpuAt) +
                                " segments=" + decoded.segments.size)
                            // Once JNI returns, keep the whole chunk together and
                            // commit it atomically BEFORE advancing progress.
                            for (segment in decoded.segments) {
                                val text = TranscriptQuality.clean(segment.text)
                                if (text.isBlank()) continue
                                val start = (window.offsetMs + segment.startMs.toLong())
                                    .coerceIn(window.offsetMs, window.endFrame *
                                        1_000L / WhisperWavChunks.SAMPLE_RATE)
                                val end = (window.offsetMs + segment.endMs.toLong())
                                    .coerceAtLeast(start + 1L)
                                val middle = (start + end) / 2L
                                if (middle < window.coreStartMs || middle >= window.coreEndMs) continue
                                all.add(Caption(all.size.toLong() + 1L, start, end, text))
                            }
                            checkpoints.save(expectedId,
                                WhisperCheckpointStore.Snapshot(position + 1, all.toList()))
                            position += 1
                        } finally {
                            piece.delete()
                        }
                        val snap = WhisperProgress.estimate(
                            window.coreEndMs, totalMs,
                            SystemClock.elapsedRealtime() - decodeStart)
                        tasks.modify { current ->
                            if (current.id == expectedId && current.active())
                                current.copy(partStartedAtMs = 0L, partIndex = 0)
                            else current
                        }
                        update(expectedId, "RUNNING",
                            "Saved part $position/${windows.size}",
                            completed = snap.completedMs, total = snap.totalMs,
                            remaining = snap.remainingMs)
                        abortIfRequested()
                    }
                } finally {
                    Whisper.releaseModel(model)
                }
            }
            abortIfRequested()
            val captions = TranscriptQuality.captions(all)
            checkpoints.save(expectedId,
                WhisperCheckpointStore.Snapshot(windows.size, captions, complete = true))
            update(expectedId, "COMPLETED",
                "Transcription complete · ${captions.size} captions saved",
                completed = totalMs, total = totalMs)
            // Keep the result until the editor commits it to the project.
        } catch (_: PauseRequested) {
            tasks.modify { current ->
                if (current.id == expectedId)
                    current.copy(partStartedAtMs = 0L, partIndex = 0)
                else current
            }
            update(expectedId, "PAUSED", "Paused. Resume from the last saved audio part.")
        } catch (error: Exception) {
            if (!cancelRequested) {
                Log.e("RivoCaptionWhisper", "Background Whisper failed", error)
                update(expectedId, "INTERRUPTED",
                    "Stopped: ${error.message ?: "unknown error"}. Resume from saved part.")
            }
        } finally {
            occupied = false
            heartbeat.cancel()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
