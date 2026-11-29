package com.rivocaption.editor

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await

/** On-device translation of existing subtitle text. This does NOT transcribe speech. */
object OfflineTranslationEngine {
    data class Language(val name: String, val code: String)

    val languages: List<Language> = listOf(
        Language("English", TranslateLanguage.ENGLISH),
        Language("Arabic", TranslateLanguage.ARABIC),
        Language("French", TranslateLanguage.FRENCH),
        Language("Spanish", TranslateLanguage.SPANISH),
        Language("Portuguese", TranslateLanguage.PORTUGUESE),
        Language("Hindi", TranslateLanguage.HINDI),
        Language("Indonesian", TranslateLanguage.INDONESIAN),
        Language("Turkish", TranslateLanguage.TURKISH),
        Language("German", TranslateLanguage.GERMAN),
        Language("Italian", TranslateLanguage.ITALIAN)
    )

    suspend fun translate(
        source: List<Caption>,
        sourceLanguage: Language,
        targetLanguage: Language,
        onModelReady: () -> Unit = {},
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): List<Caption> {
        require(source.isNotEmpty()) { "There are no subtitles to translate." }
        require(sourceLanguage.code != targetLanguage.code) { "Choose two different languages." }
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLanguage.code)
            .setTargetLanguage(targetLanguage.code)
            .build()
        val translator = Translation.getClient(options)
        try {
            // One-time model download requires Wi-Fi. Previously downloaded models work offline.
            translator.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build())
                .await()
            onModelReady()
            val translated = ArrayList<Caption>(source.size)
            source.forEachIndexed { index, caption ->
                currentCoroutineContext().ensureActive()
                val text = translator.translate(caption.text).await()
                translated.add(caption.copy(text = text.trim()))
                onProgress(index + 1, source.size)
            }
            return translated
        } finally {
            translator.close()
        }
    }
}
