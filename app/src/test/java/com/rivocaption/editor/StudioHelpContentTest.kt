package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class StudioHelpContentTest {
    @Test fun categoriesAndEntriesHaveArabicAndEnglishDescriptions() {
        val all = StudioHelpContent.categories
        assertTrue(all.size >= 9)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        for (category in all) {
            assertTrue(category.title.isNotBlank())
            assertTrue(category.arabicTitle.isNotBlank())
            assertTrue(category.entries.isNotEmpty())
            for (entry in category.entries) {
                assertTrue(entry.name.isNotBlank())
                assertTrue(entry.arabicName.isNotBlank())
                assertTrue(entry.explanation.isNotBlank())
                assertTrue(entry.arabicExplanation.isNotBlank())
            }
        }
    }

    @Test fun searchFindsEnglishAndArabicSettings() {
        assertTrue(StudioHelpContent.search("Ultra Fast").any {
            category -> category.entries.any { it.name.contains("Ultra Fast") }
        })
        assertTrue(StudioHelpContent.search("الخصوصية").any {
            category -> category.entries.any { it.arabicName.contains("الخصوصية") }
        })
        assertTrue(StudioHelpContent.search("pause").any {
            category -> category.entries.any { it.name.contains("Pause") }
        })
        assertTrue(StudioHelpContent.search("SRT").isNotEmpty())
        assertTrue(StudioHelpContent.search("").size == StudioHelpContent.categories.size)
        assertTrue(StudioHelpContent.search("NOT_A_REAL_STUDIO_SETTING").isEmpty())
    }

    @Test fun userHelpCoversAllMajorOptions() {
        val all = StudioHelpContent.categories.flatMap { it.entries }.map { it.name }
        listOf(
            "Offline", "Cloud", "Whisper · precise", "Vosk · light",
            "Ultra · original", "Ultra Fast · Q5",
            "Skip completely silent chunks", "Adaptive CPU threads",
            "Audio chunk duration: 10 / 20 / 30 sec", "Pause / Resume",
            "Cancel", "Continue in background", "Translate captions",
            "Restore original subtitles", "Classic", "Sunburst",
            "Minimal", "Neon", "720p", "1080p",
            "Export captioned MP4", "Privacy & ad options",
            "About RivoCaption", "Share app"
        ).forEach { assertTrue("Unexplained setting: $it", it in all) }
    }
}
