package io.github.khaerldev.lyricradar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.khaerldev.lyricradar.data.AppSettings
import io.github.khaerldev.lyricradar.data.SecondaryMode
import io.github.khaerldev.lyricradar.data.ThemeMode
import io.github.khaerldev.lyricradar.engine.Phase
import io.github.khaerldev.lyricradar.engine.UiState
import io.github.khaerldev.lyricradar.model.Song
import io.github.khaerldev.lyricradar.ui.components.MiniButton
import io.github.khaerldev.lyricradar.ui.components.PillToggle
import io.github.khaerldev.lyricradar.ui.components.RemoteCover
import io.github.khaerldev.lyricradar.ui.components.RoundIconButton
import io.github.khaerldev.lyricradar.ui.components.ScanButton
import io.github.khaerldev.lyricradar.ui.components.StatusDot
import io.github.khaerldev.lyricradar.ui.components.SurfaceCard
import io.github.khaerldev.lyricradar.ui.components.formatTime
import io.github.khaerldev.lyricradar.ui.theme.Ink
import io.github.khaerldev.lyricradar.ui.theme.LocalAccent

@Composable
fun MainScreen(
    state: UiState,
    settings: AppSettings,
    onScan: () -> Unit,
    onCancelScan: () -> Unit,
    onAuto: (Boolean) -> Unit,
    onRomanize: (Boolean) -> Unit,
    onNudge: (Double) -> Unit,
    onTogglePause: () -> Unit,
    onOpenHistory: (Song) -> Unit,
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit,
    onCaptureSeconds: (Int) -> Unit,
    onAutoInterval: (Int) -> Unit,
    onKeepAwake: (Boolean) -> Unit,
    onSecondaryMode: (SecondaryMode) -> Unit,
    onTranslationTarget: (String) -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onCustomAccent: (Int) -> Unit,
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var fontScale by rememberSaveable { mutableFloatStateOf(1f) }

    BackHandler(enabled = showSettings) { showSettings = false }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp),
    ) {
        Header(onSettings = { showSettings = true })
        StatusRow(state)

        AnimatedVisibility(visible = state.song != null) {
            state.song?.let { song ->
                Spacer(Modifier.height(4.dp))
                TrackCard(song = song, synced = state.lyrics?.synced == true)
                Spacer(Modifier.height(6.dp))
            }
        }

        LyricsPane(
            state = state,
            fontScale = fontScale,
            modifier = Modifier.weight(1f),
        )

        if (state.lyrics?.synced == true && (state.lyrics.duration ?: 0.0) > 0.0) {
            Timeline(state)
        }

        QuickActions(
            state = state,
            onNudge = onNudge,
            onTogglePause = onTogglePause,
            onFontScale = { fontScale = (fontScale + it).coerceIn(0.85f, 1.45f) },
        )

        BottomBar(
            state = state,
            onScan = onScan,
            onCancelScan = onCancelScan,
            onAuto = onAuto,
            onRomanize = onRomanize,
        )
    }

    if (showSettings) {
        SettingsSheet(
            state = state,
            settings = settings,
            onDismiss = { showSettings = false },
            onCaptureSeconds = onCaptureSeconds,
            onAutoInterval = onAutoInterval,
            onKeepAwake = onKeepAwake,
            onSecondaryMode = onSecondaryMode,
            onTranslationTarget = onTranslationTarget,
            onThemeMode = onThemeMode,
            onCustomAccent = onCustomAccent,
            onOpenHistory = {
                showSettings = false
                onOpenHistory(it)
            },
            onClearHistory = onClearHistory,
            onClearCache = onClearCache,
        )
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Lyric Radar",
            color = Ink.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.1.sp,
        )
        RoundIconButton(
            icon = Icons.Filled.Settings,
            contentDescription = "Settings",
            onClick = onSettings,
        )
    }
}

@Composable
private fun StatusRow(state: UiState) {
    val accent = LocalAccent.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        StatusDot(
            active = state.phase == Phase.LISTENING || state.phase == Phase.IDENTIFYING,
            color = if (state.error != null) Ink.Warning else accent,
        )
        Text(
            text = state.translationNotice ?: state.status,
            color = when {
                state.error != null -> Ink.Warning
                state.translationNotice != null -> Ink.TextTertiary
                else -> Ink.TextSecondary
            },
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (state.isBusy) {
            Text(
                text = "${(state.progress * 100).toInt()}%",
                color = Ink.TextTertiary,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun TrackCard(song: Song, synced: Boolean) {
    val accent = LocalAccent.current

    SurfaceCard(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RemoteCover(url = song.coverUrl, size = 46.dp)

            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = Ink.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song.artist.ifBlank { "Unknown artist" },
                    color = Ink.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = if (synced) "Synced lyrics" else "Unsynchronised",
                color = Ink.TextTertiary,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun Timeline(state: UiState) {
    val accent = LocalAccent.current
    val duration = state.lyrics?.duration ?: return
    val fraction = (state.positionSeconds / duration).coerceIn(0.0, 1.0).toFloat()

    Column(Modifier.padding(top = 8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(CircleShape)
                .background(Ink.HairlineStrong)
        ) {
            if (fraction > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatTime(state.positionSeconds), color = Ink.TextTertiary, fontSize = 10.sp)
            Text(formatTime(duration), color = Ink.TextTertiary, fontSize = 10.sp)
        }
    }
}

@Composable
private fun QuickActions(
    state: UiState,
    onNudge: (Double) -> Unit,
    onTogglePause: () -> Unit,
    onFontScale: (Float) -> Unit,
) {
    if (state.song == null) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniButton("−0.5s") { onNudge(-0.5) }
        MiniButton("+0.5s") { onNudge(0.5) }
        MiniButton(if (state.lyrics?.synced == true) "Pause" else "Resume") { onTogglePause() }
        Spacer(Modifier.weight(1f))
        MiniButton("A−") { onFontScale(-0.08f) }
        MiniButton("A+") { onFontScale(0.08f) }
    }
}

@Composable
private fun BottomBar(
    state: UiState,
    onScan: () -> Unit,
    onCancelScan: () -> Unit,
    onAuto: (Boolean) -> Unit,
    onRomanize: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        PillToggle(
            label = "Auto",
            checked = state.autoDetect,
            onChange = onAuto,
        )

        ScanButton(
            busy = state.isBusy,
            progress = state.progress,
            onClick = { if (state.isBusy) onCancelScan() else onScan() },
        )

        PillToggle(
            label = "Romanize",
            checked = state.romanize,
            onChange = onRomanize,
        )
    }
}
