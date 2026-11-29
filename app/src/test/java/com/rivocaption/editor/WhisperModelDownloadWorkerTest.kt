package com.rivocaption.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WhisperModelDownloadWorkerTest {
    @Test fun uniqueDownloadPerWhisperTier() {
        val fast = WhisperModelDownloadWorker.uniqueName(WhisperQuality.BALANCED)
        val accurate = WhisperModelDownloadWorker.uniqueName(WhisperQuality.ACCURATE)
        val ultra = WhisperModelDownloadWorker.uniqueName(WhisperQuality.ULTRA)
        assertEquals("rivocaption-whisper-balanced", fast)
        assertEquals("rivocaption-whisper-accurate", accurate)
        assertEquals("rivocaption-whisper-ultra", ultra)
        assertNotEquals(fast, ultra)
        assertNotEquals(accurate, ultra)
    }
}
