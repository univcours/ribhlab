package com.rivocaption.editor

/** Explicit opt-ins; defaults reproduce the previously published code21 behavior. */
data class WhisperPerformanceOptions(
    val skipSilentChunks: Boolean = false,
    val adaptiveThreads: Boolean = false,
    val chunkSeconds: Int = 20
) {
    init { require(chunkSeconds == 10 || chunkSeconds == 20 || chunkSeconds == 30) }
    fun isDefault() = !skipSilentChunks && !adaptiveThreads && chunkSeconds == 20
    val signature: String get() = "ultra-speed-v1:$skipSilentChunks:$adaptiveThreads:$chunkSeconds"

    fun threadCount(availableProcessors: Int): Int =
        if (!adaptiveThreads) availableProcessors.coerceIn(2, 4)
        else when {
            availableProcessors >= 8 -> 6
            availableProcessors >= 6 -> 4
            else -> availableProcessors.coerceIn(2, 4)
        }
}
