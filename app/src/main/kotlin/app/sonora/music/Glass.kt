/*
 * Glass surface styling for floating chrome. Uses translucent fills and
 * highlights (no live backdrop capture) so it stays stable across devices.
 * Frosted = denser/softer; Liquid = clearer with a stronger specular edge.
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
    val edge = Color.White.copy(alpha = 0.14f)
    if (mode == GlassMode.OFF) {
        return this.background(fallbackColor, shape).border(0.5.dp, edge, shape)
    }
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val tint = if (light) Color(0xFFF7F7F8) else Color(0xFF141416)
    val fillAlpha = when (mode) {
        GlassMode.FROSTED -> if (light) 0.72f else 0.62f
        GlassMode.LIQUID -> if (light) 0.42f else 0.34f
        GlassMode.OFF -> 1f
    }
    val highlight = when (mode) {
        GlassMode.LIQUID -> if (light) 0.55f else 0.28f
        GlassMode.FROSTED -> if (light) 0.28f else 0.14f
        GlassMode.OFF -> 0f
    }
    return this
        .clip(shape)
        .background(tint.copy(alpha = fillAlpha), shape)
        .drawBehind {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = highlight),
                        Color.White.copy(alpha = highlight * 0.12f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.9f,
                ),
            )
            drawLine(
                color = Color.White.copy(alpha = if (mode == GlassMode.LIQUID) 0.35f else 0.18f),
                start = Offset(size.width * 0.08f, 1f),
                end = Offset(size.width * 0.92f, 1f),
                strokeWidth = 1f,
            )
        }
        .border(0.5.dp, Color.White.copy(alpha = if (light) 0.28f else 0.16f), shape)
}
