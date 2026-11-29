package com.rivocaption.editor

import android.content.Context
import android.content.Intent
import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Single place for global Studio configuration; not scattered across tool panels. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioSettingsSheet(
    onDismiss: () -> Unit,
    cloudMode: Boolean,
    onCloudMode: (Boolean) -> Unit,
    whisperMode: Boolean,
    onWhisperMode: (Boolean) -> Unit,
    profile: SpeechProfile,
    onProfile: (SpeechProfile) -> Unit,
    quality: WhisperQuality,
    onQuality: (WhisperQuality) -> Unit,
    performance: WhisperPerformanceOptions,
    onPerformance: (WhisperPerformanceOptions) -> Unit,
    resolution: VideoResolution,
    onResolution: (VideoResolution) -> Unit,
    onBackupVosk: () -> Unit,
    canBackupVosk: Boolean,
    onRestoreVosk: () -> Unit,
    privacyAvailable: Boolean,
    onPrivacyOptions: () -> Unit,
    isBusy: Boolean
) {
    val context = LocalContext.current
    var languageMenu by remember { mutableStateOf(false) }
    var aboutOpen by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Studio settings", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss, modifier = Modifier.height(34.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Done") }
            }
            Text("SPEECH ENGINE", color = StudioFeatureColors.speech,
                style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CompactStudioChip("Offline", !cloudMode,
                    { onCloudMode(false) }, Modifier.weight(1f),
                    enabled = !isBusy, accent = StudioFeatureColors.speech)
                CompactStudioChip("Cloud", cloudMode,
                    { onCloudMode(true) }, Modifier.weight(1f),
                    enabled = !isBusy, accent = StudioFeatureColors.speech)
            }
            if (cloudMode) {
                Text("Cloud speech requires a configured private endpoint and your consent. " +
                    "Offline processing is preferred.",
                    style = MaterialTheme.typography.bodySmall)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompactStudioChip("Whisper · precise", whisperMode,
                        { onWhisperMode(true) }, Modifier.weight(1f),
                        enabled = !isBusy, accent = StudioFeatureColors.speech)
                    CompactStudioChip("Vosk · light", !whisperMode,
                        { onWhisperMode(false) }, Modifier.weight(1f),
                        enabled = !isBusy, accent = StudioFeatureColors.speech)
                }
            }
            Text("SPOKEN LANGUAGE", color = StudioFeatureColors.speech,
                style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "Auto" to "auto",
                    "الدارجة" to "ar-MA",
                    "Français" to "fr"
                ).forEach { (label, code) ->
                    CompactStudioChip(
                        label, profile.code == code,
                        { onProfile(SpeechCatalog.profile(code)) },
                        Modifier.weight(1f),
                        enabled = !isBusy && (whisperMode || cloudMode || code != "auto"),
                        accent = StudioFeatureColors.speech
                    )
                }
            }
            Box {
                OutlinedButton(
                    onClick = { languageMenu = true },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text("Language: " +
                        (if (whisperMode && profile.code == "en")
                            "English (language locked, NOT faster)"
                         else profile.title) + "  ▾",
                        maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
                DropdownMenu(expanded = languageMenu,
                    onDismissRequest = { languageMenu = false }) {
                    SpeechCatalog.profiles.filter {
                        cloudMode || whisperMode || it.model != null
                    }.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.title) },
                            onClick = {
                                onProfile(option)
                                languageMenu = false
                            }
                        )
                    }
                }
            }
            if (!cloudMode && whisperMode) {
                if (profile.code == "en") {
                    Text("English is a recognition language, NOT a fast mode. " +
                        "For Moroccan Darija use الدارجة, or Auto to detect speech.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }
                Text("WHISPER MODEL", color = StudioFeatureColors.speech,
                    style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(WhisperQuality.BALANCED, WhisperQuality.ACCURATE).forEach { item ->
                        CompactStudioChip(
                            if (item == WhisperQuality.BALANCED) "Fast" else "Accurate",
                            quality == item, { onQuality(item) }, Modifier.weight(1f),
                            enabled = !isBusy, accent = StudioFeatureColors.speech
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(WhisperQuality.ULTRA, WhisperQuality.ULTRA_FAST).forEach { item ->
                        CompactStudioChip(
                            if (item == WhisperQuality.ULTRA) "Ultra · original"
                            else "Ultra Fast · Q5",
                            quality == item, { onQuality(item) }, Modifier.weight(1f),
                            enabled = !isBusy, accent = StudioFeatureColors.speech
                        )
                    }
                }
                Text(quality.label + " · ~" + quality.approxMb + " MB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (quality == WhisperQuality.ULTRA || quality == WhisperQuality.ULTRA_FAST) {
                    Text("OPTIONAL ULTRA SPEED CONTROLS",
                        color = StudioFeatureColors.speech,
                        style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Skip completely silent chunks",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("Experimental, conservative silence check — not a full VAD.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = performance.skipSilentChunks,
                            onCheckedChange = { onPerformance(performance.copy(skipSilentChunks = it)) },
                            enabled = !isBusy)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Adaptive CPU threads", style = MaterialTheme.typography.bodyMedium)
                            Text("May improve speed; on some phones can increase heat.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = performance.adaptiveThreads,
                            onCheckedChange = { onPerformance(performance.copy(adaptiveThreads = it)) },
                            enabled = !isBusy)
                    }
                    Text("Audio chunk duration", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 20, 30).forEach { seconds ->
                            CompactStudioChip("$seconds sec", performance.chunkSeconds == seconds,
                                { onPerformance(performance.copy(chunkSeconds = seconds)) },
                                Modifier.weight(1f), enabled = !isBusy,
                                accent = StudioFeatureColors.speech)
                        }
                    }
                    Text("10 sec can show the first real result sooner; short chunks may " +
                        "reduce sentence continuity. 20 sec is the original default. " +
                        "30 sec takes longer to show the first completed part. " +
                        "Changing the duration starts a separate saved transcription.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (!cloudMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    OutlinedButton(onClick = onBackupVosk,
                        enabled = !isBusy && canBackupVosk,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(6.dp)) {
                        Text("Backup Vosk", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onRestoreVosk,
                        enabled = !isBusy, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(6.dp)) {
                        Text("Restore model", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            HorizontalDivider()
            Text("VIDEO EXPORT", color = StudioFeatureColors.export,
                style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                VideoResolution.entries.forEach { item ->
                    CompactStudioChip(
                        label = item.label,
                        selected = resolution == item,
                        onClick = { onResolution(item) },
                        modifier = Modifier.weight(1f),
                        enabled = !isBusy,
                        accent = StudioFeatureColors.export
                    )
                }
            }
            Text("Original aspect ratio preserved.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (privacyAvailable) {
                HorizontalDivider()
                TextButton(onClick = onPrivacyOptions) { Text("Privacy & ad options") }
            }
            HorizontalDivider()
            Text(stringResource(R.string.rivo_about_section),
                color = StudioFeatureColors.settings,
                style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { aboutOpen = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.rivo_about_title))
                }
                OutlinedButton(onClick = { shareRivoCaption(context) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.rivo_share_title))
                }
            }
        }
    }
    if (aboutOpen) {
        AlertDialog(
            onDismissRequest = { aboutOpen = false },
            icon = {
                Image(painterResource(R.drawable.rivo_launcher_foreground),
                    contentDescription = null, modifier = Modifier.size(64.dp))
            },
            title = { Text(stringResource(R.string.rivo_about_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("RivoCaption", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.rivo_about_version,
                        BuildConfig.VERSION_NAME.removeSuffix("-debug")))
                    Text(stringResource(R.string.rivo_about_description))
                    Text(stringResource(R.string.rivo_about_developer),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = { aboutOpen = false }) {
                    Text(stringResource(R.string.rivo_about_close))
                }
            },
            dismissButton = {
                TextButton(onClick = { shareRivoCaption(context) }) {
                    Text(stringResource(R.string.rivo_share_title))
                }
            }
        )
    }
}

/** Share the official Play listing, not a local video or private APK. */
fun shareRivoCaption(context: Context) {
    val url = "https://play.google.com/store/apps/details?id=com.rivocaption.editor"
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "RivoCaption")
        putExtra(Intent.EXTRA_TEXT, context.getString(R.string.rivo_share_message, url))
    }
    try {
        context.startActivity(Intent.createChooser(share,
            context.getString(R.string.rivo_share_title)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.rivo_share_unavailable, Toast.LENGTH_SHORT).show()
    }
}
