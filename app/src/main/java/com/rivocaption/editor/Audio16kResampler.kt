package com.rivocaption.editor

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Streaming PCM → mono 16 kHz converter.
 *
 * Unlike dropping samples, a weighted box integration averages all contributing
 * input samples when downsampling 44.1/48 kHz speech. Accumulator state continues
 * across MediaCodec output buffers, preventing timing discontinuities.
 */
class Audio16kResampler {
    private var currentRate = 0
    private var outputWindow = 0.0
    private var windowWeight = 0.0
    private var windowSum = 0.0

    fun convert(input: ByteArray, rate: Int, channels: Int, floatingPoint: Boolean): ByteArray {
        require(rate in 8_000..192_000) { "Unsupported sampling frequency" }
        require(channels in 1..8) { "Unsupported audio channel count" }
        val bytesPerSample = if (floatingPoint) 4 else 2
        val frameBytes = channels * bytesPerSample
        require(input.size % frameBytes == 0) { "Invalid audio PCM frame alignment" }
        if (currentRate != rate) {
            currentRate = rate
            outputWindow = rate / 16_000.0
            windowWeight = 0.0
            windowSum = 0.0
        }
        val frames = input.size / frameBytes
        val bytes = ByteBuffer.wrap(input).order(ByteOrder.LITTLE_ENDIAN)
        val result = ByteArrayOutputStream((frames * 16_000L / rate * 2 + 8).toInt())
        for (frame in 0 until frames) {
            var summed = 0.0
            for (channel in 0 until channels) {
                val offset = (frame * channels + channel) * bytesPerSample
                summed += if (floatingPoint) {
                    (bytes.getFloat(offset).takeIf { it.isFinite() } ?: 0f)
                        .coerceIn(-1f, 1f).toDouble() * 32767.0
                } else bytes.getShort(offset).toDouble()
            }
            val sample = summed / channels
            var inputRemaining = 1.0
            while (inputRemaining > 1e-8) {
                val weight = min(inputRemaining, outputWindow - windowWeight)
                windowWeight += weight
                windowSum += sample * weight
                inputRemaining -= weight
                if (windowWeight + 1e-7 >= outputWindow) {
                    val value = (windowSum / windowWeight).roundToInt()
                        .coerceIn(-32768, 32767)
                    result.write(value and 0xff)
                    result.write((value ushr 8) and 0xff)
                    windowWeight = 0.0
                    windowSum = 0.0
                }
            }
        }
        return result.toByteArray()
    }
}
