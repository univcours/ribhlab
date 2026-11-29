package com.rivocaption.editor

import android.app.ActivityManager
import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class WhisperQuality(
    val fileName: String, val label: String, val approxMb: Int,
    val minBytes: Long, val maxBytes: Long,
    val minDeviceRamBytes: Long = 0L,
    val expectedSha256: String? = null
) {
    BALANCED("ggml-base.bin", "Whisper · Balanced", 142,
        90_000_000L, 220_000_000L),
    ACCURATE("ggml-small.bin", "Whisper · Accurate", 466,
        350_000_000L, 620_000_000L),
    ULTRA("ggml-large-v3-turbo.bin", "Whisper Large v3 Turbo · Ultra", 1625,
        1_624_555_275L, 1_624_555_275L, 7_000_000_000L,
        "1fc70f774d38eb169993ac391eea357ef47c88757ef72ee5943879b7e8e2bc69"),
    ULTRA_FAST("ggml-large-v3-turbo-q5_0.bin",
        "Whisper Large v3 Turbo Q5 · Ultra Fast", 574,
        570_000_000L, 580_000_000L, 5_000_000_000L,
        "394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2")
}

/** Pure policy so low-RAM safeguards can be regression-tested without a device. */
object WhisperDevicePolicy {
    fun compatible(quality: WhisperQuality, totalRamBytes: Long, lowRam: Boolean): Boolean =
        !lowRam && totalRamBytes >= quality.minDeviceRamBytes

    fun compatible(context: Context, quality: WhisperQuality): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return compatible(quality, info.totalMem, manager.isLowRamDevice)
    }

    fun requirement(quality: WhisperQuality): String =
        when (quality) {
            WhisperQuality.ULTRA ->
                "Ultra needs a strong ARM64 device with around 8 GB RAM or more."
            WhisperQuality.ULTRA_FAST ->
                "Ultra Fast Q5 requires an ARM64 device with around 6 GB RAM or more. " +
                    "Quantization can change recognition accuracy."
            else -> "Local transcription quality depends on the recording."
        }
}

/** Offline model downloads: resumable, bounded, integrity-checked for Ultra, private storage. */
class WhisperModelStore(private val context: Context) {
    private val root = File(context.filesDir, "whisper-models")

    fun file(quality: WhisperQuality): File = File(root, quality.fileName)

    private fun verifiedMarker(quality: WhisperQuality) = File(root, quality.fileName + ".sha256")

    fun installed(quality: WhisperQuality): Boolean {
        val f = file(quality)
        if (!f.isFile || f.length() !in quality.minBytes..quality.maxBytes) return false
        return quality.expectedSha256 == null ||
            verifiedMarker(quality).takeIf { it.isFile }?.readText()?.trim() ==
                quality.expectedSha256
    }

    /**
     * A complete .part file can be resumed from the validation step after process
     * death. Never mark an Ultra file installed before its SHA-256 is checked.
     */
    private suspend fun verifyAndPromote(
        quality: WhisperQuality, part: File, target: File
    ) {
        check(part.length() in quality.minBytes..quality.maxBytes) {
            "Invalid model size. Download again."
        }
        quality.expectedSha256?.let { trustedSha ->
            val digest = MessageDigest.getInstance("SHA-256")
            part.inputStream().buffered().use { input ->
                val bytes = ByteArray(1024 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(bytes)
                    if (n < 0) break
                    if (n > 0) digest.update(bytes, 0, n)
                }
            }
            val observed = digest.digest().joinToString("") { "%02x".format(it) }
            if (!observed.equals(trustedSha, true)) {
                part.delete()
                throw IOException("Downloaded model SHA-256 mismatch; file rejected")
            }
        }
        if (target.exists()) check(target.delete()) { "Cannot replace old model" }
        check(part.renameTo(target)) { "Cannot save downloaded model" }
        quality.expectedSha256?.let { verifiedMarker(quality).writeText(it) }
    }

    suspend fun install(quality: WhisperQuality, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            if (installed(quality)) return@withContext file(quality)
            check(root.isDirectory || root.mkdirs()) { "Cannot create model directory" }
            val target = file(quality)
            val part = File(root, quality.fileName + ".part")
            var existing = if (part.isFile) part.length() else 0L
            if (existing !in 0..quality.maxBytes) {
                part.delete()
                existing = 0L
            }
            val remaining = quality.maxBytes - existing
            if (quality.expectedSha256 != null && existing == quality.maxBytes) {
                // App/OS may stop between finishing the transfer and promoting .part.
                // Validate this complete partial file without asking the server for
                // a Range beyond EOF (which typically returns HTTP 416).
                verifyAndPromote(quality, part, target)
                onProgress(100)
                return@withContext target
            }
            check(root.usableSpace > remaining + 512L * 1024L * 1024L) {
                "Not enough free storage. Ultra needs about 2 GB free on first download."
            }
            val url = URL(
                "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/" +
                    quality.fileName + "?download=true"
            )
            val connection = url.openConnection() as HttpsURLConnection
            try {
                connection.connectTimeout = 25_000
                connection.readTimeout = 45_000
                connection.instanceFollowRedirects = true
                if (existing > 0) connection.setRequestProperty("Range", "bytes=$existing-")
                connection.connect()
                check(connection.url.protocol.equals("https", true)) { "Insecure model redirect" }
                val code = connection.responseCode
                if (code == 408 || code == 429 || code in 500..599) {
                    throw IOException("Temporary model server error HTTP $code")
                }
                check(code == HttpURLConnection.HTTP_OK ||
                    code == HttpURLConnection.HTTP_PARTIAL) { "Model server HTTP $code" }
                val range = connection.getHeaderField("Content-Range").orEmpty()
                val resume = existing > 0 && code == HttpURLConnection.HTTP_PARTIAL &&
                    range.startsWith("bytes $existing-")
                check(code != HttpURLConnection.HTTP_PARTIAL || resume) {
                    "Unexpected model response range"
                }
                if (!resume) {
                    // Some download servers ignore Range. Restart safely instead
                    // of appending duplicate bytes to the previously saved .part.
                    if (existing > 0L) {
                        check(root.usableSpace > quality.maxBytes + 512L * 1024L * 1024L) {
                            "Insufficient storage to restart the model download"
                        }
                    }
                    existing = 0L
                } else {
                    // Restore progress after process death or Internet interruptions.
                    onProgress(((existing * 98L) / quality.maxBytes).toInt().coerceIn(0, 98))
                }
                val responseLength = connection.contentLengthLong
                val expected = if (responseLength > 0) existing + responseLength else -1L
                check(expected < 0 || expected <= quality.maxBytes) {
                    "Model download exceeds verified size limit"
                }
                var total = existing
                connection.inputStream.use { input ->
                    FileOutputStream(part, resume).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (n == 0) continue
                            total += n
                            check(total <= quality.maxBytes) { "Model download too large" }
                            output.write(buffer, 0, n)
                            val base = if (expected > 0) expected else quality.approxMb * 1_000_000L
                            onProgress(((total * 98) / base).toInt().coerceIn(0, 98))
                        }
                        output.fd.sync()
                    }
                }
                if (expected > 0 && total != expected) throw IOException("Incomplete model transfer")
                verifyAndPromote(quality, part, target)
                onProgress(100)
                target
            } finally {
                connection.disconnect()
            }
        }
}
