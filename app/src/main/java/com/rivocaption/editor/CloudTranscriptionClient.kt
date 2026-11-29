package com.rivocaption.editor

import android.content.Context
import android.net.Uri
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Optional private HTTPS speech backend. Never invoked without explicit
 * per-video consent in MainActivity. Server receives the ENTIRE selected
 * video (audio + frames), not merely extracted speech. Local mode never calls it.
 *
 * POST binary body; X-RivoCaption-Language: e.g. ar-MA or auto
 * Response JSON: {"segments":[{"start_ms":0,"end_ms":2000,"text":"..."}]}
 */
object CloudTranscriptionClient {
    private const val MAX_UPLOAD = 50L * 1024L * 1024L
    private const val MAX_RESPONSE = 3L * 1024L * 1024L

    suspend fun transcribe(
        context: Context,
        video: Uri,
        profile: SpeechProfile,
        onProgress: (Int) -> Unit = {}
    ): List<Caption> = withContext(Dispatchers.IO) {
        val endpoint = BuildConfig.CLOUD_ENDPOINT
        check(endpoint.startsWith("https://") && endpoint.isNotBlank()) {
            "Secure cloud transcription server is not configured."
        }
        val url = URL(endpoint)
        check(url.protocol.equals("https", ignoreCase = true)) {
            "Cloud transcription requires HTTPS"
        }
        val declaredSize = context.contentResolver
            .openAssetFileDescriptor(video, "r")?.use { it.length } ?: -1L
        check(declaredSize < 0L || declaredSize <= MAX_UPLOAD) {
            "Video exceeds 50 MB cloud upload limit; use local transcription."
        }
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 25_000
            connection.readTimeout = 120_000
            connection.doOutput = true
            connection.instanceFollowRedirects = false // Never leak data to redirects
            connection.setRequestProperty("Content-Type", "application/octet-stream")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("X-RivoCaption-Language", profile.code)
            connection.setRequestProperty("X-RivoCaption-Protocol", "1")
            connection.setChunkedStreamingMode(64 * 1024)
            val stream = context.contentResolver.openInputStream(video)
                ?: error("Video cannot be opened")
            stream.use { input ->
                connection.outputStream.use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var sent = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        if (n == 0) continue
                        sent += n
                        require(sent <= MAX_UPLOAD) {
                            "Video exceeds 50 MB cloud upload limit"
                        }
                        output.write(buffer, 0, n)
                        if (declaredSize > 0) {
                            onProgress(((sent * 90) / declaredSize).toInt().coerceIn(0, 90))
                        }
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            check(connection.responseCode == 200) {
                "Cloud server response HTTP " + connection.responseCode
            }
            val response = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (n == 0) continue
                    total += n
                    require(total <= MAX_RESPONSE) { "Speech response exceeded limit" }
                    output.write(buffer, 0, n)
                }
                output.toString(Charsets.UTF_8.name())
            }
            val segments = JSONObject(response).getJSONArray("segments")
            val captions = buildList {
                for (i in 0 until segments.length()) {
                    currentCoroutineContext().ensureActive()
                    val s = segments.getJSONObject(i)
                    val start = s.getLong("start_ms")
                    val end = s.getLong("end_ms")
                    val text = s.getString("text").trim()
                    if (start >= 0 && end > start && text.isNotEmpty()) {
                        add(Caption((i + 1).toLong(), start, end, text))
                    }
                }
            }
            check(captions.isNotEmpty()) { "Cloud service returned no valid caption segments" }
            onProgress(100)
            captions
        } finally {
            connection.disconnect()
        }
    }
}
