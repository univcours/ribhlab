package com.rivocaption.editor

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Fallback for document providers that cannot offer a seekable file descriptor.
 * Only called on a user's explicit action, not during every normal video import.
 * Keeps a local app-private seekable video copy with the original container type.
 */
object LocalVideoCopy {
    private const val MAX_VIDEO_BYTES = 2L * 1024 * 1024 * 1024

    suspend fun create(context: Context, source: Uri, progress: (Int) -> Unit = {}): Uri =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val mime = resolver.getType(source).orEmpty()
            val filename = resolver.query(
                source, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null, null, null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use Pair("", -1L)
                val n = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val z = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (n >= 0) cursor.getString(n).orEmpty() else ""
                val size = if (z >= 0 && !cursor.isNull(z)) cursor.getLong(z) else -1L
                Pair(name, size)
            } ?: Pair("", -1L)
            val expected = filename.second
            require(expected <= MAX_VIDEO_BYTES) { "Video is too large for a local copy (max 2 GB)" }
            val extension = filename.first.substringAfterLast('.', "").lowercase()
                .takeIf { it in setOf("mp4", "m4v", "mov", "mkv", "webm", "avi", "3gp") }
                ?: MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                    ?.takeIf { it in setOf("mp4", "m4v", "mov", "mkv", "webm", "avi", "3gp") }
                ?: "mp4"
            val directory = File(context.filesDir, "imported-videos")
            check(directory.isDirectory || directory.mkdirs()) { "Cannot create video storage" }
            check(directory.usableSpace > (if (expected > 0) expected else 120L * 1024 * 1024)) {
                "Not enough free storage for a local video copy"
            }
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(source.toString().toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            val destination = File(directory, "$digest.$extension")
            if (destination.isFile && destination.length() > 0L) {
                progress(100)
                return@withContext Uri.fromFile(destination)
            }
            val temporary = File(directory, "$digest.partial")
            try {
                var copied = 0L
                val input = resolver.openInputStream(source)
                    ?: error("Cannot read video from its document provider")
                input.use { stream ->
                    FileOutputStream(temporary).use { output ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = stream.read(buffer)
                            if (n < 0) break
                            if (n == 0) continue
                            copied += n
                            require(copied <= MAX_VIDEO_BYTES) { "Video exceeds 2 GB limit" }
                            output.write(buffer, 0, n)
                            if (expected > 0L) {
                                progress((copied * 100 / expected).toInt().coerceIn(0, 99))
                            }
                        }
                        output.fd.sync()
                    }
                }
                check(copied > 0L) { "Empty video file" }
                check(temporary.renameTo(destination)) { "Cannot save video locally" }
                progress(100)
                Uri.fromFile(destination)
            } catch (failure: Exception) {
                temporary.delete()
                throw failure
            }
        }
}
