package io.github.khaerldev.lyricradar.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.khaerldev.lyricradar.ui.theme.Ink
import io.github.khaerldev.lyricradar.ui.theme.LocalAccent
import io.github.khaerldev.lyricradar.ui.theme.onAccent

/**
 * The one full-round control in the app: a physical-feeling scan button.
 * Movement only happens while it is actually listening - no idle breathing.
 */
@Composable
fun ScanButton(
    busy: Boolean,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current

    val transition = rememberInfiniteTransition(label = "scan")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(760, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wave",
    )

    Box(
        modifier = modifier
            .size(84.dp)
            .semantics { contentDescription = if (busy) "Stop listening" else "Scan for a song" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val inset = stroke / 2
            drawCircle(
                color = accent.copy(alpha = if (busy) 0.18f else 0.10f),
                radius = size.minDimension / 2 - inset,
                style = Stroke(width = stroke),
            )
            if (busy) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0.02f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(66.dp)
                .background(accent, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(24.dp)) {
                val barWidth = size.width / 7f
                val heights = if (busy) {
                    floatArrayOf(0.32f, 0.68f, 1f, 0.55f, 0.8f)
                } else {
                    floatArrayOf(0.38f, 0.7f, 1f, 0.7f, 0.38f)
                }
                heights.forEachIndexed { index, base ->
                    val factor = if (busy) 0.55f + 0.45f * wave else 1f
                    val height = size.height * base * factor
                    drawRoundRect(
                        color = onAccent(accent).copy(alpha = if (index == 2) 1f else 0.72f),
                        topLeft = Offset(barWidth * (index * 1.45f), (size.height - height) / 2),
                        size = Size(barWidth, height),
                        cornerRadius = CornerRadius(barWidth / 2),
                    )
                }
            }
        }
    }
}
