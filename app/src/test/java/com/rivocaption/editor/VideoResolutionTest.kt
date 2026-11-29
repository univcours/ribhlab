package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class VideoResolutionTest {
    @Test fun originalDoesNotForceUpscaling() {
        assertNull(VideoResolution.ORIGINAL.shortSidePx)
    }

    @Test fun resolutionsHaveDistinctMeaningfulShortSides() {
        assertEquals(720, VideoResolution.HD_720.shortSidePx)
        assertEquals(1080, VideoResolution.FULL_HD_1080.shortSidePx)
        assertTrue(VideoResolution.entries.map { it.label }.distinct().size ==
            VideoResolution.entries.size)
    }
}
