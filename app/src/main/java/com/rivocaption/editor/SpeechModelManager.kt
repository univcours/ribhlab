package com.rivocaption.editor

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.io.IOException
import java.net.URL
import java.util.zip.ZipInputStream
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Download vetted speech models on demand, then recognize audio offline. */
class SpeechModelManager(private val context: Context) {
    companion object {
        private const val BASE_URL = "https://alphacephei.com/vosk/models/"
        private const val MAX_DOWNLOAD_BYTES = 700L * 1024L * 1024L
        private const val MAX_UNPACKED_BYTES = 2_100L * 1024L * 1024L
    }

    private val root get() = File(context.filesDir, "speech-models")
    private fun archive(model: SpeechModelSpec) = File(root, model.id + ".zip.part")

    fun directory(model: SpeechModelSpec): File {
        require(SpeechCatalog.vetted(model))
        return File(root, model.id)
    }

    fun installed(model: SpeechModelSpec): Boolean {
        val dir = directory(model)
        return File(dir, "am/final.mdl").isFile && File(dir, "conf/model.conf").isFile
    }

    suspend fun install(
        model: SpeechModelSpec,
        onProgress: (Int) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        require(SpeechCatalog.vetted(model)) { "Untrusted model" }
        // An in-app update retains filesDir. Keep valid installed models untouched.
        if (installed(model)) {
            onProgress(100)
            return@withContext directory(model)
        }
        check(root.isDirectory || root.mkdirs()) { "Cannot create speech model storage" }
        val freeSpace = root.usableSpace
        val estimate = model.downloadMb.toLong() * 1024 * 1024 * 3
        check(freeSpace > estimate) { "Not enough free storage for " + model.label }
        val archive = archive(model)
        var existing = if (archive.isFile) archive.length() else 0L
        if (existing > MAX_DOWNLOAD_BYTES) {
            archive.delete()
            existing = 0L
        }
        val staging = File(root, ".${model.id}-staging")
        var connection: HttpsURLConnection? = null
        try {
            connection = URL(BASE_URL + model.id + ".zip").openConnection() as HttpsURLConnection
            connection.connectTimeout = 20_000
            connection.readTimeout = 40_000
            connection.instanceFollowRedirects = true
            if (existing > 0) {
                connection.setRequestProperty("Range", "bytes=" + existing + "-")
            }
            connection.connect()
            val response = connection.responseCode
            check(response == HttpURLConnection.HTTP_OK ||
                response == HttpURLConnection.HTTP_PARTIAL) {
                "Download failed: HTTP " + response
            }
            val range = connection.getHeaderField("Content-Range").orEmpty()
            val resume = existing > 0 && response == 206 &&
                range.startsWith("bytes " + existing + "-")
            if (response == 206 && !resume) {
                error("Invalid HTTP resume range returned by model server")
            }
            if (!resume) existing = 0L
            val remainder = connection.contentLengthLong
            val length = if (remainder > 0) remainder + existing else -1L
            require(length <= MAX_DOWNLOAD_BYTES || length < 0) {
                "Speech model archive too large"
            }
            var downloaded = existing
            connection.inputStream.use { input ->
                FileOutputStream(archive, resume).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        downloaded += count
                        require(downloaded <= MAX_DOWNLOAD_BYTES) {
                            "Speech model archive exceeds size limit"
                        }
                        output.write(buffer, 0, count)
                        if (length > 0) onProgress(
                            ((downloaded.toDouble() / length) * 70).toInt().coerceIn(0, 70)
                        )
                    }
                    output.fd.sync()
                }
            }
            if (length > 0 && downloaded != length) {
                throw IOException("Incomplete archive: " + downloaded + " of " + length)
            }
            staging.deleteRecursively()
            check(staging.mkdirs())
            try {
                var inflatedBytes = 0L
                var count = 0
                val prefix = model.id + "/"
                val canonicalRoot = staging.canonicalPath + File.separator
                ZipInputStream(archive.inputStream().buffered()).use { zip ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val entry = zip.nextEntry ?: break
                        count++
                        require(count <= 5000) { "Too many model files" }
                        val name = entry.name.replace('\\', '/')
                        require(name == model.id || name.startsWith(prefix)) {
                            "Unexpected model archive file"
                        }
                        val relative = name.removePrefix(prefix)
                        if (name != model.id && relative.isNotBlank()) {
                            val dest = File(staging, relative)
                            require(dest.canonicalPath.startsWith(canonicalRoot)) {
                                "Unsafe model archive path"
                            }
                            if (entry.isDirectory) {
                                check(dest.isDirectory || dest.mkdirs())
                            } else {
                                check(dest.parentFile?.isDirectory == true ||
                                    dest.parentFile?.mkdirs() == true)
                                FileOutputStream(dest).use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    while (true) {
                                        currentCoroutineContext().ensureActive()
                                        val bytes = zip.read(buffer)
                                        if (bytes < 0) break
                                        if (bytes == 0) continue
                                        inflatedBytes += bytes
                                        require(inflatedBytes <= MAX_UNPACKED_BYTES) {
                                            "Model uncompressed size exceeds limit"
                                        }
                                        output.write(buffer, 0, bytes)
                                    }
                                }
                            }
                        }
                        zip.closeEntry()
                        if (count % 20 == 0) onProgress((70 + (count / 15)).coerceAtMost(98))
                    }
                }
                check(File(staging, "am/final.mdl").isFile &&
                    File(staging, "conf/model.conf").isFile) {
                    "Speech archive is invalid"
                }
                val destination = directory(model)
                check(!destination.exists() || destination.deleteRecursively())
                check(staging.renameTo(destination)) { "Cannot finish model installation" }
                archive.delete()
                onProgress(100)
                destination
            } catch (e: Exception) {
                staging.deleteRecursively()
                throw e
            }
        } finally {
            connection?.disconnect()
            // Persist archive while incomplete for HTTP Range resume on next run.
        }
    }

    fun delete(model: SpeechModelSpec): Boolean =
        (!directory(model).exists() || directory(model).deleteRecursively()) &&
            (!archive(model).exists() || archive(model).delete())
}
