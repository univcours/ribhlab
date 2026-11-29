package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class SpeechCatalogTest {
    @Test fun profilesAndModelsHaveUniqueIds() {
        assertEquals(SpeechCatalog.profiles.size, SpeechCatalog.profiles.map { it.code }.toSet().size)
        assertEquals(SpeechCatalog.availableModels.size,
            SpeechCatalog.availableModels.map { it.id }.toSet().size)
    }

    @Test fun noUnvettedModelOrUnsafeFilename() {
        assertTrue(SpeechCatalog.availableModels.all {
            it.id.matches(Regex("vosk-model-[a-z0-9.\\-]+")) &&
                it.downloadMb in 1..700
        })
        assertTrue(SpeechCatalog.profiles.all {
            it.model == null || SpeechCatalog.vetted(it.model)
        })
    }

    @Test fun dialectsNeverClaimDedicatedModelsWithoutEvidence() {
        assertEquals(SpeechCatalog.generalArabic, SpeechCatalog.profile("ar-MA").model)
        assertEquals(SpeechCatalog.generalArabic, SpeechCatalog.profile("ar-EG").model)
        assertEquals(SpeechCatalog.tunisian, SpeechCatalog.profile("ar-TN").model)
        assertTrue(SpeechCatalog.profile("ar-MA").note.contains("NOT"))
        assertNull(SpeechCatalog.profile("auto").model)
    }
}
