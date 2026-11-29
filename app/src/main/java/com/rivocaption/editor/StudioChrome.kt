package com.rivocaption.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class StudioPanel(val title: String, val icon: Int) {
    AI("AI Speech", R.drawable.ic_ms_translate),
    CAPTIONS("Captions", R.drawable.ic_ms_subtitles),
    STYLE("Styles", R.drawable.ic_ms_edit),
    EXPORT("Export", R.drawable.ic_ms_download)
}

/** Material 3 Expressive hierarchy: readable, responsive and theme-aware. */
@Composable
fun StudioHeader(segmentCount: Int, timeMs: Long) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("RivoCaption Studio", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text("Transcribe · Review · Create",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(SubtitleCodec.formatTime(timeMs),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold)
                Text("$segmentCount captions", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Feature groups have distinct stable accents:
 * AI violet, captions cyan, styles amber, export green, settings blue.
 * Active items keep readable label text and a subtle luminous border.
 */
object StudioFeatureColors {
    val speech = Color(0xFFC8A9FF)
    val captions = Color(0xFF6EE2EB)
    val styles = Color(0xFFFFCA7B)
    val export = Color(0xFF87E7AD)
    val settings = Color(0xFF95B6FF)

    fun forPanel(panel: StudioPanel): Color = when (panel) {
        StudioPanel.AI -> speech
        StudioPanel.CAPTIONS -> captions
        StudioPanel.STYLE -> styles
        StudioPanel.EXPORT -> export
    }
}

/** Compact illuminated tabs: 40dp tall and icon+label. */
@Composable
fun StudioTabBar(selected: StudioPanel, onSelect: (StudioPanel) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(38.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        StudioPanel.entries.forEach { item ->
            val active = selected == item
            val accent = StudioFeatureColors.forPanel(item)
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .then(if (active) Modifier.shadow(
                        3.dp, shape, ambientColor = accent.copy(alpha = .50f),
                        spotColor = accent.copy(alpha = .56f)
                    ) else Modifier)
                    .clip(shape)
                    .background(
                        if (active) accent.copy(alpha = .17f)
                        else MaterialTheme.colorScheme.surfaceContainer
                    )
                    .border(
                        if (active) 1.dp else 0.75.dp,
                        if (active) accent else MaterialTheme.colorScheme.outlineVariant,
                        shape
                    )
                    .clickable(role = Role.Tab) { onSelect(item) }
                    .semantics { this.selected = active },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        painterResource(item.icon), contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        when (item) {
                            StudioPanel.AI -> "AI"
                            StudioPanel.CAPTIONS -> "Captions"
                            StudioPanel.STYLE -> "Styles"
                            StudioPanel.EXPORT -> "Export"
                        },
                        color = if (active) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp, maxLines = 1,
                        softWrap = false, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** Small visual button, with a 40dp tap target for touchability. */
@Composable
fun CompactStudioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = StudioFeatureColors.speech
) {
    val shape = RoundedCornerShape(9.dp)
    val fill = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerLow
        selected -> accent.copy(alpha = .24f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .58f)
        selected -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier.height(40.dp)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(30.dp)
                .then(if (selected) Modifier.shadow(
                    2.dp, shape, ambientColor = accent.copy(alpha = .44f),
                    spotColor = accent.copy(alpha = .48f)
                ) else Modifier)
                .clip(shape)
                .background(fill)
                .border(
                    if (selected) 1.dp else 0.75.dp,
                    if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                    shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label, color = textColor, fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

/** Virtualized timeline remains smooth for long videos with thousands of subtitles. */
@Composable
fun StudioTimeline(captions: List<Caption>, currentMs: Long, onSeek: (Long) -> Unit) {
    if (captions.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TIMELINE", style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.weight(1f))
            Text("Tap a caption to seek", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(captions.sortedBy { it.startMs }, key = { it.id }) { caption ->
                val active = currentMs in caption.startMs until caption.endMs
                Surface(
                    onClick = { onSeek(caption.startMs) },
                    modifier = Modifier.width(138.dp).heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = if (active) BorderStroke(1.dp,
                        MaterialTheme.colorScheme.primary) else null
                ) {
                    Column(
                        Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(SubtitleCodec.formatTime(caption.startMs),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium)
                        Text(caption.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
