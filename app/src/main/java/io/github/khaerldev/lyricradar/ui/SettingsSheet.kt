package io.github.khaerldev.lyricradar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.khaerldev.lyricradar.data.AppSettings
import io.github.khaerldev.lyricradar.data.SecondaryMode
import io.github.khaerldev.lyricradar.data.ThemeMode
import io.github.khaerldev.lyricradar.engine.UiState
import io.github.khaerldev.lyricradar.lyrics.TranslationRepository
import io.github.khaerldev.lyricradar.model.Song
import io.github.khaerldev.lyricradar.ui.components.AccentColorPicker
import io.github.khaerldev.lyricradar.ui.components.RemoteCover
import io.github.khaerldev.lyricradar.ui.components.SectionLabel
import io.github.khaerldev.lyricradar.ui.theme.Ink
import io.github.khaerldev.lyricradar.ui.theme.LocalAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: UiState,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onCaptureSeconds: (Int) -> Unit,
    onAutoInterval: (Int) -> Unit,
    onKeepAwake: (Boolean) -> Unit,
    onSecondaryMode: (SecondaryMode) -> Unit,
    onTranslationTarget: (String) -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onCustomAccent: (Int) -> Unit,
    onOpenHistory: (Song) -> Unit,
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = LocalAccent.current
    var showLanguagePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Ink.Surface,
        contentColor = Ink.TextPrimary,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .size(width = 34.dp, height = 3.dp)
                    .clip(CircleShape)
                    .background(Ink.HairlineStrong)
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "Settings",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
            )

            /* ---------------- Appearance ---------------- */
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Appearance")
                Segmented(
                    options = listOf(
                        ThemeMode.DYNAMIC to "Dynamic",
                        ThemeMode.DEFAULT to "Default",
                        ThemeMode.CUSTOM to "Custom",
                    ),
                    selected = settings.themeMode,
                    onSelect = onThemeMode,
                )
                Text(
                    text = when (settings.themeMode) {
                        ThemeMode.DYNAMIC ->
                            "Accent follows the album cover and is remembered for next time."
                        ThemeMode.DEFAULT -> "Always use the app's warm amber accent."
                        ThemeMode.CUSTOM -> "Pick any accent colour below."
                    },
                    color = Ink.TextTertiary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )

                if (settings.themeMode == ThemeMode.CUSTOM) {
                    AccentColorPicker(
                        color = Color(settings.customAccent),
                        onColorChange = { onCustomAccent(it.toArgb()) },
                        modifier = Modifier.padding(top = 2.dp),
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(accent)
                        )
                        Text(
                            text = if (settings.themeMode == ThemeMode.DYNAMIC) {
                                state.song?.let { "From “${it.title}”" } ?: "Waiting for the first song"
                            } else {
                                "Warm amber"
                            },
                            color = Ink.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
            }

            /* ---------------- Listening ---------------- */
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionLabel("Listening")

                Segmented(
                    options = listOf(6 to "6s", 9 to "9s", 12 to "12s"),
                    selected = state.captureSeconds,
                    onSelect = onCaptureSeconds,
                )
                Text(
                    "How long each identification records for. Longer is more accurate, slower.",
                    color = Ink.TextTertiary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )

                Segmented(
                    options = listOf(30 to "30s", 60 to "60s", 90 to "90s"),
                    selected = state.autoIntervalSeconds,
                    onSelect = onAutoInterval,
                )
                Text(
                    "Re-check interval while a song is locked. The end of the lyrics is checked automatically.",
                    color = Ink.TextTertiary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )

                SwitchRow(
                    label = "Keep screen on",
                    hint = "Stops the display from sleeping while lyrics run.",
                    checked = state.keepScreenOn,
                    onChange = onKeepAwake,
                )
            }

            /* ---------------- Secondary line ---------------- */
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Secondary line")
                SegmentedRow(
                    labels = listOf("Off", "Original", "Translate"),
                    selectedIndex = state.secondaryMode.ordinal,
                    onSelectIndex = { onSecondaryMode(SecondaryMode.entries[it]) },
                )
                Text(
                    text = when (state.secondaryMode) {
                        SecondaryMode.OFF -> "Shows the lyric line on its own."
                        SecondaryMode.ORIGINAL ->
                            "Prints the original script under the romanised line."
                        SecondaryMode.TRANSLATE ->
                            "Translates every line on the device with ML Kit. The ~30 MB " +
                                "language model downloads once and no lyric leaves the phone."
                    },
                    color = Ink.TextTertiary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )

                if (state.secondaryMode == SecondaryMode.TRANSLATE) {
                    val target = settings.translationTarget
                    val chosen = when {
                        target == "system" -> 0
                        target == "en" -> 1
                        else -> 2
                    }

                    SegmentedRow(
                        labels = listOf("System", "English", "Choose"),
                        selectedIndex = chosen,
                        onSelectIndex = { index ->
                            when (index) {
                                0 -> onTranslationTarget("system")
                                1 -> onTranslationTarget("en")
                                else -> showLanguagePicker = true
                            }
                        },
                    )

                    Text(
                        text = state.translationNotice ?: when (chosen) {
                            0 -> "Follows the phone language — currently " +
                                "${languageName(TranslationRepository.resolveTarget("system"))}."
                            1 -> "Every lyric line is translated to English."
                            else -> "Every lyric line is translated to ${languageName(target)}."
                        },
                        color = Ink.TextTertiary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )

                    if (chosen == 2) {
                        Text(
                            text = "Change language",
                            color = accent,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showLanguagePicker = true }
                                .padding(vertical = 2.dp),
                        )
                    }
                }
            }

            /* ---------------- History ---------------- */
            if (state.history.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel("Recent")
                        Text(
                            text = "Clear",
                            fontSize = 11.sp,
                            color = accent,
                            modifier = Modifier.clickable(onClick = onClearHistory),
                        )
                    }
                    state.history.take(6).forEach { song ->
                        HistoryRow(song = song, onClick = { onOpenHistory(song) })
                    }
                }
            }

            Text(
                text = "Clear lyric cache",
                color = accent,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onClearCache)
                    .padding(vertical = 4.dp),
            )

            Text(
                text = "Recognition uses Shazam's public discovery endpoint (no API key, not an " +
                    "official API) and lyrics come from LRCLIB. Audio is fingerprinted on the " +
                    "device, sent once, and never stored.",
                color = Ink.TextTertiary,
                fontSize = 10.sp,
                lineHeight = 15.sp,
            )
        }
    }

    if (showLanguagePicker) {
        val languages = remember { TranslationRepository.supportedLanguages() }

        AlertDialog(
            onDismissRequest = { showLanguagePicker = false },
            containerColor = Ink.Surface,
            title = {
                Text(
                    text = "Translate to",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(languages) { (tag, name) ->
                        val selected = tag == settings.translationTarget
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    onTranslationTarget(tag)
                                    showLanguagePicker = false
                                }
                                .padding(vertical = 9.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = name,
                                color = if (selected) accent else Ink.TextPrimary,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showLanguagePicker = false }) {
                    Text("Cancel", color = accent, fontSize = 13.sp)
                }
            },
        )
    }
}

/** English name of a language tag, e.g. "tl" -> "Tagalog". */
private fun languageName(tag: String?): String {
    if (tag.isNullOrBlank() || tag == "system") return "System"
    val name = java.util.Locale.forLanguageTag(tag)
        .getDisplayLanguage(java.util.Locale.ENGLISH)
    return name.ifBlank { tag.uppercase(java.util.Locale.ROOT) }
        .replaceFirstChar { it.uppercase(java.util.Locale.ENGLISH) }
}

@Composable
private fun Segmented(
    options: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    SegmentedRow(
        labels = options.map { it.second },
        selectedIndex = options.indexOfFirst { it.first == selected },
        onSelectIndex = { onSelect(options[it].first) },
    )
}

@Composable
private fun Segmented(
    options: List<Pair<ThemeMode, String>>,
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    SegmentedRow(
        labels = options.map { it.second },
        selectedIndex = options.indexOfFirst { it.first == selected },
        onSelectIndex = { onSelect(options[it].first) },
    )
}

@Composable
private fun SegmentedRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
) {
    val accent = LocalAccent.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Ink.SurfaceRaised)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (active) accent.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelectIndex(index) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = if (active) accent else Ink.TextSecondary,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    hint: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val accent = LocalAccent.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(hint, fontSize = 11.sp, color = Ink.TextTertiary, lineHeight = 15.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF101114),
                checkedTrackColor = accent,
                uncheckedThumbColor = Ink.TextSecondary,
                uncheckedTrackColor = Ink.SurfaceRaised,
                uncheckedBorderColor = Ink.Hairline,
            ),
        )
    }
}

@Composable
private fun HistoryRow(song: Song, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Ink.SurfaceRaised)
            .clickable(onClick = onClick)
            .padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RemoteCover(url = song.coverUrl, size = 34.dp)
        Column(Modifier.fillMaxWidth()) {
            Text(song.title, fontSize = 13.sp, maxLines = 1, fontWeight = FontWeight.Medium)
            Text(song.artist, fontSize = 11.sp, color = Ink.TextTertiary, maxLines = 1)
        }
    }
}
