/*
 * Glass surface styling for floating chrome. Static (no live backdrop capture)
 * to stay stable on this device. Frosted = dense soft material; Liquid = clearer
 * with a stronger specular rim/highlight.
 */
package app.sonora.music

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import app.sonora.music.playback.GlassMode

val LocalGlassMode = staticCompositionLocalOf { GlassMode.OFF }

@Composable
fun Modifier.sonoraGlass(
    shape: CornerBasedShape,
    fallbackColor: Color,
): Modifier {
    val mode = LocalGlassMode.current
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    if (mode == GlassMode.OFF) {
        return this
            .clip(shape)
            .background(fallbackColor, shape)
            .border(0.5.dp, if (light) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f), shape)
    }

    val liquid = mode == GlassMode.LIQUID
    // Neutral Apple-like base: dark graphite / light porcelain.
    val base = if (light) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)
    val fillAlpha = when {
        liquid && light -> 0.52f
        liquid -> 0.38f
        !liquid && light -> 0.82f
        else -> 0.76f
    }
    val topSheen = when {
        liquid && light -> 0.70f
        liquid -> 0.22f
        !liquid && light -> 0.40f
        else -> 0.10f
    }
    val rim = when {
        liquid && light -> 0.55f
        liquid -> 0.30f
        !liquid && light -> 0.35f
        else -> 0.14f
    }
    val border = if (light) Color.White.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.18f)

    return this
        .clip(shape)
        .background(base.copy(alpha = fillAlpha), shape)
        .drawBehind {
            // Soft top sheen (specular), fades down.
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = topSheen),
                    0.18f to Color.White.copy(alpha = topSheen * 0.18f),
                    0.55f to Color.Transparent,
                    1f to Color.Black.copy(alpha = if (light) 0.04f else 0.12f),
                ),
            )
            // Top edge catch-light.
            drawLine(
                color = Color.White.copy(alpha = rim),
                start = Offset(size.width * 0.06f, 1f),
                end = Offset(size.width * 0.94f, 1f),
                strokeWidth = 1.5f,
            )
        }
        .border(0.5.dp, border, shape)
}
