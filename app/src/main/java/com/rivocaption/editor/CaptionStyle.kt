package com.rivocaption.editor

/**
 * Caption styles shared by player preview and exported MP4.
 * Keep display colors and default sizes synchronized across both renderers.
 */
enum class CaptionStyle(
    val title: String,
    val textArgb: Int,
    val backgroundArgb: Int,
    val fontFraction: Float,
    val verticalFraction: Float
) {
    CLASSIC("Classic", 0xFFFFFFFF.toInt(), 0xD0000000.toInt(), 0.046f, 0.83f),
    SUNBURST("Sunburst", 0xFFFFDE59.toInt(), 0xC51A073D.toInt(), 0.055f, 0.83f),
    MINIMAL("Minimal", 0xFFFFFFFF.toInt(), 0x00000000, 0.043f, 0.87f),
    NEON("Neon", 0xFFC3F86B.toInt(), 0xDB211047.toInt(), 0.052f, 0.82f),
    CINEMA("Cinema", 0xFFFFFFFF.toInt(), 0xCA050505.toInt(), 0.046f, 0.85f),
    BOLD("Bold", 0xFFFFE066.toInt(), 0x00000000, 0.062f, 0.79f),
    PODCAST("Podcast", 0xFF90EBFF.toInt(), 0xC5102335.toInt(), 0.047f, 0.84f);

    companion object {
        fun safeFrom(value: String?): CaptionStyle =
            entries.firstOrNull { it.name == value } ?: CLASSIC
    }
}
