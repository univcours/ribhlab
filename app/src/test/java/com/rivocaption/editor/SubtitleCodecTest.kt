package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class SubtitleCodecTest {
    @Test fun roundTripArabicAndEnglish() {
        val captions = listOf(
            Caption(1, 0L, 2301L, "سلام!"),
            Caption(2, 2500L, 5001L, "Hello, world!")
        )
        val decoded = SubtitleCodec.importSrt(SubtitleCodec.exportSrt(captions))
        assertEquals(captions.map { it.text }, decoded.map { it.text })
        assertEquals(captions.map { it.startMs }, decoded.map { it.startMs })
        assertEquals(captions.map { it.endMs }, decoded.map { it.endMs })
    }

    @Test fun multilineSrtImport() {
        val parsed = SubtitleCodec.importSrt("1\r\n00:00:01,000 --> 00:00:02,000\r\nfirst\r\nsecond\r\n")
        assertEquals(1, parsed.size)
        assertEquals("first\nsecond", parsed[0].text)
    }

    @Test fun invalidTimesRejected() {
        assertEquals(null, SubtitleCodec.parseTime("00:60:00,000"))
        assertTrue(SubtitleCodec.importSrt("1\n00:00:04,000 --> 00:00:03,000\ninvalid").isEmpty())
    }

    @Test fun sortingAndTimeFormatting() {
        assertEquals("01:02:03,004", SubtitleCodec.formatTime(3_723_004L))
        val captions = listOf(Caption(2, 3000, 3500, "second"), Caption(1, 0, 1000, "first"))
        val srt = SubtitleCodec.exportSrt(captions)
        assertTrue(srt.indexOf("first") < srt.indexOf("second"))
    }
    @Test fun webVttRoundTripMultilingual() {
        val cues = listOf(
            Caption(1, 1250, 2350, "مرحبا بالعالم"),
            Caption(2, 3000, 4500, "Bonjour !")
        )
        val vtt = SubtitleCodec.exportVtt(cues)
        assertTrue(vtt.startsWith("WEBVTT\n\n"))
        assertTrue(vtt.contains("00:00:01.250 --> 00:00:02.350"))
        val restored = SubtitleCodec.importVtt(vtt)
        assertEquals(cues.map { it.text }, restored.map { it.text })
        assertEquals(cues.map { it.startMs }, restored.map { it.startMs })
        assertEquals(cues.map { it.endMs }, restored.map { it.endMs })
    }

    @Test fun emptyVttAndTxt() {
        assertEquals("WEBVTT\n\n", SubtitleCodec.exportVtt(emptyList()))
        assertEquals("", SubtitleCodec.exportTxt(emptyList()))
        assertTrue(SubtitleCodec.importVtt("not a vtt").isEmpty())
    }

    @Test fun plainTextTranscriptIsChronological() {
        val transcript = SubtitleCodec.exportTxt(listOf(
            Caption(2, 2000, 3500, "second"),
            Caption(1, 0, 1000, "first")
        ))
        assertEquals("first\nsecond\n", transcript)
    }

}
