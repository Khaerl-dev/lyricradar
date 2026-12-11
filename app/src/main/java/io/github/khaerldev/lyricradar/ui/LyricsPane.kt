package io.github.khaerldev.lyricradar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.khaerldev.lyricradar.data.SecondaryMode
import io.github.khaerldev.lyricradar.engine.UiState
import io.github.khaerldev.lyricradar.model.LyricLine
import io.github.khaerldev.lyricradar.ui.theme.Ink
import io.github.khaerldev.lyricradar.ui.theme.LocalAccent

/** Sub-line colour: one warm yellow for both Original and Translate. */
private val SecondaryYellow = Color(0xFFFACC15)

/**
 * The lyric view.
 *
 *  - Half-viewport spacers above and below mean the first and last lines can sit
 *    dead centre too.
 *  - Every active-line change gets exactly one smooth centring animation.
 *  - Touching the list hands the camera to the user; tapping the active line or
 *    the floating pill glides back.
 *  - The active block scales up like Shazam's lyric view (draw-only transform,
 *    so the list never re-flows).
 */
@Composable
fun LyricsPane(
    state: UiState,
    fontScale: Float,
    modifier: Modifier = Modifier,
) {
    val lyrics = state.lyrics
    val lines = lyrics?.lines.orEmpty()

    if (lines.isEmpty()) {
        EmptyLyrics(state, modifier)
        return
    }

    val accent = LocalAccent.current
    val synced = lyrics?.synced == true
    val listState = rememberLazyListState()
    val measuredHeights = remember { mutableStateMapOf<Int, Int>() }
    var userScrolling by remember { mutableStateOf(false) }

    val isDragged by listState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(isDragged) {
        if (isDragged) userScrolling = true
    }

    LaunchedEffect(lyrics) {
        userScrolling = false
        measuredHeights.clear()
    }

    // Runs on every index change - no "already close enough" shortcut, which is
    // what made the camera move every other line.
    LaunchedEffect(state.activeIndex, userScrolling) {
        val index = state.activeIndex
        if (userScrolling || index < 0 || !synced) return@LaunchedEffect

        val info = listState.layoutInfo
        val viewport = info.viewportEndOffset - info.viewportStartOffset
        if (viewport <= 0) return@LaunchedEffect

        // +1 for the leading spacer item.
        val itemHeight = measuredHeights[index] ?: (viewport / 4)
        val targetOffset = -(viewport / 2 - itemHeight / 2)
        runCatching { listState.animateScrollToItem(index + 1, targetOffset) }

        // The cached height can be stale when a line newly wraps, so glide the
        // final pixels to the true middle using the row's real laid-out size.
        if (userScrolling) return@LaunchedEffect
        val info2 = listState.layoutInfo
        val item = info2.visibleItemsInfo.firstOrNull { it.index == index + 1 }
            ?: return@LaunchedEffect

        val drift = (item.offset - info2.viewportStartOffset) - ((viewport - item.size) / 2)
        if (kotlin.math.abs(drift) > 1) {
            runCatching {
                listState.animateScrollBy(
                    value = drift.toFloat(),
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 26.dp),
        ) {
            item(key = "pad-top") {
                Spacer(Modifier.fillParentMaxHeight(0.5f))
            }

            itemsIndexed(
                items = lines,
                key = { index, _ -> "line-$index" },
            ) { index, line ->
                val isActive = synced && index == state.activeIndex
                val isPast = synced && state.activeIndex in 0 until index

                val original = line.text
                val romanized = state.romanized.getOrNull(index)?.ifBlank { original } ?: original
                val main = if (state.romanize) romanized else original

                val secondary = when (state.secondaryMode) {
                    SecondaryMode.OFF -> null
                    SecondaryMode.ORIGINAL ->
                        if (state.romanize && romanized != original) original else null
                    SecondaryMode.TRANSLATE -> state.translated.getOrNull(index)
                        ?.takeIf { it.isNotBlank() && !it.equals(main, ignoreCase = true) }
                }

                val progress = when {
                    isActive -> lineProgress(line, state.positionSeconds)
                    isPast -> 1f
                    else -> 0f
                }

                LyricRow(
                    text = main,
                    secondary = secondary,
                    active = isActive,
                    past = isPast,
                    progress = progress,
                    fontScale = fontScale,
                    accent = accent,
                    onMeasured = { measuredHeights[index] = it },
                    onTap = if (isActive) ({ userScrolling = false }) else null,
                )
            }

            item(key = "pad-bottom") {
                Spacer(Modifier.fillParentMaxHeight(0.5f))
            }
        }

        AnimatedVisibility(
            visible = userScrolling && synced,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(Ink.Surface)
                    .border(1.dp, Ink.HairlineStrong, RoundedCornerShape(7.dp))
                    .clickable { userScrolling = false }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = "Back to current line",
                    color = Ink.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

private fun lineProgress(line: LyricLine, position: Double): Float {
    if (line.end <= line.start) return 0f
    return ((position - line.start) / (line.end - line.start)).toFloat().coerceIn(0f, 1f)
}

@Composable
private fun LyricRow(
    text: String,
    secondary: String?,
    active: Boolean,
    past: Boolean,
    progress: Float,
    fontScale: Float,
    accent: Color,
    onMeasured: (Int) -> Unit,
    onTap: (() -> Unit)?,
) {
    val fontSize = 24.sp * fontScale
    val lineHeight = 34.sp * fontScale
    val gapHeight = with(LocalDensity.current) { lineHeight.toDp() }

    // Shazam-style emphasis: draw-only scale, so the row keeps its layout height
    // and the list never jumps while the animation runs.
    val scale by animateFloatAsState(
        targetValue = if (active) 1.16f else 1f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "lyric-scale",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { onMeasured(it.height) }
            .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
            }
            .padding(vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (text.isBlank()) {
            Box(
                modifier = Modifier.height(gapHeight),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "♪",
                    color = if (active) accent.copy(alpha = 0.75f) else Ink.TextTertiary,
                    fontSize = 13.sp * fontScale,
                )
            }
        } else if (active) {
            SweepText(
                text = text,
                progress = progress,
                accent = accent,
                fontSize = fontSize,
                lineHeight = lineHeight,
            )
        } else {
            Text(
                text = text,
                color = if (past) Ink.TextTertiary else Ink.TextSecondary,
                fontSize = fontSize,
                lineHeight = lineHeight,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (secondary != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = secondary,
                color = if (active) SecondaryYellow else SecondaryYellow.copy(alpha = 0.28f),
                fontSize = 13.sp * fontScale,
                lineHeight = 17.sp * fontScale,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Karaoke sweep that never splits characters.
 *
 * The text stays one run - Arabic ligatures, Indic combining marks and emoji
 * survive - but it is drawn twice: a plain base layer and an accent layer
 * clipped to a path. The path fills one *visual line* at a time, left to right
 * (right to left for RTL). A plain gradient cannot do that, because one
 * gradient colours every wrapped line at the same moment.
 */
@Composable
private fun SweepText(
    text: String,
    progress: Float,
    accent: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val rtl = isRtl(text)

    Box {
        Text(
            text = text,
            color = Ink.TextPrimary,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout = it },
        )
        Text(
            text = text,
            color = accent,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.drawWithContent {
                val result = layout
                if (result == null) {
                    drawContent()
                    return@drawWithContent
                }
                clipPath(sweepPath(result, progress, rtl)) {
                    this@drawWithContent.drawContent()
                }
            },
        )
    }
}

/**
 * One filled rectangle per visual line, spending progress in reading order so
 * line 1 finishes before line 2 starts.
 */
private fun sweepPath(layout: TextLayoutResult, progress: Float, rtl: Boolean): Path {
    val path = Path()
    val chars = (0 until layout.lineCount).map { line ->
        (layout.getLineEnd(line, visibleEnd = true) - layout.getLineStart(line)).coerceAtLeast(1)
    }
    val total = chars.sum().coerceAtLeast(1)
    val consumed = progress.coerceIn(0f, 1f) * total

    var before = 0f
    for (line in 0 until layout.lineCount) {
        val fraction = ((consumed - before) / chars[line]).coerceIn(0f, 1f)
        if (fraction > 0f) {
            val left = layout.getLineLeft(line)
            val right = layout.getLineRight(line)
            val top = layout.getLineTop(line)
            val bottom = layout.getLineBottom(line)

            if (rtl) {
                path.addRect(Rect(right - fraction * (right - left), top, right, bottom))
            } else {
                path.addRect(Rect(left, top, left + fraction * (right - left), bottom))
            }
        }
        before += chars[line]
    }
    return path
}

/** True when the line is written right-to-left (Hebrew / Arabic / Urdu / Persian). */
private fun isRtl(text: String): Boolean {
    for (character in text) {
        when (character.code) {
            in 0x0590..0x05FF, // Hebrew
            in 0x0600..0x06FF, // Arabic
            in 0x0750..0x077F, // Arabic supplement
            in 0x08A0..0x08FF, // Arabic extended-A
            in 0xFB1D..0xFDFF, // presentation forms A
            in 0xFE70..0xFEFF, // presentation forms B
            -> return true
        }
    }
    return false
}

@Composable
private fun EmptyLyrics(state: UiState, modifier: Modifier = Modifier) {
    val title = when {
        state.song != null && state.phase.name == "LOADING" -> "Looking for lyrics…"
        state.song != null -> "No lyrics available"
        state.isBusy -> "Listening…"
        else -> "Start listening"
    }
    val hint = when {
        state.song != null && state.phase.name == "LOADING" -> "Searching LRCLIB"
        state.song != null -> "This song has no lyrics on LRCLIB"
        state.isBusy -> "Hold the phone near the music"
        else -> "Tap the button below and point the mic at the speakers"
    }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = 40.dp),
        ) {
            Text(
                text = "♪",
                color = Ink.TextTertiary,
                fontSize = 30.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                color = Ink.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = hint,
                color = Ink.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp,
            )
        }
    }
}
