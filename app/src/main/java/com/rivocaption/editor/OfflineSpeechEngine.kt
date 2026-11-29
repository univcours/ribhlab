package com.rivocaption.editor

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer

/**
 * Real file-based, on-device ASR. Uses MediaExtractor + MediaCodec to decode
 * a chosen video's audio, a mono 16 kHz PCM converter and Vosk with word timings.
 *
 * Supports whichever vetted on-device Vosk model the user selected. Dialect quality
 * is not guaranteed, and timings must be checked on real Android devices.
 */
class OfflineSpeechEngine(private val context: Context) {
    private data class Word(val startSeconds: Double, val endSeconds: Double, val text: String)

    suspend fun transcribe(
        uri: Uri,
        modelDirectory: File,
        onProgress: (Int) -> Unit = {}
    ): List<Caption> = withContext(Dispatchers.IO) {
        check(modelDirectory.isDirectory) { "Download a supported speech model first" }
        Model(modelDirectory.absolutePath).use { model ->
            Recognizer(model, 16_000f).use { recognizer ->
                recognizer.setWords(true)
                val words = mutableListOf<Word>()
                extractAndRecognize(uri, recognizer, words, onProgress)
                words += parseWords(recognizer.finalResult)
                onProgress(100)
                segmentWords(words)
            }
        }
    }

    private suspend fun extractAndRecognize(
        uri: Uri,
        recognizer: Recognizer,
        outputWords: MutableList<Word>,
        onProgress: (Int) -> Unit
    ) {
        val extractor = MediaExtractor()
        try {
            // Context/URI understands document-provider and cloud-backed content.
            // Some providers return UNKNOWN_LENGTH; using that length as an FD
            // range caused otherwise valid imported videos to fail decoding.
            try {
                extractor.setDataSource(context, uri, null)
            } catch (_: Exception) {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length >= 0L) {
                        extractor.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    } else {
                        extractor.setDataSource(afd.fileDescriptor)
                    }
                } ?: error("Cannot read this video's audio. Re-select the file.")
            }
            var audioTrack = -1
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    break
                }
            }
            check(audioTrack >= 0) { "The selected video has no audio track" }
            extractor.selectTrack(audioTrack)
            val inputFormat = extractor.getTrackFormat(audioTrack)
            val inputMime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: error("Unknown audio format")
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L

            val decoder = MediaCodec.createDecoderByType(inputMime)
            try {
                decoder.configure(inputFormat, null, null, 0)
                decoder.start()
                var decoderOutputFormat = inputFormat
                val outInfo = MediaCodec.BufferInfo()
                val resampler = Audio16kResampler()
                var inputFinished = false
                var outputFinished = false
                var lastPercent = -1
                var lastInputUs = 0L
                while (!outputFinished) {
                    currentCoroutineContext().ensureActive()
                    if (!inputFinished) {
                        val index = decoder.dequeueInputBuffer(10_000)
                        if (index >= 0) {
                            val buffer = decoder.getInputBuffer(index)
                                ?: error("Audio decoder input buffer missing")
                            buffer.clear()
                            val sampleSize = extractor.readSampleData(buffer, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(
                                    index, 0, 0, lastInputUs,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputFinished = true
                            } else {
                                lastInputUs = extractor.sampleTime.coerceAtLeast(0L)
                                decoder.queueInputBuffer(index, 0, sampleSize, lastInputUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                    when (val outIndex = decoder.dequeueOutputBuffer(outInfo, 10_000)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            decoderOutputFormat = decoder.outputFormat
                        }
                        MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                        else -> if (outIndex >= 0) {
                            try {
                                if (outInfo.size > 0) {
                                    val out = decoder.getOutputBuffer(outIndex)
                                        ?: error("Audio decoder output buffer missing")
                                    out.position(outInfo.offset)
                                    out.limit(outInfo.offset + outInfo.size)
                                    val bytes = ByteArray(outInfo.size)
                                    out.get(bytes)
                                    val pcmEncoding = if (decoderOutputFormat.containsKey(
                                        MediaFormat.KEY_PCM_ENCODING
                                    )) decoderOutputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                                        else AudioFormat.ENCODING_PCM_16BIT
                                    check(pcmEncoding == AudioFormat.ENCODING_PCM_16BIT ||
                                        pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                        "The video uses an unsupported audio PCM format"
                                    }
                                    val pcm = resampler.convert(
                                        bytes,
                                        decoderOutputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                                        decoderOutputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                                        pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
                                    )
                                    if (pcm.isNotEmpty() &&
                                        recognizer.acceptWaveForm(pcm, pcm.size)) {
                                        outputWords += parseWords(recognizer.result)
                                    }
                                    if (durationUs > 0) {
                                        val percent =
                                            ((outInfo.presentationTimeUs.coerceAtLeast(0L) * 100) /
                                                durationUs).toInt().coerceIn(0, 99)
                                        if (percent >= lastPercent + 2) {
                                            lastPercent = percent
                                            onProgress(percent)
                                        }
                                    }
                                }
                            } finally {
                                decoder.releaseOutputBuffer(outIndex, false)
                            }
                            outputFinished = (outInfo.flags and
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        }
                    }
                }
            } finally {
                runCatching { decoder.stop() }
                decoder.release()
            }
        } finally {
            extractor.release()
        }
    }

    private fun parseWords(resultJson: String): List<Word> = runCatching {
        val raw = JSONObject(resultJson).optJSONArray("result")
            ?: return@runCatching emptyList()
        buildList {
            for (i in 0 until raw.length()) {
                val obj = raw.getJSONObject(i)
                val text = obj.optString("word").trim()
                val start = obj.optDouble("start")
                val end = obj.optDouble("end")
                if (text.isNotBlank() && start.isFinite() && end.isFinite() && end > start) {
                    add(Word(start, end, text))
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun segmentWords(input: List<Word>): List<Caption> {
        val ordered = input.sortedBy { it.startSeconds }
        val captions = mutableListOf<Caption>()
        var chunk = mutableListOf<Word>()
        fun flush() {
            if (chunk.isEmpty()) return
            val start = (chunk.first().startSeconds * 1000).toLong().coerceAtLeast(0)
            val end = (chunk.last().endSeconds * 1000).toLong().coerceAtLeast(start + 50)
            captions.add(Caption(captions.size.toLong() + 1, start, end,
                chunk.joinToString(" ") { it.text }))
            chunk = mutableListOf()
        }
        for (word in ordered) {
            if (chunk.isNotEmpty()) {
                val first = chunk.first()
                val last = chunk.last()
                val candidateLength = chunk.sumOf { it.text.length + 1 } +
                    word.text.length
                if (chunk.size >= 6 ||
                    (word.endSeconds - first.startSeconds) > 3.1 ||
                    word.startSeconds - last.endSeconds > 0.55 ||
                    candidateLength > 48) flush()
            }
            chunk.add(word)
        }
        flush()
        return captions
    }

}
