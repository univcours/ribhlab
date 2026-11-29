package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

class WhisperPerformanceOptionsTest {
    @Test fun defaultRetainsExistingSettings() {
        val defaults = WhisperPerformanceOptions()
        assertTrue(defaults.isDefault())
        assertEquals(20, defaults.chunkSeconds)
        assertEquals(4, defaults.threadCount(12))
        assertEquals(2, defaults.threadCount(1))
    }

    @Test fun adaptiveModeAndCheckpointSignaturesAreDistinct() {
        val defaults = WhisperPerformanceOptions()
        val adaptive = defaults.copy(adaptiveThreads = true)
        val longer = defaults.copy(chunkSeconds = 30)
        val silent = defaults.copy(skipSilentChunks = true)
        assertEquals(6, adaptive.threadCount(8))
        assertEquals(4, adaptive.threadCount(6))
        assertNotEquals(defaults.signature, adaptive.signature)
        assertNotEquals(defaults.signature, longer.signature)
        assertNotEquals(defaults.signature, silent.signature)
        assertFalse(adaptive.isDefault())
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidChunkLengthIsRejected() {
        WhisperPerformanceOptions(chunkSeconds = 60)
    }

    @Test fun chunkPlanningKeepsDefaultAndSupportsTenAndThirtySeconds() {
        val count = 60L * WhisperWavChunks.SAMPLE_RATE
        val old = WhisperWavChunks.plan(count)
        val default = WhisperWavChunks.plan(count, 20)
        val shorter = WhisperWavChunks.plan(count, 10)
        val longer = WhisperWavChunks.plan(count, 30)
        assertEquals(old, default)
        assertEquals(3, old.size)
        assertEquals(6, shorter.size)
        assertEquals(10_000L, shorter[0].coreEndMs)
        assertEquals(2, longer.size)
        assertEquals(30_000L, longer[0].coreEndMs)
        assertEquals(60_000L, longer.last().coreEndMs)
    }

    @Test fun tenSecondOptionUsesASeparateCheckpointSignature() {
        val original = WhisperPerformanceOptions()
        val quickerFeedback = original.copy(chunkSeconds = 10)
        assertFalse(quickerFeedback.isDefault())
        assertNotEquals(original.signature, quickerFeedback.signature)
        assertEquals(10, quickerFeedback.chunkSeconds)
    }

    @Test fun silentGateNeverSkipsAChunkContainingSpeechAmplitude() {
        val wav = File.createTempFile("rivo-whisper-silence-", ".wav")
        try {
            val frames = 2_000L
            RandomAccessFile(wav, "rw").use { file ->
                file.write(ByteArray(44))
                file.write(ByteArray((frames * 2).toInt()))
            }
            val window = WhisperWavChunks.Window(0, frames, 0, frames)
            assertTrue(WhisperSilenceGate.entirelySilent(wav, window))
            RandomAccessFile(wav, "rw").use { file ->
                file.seek(44L + 100L * 2L)
                file.write(byteArrayOf(0x40.toByte(), 0x01.toByte()))
            }
            assertFalse(WhisperSilenceGate.entirelySilent(wav, window))
        } finally {
            wav.delete()
        }
    }
}
