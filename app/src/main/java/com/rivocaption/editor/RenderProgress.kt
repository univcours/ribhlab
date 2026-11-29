package com.rivocaption.editor

/** Export progress: Media3 Transformer reports 0..100 when supported; unknown is indeterminate. */
object RenderProgress {
    data class Snapshot(val percent: Int, val remainingMs: Long?)

    fun estimate(percent: Int, elapsedMs: Long): Snapshot {
        val bounded = percent.coerceIn(0, 99)
        if (bounded == 0 || elapsedMs <= 0L) return Snapshot(bounded, null)
        val remaining = elapsedMs.toDouble() * (100 - bounded) / bounded
        return Snapshot(bounded, remaining.toLong().coerceIn(1000L, 86_400_000L))
    }

    fun transferred(bytes: Long, total: Long): Int {
        if (bytes < 0 || total <= 0) return 0
        return ((bytes.toDouble() * 100.0 / total).toInt()).coerceIn(0, 99)
    }
}
