package com.rivocaption.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Offline, searchable bilingual reference. Help does not change settings,
 * trigger Whisper or interrupt running background transcription.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioHelpSheet(onDismiss: () -> Unit) {
    var arabic by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf<String?>(null) }
    val categories = remember(query) { StudioHelpContent.search(query) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.91f)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (arabic) "مساعدة RivoCaption" else "RivoCaption Help",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(if (arabic) "إغلاق" else "Close")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = arabic, onClick = { arabic = true },
                    label = { Text("العربية") }
                )
                FilterChip(
                    selected = !arabic, onClick = { arabic = false },
                    label = { Text("English") }
                )
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (arabic) "ابحث عن إعداد أو ميزة" else "Search settings or features") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotBlank()) TextButton(onClick = { query = "" }) {
                        Text("×")
                    }
                }
            )
            Text(
                if (arabic) "اضغط على قسم باش تشوف الشرح. About وShare كاينين فـSettings."
                else "Tap a section to read the guide. About and Share are in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (categories.isEmpty()) {
                    item {
                        Text(
                            if (arabic) "ما لقينا حتى إعداد بهاد الكلمة."
                            else "No matching setting found.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                items(categories, key = { it.id }) { category ->
                    val open = query.isNotBlank() || expanded == category.id
                    Surface(
                        onClick = {
                            expanded = if (expanded == category.id) null else category.id
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (arabic) category.arabicTitle else category.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(if (open) "−" else "+",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            if (open) {
                                category.entries.forEachIndexed { index, entry ->
                                    if (index != 0) HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            if (arabic) entry.arabicName else entry.name,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            if (arabic) entry.arabicExplanation else entry.explanation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
