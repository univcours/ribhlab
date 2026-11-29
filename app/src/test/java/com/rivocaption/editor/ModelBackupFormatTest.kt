package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class ModelBackupFormatTest {
    @Test fun allModelsRoundTrip() {
        SpeechCatalog.availableModels.forEach { model ->
            val path = ModelBackupFormat.entry(model, "am/final.mdl")
            assertEquals(model, ModelBackupFormat.model(path))
            assertEquals("am/final.mdl", ModelBackupFormat.relative(model, path))
        }
    }
    @Test fun rejectZipSlipAndUnknownModels() {
        listOf("../abc", "am/../abc", "/am/abc", "am\\abc",
            "am//abc", "am/./abc", "am/\u0000bad"
        ).forEach { assertFalse(ModelBackupFormat.safe(it)) }
        assertNull(ModelBackupFormat.model("rivocaption-model-v1/unknown/am/final.mdl"))
    }
}
