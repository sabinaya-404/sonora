/*
 * Glass surface glue over the vendored Kyant0/backdrop engine (Apache-2.0).
 * Draws a blurred/lensed sample of the content behind the surface. Frosted
 * uses blur only; Liquid adds lens refraction on API 33+.
 */
package app.sonora.music

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.sonora.music.backdrop.Backdrop
import app.sonora.music.backdrop.backdrops.LayerBackdrop
import app.sonora.music.backdrop.backdrops.emptyBackdrop
import app.sonora.music.backdrop.drawBackdrop
import app.sonora.music.backdrop.effects.blur
import app.sonora.music.backdrop.effects.colorControls
import app.sonora.music.backdrop.effects.lens
import app.sonora.music.backdrop.highlight.Highlight
import app.sonora.music.backdrop.shadow.Shadow
import app.sonora.music.playback.GlassMode

val LocalGlassMode = staticCompositionLocalOf { GlassMode.OFF }
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop> { emptyBackdrop() }

private const val FROST_BLUR_DP = 16f
private const val FROST_SCALE = 0.25f
private const val LIQUID_BLUR_DP = 8f
private const val LIQUID_SCALE = 0.33f
private const val LENS_HEIGHT_DP = 24f
private const val LENS_AMOUNT_DP = 24f

fun glassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
    sdkInt >= Build.VERSION_CODES.S

@Composable
fun Modifier.sonoraGlass(
    shape: CornerBasedShape,
    fallbackColor: Color,
): Modifier {
    val mode = LocalGlassMode.current
    if (mode == GlassMode.OFF || !glassSupported()) {
        return background(fallbackColor, shape).border(0.5.dp, Color.White.copy(alpha = 0.10f), shape)
    }
    val backdrop = LocalAppBackdrop.current
    val density = LocalDensity.current
    val liquid = mode == GlassMode.LIQUID
    val blurRadius = with(density) { (if (liquid) LIQUID_BLUR_DP else FROST_BLUR_DP).dp.toPx() }
    val scale = if (liquid) LIQUID_SCALE else FROST_SCALE
    val lensHeight = with(density) { LENS_HEIGHT_DP.dp.toPx() } * scale
    val lensAmount = with(density) { LENS_AMOUNT_DP.dp.toPx() } * scale
    val tint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color(0xFFFAFAFA) else Color(0xFF121212)
    val tintAlpha = if (liquid) 0.40f else 0.55f

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(saturation = 1.5f)
            blur(blurRadius * scale)
            if (liquid && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                lens(
                    refractionHeight = lensHeight,
                    refractionAmount = lensAmount,
                    depthEffect = true,
                    chromaticAberration = true,
                )
            }
        },
        highlight = { Highlight.Default },
        shadow = { Shadow.Default },
        onDrawSurface = { drawRect(color = tint.copy(alpha = tintAlpha), size = size) },
        backdropScale = scale,
    )
}
