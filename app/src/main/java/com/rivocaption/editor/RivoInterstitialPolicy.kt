package com.rivocaption.editor

/**
 * Show an optional, preloaded interstitial at a natural break after the first
 * completed MP4 export, then at most once per three additional completed exports.
 * Never show on launch, app exit, a click, an unfinished job or a failed export.
 * UMP consent and loaded-ad freshness are checked separately by MainActivity.
 */
internal object RivoInterstitialPolicy {
    const val FIRST_SUCCESSFUL_EXPORTS_PER_AD = 1
    const val REPEAT_SUCCESSFUL_EXPORTS_PER_AD = 3
    const val MAX_TRACKED_EXPORTS = REPEAT_SUCCESSFUL_EXPORTS_PER_AD
    const val MIN_TIME_BETWEEN_ADS_MS = 10 * 60_000L
    const val MAX_LOADED_AD_AGE_MS = 55 * 60_000L

    fun mayShowAfterExport(
        successfulExports: Int,
        hasShownPreviously: Boolean,
        lastShownWallClockMs: Long,
        nowWallClockMs: Long
    ): Boolean {
        val threshold = if (hasShownPreviously) REPEAT_SUCCESSFUL_EXPORTS_PER_AD
            else FIRST_SUCCESSFUL_EXPORTS_PER_AD
        if (successfulExports < threshold) return false
        if (lastShownWallClockMs <= 0L) return true
        if (nowWallClockMs < lastShownWallClockMs) return false
        return nowWallClockMs - lastShownWallClockMs >= MIN_TIME_BETWEEN_ADS_MS
    }

    fun loadedAdIsFresh(loadedElapsedRealtimeMs: Long, currentElapsedRealtimeMs: Long): Boolean =
        loadedElapsedRealtimeMs > 0L &&
            currentElapsedRealtimeMs >= loadedElapsedRealtimeMs &&
            currentElapsedRealtimeMs - loadedElapsedRealtimeMs < MAX_LOADED_AD_AGE_MS
}
