package com.rivocaption.editor

import java.io.File
import java.io.RandomAccessFile

/**
 * Conservative near-digital-silence gate, NOT a trained VAD.
 * Skips an entire overlapping chunk only if EVERY PCM16 sample is extremely quiet.
 * A single sample above threshold forces normal Whisper decoding.
 */
internal object WhisperSilenceGate {
    private const val MAX_ABSOLUTE_SAMPLE = 96
    fun entirelySilent(wav: File, window: WhisperWavChunks.Window): Boolean {
        val startByte = 44L + window.startFrame * 2L
        val length = (window.endFrame - window.startFrame) * 2L
        require(length > 0 && length % 2 == 0L)
        val bytes = ByteArray(32 * 1024)
        RandomAccessFile(wav, "r").use { input ->
            require(startByte + length <= input.length())
            input.seek(startByte)
            var remaining = length
            while (remaining > 0L) {
                val toRead = minOf(remaining, bytes.size.toLong()).toInt()
                input.readFully(bytes, 0, toRead)
                for (i in 0 until toRead step 2) {
                    val sample = ((bytes[i + 1].toInt() shl 8) or
                        (bytes[i].toInt() and 0xff)).toShort().toInt()
                    if (kotlin.math.abs(sample) > MAX_ABSOLUTE_SAMPLE) return false
                }
                remaining -= toRead
            }
        }
        return true
    }
}
