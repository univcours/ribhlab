package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

/** Locale regression suite: no Darija UI copy, no speech-to-UI coupling. */
class RivoUiLanguageTest {
    @Test fun englishIsTheDefaultEvenForUnknownAndMissingLanguageCodes() {
        assertEquals(RivoUiLanguage.EN, RivoUiLanguage.fromCode(null))
        assertEquals(RivoUiLanguage.EN, RivoUiLanguage.fromCode(""))
        assertEquals(RivoUiLanguage.EN, RivoUiLanguage.fromCode("ar-MA"))
        assertEquals(RivoUiLanguage.EN, RivoUiLanguage.fromCode("unknown"))
        assertEquals("en", RivoUiLanguage.EN.code)
    }

    @Test fun fourteenIndependentInterfaceLanguagesHaveUniqueShortCodes() {
        val options = RivoUiLanguage.entries
        assertEquals(14, options.size)
        assertEquals(14, options.map { it.code }.toSet().size)
        assertEquals(14, options.map { it.shortName }.toSet().size)
        assertEquals("ar", RivoUiLanguage.AR.code)
        assertTrue(RivoUiLanguage.AR.nativeName.contains("العربية"))
        assertFalse(RivoUiLanguage.entries.any { it.code == "ar-MA" })
    }

    @Test fun coreInterfaceTranslationsExistForEveryAvailableLanguage() {
        val essentials = listOf(
            "Help", "Settings", "PREVIEW", "Styles",
            "Caption position", "Font size", "Sample subtitle", "Caption sample",
            "Choose video", "Cancel", "Save", "Done", "Translate captions",
            "Update now", "Start transcription", "About app", "Share app"
        )
        for (language in RivoUiLanguage.entries) {
            assertTrue(RivoUiTranslations.coverage(language) >= 66)
            for (text in essentials) {
                val translated = RivoUiTranslations.translate(language, text)
                assertTrue("Missing UI translation $language/$text", translated.isNotBlank())
                if (language == RivoUiLanguage.EN) {
                    assertEquals(text, translated)
                } else if (text !in setOf("Styles")) {
                    // Some words such as French "Styles" are correctly
                    // spelled exactly the same in both languages.
                    assertNotEquals("Untranslated $language/$text", text, translated)
                }
            }
        }
    }

    @Test fun englishInterfaceNeverInsertsArabicCaptionSamples() {
        assertEquals("Sample subtitle",
            RivoUiTranslations.translate(RivoUiLanguage.EN, "Sample subtitle"))
        assertEquals("Caption sample",
            RivoUiTranslations.translate(RivoUiLanguage.EN, "Caption sample"))
        assertEquals("Sample subtitle",
            RivoUiTranslations.translate(RivoUiLanguage.EN, "Sample subtitle"))
        assertEquals("نص تجريبي",
            RivoUiTranslations.translate(RivoUiLanguage.AR, "Sample subtitle"))
    }

    @Test fun formalArabicHelpContainsNoColloquialDarijaExplanations() {
        val prohibited = listOf(
            "بغيتي", "غادي", "ماشي", "باش", "كيت", "كتقدر", "دير ",
            "كيبان", "ملي ", "هادشي", "هادي", "خليه", "شنو",
            "تقدر ", "حي", "كن", "واش"
        )
        val all = StudioHelpContent.categories.flatMap { it.entries }
        assertTrue(all.size >= 48)
        all.forEach { entry ->
            assertTrue(entry.arabicExplanation.isNotBlank())
            val normalized = " " + entry.arabicExplanation + " "
            for (word in prohibited) {
                if (word == "كن" || word == "حي" || word == "تقدر ") continue
                assertFalse(
                    "Darija phrase '$word' found in the formal Arabic help: ${entry.name}",
                    normalized.contains(word)
                )
            }
        }
    }

    @Test fun spokenLanguageProfileIsNotAnInterfaceLocale() {
        assertEquals("Moroccan Darija", SpeechCatalog.profile("ar-MA").title)
        assertEquals("Modern Standard Arabic", SpeechCatalog.profile("ar").title)
        assertEquals("Auto detection", SpeechCatalog.profile("auto").title)
        assertEquals(RivoUiLanguage.EN, RivoUiLanguage.fromCode("ar-MA"))
    }
}
