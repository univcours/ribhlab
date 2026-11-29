package com.rivocaption.editor

/** Supported on-demand Vosk models. The model archive names refer to Vosk's publisher catalog. */
data class SpeechModelSpec(val id: String, val label: String, val downloadMb: Int)
data class SpeechProfile(
    val code: String,
    val title: String,
    val model: SpeechModelSpec?,
    val note: String
)

object SpeechCatalog {
    val english = SpeechModelSpec("vosk-model-small-en-us-0.15", "English • fast", 40)
    // Optional accuracy-oriented Vosk model; larger memory footprint on phones.
    val englishAccurate = SpeechModelSpec(
        "vosk-model-en-us-0.22-lgraph", "English • HD accuracy", 128
    )
    val generalArabic = SpeechModelSpec("vosk-model-ar-mgb2-0.4", "Arabic (general)", 318)
    val tunisian = SpeechModelSpec("vosk-model-small-ar-tn-0.1-linto", "Tunisian Arabic", 158)
    val french = SpeechModelSpec("vosk-model-small-fr-0.22", "French", 41)
    val spanish = SpeechModelSpec("vosk-model-small-es-0.42", "Spanish", 39)
    val portuguese = SpeechModelSpec("vosk-model-small-pt-0.3", "Portuguese", 31)
    val german = SpeechModelSpec("vosk-model-small-de-0.15", "German", 45)
    val italian = SpeechModelSpec("vosk-model-small-it-0.22", "Italian", 48)
    val hindi = SpeechModelSpec("vosk-model-small-hi-0.22", "Hindi", 42)
    val turkish = SpeechModelSpec("vosk-model-small-tr-0.3", "Turkish", 35)
    val russian = SpeechModelSpec("vosk-model-small-ru-0.22", "Russian", 45)
    val chinese = SpeechModelSpec("vosk-model-small-cn-0.22", "Mandarin Chinese", 42)

    val availableModels = listOf(english, englishAccurate, generalArabic, tunisian, french, spanish,
        portuguese, german, italian, hindi, turkish, russian, chinese)

    val profiles = listOf(
        SpeechProfile("en", "English (fast)", english,
            "Lightweight offline model; quickest and smaller download"),
        SpeechProfile("en-HQ", "English (higher accuracy)", englishAccurate,
            "128 MB model; potentially more accurate, needs more RAM and processing time"),
        SpeechProfile("ar", "العربية الفصحى", generalArabic, "General Arabic; review transcription"),
        SpeechProfile("ar-MA", "الدارجة المغربية", generalArabic,
            "Generic Arabic model; NOT trained specifically for Moroccan Darija"),
        SpeechProfile("ar-DZ", "الدارجة الجزائرية", generalArabic,
            "Generic Arabic model; Algerian dialect accuracy unverified"),
        SpeechProfile("ar-TN", "التونسية", tunisian,
            "Dedicated Tunisian Arabic model; assess accuracy on real speech"),
        SpeechProfile("ar-EG", "المصرية", generalArabic,
            "Generic Arabic model; Egyptian dialect accuracy unverified"),
        SpeechProfile("ar-GULF", "الخليجية والسعودية والإماراتية", generalArabic,
            "Generic Arabic model; Gulf dialect accuracy unverified"),
        SpeechProfile("ar-LEV", "الشامية", generalArabic,
            "Generic Arabic model; Levantine dialect accuracy unverified"),
        SpeechProfile("ar-IQ", "العراقية", generalArabic,
            "Generic Arabic model; Iraqi dialect accuracy unverified"),
        SpeechProfile("fr", "Français", french, "French model"),
        SpeechProfile("es", "Español", spanish, "Spanish model"),
        SpeechProfile("pt", "Português", portuguese, "Portuguese model"),
        SpeechProfile("de", "Deutsch", german, "German model"),
        SpeechProfile("it", "Italiano", italian, "Italian model"),
        SpeechProfile("hi", "हिन्दी", hindi, "Hindi model"),
        SpeechProfile("tr", "Türkçe", turkish, "Turkish model"),
        SpeechProfile("ru", "Русский", russian, "Russian model"),
        SpeechProfile("zh", "中文", chinese, "Mandarin model"),
        SpeechProfile("auto", "كشف اللغة تلقائياً", null,
            "No automatic language detection in the offline engine; choose a language")
    )

    fun profile(code: String): SpeechProfile = profiles.first { it.code == code }
    fun vetted(model: SpeechModelSpec): Boolean = model in availableModels
}
