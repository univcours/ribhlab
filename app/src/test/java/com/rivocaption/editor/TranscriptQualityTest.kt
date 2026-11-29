package com.rivocaption.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptQualityTest {
    @Test fun arabicAndFrenchCodeSwitchingIsNotRewritten() {
        assertEquals("السلام عليكم، ça va؟",
            TranscriptQuality.clean("  السلام  عليكم ، ça va ؟  "))
    }

    @Test fun duplicateOverlappingASROutputIsMerged() {
        val input = listOf(
            Caption(12, 0, 1700, "سلام"),
            Caption(13, 1500, 1900, " سلام "),
            Caption(14, 3000, 3800, "سلام")
        )
        val cleaned = TranscriptQuality.captions(input)
        assertEquals(2, cleaned.size)
        assertEquals(1900L, cleaned[0].endMs)
        assertEquals(3000L, cleaned[1].startMs)
        assertEquals(1L, cleaned[0].id)
    }

    @Test fun punctuationIsNotDoubledAndEmptySegmentsDisappear() {
        val input = listOf(Caption(1, 0, 50, "  "), Caption(2, 100, 200, "Hello , world !"))
        assertEquals("Hello, world!", TranscriptQuality.captions(input).single().text)
    }
}
