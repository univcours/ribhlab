package com.rivocaption.editor

import org.junit.Assert.*
import org.junit.Test

class CaptionAppearanceTest {
    @Test fun defaultAppearancePreservesEachOriginalPreset() {
        val appearance = CaptionAppearance()
        CaptionStyle.entries.forEach { style ->
            assertEquals(style.textArgb, appearance.textColor(style))
            assertEquals(style.backgroundArgb, appearance.backgroundColor(style))
            assertEquals(style.fontFraction, appearance.fontFraction(style), 0.00001f)
            assertEquals(style.verticalFraction, appearance.position(style), 0.00001f)
        }
    }

    @Test fun customPositionAndSizeAppliedConsistently() {
        val tuned = CaptionAppearance(sizeScale = 1.45f, positionFraction = 0.35f)
        CaptionStyle.entries.forEach { preset ->
            assertEquals(preset.fontFraction * 1.45f,
                tuned.fontFraction(preset), 0.00001f)
            assertEquals(0.35f, tuned.position(preset), 0.00001f)
        }
    }

    @Test fun customColorsAndTransparentBackgroundWork() {
        val chosen = CaptionAppearance(
            textColorArgb = 0xFFFFDE59.toInt(),
            backgroundColorArgb = 0
        )
        assertEquals(0xFFFFDE59.toInt(), chosen.textColor(CaptionStyle.MINIMAL))
        assertEquals(0, chosen.backgroundColor(CaptionStyle.NEON))
        assertNull(chosen.resetColors().textColorArgb)
        assertNull(chosen.resetColors().backgroundColorArgb)
        assertEquals(CaptionStyle.NEON.textArgb,
            chosen.resetColors().textColor(CaptionStyle.NEON))
    }

    @Test fun invalidAndUntrustedSavedValuesAreClamped() {
        val broken = CaptionAppearance(
            sizeScale = Float.NaN, positionFraction = Float.POSITIVE_INFINITY
        ).sanitized()
        assertEquals(1f, broken.sizeScale, 0.00001f)
        assertNull(broken.positionFraction)
        assertEquals(0.65f,
            CaptionAppearance(sizeScale = -4f).sanitized().sizeScale, 0.0001f)
        assertEquals(1.8f,
            CaptionAppearance(sizeScale = 99f).sanitized().sizeScale, 0.0001f)
        assertEquals(0.25f,
            CaptionAppearance(positionFraction = -9f).sanitized().positionFraction!!, 0.0001f)
        assertEquals(0.93f,
            CaptionAppearance(positionFraction = 9f).sanitized().positionFraction!!, 0.0001f)
    }

    @Test fun newStylePresetsPreserveLegacyNamesAndHaveSensiblePositions() {
        assertEquals(CaptionStyle.CLASSIC, CaptionStyle.safeFrom("CLASSIC"))
        assertEquals(CaptionStyle.SUNBURST, CaptionStyle.safeFrom("SUNBURST"))
        assertEquals(CaptionStyle.MINIMAL, CaptionStyle.safeFrom("MINIMAL"))
        assertEquals(CaptionStyle.NEON, CaptionStyle.safeFrom("NEON"))
        assertEquals(7, CaptionStyle.entries.size)
        assertEquals(CaptionStyle.CINEMA, CaptionStyle.safeFrom("CINEMA"))
        assertEquals(CaptionStyle.BOLD, CaptionStyle.safeFrom("BOLD"))
        assertEquals(CaptionStyle.PODCAST, CaptionStyle.safeFrom("PODCAST"))
        CaptionStyle.entries.forEach {
            assertTrue(it.verticalFraction in 0.25f..0.93f)
        }
    }

    @Test fun previewAndExporterUseIdenticalLongSubtitleScaling() {
        val appearance = CaptionAppearance(sizeScale = 1.37f)
        CaptionStyle.entries.forEach { style ->
            val normal = appearance.fontFraction(style, "short")
            assertEquals(appearance.fontFraction(style), normal, 0.00001f)
            val medium = appearance.fontFraction(style, "a".repeat(95))
            val long = appearance.fontFraction(style, "a".repeat(160))
            assertEquals(normal * 0.82f, medium, 0.00001f)
            assertEquals(normal * 0.68f, long, 0.00001f)
        }
    }

    @Test fun eachProjectCanStoreItsOwnAppearanceIndependently() {
        val a = CaptionAppearance(sizeScale = 1.2f, positionFraction = 0.35f)
        val b = CaptionAppearance(sizeScale = 0.82f, positionFraction = 0.88f)
        assertNotEquals(a, b)
        assertEquals(1f, CaptionAppearance().sizeScale, 0.0001f)
        assertNull(CaptionAppearance().positionFraction)
    }
}
