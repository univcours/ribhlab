package com.rivocaption.editor

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import android.net.Uri

/** Local MVP persistence. Room multi-project schema is a follow-on milestone. */
class ProjectStorage(private val context: Context) {
    private val file get() = File(context.filesDir, "project-v1.json")
    private val archiveDir get() = File(context.filesDir, "projects-v2")

    private fun hashUri(uri: String): String = MessageDigest.getInstance("SHA-256")
        .digest(uri.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    private fun projectFile(uri: String): File =
        File(archiveDir, hashUri(uri) + ".json")

    data class ProjectInfo(val id: String, val name: String, val updatedAt: Long)

    fun listProjects(): List<ProjectInfo> = runCatching {
        archiveDir.listFiles().orEmpty()
            .filter { it.isFile && it.name.matches(Regex("[0-9a-f]{64}\\.json")) }
            .sortedByDescending { it.lastModified() }
            .take(30)
            .mapNotNull { entry ->
                val json = JSONObject(entry.readText(Charsets.UTF_8))
                val uri = json.optString("uri")
                if (uri.isBlank()) null else ProjectInfo(
                    entry.name.removeSuffix(".json"),
                    Uri.parse(uri).lastPathSegment?.takeLast(55) ?: "Video project",
                    entry.lastModified()
                )
            }
    }.getOrDefault(emptyList())

    fun openProject(id: String): SavedProject? = runCatching {
        require(id.matches(Regex("[0-9a-f]{64}"))) { "Invalid project identifier" }
        val entry = File(archiveDir, "$id.json")
        if (!entry.isFile) null else decode(JSONObject(entry.readText(Charsets.UTF_8)))
    }.getOrNull()

    private fun decode(json: JSONObject): SavedProject {
        val captions = buildList {
            val raw = json.optJSONArray("captions")
            if (raw != null) for (i in 0 until raw.length()) {
                val c = raw.getJSONObject(i)
                add(Caption(c.getLong("id"), c.getLong("startMs"),
                    c.getLong("endMs"), c.getString("text")))
            }
        }
        val originals = buildList {
            val raw = json.optJSONArray("originalCaptions")
            if (raw != null) for (i in 0 until raw.length()) {
                val c = raw.getJSONObject(i)
                add(Caption(c.getLong("id"), c.getLong("startMs"),
                    c.getLong("endMs"), c.getString("text")))
            }
        }
        val savedAppearance = json.optJSONObject("captionAppearance")
        val appearance = CaptionAppearance(
            sizeScale = savedAppearance?.optDouble("sizeScale", 1.0)?.toFloat() ?: 1f,
            positionFraction = savedAppearance?.let {
                if (it.has("positionFraction") && !it.isNull("positionFraction"))
                    it.optDouble("positionFraction", 0.83).toFloat() else null
            },
            textColorArgb = savedAppearance?.let {
                if (it.has("textColorArgb") && !it.isNull("textColorArgb"))
                    it.optInt("textColorArgb") else null
            },
            backgroundColorArgb = savedAppearance?.let {
                if (it.has("backgroundColorArgb") && !it.isNull("backgroundColorArgb"))
                    it.optInt("backgroundColorArgb") else null
            }
        ).sanitized()
        return SavedProject(json.optString("uri"), captions, originals,
            CaptionStyle.safeFrom(json.optString("style", "CLASSIC")).name, appearance)
    }

    private fun atomicWrite(destination: File, data: String) {
        // Keep the previous complete project if writing fails mid-update.
        // Never copy-overwrite the original JSON, which can truncate it.
        val target = AtomicFile(destination)
        val stream = target.startWrite()
        try {
            stream.write(data.toByteArray(Charsets.UTF_8))
            target.finishWrite(stream)
        } catch (failure: Exception) {
            target.failWrite(stream)
            throw failure
        }
    }


    fun load(): SavedProject? = runCatching {
        if (!file.exists()) null
        else decode(JSONObject(file.readText(Charsets.UTF_8)))
    }.getOrNull()

    @Synchronized
    fun save(project: SavedProject) {
        val json = JSONObject().put("uri", project.uri)
        val array = JSONArray()
        project.captions.forEach { c ->
            array.put(JSONObject().put("id", c.id)
                .put("startMs", c.startMs).put("endMs", c.endMs).put("text", c.text))
        }
        json.put("captions", array)
        val originalArray = JSONArray()
        project.originalCaptions.forEach { c ->
            originalArray.put(JSONObject().put("id", c.id)
                .put("startMs", c.startMs).put("endMs", c.endMs).put("text", c.text))
        }
        json.put("originalCaptions", originalArray)
        json.put("style", project.style)
        val appearance = project.appearance.sanitized()
        val appearanceJson = JSONObject().put("sizeScale", appearance.sizeScale.toDouble())
        appearance.positionFraction?.let {
            appearanceJson.put("positionFraction", it.toDouble())
        }
        appearance.textColorArgb?.let { appearanceJson.put("textColorArgb", it) }
        appearance.backgroundColorArgb?.let { appearanceJson.put("backgroundColorArgb", it) }
        json.put("captionAppearance", appearanceJson)
        atomicWrite(file, json.toString())
        if (project.uri.isNotBlank()) {
            check(archiveDir.isDirectory || archiveDir.mkdirs())
            atomicWrite(projectFile(project.uri), json.toString())
        }
    }
}
data class SavedProject(
    val uri: String,
    val captions: List<Caption>,
    val originalCaptions: List<Caption> = emptyList(),
    val style: String = CaptionStyle.CLASSIC.name,
    val appearance: CaptionAppearance = CaptionAppearance()
)
