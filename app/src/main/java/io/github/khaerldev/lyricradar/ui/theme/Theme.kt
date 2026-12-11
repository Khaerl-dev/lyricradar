package io.github.khaerldev.lyricradar.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Neutral ink surfaces. Deliberately not pure black and not tinted - the accent
 * is the only colour in the interface.
 */
object Ink {
    val Background = Color(0xFF0B0C0E)
    val Surface = Color(0xFF14161A)
    val SurfaceRaised = Color(0xFF1B1E24)
    val Hairline = Color(0x14FFFFFF)
    val HairlineStrong = Color(0x24FFFFFF)
    val TextPrimary = Color(0xFFF2F3F5)
    val TextSecondary = Color(0xFF9BA1AA)
    val TextTertiary = Color(0xFF5D636E)
    val Error = Color(0xFFE4695E)
    val Warning = Color(0xFFD9A441)
}

/** Warm amber: a physical, analogue signal colour rather than neon mint. */
val DefaultAccent = Color(0xFFE0A046)

val LocalAccent = staticCompositionLocalOf { DefaultAccent }
val LocalAccentTint = staticCompositionLocalOf { Color(0x1FE0A046) }

/** Clamp any colour so it stays legible as a signal colour on the ink surfaces. */
fun readableAccent(color: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    val saturation = hsv[1].coerceIn(0.18f, 0.92f)
    val value = hsv[2].coerceIn(0.62f, 0.98f)
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], saturation, value)))
}

fun onAccent(color: Color): Color =
    if (color.luminance() > 0.55f) Color(0xFF121316) else Color(0xFFF7F7F8)

/** 12 % accent mixed into the surface colour (no alpha stacking). */
fun accentTint(color: Color, amount: Float = 0.14f): Color =
    lerp(Ink.Surface, color, amount)

private fun schemeFor(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = onAccent(accent),
    secondary = accent,
    onSecondary = onAccent(accent),
    background = Ink.Background,
    onBackground = Ink.TextPrimary,
    surface = Ink.Surface,
    onSurface = Ink.TextPrimary,
    surfaceVariant = Ink.SurfaceRaised,
    onSurfaceVariant = Ink.TextSecondary,
    outline = Ink.HairlineStrong,
    outlineVariant = Ink.Hairline,
    error = Ink.Error,
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun LyricRadarTheme(
    accent: Color = DefaultAccent,
    content: @Composable () -> Unit,
) {
    val animatedAccent by animateColorAsState(
        targetValue = readableAccent(accent),
        animationSpec = tween(durationMillis = 280),
        label = "accent",
    )
    val colorScheme = remember(animatedAccent) { schemeFor(animatedAccent) }

    CompositionLocalProvider(
        LocalAccent provides animatedAccent,
        LocalAccentTint provides accentTint(animatedAccent),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
