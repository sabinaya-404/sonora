package app.sonora.music

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord),
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/player/ArtworkMeshBackdrop.kt
 * Licensed under GPL-3.0. Modified for Sonora: Android-only pixel access, no
 * AutoMix ambient layers, and a simpler cache keyed by artwork URI.
 */

/**
 * The artwork's own colours, reduced to a tiny mesh, for the player backdrop.
 *
 * No quantiser: the sleeve is averaged into a [MESH_GRID] square of means, the
 * row against the seam is kept literal, and the rows below are flipped and
 * rotated sideways. What the backdrop holds is the cover's own colours in
 * roughly the cover's own proportions, with each cell's neighbours intact but
 * not lined up column-for-column with the artwork above it.
 *
 * Held as a small bitmap because that is what the hardware wants: one
 * [DrawScope.drawImage] with bilinear filtering interpolates the mesh in the
 * sampler, instead of dozens of full-screen radial gradients.
 */
@Immutable
class ArtworkMesh internal constructor(internal val image: ImageBitmap)

/**
 * The mesh for [artworkUri], or null until one has been read. Decoded at
 * thumbnail size through Coil and computed off the main thread, then cached by
 * URL: the artwork at a URL cannot change, so reading it twice buys nothing.
 */
@Composable
fun rememberArtworkMesh(
    artworkUri: String?,
    seedBitmap: Bitmap? = null,
): ArtworkMesh? {
    val context = LocalContext.current
    var mesh by remember(artworkUri) { mutableStateOf(artworkUri?.let(meshCache::get)) }
    LaunchedEffect(artworkUri, seedBitmap) {
        if (mesh != null) return@LaunchedEffect
        val bitmap = seedBitmap ?: artworkUri?.let { uri -> loadArtworkBitmap(context, uri) }
            ?: return@LaunchedEffect
        val found = withContext(Dispatchers.Default) {
            meshOf(bitmap, artworkUri?.hashCode() ?: 0)
        }
        if (found != null && artworkUri != null) meshCache[artworkUri] = found
        mesh = found
    }
    return mesh
}

private suspend fun loadArtworkBitmap(context: Context, artworkUri: String): Bitmap? = try {
    val request = ImageRequest.Builder(context)
        .data(if (artworkUri.startsWith("http")) upscaleArtworkUrl(artworkUri) else artworkUri)
        .size(MESH_PX)
        .allowHardware(false)
        .build()
    Coil.imageLoader(context).execute(request).drawable?.toBitmap()
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    null
}

/**
 * The player backdrop: [mesh] hung from where the artwork stops ([seam]) and
 * stretched over everything below it. Above the seam the mesh's first row is
 * held, so the colour under the artwork is the colour the artwork ended on and
 * there is no join to hide.
 *
 * One bilinear draw of a 32-texel texture and no `RenderEffect`: the softness
 * is baked into the texture when it is read (see [MESH_BLUR_RADIUS]), so
 * nothing is re-blurred as the player moves.
 */
@Composable
fun ArtworkMeshBackdrop(
    mesh: ArtworkMesh?,
    seam: () -> Dp,
    modifier: Modifier = Modifier,
    fallback: Color = FallbackBackdrop,
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(fallback),
    ) {
        val seamY = seam().toPx().coerceIn(0f, size.height)
        mesh?.let { drawMesh(it, seamY) }
        // Enough scrim to keep white text off a bright sleeve, and no more.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.06f),
                    Color.Black.copy(alpha = 0.30f),
                ),
            ),
        )
    }
}

/**
 * Paints [mesh] over the whole surface: the grid from [seamY] down, and its
 * first row held from there up. Two draws of one small texture, both stretched
 * by the sampler.
 */
private fun DrawScope.drawMesh(mesh: ArtworkMesh, seamY: Float, alpha: Float = 1f) {
    if (alpha <= 0.001f) return
    val image = mesh.image
    val width = size.width.roundToInt()

    if (seamY > 0.5f) {
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, 1),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(width, seamY.roundToInt()),
            alpha = alpha,
            filterQuality = FilterQuality.Low,
        )
    }

    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(0, seamY.roundToInt()),
        dstSize = IntSize(width, (size.height - seamY).roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Low,
    )
}

/** Drawn only until an artwork has been read. */
private val FallbackBackdrop = Color(0xFF121212)

/**
 * A session's worth of covers, at four kilobytes of texture each. Accessed from
 * composition and from [rememberArtworkMesh]'s effect, both on the main thread.
 */
private val meshCache = object : LinkedHashMap<String, ArtworkMesh>(0, 0.75f, true) {
    override fun removeEldestEntry(eldest: Map.Entry<String, ArtworkMesh>) = size > MESH_CACHE_ENTRIES
}

private const val MESH_CACHE_ENTRIES = 64

/** Whole multiple of [MESH_GRID], so every cell is an equal number of source pixels. */
private const val MESH_PX = 120

/** Coarse deliberately: enough that a cover's layout survives, few enough that nothing recognisable does. */
private const val MESH_GRID = 6

/** Interpolated on the CPU before the GPU stretches it, so cell boundaries don't crease. */
private const val MESH_TEX = 32

/** Blur baked into the texture rather than left to a full-screen `RenderEffect`. */
private const val MESH_BLUR_RADIUS = 1
private const val MESH_BLUR_PASSES = 3

/** Bounds the work per frame however large the source is. */
private const val MESH_SAMPLE = 128

/**
 * Averages [source] into the mesh texture, flipped top to bottom and rotated
 * sideways below the seam row. Row 0 is the sleeve's own bottom edge.
 *
 * A mean per cell, not a quantised swatch: what should sit under the artwork is
 * what a blur of the artwork would leave there, and a blur has no opinion about
 * which colour in the frame was the interesting one.
 */
private fun meshOf(source: Bitmap, seed: Int): ArtworkMesh? {
    val width = source.width
    val height = source.height
    if (width < 1 || height < 1) return null

    val cols = MESH_GRID.coerceAtMost(width)
    val rows = MESH_GRID.coerceAtMost(height)
    val rowStep = (height / MESH_SAMPLE).coerceAtLeast(1)
    val colStep = (width / MESH_SAMPLE).coerceAtLeast(1)

    val cells = rows * cols
    val red = LongArray(cells)
    val green = LongArray(cells)
    val blue = LongArray(cells)
    val count = IntArray(cells)

    val line = IntArray(width)
    var y = 0
    while (y < height) {
        source.getPixels(line, 0, width, 0, y, width, 1)
        val rowBase = ((height - 1 - y) * rows / height) * cols
        var x = 0
        while (x < width) {
            val cell = rowBase + x * cols / width
            val pixel = line[x]
            red[cell] += (pixel shr 16) and 0xFF
            green[cell] += (pixel shr 8) and 0xFF
            blue[cell] += pixel and 0xFF
            count[cell]++
            x += colStep
        }
        y += rowStep
    }

    val grid = IntArray(cells) { cell ->
        val n = count[cell].coerceAtLeast(1)
        argb((red[cell] / n).toInt(), (green[cell] / n).toInt(), (blue[cell] / n).toInt()).lifted()
    }
    val texels = grid.rotatedBelowSeam(cols, rows, seed).resampled(cols, rows, MESH_TEX)
    val scratch = IntArray(texels.size)
    repeat(MESH_BLUR_PASSES) {
        boxBlurPass(texels, scratch, MESH_TEX, MESH_TEX, MESH_BLUR_RADIUS, horizontal = true)
        boxBlurPass(scratch, texels, MESH_TEX, MESH_TEX, MESH_BLUR_RADIUS, horizontal = false)
    }
    return ArtworkMesh(Bitmap.createBitmap(texels, MESH_TEX, MESH_TEX, Bitmap.Config.ARGB_8888).asImageBitmap())
}

/**
 * Every row but row 0 - the seam row stays literal - rotated sideways by a
 * seeded amount and mirrored half the time.
 *
 * A pure flip reads as a mirror on any cover with real layout: a face or logo
 * reappears upside down in the same columns it left off in. A cyclic shift keeps
 * every cell's original neighbours (so the mesh's gradients survive), while
 * moving where on screen they sit. Seeded so the same artwork lands in the same
 * arrangement each time it is read.
 */
private fun IntArray.rotatedBelowSeam(cols: Int, rows: Int, seed: Int): IntArray {
    if (rows <= 1) return this
    val random = Random(seed)
    val mirror = random.nextBoolean()
    val shift = random.nextInt(cols)
    val out = copyOf()
    for (row in 1 until rows) {
        val base = row * cols
        for (x in 0 until cols) {
            val src = if (mirror) cols - 1 - x else x
            out[base + x] = this[base + (src + shift) % cols]
        }
    }
    return out
}

/** Resamples a [cols] x [rows] grid of control points up to a [size] x [size] texture. */
private fun IntArray.resampled(cols: Int, rows: Int, size: Int): IntArray {
    val out = IntArray(size * size)
    for (ty in 0 until size) {
        val fy = (ty + 0.5f) / size * rows - 0.5f
        val y0 = floor(fy).toInt().coerceIn(0, rows - 1)
        val y1 = (y0 + 1).coerceAtMost(rows - 1)
        val wy = smoothstep(fy - y0)
        for (tx in 0 until size) {
            val fx = (tx + 0.5f) / size * cols - 0.5f
            val x0 = floor(fx).toInt().coerceIn(0, cols - 1)
            val x1 = (x0 + 1).coerceAtMost(cols - 1)
            val wx = smoothstep(fx - x0)
            val top = lerpArgb(this[y0 * cols + x0], this[y0 * cols + x1], wx)
            val bottom = lerpArgb(this[y1 * cols + x0], this[y1 * cols + x1], wx)
            out[ty * size + tx] = lerpArgb(top, bottom, wy)
        }
    }
    return out
}

/** Flat at both ends, so no cell boundary shows up as a crease once magnified. */
private fun smoothstep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

private fun lerpArgb(from: Int, to: Int, t: Float): Int {
    if (t <= 0f) return from
    if (t >= 1f) return to
    fun channel(shift: Int): Int {
        val a = (from shr shift) and 0xFF
        val b = (to shr shift) and 0xFF
        return (a + ((b - a) * t)).roundToInt().coerceIn(0, 255)
    }
    return argb(channel(16), channel(8), channel(0))
}

private fun argb(red: Int, green: Int, blue: Int): Int =
    (0xFF shl 24) or (red shl 16) or (green shl 8) or blue

/**
 * The one liberty taken with the artwork's colours: saturation is nudged back
 * to roughly what block averaging took, and lightness is only floored off pure
 * black. Neither touches the proportions.
 */
private fun Int.lifted(): Int {
    val hsl = FloatArray(3).also { ColorUtils.colorToHSL(this, it) }
    hsl[1] = (hsl[1] * MESH_VIBRANCE).coerceAtMost(1f)
    hsl[2] = hsl[2].coerceAtLeast(MESH_FLOOR)
    return ColorUtils.HSLToColor(hsl)
}

private const val MESH_VIBRANCE = 1.12f
private const val MESH_FLOOR = 0.045f

private fun boxBlurPass(
    source: IntArray,
    target: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    horizontal: Boolean,
) {
    val major = if (horizontal) width else height
    val minor = if (horizontal) height else width
    val window = radius * 2 + 1
    repeat(minor) { fixed ->
        var red = 0
        var green = 0
        var blue = 0
        fun pixel(at: Int): Int {
            val position = at.coerceIn(0, major - 1)
            return if (horizontal) source[fixed * width + position]
            else source[position * width + fixed]
        }
        for (offset in -radius..radius) {
            val color = pixel(offset)
            red += color shr 16 and 0xFF
            green += color shr 8 and 0xFF
            blue += color and 0xFF
        }
        repeat(major) { moving ->
            val index = if (horizontal) fixed * width + moving else moving * width + fixed
            target[index] = argb(
                (red + window / 2) / window,
                (green + window / 2) / window,
                (blue + window / 2) / window,
            )
            val leaving = pixel(moving - radius)
            val entering = pixel(moving + radius + 1)
            red += (entering shr 16 and 0xFF) - (leaving shr 16 and 0xFF)
            green += (entering shr 8 and 0xFF) - (leaving shr 8 and 0xFF)
            blue += (entering and 0xFF) - (leaving and 0xFF)
        }
    }
}
