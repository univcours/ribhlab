package com.rivocaption.editor

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.File
import java.io.RandomAccessFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Decode a user-selected video to compact, mono PCM16 / 16 kHz WAV for Whisper. */
object WhisperVideoAudio {
    suspend fun extract(context: Context, video: Uri, onProgress: (Int) -> Unit): File {
        val wav = File.createTempFile("rivo-whisper-", ".wav", context.cacheDir)
        try {
            RandomAccessFile(wav, "rw").use { out ->
                out.write(ByteArray(44))
                var byteCount = 0L
                val extractor = MediaExtractor()
                try {
                    try {
                        extractor.setDataSource(context, video, null)
                    } catch (_: Exception) {
                        context.contentResolver.openAssetFileDescriptor(video, "r")?.use { fd ->
                            if (fd.length >= 0) {
                                extractor.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                            } else extractor.setDataSource(fd.fileDescriptor)
                        } ?: error("Video audio cannot be opened")
                    }
                    val track = (0 until extractor.trackCount).firstOrNull {
                        extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)
                            .orEmpty().startsWith("audio/")
                    } ?: error("Video has no audio track")
                    extractor.selectTrack(track)
                    val format = extractor.getTrackFormat(track)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: error("Audio type missing")
                    val duration = if (format.containsKey(MediaFormat.KEY_DURATION))
                        format.getLong(MediaFormat.KEY_DURATION) else 0L
                    val codec = MediaCodec.createDecoderByType(mime)
                    try {
                        codec.configure(format, null, null, 0)
                        codec.start()
                        val info = MediaCodec.BufferInfo()
                        val resampler = Audio16kResampler()
                        var decoderFormat = format
                        var inputEnded = false
                        var outputEnded = false
                        var lastTime = 0L
                        while (!outputEnded) {
                            currentCoroutineContext().ensureActive()
                            if (!inputEnded) {
                                val index = codec.dequeueInputBuffer(10_000)
                                if (index >= 0) {
                                    val input = codec.getInputBuffer(index)
                                        ?: error("Audio input unavailable")
                                    input.clear()
                                    val size = extractor.readSampleData(input, 0)
                                    if (size < 0) {
                                        codec.queueInputBuffer(index, 0, 0, lastTime,
                                            MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                        inputEnded = true
                                    } else {
                                        lastTime = extractor.sampleTime.coerceAtLeast(0L)
                                        codec.queueInputBuffer(index, 0, size, lastTime, 0)
                                        extractor.advance()
                                    }
                                }
                            }
                            when (val index = codec.dequeueOutputBuffer(info, 10_000)) {
                                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED ->
                                    decoderFormat = codec.outputFormat
                                MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                                else -> if (index >= 0) {
                                    try {
                                        if (info.size > 0) {
                                            val buffer = codec.getOutputBuffer(index)
                                                ?: error("Audio output unavailable")
                                            buffer.position(info.offset)
                                            buffer.limit(info.offset + info.size)
                                            val raw = ByteArray(info.size)
                                            buffer.get(raw)
                                            val encoding = if (decoderFormat.containsKey(
                                                MediaFormat.KEY_PCM_ENCODING))
                                                decoderFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                                                else AudioFormat.ENCODING_PCM_16BIT
                                            check(encoding == AudioFormat.ENCODING_PCM_16BIT ||
                                                encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                                "Unsupported audio PCM encoding"
                                            }
                                            val pcm = resampler.convert(raw,
                                                decoderFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                                                decoderFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                                                encoding == AudioFormat.ENCODING_PCM_FLOAT)
                                            out.write(pcm)
                                            byteCount += pcm.size
                                            check(byteCount < Int.MAX_VALUE - 44L) {
                                                "Audio too long for WAV; use a shorter clip"
                                            }
                                            if (duration > 0) {
                                                onProgress(((info.presentationTimeUs.coerceAtLeast(0L) *
                                                    100) / duration).toInt().coerceIn(0, 99))
                                            }
                                        }
                                    } finally {
                                        codec.releaseOutputBuffer(index, false)
                                    }
                                    outputEnded = (info.flags and
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                                }
                            }
                        }
                    } finally {
                        runCatching { codec.stop() }
                        codec.release()
                    }
                } finally {
                    extractor.release()
                }
                check(byteCount > 0) { "No decoded speech audio" }
                // WAVE little-endian RIFF / PCM mono / 16kHz.
                fun le16(n: Int) { out.write(n and 255); out.write((n shr 8) and 255) }
                fun le32(n: Int) { repeat(4) { out.write((n shr (it * 8)) and 255) } }
                out.seek(0)
                out.writeBytes("RIFF"); le32(36 + byteCount.toInt())
                out.writeBytes("WAVEfmt "); le32(16)
                le16(1); le16(1); le32(16_000); le32(32_000); le16(2); le16(16)
                out.writeBytes("data"); le32(byteCount.toInt())
                onProgress(100)
            }
            return wav
        } catch (error: Exception) {
            wav.delete()
            throw error
        }
    }
}
