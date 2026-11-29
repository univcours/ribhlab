package com.rivocaption.editor

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

/**
 * The durable source of truth for one Whisper job. The foreground service
 * and editor are in different processes: SharedPreferences caches are unsafe.
 */
internal class WhisperTaskStore(context: Context) {
    private val file = AtomicFile(File(context.applicationContext.filesDir, "whisper-active-job.json"))

    data class Task(
        val id: String,
        val videoUri: String,
        val modelPath: String,
        val language: String,
        val state: String,
        val percent: Int = 0,
        val phase: String = "",
        val completedMs: Long = 0,
        val totalMs: Long = 0,
        val remainingMs: Long? = null,
        val startedAtMs: Long = System.currentTimeMillis(),
        val updatedAt: Long = System.currentTimeMillis(),
        val skipSilentChunks: Boolean = false,
        val adaptiveThreads: Boolean = false,
        val chunkSeconds: Int = 20,
        val partStartedAtMs: Long = 0L,
        val partIndex: Int = 0,
        val partCount: Int = 0
    ) {
        fun active(): Boolean = state in setOf("QUEUED", "PREPARING", "RUNNING", "PAUSING")
        fun paused(): Boolean = state in setOf("PAUSED", "INTERRUPTED")
        fun finished(): Boolean = state == "COMPLETED" || state == "COMPLETED_APPLIED"
    }

    @Synchronized
    fun read(): Task? = runCatching {
        if (!file.baseFile.exists()) return@runCatching null
        val json = file.openRead().bufferedReader(Charsets.UTF_8)
            .use { JSONObject(it.readText()) }
        Task(
            id = json.getString("id"),
            videoUri = json.getString("videoUri"),
            modelPath = json.getString("modelPath"),
            language = json.getString("language"),
            state = json.getString("state"),
            percent = json.optInt("percent", 0).coerceIn(0, 100),
            phase = json.optString("phase"),
            completedMs = json.optLong("completedMs", 0),
            totalMs = json.optLong("totalMs", 0),
            remainingMs = json.optLong("remainingMs", -1).takeIf { it >= 0L },
            startedAtMs = json.optLong("startedAtMs",
                json.optLong("updatedAt", System.currentTimeMillis())),
            updatedAt = json.optLong("updatedAt", 0),
            skipSilentChunks = json.optBoolean("skipSilentChunks", false),
            adaptiveThreads = json.optBoolean("adaptiveThreads", false),
            chunkSeconds = json.optInt("chunkSeconds", 20).takeIf {
                it == 10 || it == 20 || it == 30
            } ?: 20,
            partStartedAtMs = json.optLong("partStartedAtMs", 0).coerceAtLeast(0),
            partIndex = json.optInt("partIndex", 0).coerceAtLeast(0),
            partCount = json.optInt("partCount", 0).coerceAtLeast(0)
        )
    }.getOrNull()

    @Synchronized
    fun save(job: Task) {
        require(WhisperCheckpointStore.validId(job.id))
        val json = JSONObject()
            .put("id", job.id)
            .put("videoUri", job.videoUri)
            .put("modelPath", job.modelPath)
            .put("language", job.language)
            .put("state", job.state)
            .put("percent", job.percent.coerceIn(0, 100))
            .put("phase", job.phase)
            .put("completedMs", job.completedMs)
            .put("totalMs", job.totalMs)
            .put("remainingMs", job.remainingMs ?: -1L)
            .put("startedAtMs", job.startedAtMs)
            .put("updatedAt", System.currentTimeMillis())
            .put("skipSilentChunks", job.skipSilentChunks)
            .put("adaptiveThreads", job.adaptiveThreads)
            .put("chunkSeconds", job.chunkSeconds)
            .put("partStartedAtMs", job.partStartedAtMs)
            .put("partIndex", job.partIndex)
            .put("partCount", job.partCount)
        val stream = file.startWrite()
        try {
            stream.write(json.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    @Synchronized
    fun modify(block: (Task) -> Task) {
        val before = read() ?: return
        save(block(before))
    }

    @Synchronized
    fun discard() = file.delete()
}
