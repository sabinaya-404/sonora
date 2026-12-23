package app.sonora.music

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord),
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/icons/BitChordIcons.kt
 * Licensed under GPL-3.0. Modified for Sonora: the subset the expanded player
 * uses, plus transport and speaker glyphs drawn in the same family.
 */

/**
 * Thick-stroke, round-capped icons in one family. Drawn as vector strokes so
 * the 2.2px weight and round joins read as a single polished set at any size,
 * and rendered by Compose's vector painter (tinted with [androidx.compose.material3.Icon])
 * rather than by hand-rolled Canvas math.
 */
object SonoraVectorIcons {

    private const val STROKE = 2.2f
    private val stroke = SolidColor(Color.Black)

    /** Queue: stacked lines with bullet markers. */
    val Queue: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_queue", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(8f, 6f)
                lineTo(21f, 6f)
                moveTo(8f, 12f)
                lineTo(21f, 12f)
                moveTo(8f, 18f)
                lineTo(13f, 18f)
            }
            path(fill = stroke) {
                for (y in listOf(6f, 12f, 18f)) {
                    moveTo(4.35f, y)
                    arcToRelative(1.25f, 1.25f, 0f, true, true, -2.5f, 0f)
                    arcToRelative(1.25f, 1.25f, 0f, true, true, 2.5f, 0f)
                    close()
                }
            }
            // Infinity mark after the last line, as in the reference queue glyph.
            path(stroke = stroke, strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round) {
                moveTo(16.4f, 18.6f)
                curveTo(15.2f, 20.2f, 14.2f, 19.4f, 15f, 18f)
                curveTo(15.8f, 16.6f, 16.8f, 17.4f, 17.8f, 18f)
                curveTo(18.8f, 18.6f, 19.8f, 19.4f, 20.6f, 18f)
                curveTo(21.4f, 16.6f, 20.4f, 15.8f, 19.2f, 17.4f)
            }
        }.build()
    }

    /** Speech bubble with two quote marks. */
    val LyricsQuote: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_lyrics_quote", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = stroke, strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 3.5f)
                lineTo(18f, 3.5f)
                quadTo(21f, 3.5f, 21f, 6.5f)
                lineTo(21f, 15f)
                quadTo(21f, 18f, 18f, 18f)
                lineTo(10f, 18f)
                lineTo(6f, 21f)
                lineTo(6f, 18f)
                quadTo(3f, 18f, 3f, 15f)
                lineTo(3f, 6.5f)
                quadTo(3f, 3.5f, 6f, 3.5f)
                close()
            }
            path(fill = stroke) {
                for (x in listOf(7.6f, 12.8f)) {
                    moveTo(x, 8f)
                    lineTo(x + 3f, 8f)
                    lineTo(x + 3f, 11.1f)
                    quadTo(x + 3f, 13.2f, x + 0.5f, 13.7f)
                    lineTo(x + 0.5f, 12.3f)
                    quadTo(x + 1.7f, 12f, x + 1.7f, 11f)
                    lineTo(x, 11f)
                    close()
                }
            }
        }.build()
    }

    /** Audio output: broadcast arcs over an AirPlay triangle. */
    val AirPlay: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_airplay", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = stroke, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 8.6f)
                moveTo(9.4f, 11.2f)
                curveTo(8f, 9.9f, 8f, 7.9f, 9.4f, 6.6f)
                moveTo(14.6f, 11.2f)
                curveTo(16f, 9.9f, 16f, 7.9f, 14.6f, 6.6f)
                moveTo(6.9f, 13.7f)
                curveTo(4.2f, 11.4f, 4.2f, 6.4f, 6.9f, 4.1f)
                moveTo(17.1f, 13.7f)
                curveTo(19.8f, 11.4f, 19.8f, 6.4f, 17.1f, 4.1f)
            }
            path(fill = stroke) {
                moveTo(12f, 8.2f)
                arcToRelative(1.1f, 1.1f, 0f, true, true, 0f, 2.2f)
                arcToRelative(1.1f, 1.1f, 0f, true, true, 0f, -2.2f)
                close()
            }
            path(
                stroke = stroke, strokeLineWidth = 1.7f, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 14.6f)
                lineTo(18f, 21f)
                lineTo(6f, 21f)
                close()
            }
        }.build()
    }

    /** Beamed music note: solid heads, stroked stems and beam. */
    val MusicNote: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_music_note", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(fill = stroke) {
                moveTo(4.2f, 17.7f)
                arcToRelative(2.9f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 5.8f, 0f)
                arcToRelative(2.9f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, -5.8f, 0f)
                close()
                moveTo(14.2f, 15.9f)
                arcToRelative(2.9f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 5.8f, 0f)
                arcToRelative(2.9f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, -5.8f, 0f)
                close()
            }
            path(
                stroke = stroke,
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10f, 17.7f); lineTo(10f, 6.7f)
                moveTo(20f, 15.9f); lineTo(20f, 4.9f)
                moveTo(10f, 6.7f); lineTo(20f, 4.9f)
            }
        }.build()
    }

    /** Plain chevron: a disclosure hint, not a directional arrow. */
    val ChevronRight: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_chevron_right", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = stroke,
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.5f, 6.2f)
                lineTo(15.3f, 12f)
                lineTo(9.5f, 17.8f)
            }
        }.build()
    }

    val ChevronDown: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_chevron_down", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = stroke,
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 9.5f)
                lineTo(12f, 15.3f)
                lineTo(17.8f, 9.5f)
            }
        }.build()
    }

    /** Favorite star with softened tips; filled when set. */
    val Star: ImageVector by lazy { star("sn_star", filled = false) }

    val StarFilled: ImageVector by lazy { star("sn_star_filled", filled = true) }

    private fun star(name: String, filled: Boolean): ImageVector =
        ImageVector.Builder(
            name = name, defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = stroke,
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                fill = if (filled) stroke else null,
            ) {
                moveTo(12f, 3.86f)
                lineTo(14.33f, 9.66f)
                lineTo(20.56f, 10.08f)
                lineTo(15.77f, 14.08f)
                lineTo(17.29f, 20.14f)
                lineTo(12f, 16.82f)
                lineTo(6.71f, 20.14f)
                lineTo(8.23f, 14.08f)
                lineTo(3.44f, 10.08f)
                lineTo(9.67f, 9.66f)
                close()
            }
        }.build()

    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_play", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = stroke,
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                fill = stroke,
            ) {
                moveTo(6.8f, 4.8f)
                lineTo(19.2f, 12f)
                lineTo(6.8f, 19.2f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_pause", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                stroke = stroke,
                strokeLineWidth = 4.4f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(8.5f, 5.6f); lineTo(8.5f, 18.4f)
                moveTo(15.5f, 5.6f); lineTo(15.5f, 18.4f)
            }
        }.build()
    }

    val SkipNext: ImageVector by lazy { skip("sn_skip_next", previous = false) }

    val SkipPrevious: ImageVector by lazy { skip("sn_skip_previous", previous = true) }

    private fun skip(name: String, previous: Boolean): ImageVector =
        ImageVector.Builder(
            name = name, defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                fill = stroke,
                stroke = stroke,
                strokeLineWidth = 1.2f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                if (previous) {
                    moveTo(18.5f, 5f); lineTo(12.5f, 12f); lineTo(18.5f, 19f); close()
                    moveTo(11.5f, 5f); lineTo(5.5f, 12f); lineTo(11.5f, 19f); close()
                } else {
                    moveTo(5.5f, 5f); lineTo(11.5f, 12f); lineTo(5.5f, 19f); close()
                    moveTo(12.5f, 5f); lineTo(18.5f, 12f); lineTo(12.5f, 19f); close()
                }
            }
        }.build()

    val SpeakerQuiet: ImageVector by lazy { speaker("sn_speaker_quiet", waves = 1) }

    val SpeakerLoud: ImageVector by lazy { speaker("sn_speaker_loud", waves = 2) }

    private fun speaker(name: String, waves: Int): ImageVector =
        ImageVector.Builder(
            name = name, defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            path(
                fill = stroke,
                stroke = stroke,
                strokeLineWidth = 1.4f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 9.4f)
                lineTo(6.2f, 9.4f)
                lineTo(10f, 5.5f)
                lineTo(10f, 18.5f)
                lineTo(6.2f, 14.6f)
                lineTo(3f, 14.6f)
                close()
            }
            path(stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
                if (waves >= 1) {
                    moveTo(13.2f, 9.4f)
                    quadTo(14.8f, 12f, 13.2f, 14.6f)
                }
                if (waves >= 2) {
                    moveTo(15.8f, 6.8f)
                    quadTo(19f, 12f, 15.8f, 17.2f)
                }
            }
        }.build()
}
