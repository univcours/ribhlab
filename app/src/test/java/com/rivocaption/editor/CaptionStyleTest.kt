package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class CaptionStyleTest {
    @Test fun presetIdsStableAndRoundTrip() {
        CaptionStyle.entries.forEach { style ->
            assertEquals(style, CaptionStyle.safeFrom(style.name))
            assertTrue(style.fontFraction > 0.03f)
            assertTrue(style.verticalFraction in 0.65f..0.95f)
        }
    }

    @Test fun unknownLegacyStyleFallsBack() {
        assertEquals(CaptionStyle.CLASSIC, CaptionStyle.safeFrom("old-preset"))
        assertEquals(CaptionStyle.CLASSIC, CaptionStyle.safeFrom(null))
    }
}
