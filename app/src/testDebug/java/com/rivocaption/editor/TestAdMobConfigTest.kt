package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class TestAdMobConfigTest {
    @Test fun debugCannotAccidentallyUseRealInventory() {
        assertTrue(BuildConfig.ADMOB_ENABLED)
        assertEquals("ca-app-pub-3940256099942544~3347511713", BuildConfig.ADMOB_APP_ID)
        assertEquals("ca-app-pub-3940256099942544/9214589741",
            BuildConfig.ADMOB_BANNER_ID)
        assertEquals("ca-app-pub-3940256099942544/1033173712",
            BuildConfig.ADMOB_INTERSTITIAL_ID)
    }
}
