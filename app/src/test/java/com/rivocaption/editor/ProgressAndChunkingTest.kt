package com.rivocaption.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressAndChunkingTest {
    @Test fun exportEstimateFromRealEncoderProgress() {
        val result = RenderProgress.estimate(50, 40_000)
        assertEquals(50, result.percent)
        assertEquals(40_000L, result.remainingMs)
    }

    @Test fun unknownEarlyProgressNeverShowsFakeEta() {
        assertNull(RenderProgress.estimate(0, 90_000).remainingMs)
        assertEquals(0, RenderProgress.transferred(0, 500))
    }

    @Test fun copyingPercentBasedOnBytesAndNeverShowsDoneBeforeCopyFinished() {
        assertEquals(50, RenderProgress.transferred(500, 1000))
        assertEquals(99, RenderProgress.transferred(1000, 1000))
        assertEquals(0, RenderProgress.transferred(5, 0))
    }

    @Test fun transcriptionTimeNeverReports100BeforeDeliveringResult() {
        val p = WhisperProgress.estimate(20_000L, 30_000L, 40_000L)
        assertEquals(66, p.percent)
        assertEquals(20_000L, p.remainingMs)
        assertEquals(99, WhisperProgress.estimate(30_000L, 30_000L, 40_000L).percent)
    }

    @Test fun shortRecordingOneWindow() {
        val frames = WhisperWavChunks.SAMPLE_RATE * 5
        val windows = WhisperWavChunks.plan(frames)
        assertEquals(1, windows.size)
        assertEquals(0L, windows.single().startFrame)
        assertEquals(frames, windows.single().endFrame)
    }

    @Test fun longRecordingSplitsInto20SecondWindowsWithHalfSecondContext() {
        val frames = WhisperWavChunks.SAMPLE_RATE * 47
        val chunks = WhisperWavChunks.plan(frames)
        assertEquals(3, chunks.size)
        assertEquals(20_000L, chunks[1].coreStartMs)
        assertEquals(19_500L, chunks[1].offsetMs)
        assertEquals(47_000L, chunks[2].coreEndMs)
        assertTrue(chunks.zipWithNext().all { (a,b) ->
            a.coreEndMs == b.coreStartMs
        })
    }
}
