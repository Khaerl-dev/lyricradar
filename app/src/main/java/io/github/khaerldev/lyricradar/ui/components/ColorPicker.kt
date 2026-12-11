package io.github.khaerldev.lyricradar.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.khaerldev.lyricradar.ui.theme.Ink
import io.github.khaerldev.lyricradar.ui.theme.LocalAccent
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Hue ring + saturation/value square, with a HEX field. No external library:
 * everything is drawn on a Canvas and hit-tested from the pointer position.
 */
@Composable
fun AccentColorPicker(
    color: Color,
    onColorChange: (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    var hsv by remember { mutableStateOf(colorToHsv(color)) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(color) {
        if (!colorsClose(hsvToColor(hsv), color)) hsv = colorToHsv(color)
    }

    fun emit(next: FloatArray) {
        hsv = next
        onColorChange(hsvToColor(next))
    }

    fun handle(position: Offset) {
        val width = canvasSize.width.toFloat()
        val height = canvasSize.height.toFloat()
        if (width <= 0f || height <= 0f) return

        val center = Offset(width / 2f, height / 2f)
        val outer = min(width, height) / 2f - 2f
        val ringStroke = 20f
        val ringRadius = outer - ringStroke / 2f
        val side = (outer - ringStroke - 10f) * 1.38f
        val half = side / 2f
        val squareLeft = center.x - half
        val squareTop = center.y - half

        val dx = position.x - center.x
        val dy = position.y - center.y
        val distance = hypot(dx, dy)

        when {
            distance >= ringRadius - ringStroke -> {
                var angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
                if (angle < 0f) angle += 360f
                emit(floatArrayOf(angle, hsv[1], hsv[2]))
            }

            position.x in squareLeft..(squareLeft + side) &&
                position.y in squareTop..(squareTop + side) -> {
                val saturation = ((position.x - squareLeft) / side).coerceIn(0f, 1f)
                val value = (1f - (position.y - squareTop) / side).coerceIn(0f, 1f)
                emit(floatArrayOf(hsv[0], saturation, value))
            }
        }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(
            modifier = Modifier
                .size(196.dp)
                .onSizeChanged { canvasSize = it }
                .pointerInput(canvasSize) {
                    detectTapGestures { handle(it) }
                }
                .pointerInput(canvasSize) {
                    detectDragGestures { change, _ -> handle(change.position) }
                },
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outer = min(size.width, size.height) / 2f - 2f
            val ringStroke = 20f
            val ringRadius = outer - ringStroke / 2f
            val hue = hsv[0]
            val saturation = hsv[1]
            val value = hsv[2]

            // Hue ring.
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(
                        Color.Red, Color.Yellow, Color.Green,
                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red,
                    )
                ),
                radius = ringRadius,
                style = Stroke(width = ringStroke),
            )

            // Saturation / value square.
            val side = (outer - ringStroke - 10f) * 1.38f
            val topLeft = Offset(center.x - side / 2f, center.y - side / 2f)
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.White, hsvToColor(floatArrayOf(hue, 1f, 1f)))
                ),
                topLeft = topLeft,
                size = Size(side, side),
            )
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                topLeft = topLeft,
                size = Size(side, side),
            )
            drawRect(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = topLeft,
                size = Size(side, side),
                style = Stroke(width = 1f),
            )

            // Knobs.
            val angleRad = Math.toRadians(hue.toDouble())
            drawCircle(
                color = Color.White,
                radius = 6f,
                center = Offset(
                    center.x + (cos(angleRad) * ringRadius).toFloat(),
                    center.y + (sin(angleRad) * ringRadius).toFloat(),
                ),
            )
            drawCircle(
                color = Color.White,
                radius = 7f,
                center = Offset(
                    topLeft.x + saturation * side,
                    topLeft.y + (1f - value) * side,
                ),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = 7f,
                center = Offset(
                    topLeft.x + saturation * side,
                    topLeft.y + (1f - value) * side,
                ),
                style = Stroke(width = 1.5f),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(color)
                    .border(1.dp, Ink.HairlineStrong, RoundedCornerShape(6.dp))
            )
            HexField(color = color, onColorChange = onColorChange)
        }
    }
}

@Composable
private fun HexField(color: Color, onColorChange: (Color) -> Unit) {
    val accent = LocalAccent.current
    var text by remember { mutableStateOf(colorToHex(color)) }

    LaunchedEffect(color) {
        val formatted = colorToHex(color)
        if (!text.equals(formatted, ignoreCase = true)) text = formatted
    }

    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val filtered = raw.uppercase()
                .filter { it.isDigit() || it in 'A'..'F' || it == '#' }
                .take(7)
            text = filtered
            if (filtered.length == 7 && filtered.startsWith("#")) {
                runCatching {
                    val rgb = filtered.substring(1).toInt(16)
                    onColorChange(Color(0xFF000000.toInt() or rgb))
                }
            }
        },
        singleLine = true,
        textStyle = TextStyle(color = Ink.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        cursorBrush = SolidColor(accent),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Ink.SurfaceRaised)
            .border(1.dp, Ink.Hairline, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

fun colorToHex(color: Color): String =
    "#%02X%02X%02X".format(
        (color.red * 255).toInt().coerceIn(0, 255),
        (color.green * 255).toInt().coerceIn(0, 255),
        (color.blue * 255).toInt().coerceIn(0, 255),
    )

private fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.argb(
            255,
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt(),
        ),
        hsv,
    )
    return hsv
}

private fun hsvToColor(hsv: FloatArray): Color {
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], hsv[1], hsv[2]))
    return Color(argb)
}

private fun colorsClose(a: Color, b: Color): Boolean =
    kotlin.math.abs(a.red - b.red) < 0.01f &&
        kotlin.math.abs(a.green - b.green) < 0.01f &&
        kotlin.math.abs(a.blue - b.blue) < 0.01f
