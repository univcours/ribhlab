package com.rivocaption.editor

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Durable, per-video Whisper checkpoint. Only FULLY decoded 20-second chunks are
 * committed; an interrupted JNI call is re-run, never counted as completed.
 * Stored in filesDir (not cacheDir) to survive activity/process recreation.
 */
internal class WhisperCheckpointStore(context: Context) {
    private val directory = File(context.applicationContext.filesDir, "whisper-checkpoints")

    data class Snapshot(
        val completedParts: Int,
        val captions: List<Caption>,
        val complete: Boolean = false
    )

    companion object {
        fun id(videoUri: String, modelName: String, language: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(("$videoUri\n$modelName\n$language").toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }

        fun validId(id: String): Boolean = id.matches(Regex("[0-9a-f]{64}"))
    }

    private fun path(id: String, suffix: String): File {
        require(validId(id)) { "Invalid transcription checkpoint" }
        check(directory.isDirectory || directory.mkdirs()) { "Cannot create checkpoint folder" }
        return File(directory, "$id.$suffix")
    }

    fun wav(id: String): File = path(id, "wav")

    @Synchronized
    fun read(id: String): Snapshot? = runCatching {
        val target = AtomicFile(path(id, "json"))
        if (!target.baseFile.isFile) return@runCatching null
        val json = target.openRead().bufferedReader(Charsets.UTF_8).use {
            JSONObject(it.readText())
        }
        val parts = json.getInt("completedParts").coerceAtLeast(0)
        val entries = json.getJSONArray("captions")
        val captions = buildList {
            for (index in 0 until entries.length()) {
                val caption = entries.getJSONObject(index)
                add(Caption(caption.getLong("id"), caption.getLong("startMs"),
                    caption.getLong("endMs"), caption.getString("text")))
            }
        }
        Snapshot(parts, captions, json.optBoolean("complete", false))
    }.getOrNull()

    @Synchronized
    fun save(id: String, value: Snapshot) {
        val entries = JSONArray()
        value.captions.forEach { caption ->
            entries.put(JSONObject()
                .put("id", caption.id)
                .put("startMs", caption.startMs)
                .put("endMs", caption.endMs)
                .put("text", caption.text))
        }
        val json = JSONObject()
            .put("completedParts", value.completedParts)
            .put("complete", value.complete)
            .put("captions", entries)
        val atomic = AtomicFile(path(id, "json"))
        val stream = atomic.startWrite()
        try {
            stream.write(json.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (error: Exception) {
            atomic.failWrite(stream)
            throw error
        }
    }

    @Synchronized
    fun discard(id: String) {
        if (!validId(id)) return
        val checkpoint = AtomicFile(path(id, "json"))
        checkpoint.delete()
        wav(id).delete()
    }
}
