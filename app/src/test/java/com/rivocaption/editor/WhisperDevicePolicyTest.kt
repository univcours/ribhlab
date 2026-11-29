package com.rivocaption.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhisperDevicePolicyTest {
    @Test fun ultraRejectedOnSixGigabytePhone() {
        assertFalse(WhisperDevicePolicy.compatible(
            WhisperQuality.ULTRA, 6_000_000_000L, false))
    }
    @Test fun ultraAllowedOnEightGigabytePhone() {
        assertTrue(WhisperDevicePolicy.compatible(
            WhisperQuality.ULTRA, 7_600_000_000L, false))
    }
    @Test fun lowRamDevicesRejectedRegardlessOfModel() {
        assertFalse(WhisperDevicePolicy.compatible(
            WhisperQuality.BALANCED, 8_000_000_000L, true))
    }
    @Test fun ultraPinnedToCanonicalSha256AndExactSize() {
        assertEquals(1_624_555_275L, WhisperQuality.ULTRA.maxBytes)
        assertEquals(WhisperQuality.ULTRA.maxBytes, WhisperQuality.ULTRA.minBytes)
        assertEquals("1fc70f774d38eb169993ac391eea357ef47c88757ef72ee5943879b7e8e2bc69",
            WhisperQuality.ULTRA.expectedSha256)
        assertEquals("ggml-large-v3-turbo.bin", WhisperQuality.ULTRA.fileName)
    }
}
