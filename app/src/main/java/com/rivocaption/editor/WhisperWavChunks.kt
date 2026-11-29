package com.rivocaption.editor

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Chunks mono PCM16 16 kHz WAV without buffering an entire video in memory. */
object WhisperWavChunks {
    const val SAMPLE_RATE = 16_000L
    private const val BYTES_PER_FRAME = 2L
    private const val HEADER_SIZE = 44L
    private const val OVERLAP_FRAMES = SAMPLE_RATE / 2L

    data class Window(
        val startFrame: Long,
        val endFrame: Long,
        val coreStartFrame: Long,
        val coreEndFrame: Long
    ) {
        val offsetMs get() = startFrame * 1_000L / SAMPLE_RATE
        val coreStartMs get() = coreStartFrame * 1_000L / SAMPLE_RATE
        val coreEndMs get() = coreEndFrame * 1_000L / SAMPLE_RATE
    }

    fun plan(frameCount: Long, coreSeconds: Int = 20): List<Window> {
        require(frameCount > 0) { "Audio is empty" }
        require(coreSeconds == 10 || coreSeconds == 20 || coreSeconds == 30)
        val coreFrames = SAMPLE_RATE * coreSeconds.toLong()
        val windows = ArrayList<Window>()
        var position = 0L
        while (position < frameCount) {
            val end = (position + coreFrames).coerceAtMost(frameCount)
            windows.add(Window(
                startFrame = (position - OVERLAP_FRAMES).coerceAtLeast(0L),
                endFrame = (end + OVERLAP_FRAMES).coerceAtMost(frameCount),
                coreStartFrame = position, coreEndFrame = end
            ))
            position = end
        }
        return windows
    }

    fun validateAndCountFrames(wav: File): Long {
        require(wav.isFile && wav.length() >= HEADER_SIZE + 2) { "Audio WAV missing" }
        RandomAccessFile(wav, "r").use { file ->
            val header = ByteArray(44)
            file.readFully(header)
            val b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            require(String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                String(header, 8, 4, Charsets.US_ASCII) == "WAVE" &&
                String(header, 12, 4, Charsets.US_ASCII) == "fmt " &&
                String(header, 36, 4, Charsets.US_ASCII) == "data" &&
                b.getShort(20).toInt() == 1 &&
                b.getShort(22).toInt() == 1 &&
                b.getInt(24) == SAMPLE_RATE.toInt() &&
                b.getShort(34).toInt() == 16
            ) { "Unsupported audio format; expected PCM16 mono 16kHz" }
            val dataBytes = b.getInt(40).toLong() and 0xffffffffL
            require(dataBytes > 0 && dataBytes <= wav.length() - HEADER_SIZE &&
                dataBytes % BYTES_PER_FRAME == 0L) { "Invalid WAV payload" }
            return dataBytes / BYTES_PER_FRAME
        }
    }

    fun writeChunk(source: File, destination: File, window: Window) {
        val size = (window.endFrame - window.startFrame) * BYTES_PER_FRAME
        require(size in 2L..Int.MAX_VALUE.toLong() - 44) { "Unsupported chunk length" }
        val header = ByteArray(44)
        RandomAccessFile(source, "r").use { input ->
            input.readFully(header)
            val h = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            h.putInt(4, (size + 36L).toInt())
            h.putInt(40, size.toInt())
            FileOutputStream(destination).buffered().use { output ->
                output.write(header)
                input.seek(HEADER_SIZE + window.startFrame * BYTES_PER_FRAME)
                val buffer = ByteArray(64 * 1024)
                var remaining = size
                while (remaining > 0L) {
                    val n = input.read(buffer, 0,
                        minOf(buffer.size.toLong(), remaining).toInt())
                    require(n > 0) { "Audio chunk truncated" }
                    output.write(buffer, 0, n)
                    remaining -= n.toLong()
                }
            }
        }
    }
}
