package com.rivocaption.editor

/** Pure, bounded subtitle appearance shared by Compose preview and MP4 renderer.
 * Null overrides preserve the original preset's exact colors and position.
 */
data class CaptionAppearance(
    val sizeScale: Float = 1.0f,
    val positionFraction: Float? = null,
    val textColorArgb: Int? = null,
    val backgroundColorArgb: Int? = null
) {
    fun sanitized(): CaptionAppearance = copy(
        sizeScale = if (sizeScale.isFinite()) sizeScale.coerceIn(0.65f, 1.8f) else 1f,
        positionFraction = positionFraction?.takeIf { it.isFinite() }?.coerceIn(0.25f, 0.93f)
    )

    fun textColor(preset: CaptionStyle): Int = textColorArgb ?: preset.textArgb
    fun backgroundColor(preset: CaptionStyle): Int =
        backgroundColorArgb ?: preset.backgroundArgb
    fun position(preset: CaptionStyle): Float =
        sanitized().positionFraction ?: preset.verticalFraction
    fun fontFraction(preset: CaptionStyle): Float =
        preset.fontFraction * sanitized().sizeScale

    /** Identical length adaptation in Compose preview and Media3 MP4 renderer. */
    fun fontFraction(preset: CaptionStyle, text: String): Float =
        fontFraction(preset) * when {
            text.length > 130 -> 0.68f
            text.length > 80 -> 0.82f
            else -> 1.0f
        }

    fun resetColors(): CaptionAppearance = copy(
        textColorArgb = null, backgroundColorArgb = null
    )
}
