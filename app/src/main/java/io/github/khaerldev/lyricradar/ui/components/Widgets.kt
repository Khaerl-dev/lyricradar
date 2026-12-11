package io.github.khaerldev.lyricradar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.khaerldev.lyricradar.data.ArtworkLoader
import io.github.khaerldev.lyricradar.ui.theme.Ink
import io.github.khaerldev.lyricradar.ui.theme.LocalAccent
import io.github.khaerldev.lyricradar.ui.theme.LocalAccentTint

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Ink.Surface)
            .border(1.dp, Ink.Hairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        content()
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        color = Ink.TextTertiary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.8.sp,
        modifier = modifier,
    )
}

@Composable
fun PillToggle(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    val tint = LocalAccentTint.current

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (checked) tint else Ink.Surface)
            .border(
                1.dp,
                if (checked) accent.copy(alpha = 0.35f) else Ink.Hairline,
                RoundedCornerShape(8.dp),
            )
            .clickable { onChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(
            text = label,
            color = if (checked) Ink.TextPrimary else Ink.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
        Box(
            modifier = Modifier
                .size(width = 26.dp, height = 15.dp)
                .clip(CircleShape)
                .background(if (checked) accent else Color.White.copy(alpha = 0.14f)),
        ) {
            Box(
                modifier = Modifier
                    .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 2.dp)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(if (checked) Color(0xFF101114) else Color.White.copy(alpha = 0.65f)),
            )
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Ink.Surface)
            .border(1.dp, Ink.Hairline, RoundedCornerShape(8.dp)),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Ink.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun StatusDot(active: Boolean, color: Color) {
    Box(
        Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(if (active) color else Ink.TextTertiary)
    )
}

@Composable
fun MiniButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text = label,
        color = Ink.TextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Ink.Surface)
            .border(1.dp, Ink.Hairline, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
fun RemoteCover(url: String?, size: Dp, modifier: Modifier = Modifier) {
    val image by produceState<ImageBitmap?>(initialValue = null, url) {
        value = ArtworkLoader.load(url, maxPx = 192)?.asImageBitmap()
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
            .background(Ink.SurfaceRaised)
            .border(1.dp, Ink.Hairline, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = image
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap,
                contentDescription = "Album cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        } else {
            Text("♪", color = Ink.TextTertiary, fontSize = 16.sp)
        }
    }
}

fun formatTime(seconds: Double): String {
    if (seconds.isNaN() || seconds <= 0) return "0:00"
    val total = seconds.toInt()
    return "%d:%02d".format(total / 60, total % 60)
}
