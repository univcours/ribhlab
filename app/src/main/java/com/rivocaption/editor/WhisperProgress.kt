package com.rivocaption.editor

/**
 * Real progress is the duration of media chunks Whisper has actually transcribed.
 * ETA is inferred from observed processing speed, never from the extraction progress.
 */
object WhisperProgress {
    data class Snapshot(
        val percent: Int,
        val remainingMs: Long?,
        val completedMs: Long,
        val totalMs: Long
    )

    fun estimate(completedMs: Long, totalMs: Long, elapsedMs: Long): Snapshot {
        if (totalMs <= 0L) return Snapshot(0, null, 0, 0)
        val done = completedMs.coerceIn(0L, totalMs)
        val percentage = ((done * 100L) / totalMs).toInt().coerceIn(0, 99)
        val remaining = if (done > 0L && done < totalMs && elapsedMs > 0L) {
            ((elapsedMs.toDouble() * (totalMs - done).toDouble()) / done.toDouble())
                .toLong().coerceIn(1_000L, 86_400_000L)
        } else null
        return Snapshot(percentage, remaining, done, totalMs)
    }

    fun clock(ms: Long): String {
        val seconds = (ms.coerceAtLeast(0L) / 1_000L)
        return if (seconds >= 3600L) {
            "%02d:%02d:%02d".format(seconds / 3600L, (seconds / 60L) % 60L, seconds % 60L)
        } else "%02d:%02d".format(seconds / 60L, seconds % 60L)
    }
}
