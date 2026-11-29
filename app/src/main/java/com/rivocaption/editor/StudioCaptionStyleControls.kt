package com.rivocaption.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** All controls affect the same appearance passed to preview and MP4 export. */
@Composable
fun StudioCaptionStyleControls(
    preset: CaptionStyle,
    appearance: CaptionAppearance,
    onPreset: (CaptionStyle) -> Unit,
    onAppearance: (CaptionAppearance) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ui("CAPTION STYLES"), style = MaterialTheme.typography.labelMedium,
                color = StudioFeatureColors.styles,
                modifier = Modifier.weight(1f))
            TextButton(onClick = { onAppearance(CaptionAppearance()) },
                contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(ui("Reset"), fontSize = 12.sp)
            }
        }
        Text(ui("Choose a style and customize the font, position, and colors. Changes also apply to exported MP4."),
            style = MaterialTheme.typography.bodySmall)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            CaptionStyle.entries.forEach { candidate ->
                val selected = preset == candidate
                Surface(
                    onClick = { onPreset(candidate) },
                    modifier = Modifier.width(125.dp).height(94.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(if (selected) 2.dp else 1.dp,
                        if (selected) StudioFeatureColors.styles
                        else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                                .background(Color(0xFF101016), RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(ui("Sample subtitle"),
                                color = Color(candidate.textArgb),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .background(Color(candidate.backgroundArgb),
                                        RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 3.dp))
                        }
                        Text(ui(candidate.title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ui("Font size"), style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f))
            Text(ui("${(appearance.sanitized().sizeScale * 100).roundToInt()}%"),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            value = appearance.sanitized().sizeScale,
            onValueChange = { onAppearance(appearance.copy(sizeScale = it).sanitized()) },
            valueRange = 0.65f..1.8f,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ui("Caption position"), style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f))
            Text(ui("${(appearance.position(preset) * 100).roundToInt()}% from top"),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium)
        }
        Slider(
            value = appearance.position(preset),
            onValueChange = { onAppearance(appearance.copy(positionFraction = it).sanitized()) },
            valueRange = 0.25f..0.93f,
            modifier = Modifier.fillMaxWidth()
        )
        Text(ui("Move subtitles vertically without changing timing. Reset restores the preset."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall)
        Text(ui("Text color"), style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            listOf(
                "Preset" to null,
                "White" to 0xFFFFFFFF.toInt(),
                "Yellow" to 0xFFFFDE59.toInt(),
                "Green" to 0xFFC3F86B.toInt(),
                "Cyan" to 0xFF88EAFF.toInt(),
                "Black" to 0xFF171717.toInt()
            ).forEach { (name, color) ->
                FilterChip(
                    selected = appearance.textColorArgb == color,
                    onClick = { onAppearance(appearance.copy(textColorArgb = color)) },
                    label = { Text(ui(name), fontSize = 11.sp) }
                )
            }
        }
        Text(ui("Subtitle background"), style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            listOf(
                "Preset" to null,
                "None" to 0x00000000,
                "Black" to 0xD0000000.toInt(),
                "Violet" to 0xC51A073D.toInt(),
                "Solid" to 0xFF090909.toInt()
            ).forEach { (name, color) ->
                FilterChip(
                    selected = appearance.backgroundColorArgb == color,
                    onClick = { onAppearance(appearance.copy(backgroundColorArgb = color)) },
                    label = { Text(ui(name), fontSize = 11.sp) }
                )
            }
        }
        Text(ui("Your style is saved with this project. Preview samples are never exported."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
