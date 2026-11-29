package com.rivocaption.editor

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Independent UI language. Not the spoken-audio language, transcription output,
 * caption text, or translation language.
 *
 * English is the ONLY fresh-install default; never inherit Android's system
 * locale implicitly. User choice persists between sessions and app upgrades.
 */
internal enum class RivoUiLanguage(
    val code: String,
    val shortName: String,
    val nativeName: String
) {
    EN("en", "EN", "English"),
    AR("ar", "AR", "العربية الفصحى"),
    FR("fr", "FR", "Français"),
    ES("es", "ES", "Español"),
    PT("pt", "PT", "Português"),
    DE("de", "DE", "Deutsch"),
    IT("it", "IT", "Italiano"),
    TR("tr", "TR", "Türkçe"),
    RU("ru", "RU", "Русский"),
    ZH("zh", "ZH", "简体中文"),
    JA("ja", "JA", "日本語"),
    KO("ko", "KO", "한국어"),
    HI("hi", "HI", "हिन्दी"),
    ID("id", "ID", "Bahasa Indonesia");

    val englishName: String get() = when (this) {
        EN -> "English"; AR -> "Arabic"; FR -> "French"
        ES -> "Spanish"; PT -> "Portuguese"; DE -> "German"
        IT -> "Italian"; TR -> "Turkish"; RU -> "Russian"
        ZH -> "Chinese (Simplified)"; JA -> "Japanese"
        KO -> "Korean"; HI -> "Hindi"; ID -> "Indonesian"
    }

    companion object {
        fun fromCode(code: String?): RivoUiLanguage =
            entries.firstOrNull { it.code == code } ?: EN
    }
}

internal object RivoUiLanguageStore {
    private const val PREFS = "rivocaption_interface_language"
    private const val KEY = "interface_language"
    fun read(context: Context): RivoUiLanguage =
        RivoUiLanguage.fromCode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "en"))

    fun write(context: Context, language: RivoUiLanguage) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, language.code).apply()
    }
}

internal val LocalRivoUiLanguage = staticCompositionLocalOf { RivoUiLanguage.EN }

@Composable
internal fun ui(english: String): String =
    RivoUiTranslations.translate(LocalRivoUiLanguage.current, english)
