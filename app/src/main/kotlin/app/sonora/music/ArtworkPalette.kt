package app.sonora.music

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlin.math.sqrt

/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord),
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/theme/ArtworkPalette.kt
 * Licensed under GPL-3.0. Modified for Sonora: reduced to the seed colours
 * (dominant, vibrant, bottom edge) and the saturation adaptation.
 */

/**
 * The raw artwork colours: what the cover is mostly made of, its brightest
 * note, and what its bottom edge averages out to.
 */
data class ArtworkSeed(
    val dominant: Color,
    val vibrant: Color,
    val edge: Color,
)

private const val SWATCH_COUNT = 24

/** How much of the artwork's height the edge colour is read from. */
private const val EDGE_BAND = 0.18f

/**
 * Reads [bitmap] into an [ArtworkSeed], or null when it holds no pixels.
 *
 * The dominant colour comes from the unfiltered swatches: Palette's default
 * filter throws away near-black and near-white, which is the wrong answer to
 * "what colour is this mostly made of?" The accent comes from the filtered set
 * when it has anything in it, scored by saturation against the square root of
 * population so a cover that is mostly black sky still accents in colour.
 */
fun artworkSeedOf(bitmap: Bitmap): ArtworkSeed? {
    val all = Palette.from(bitmap)
        .maximumColorCount(SWATCH_COUNT)
        .clearFilters()
        .generate()
        .swatches
    if (all.isEmpty()) return null
    val accentCandidates = Palette.from(bitmap)
        .maximumColorCount(SWATCH_COUNT)
        .generate()
        .swatches
        .ifEmpty { all }
    val dominant = all.maxBy { swatch -> swatch.population }
    val vibrant = accentCandidates.maxBy { swatch ->
        val hsl = FloatArray(3).also { ColorUtils.colorToHSL(swatch.rgb, it) }
        hsl[1] * sqrt(swatch.population.toFloat())
    }
    return ArtworkSeed(
        dominant = Color(dominant.rgb),
        vibrant = Color(vibrant.rgb),
        edge = bitmap.bottomEdgeColor(),
    )
}

/** The mean of the artwork's bottom band: what a wide blur leaves at that edge. */
private fun Bitmap.bottomEdgeColor(): Color {
    val band = (height * EDGE_BAND).toInt().coerceIn(1, height)
    val pixels = IntArray(width * band)
    getPixels(pixels, 0, width, 0, height - band, width, band)
    var red = 0L
    var green = 0L
    var blue = 0L
    for (pixel in pixels) {
        red += (pixel shr 16) and 0xFF
        green += (pixel shr 8) and 0xFF
        blue += pixel and 0xFF
    }
    val count = pixels.size.coerceAtLeast(1)
    return Color(
        red = (red / count).toInt(),
        green = (green / count).toInt(),
        blue = (blue / count).toInt(),
    )
}

/**
 * Keeps neutral artwork neutral instead of inventing a hue for it.
 *
 * HSL represents grey with hue zero, so raising a grey to a saturation floor
 * manufactures red, which turns maroon once lightness drops. A tiny real amount
 * of colour is kept as-is; an unmistakably chromatic swatch is clamped into
 * [minimum]..[maximum] so controls stay legible.
 */
internal fun adaptedArtworkSaturation(source: Float, minimum: Float, maximum: Float): Float {
    val saturation = source.coerceIn(0f, 1f)
    return if (saturation < CHROMATIC_SATURATION_THRESHOLD) {
        saturation
    } else {
        saturation.coerceIn(minimum, maximum)
    }
}

/** Below this, boosting saturation makes quantisation noise visible as a tint. */
private const val CHROMATIC_SATURATION_THRESHOLD = 0.12f

/** Applies a saturation/lightness adaptation in HSL and returns the resulting colour. */
internal fun Color.withHsl(
    saturation: (Float) -> Float = { it },
    lightness: (Float) -> Float = { it },
): Color {
    val hsl = toHsl()
    return hslToColor(
        hue = hsl[0],
        saturation = saturation(hsl[1]).coerceIn(0f, 1f),
        lightness = lightness(hsl[2]).coerceIn(0f, 1f),
    )
}

/** [hue] in degrees, then saturation and lightness from 0 to 1. */
internal fun Color.toHsl(): FloatArray {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val lightness = (max + min) / 2f
    if (max == min) return floatArrayOf(0f, 0f, lightness)
    val delta = max - min
    val saturation = if (lightness > 0.5f) delta / (2f - max - min) else delta / (max + min)
    val hue = when (max) {
        red -> 60f * (((green - blue) / delta) % 6f)
        green -> 60f * (((blue - red) / delta) + 2f)
        else -> 60f * (((red - green) / delta) + 4f)
    }
    return floatArrayOf(if (hue < 0f) hue + 360f else hue, saturation, lightness)
}

internal fun hslToColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    if (s == 0f) return Color(l, l, l)
    val chroma = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = chroma * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val (r, g, b) = when {
        h < 60f -> Triple(chroma, x, 0f)
        h < 120f -> Triple(x, chroma, 0f)
        h < 180f -> Triple(0f, chroma, x)
        h < 240f -> Triple(0f, x, chroma)
        h < 300f -> Triple(x, 0f, chroma)
        else -> Triple(chroma, 0f, x)
    }
    val m = l - chroma / 2f
    return Color(
        red = (r + m).coerceIn(0f, 1f),
        green = (g + m).coerceIn(0f, 1f),
        blue = (b + m).coerceIn(0f, 1f),
    )
}
