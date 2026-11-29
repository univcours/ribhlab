package com.rivocaption.editor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RivoInterstitialPolicyTest {
    @Test
    fun firstCompletedExportCanShowFirstAdButNeverBeforeExport() {
        assertFalse(RivoInterstitialPolicy.mayShowAfterExport(0, false, 0L, 123_000L))
        assertTrue(RivoInterstitialPolicy.mayShowAfterExport(1, false, 0L, 123_000L))
    }

    @Test
    fun laterAdsRequireThreeMoreCompletedExports() {
        val shownAt = 1_000_000L
        assertFalse(RivoInterstitialPolicy.mayShowAfterExport(1, true, shownAt, shownAt + 700_000L))
        assertFalse(RivoInterstitialPolicy.mayShowAfterExport(2, true, shownAt, shownAt + 700_000L))
        assertTrue(RivoInterstitialPolicy.mayShowAfterExport(3, true, shownAt, shownAt + 700_000L))
    }

    @Test
    fun tenMinuteCooldownAppliesEvenToFirstEligibleAd() {
        val shownAt = 1_000_000L
        assertFalse(RivoInterstitialPolicy.mayShowAfterExport(3, true, shownAt, shownAt))
        assertFalse(RivoInterstitialPolicy.mayShowAfterExport(3, true, shownAt, shownAt + 599_999L))
        assertTrue(RivoInterstitialPolicy.mayShowAfterExport(3, true, shownAt, shownAt + 600_000L))
    }

    @Test
    fun clockMovingBackwardNeverTriggersAds() {
        assertFalse(RivoInterstitialPolicy.mayShowAfterExport(3, true, 2_000_000L, 1_000_000L))
    }

    @Test
    fun missingOrExpiredLoadedAdMustNotBeDisplayed() {
        assertFalse(RivoInterstitialPolicy.loadedAdIsFresh(0L, 100L))
        assertFalse(RivoInterstitialPolicy.loadedAdIsFresh(10_000L, 1_000L))
        assertTrue(RivoInterstitialPolicy.loadedAdIsFresh(10_000L, 10_001L))
        assertTrue(RivoInterstitialPolicy.loadedAdIsFresh(10_000L, 10_000L + 3_299_999L))
        assertFalse(RivoInterstitialPolicy.loadedAdIsFresh(10_000L, 10_000L + 3_300_000L))
    }
}
