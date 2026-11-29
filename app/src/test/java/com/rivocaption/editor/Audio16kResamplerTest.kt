package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Audio16kResamplerTest {
    private fun pcm16(vararg samples: Short): ByteArray =
        ByteBuffer.allocate(samples.size * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply { samples.forEach { putShort(it) } }.array()

    @Test fun constant48kSpeechDownsamplesWithoutDroppingDuration() {
        val input = ByteBuffer.allocate(48_000 * 2).order(ByteOrder.LITTLE_ENDIAN)
            .apply { repeat(48_000) { putShort(15000) } }.array()
        val audio = Audio16kResampler().convert(input, 48_000, 1, false)
        assertEquals(16_000 * 2, audio.size)
        val result = ByteBuffer.wrap(audio).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(15000, result.getShort().toInt())
        assertEquals(15000, result.getShort(15_999 * 2).toInt())
    }

    @Test fun chunksAndWholeFileProduceIdenticalPcm() {
        val input = ByteBuffer.allocate(44100 * 2).order(ByteOrder.LITTLE_ENDIAN)
            .apply { repeat(44100) { putShort((it % 5000).toShort()) } }.array()
        val one = Audio16kResampler().convert(input, 44100, 1, false)
        val split = Audio16kResampler()
        val a = split.convert(input.copyOfRange(0, 10002), 44100, 1, false)
        val b = split.convert(input.copyOfRange(10002, input.size), 44100, 1, false)
        assertArrayEquals(one, a + b)
        assertTrue(one.size >= 31998)
    }

    @Test fun stereoIsDownmixedBeforeRecognizing() {
        val input = ByteBuffer.allocate(480 * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
            repeat(480) {
                putShort(8000)
                putShort(-8000)
            }
        }.array()
        val out = Audio16kResampler().convert(input, 48000, 2, false)
        assertEquals(320, out.size)
        assertTrue(out.all { it.toInt() == 0 })
    }

    @Test fun malformedAudioFramesAreRejected() {
        try {
            Audio16kResampler().convert(byteArrayOf(1, 2, 3), 44100, 2, false)
            fail("Expected invalid frame alignment")
        } catch (_: IllegalArgumentException) { }
    }
}
