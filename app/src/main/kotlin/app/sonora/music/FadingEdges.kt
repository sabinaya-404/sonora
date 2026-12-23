package app.sonora.music

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp

/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord),
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/graphics/FadingEdges.kt
 * and .../FadeCurve.kt. Licensed under GPL-3.0. Modified for Sonora: the fade
 * runs top and bottom instead of start and end.
 */

/**
 * Smootherstep, `6t⁵ − 15t⁴ + 10t³`, for a fade across `t` in 0..1.
 *
 * Its slope and curvature are both zero at either end, so the fade eases in
 * from nothing and settles into nothing: no line marks where it starts or
 * finishes, unlike a straight ramp whose corners the eye picks out as edges.
 */
internal fun smootherStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * x * (x * (x * 6f - 15f) + 10f)
}

/** Enough stops that the curve neither bands nor shows as facets over a tall fade. */
internal const val FADE_CURVE_STOPS = 16

private val NoFade = { 0f }

/**
 * Fades what is drawn here out toward its top and bottom edges, each over
 * [height] along [smootherStep].
 *
 * [top] and [bottom] are how much of each fade is on, from 0 to 1, read as it
 * draws. It draws into an offscreen layer and erases from that, so it belongs
 * on the content that fades, never on a surface the content sits over.
 */
internal fun Modifier.fadingVerticalEdges(
    height: Dp,
    top: () -> Float = NoFade,
    bottom: () -> Float = NoFade,
): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val fade = height.toPx().coerceAtMost(size.height / 2f)
        val stops = Array(FADE_CURVE_STOPS + 1) { index ->
            val t = index / FADE_CURVE_STOPS.toFloat()
            t to Color.Black.copy(alpha = 1f - smootherStep(t))
        }
        val topBrush = Brush.verticalGradient(*stops, startY = 0f, endY = fade)
        val bottomBrush = Brush.verticalGradient(*stops, startY = size.height, endY = size.height - fade)
        onDrawWithContent {
            drawContent()
            val topAlpha = top().coerceIn(0f, 1f)
            if (topAlpha > 0f) {
                drawRect(
                    brush = topBrush,
                    topLeft = Offset.Zero,
                    size = Size(size.width, fade),
                    alpha = topAlpha,
                    blendMode = BlendMode.DstOut,
                )
            }
            val bottomAlpha = bottom().coerceIn(0f, 1f)
            if (bottomAlpha > 0f) {
                drawRect(
                    brush = bottomBrush,
                    topLeft = Offset(0f, size.height - fade),
                    size = Size(size.width, fade),
                    alpha = bottomAlpha,
                    blendMode = BlendMode.DstOut,
                )
            }
        }
    }
