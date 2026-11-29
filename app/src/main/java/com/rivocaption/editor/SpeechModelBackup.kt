package com.rivocaption.editor

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Backups are only needed when uninstalling, changing signing keys or changing phones. */
object ModelBackupFormat {
    private const val PREFIX = "rivocaption-model-v1/"
    fun safe(path: String): Boolean = path.isNotBlank() && !path.startsWith("/") &&
        !path.contains('\\') && !path.contains('\u0000') && path.split("/").all {
            it.isNotBlank() && it != ".." && it != "."
        }
    fun entry(model: SpeechModelSpec, relative: String): String {
        require(SpeechCatalog.vetted(model) && safe(relative))
        return PREFIX + model.id + "/" + relative
    }
    fun model(path: String): SpeechModelSpec? =
        if (!path.startsWith(PREFIX)) null else SpeechCatalog.availableModels.firstOrNull {
            it.id == path.removePrefix(PREFIX).substringBefore("/")
        }
    fun relative(model: SpeechModelSpec, path: String): String? {
        val prefix = PREFIX + model.id + "/"
        return if (path.startsWith(prefix)) {
            path.removePrefix(prefix).takeIf(::safe)
        } else null
    }
}

class SpeechModelBackup(private val context: Context) {
    private val manager = SpeechModelManager(context)
    private val root get() = File(context.filesDir, "speech-models")
    private val maxBytes = 2_100L * 1024L * 1024L

    data class RestoreResult(val model: SpeechModelSpec, val exists: Boolean)

    suspend fun export(model: SpeechModelSpec, destination: Uri, onProgress: (Int) -> Unit = {}) =
        withContext(Dispatchers.IO) {
            check(manager.installed(model)) { "Model is not downloaded" }
            val source = manager.directory(model)
            val prefix = source.canonicalPath + File.separator
            val files = source.walkTopDown().filter { it.isFile }.toList()
            check(files.isNotEmpty() && files.size <= 5000) { "Invalid model file count" }
            val total = files.sumOf { it.length() }
            check(total in 1L..maxBytes) { "Model exceeds backup limit" }
            var done = 0L
            val out = context.contentResolver.openOutputStream(destination, "w")
                ?: error("Could not open backup destination")
            ZipOutputStream(out.buffered()).use { zip ->
                zip.setLevel(java.util.zip.Deflater.BEST_SPEED)
                for (file in files) {
                    currentCoroutineContext().ensureActive()
                    check(file.canonicalPath.startsWith(prefix)) { "Unsafe model file" }
                    val relative = file.relativeTo(source).invariantSeparatorsPath
                    zip.putNextEntry(ZipEntry(ModelBackupFormat.entry(model, relative)))
                    file.inputStream().use { input ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (n == 0) continue
                            zip.write(buffer, 0, n)
                            done += n
                            onProgress(((done * 100) / total).toInt().coerceIn(0, 99))
                        }
                    }
                    zip.closeEntry()
                }
            }
            onProgress(100)
        }

    suspend fun restore(source: Uri, onProgress: (Int) -> Unit = {}): RestoreResult =
        withContext(Dispatchers.IO) {
            check(root.isDirectory || root.mkdirs()) { "No model storage" }
            val stream = context.contentResolver.openInputStream(source)
                ?: error("Could not open model backup")
            var selected: SpeechModelSpec? = null
            var staging: File? = null
            var bytes = 0L
            var entries = 0
            val seen = HashSet<String>()
            try {
                ZipInputStream(stream.buffered()).use { zip ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val item = zip.nextEntry ?: break
                        entries++
                        check(entries <= 5000) { "Too many files in backup" }
                        val m = ModelBackupFormat.model(item.name)
                            ?: error("Unknown model in backup")
                        if (selected == null) {
                            selected = m
                            if (manager.installed(m)) {
                                return@withContext RestoreResult(m, true)
                            }
                            check(!manager.directory(m).exists()) {
                                "Existing model directory is never overwritten"
                            }
                            staging = File(root, ".restore-" + m.id + "-" + System.nanoTime())
                            check(staging!!.mkdirs()) { "Could not create staging area" }
                        }
                        check(m.id == selected!!.id) { "One model per backup ZIP" }
                        val relative = ModelBackupFormat.relative(m, item.name)
                            ?: error("Unsafe ZIP file path")
                        check(seen.add(relative)) { "Duplicate ZIP entry" }
                        val target = File(staging!!, relative)
                        check(target.canonicalPath.startsWith(staging!!.canonicalPath + File.separator)) {
                            "ZIP path outside model folder"
                        }
                        if (item.isDirectory) {
                            check(target.isDirectory || target.mkdirs())
                        } else {
                            check(target.parentFile?.isDirectory == true ||
                                target.parentFile?.mkdirs() == true)
                            FileOutputStream(target).use { output ->
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val n = zip.read(buffer)
                                    if (n < 0) break
                                    if (n == 0) continue
                                    bytes += n
                                    check(bytes <= maxBytes) { "Unpacked backup exceeds size limit" }
                                    output.write(buffer, 0, n)
                                }
                            }
                        }
                        zip.closeEntry()
                        onProgress((entries / 30).coerceIn(0, 98))
                    }
                }
                val model = selected ?: error("Empty model backup")
                val temp = staging ?: error("No restored model files")
                check(File(temp, "am/final.mdl").isFile &&
                    File(temp, "conf/model.conf").isFile) {
                    "Backup incomplete; no installed models were changed"
                }
                val target = manager.directory(model)
                check(!target.exists()) { "Installed model cannot be overwritten" }
                check(temp.renameTo(target)) { "Could not finish restoring the model" }
                onProgress(100)
                RestoreResult(model, false)
            } finally {
                staging?.takeIf { it.exists() }?.deleteRecursively()
            }
        }
}
