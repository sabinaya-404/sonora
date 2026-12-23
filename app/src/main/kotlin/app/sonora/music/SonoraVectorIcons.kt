package app.sonora.music

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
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
            // Three even rows: a bullet and a line, the lines sharing one
            // optical right edge. The rows span the same optical height as the
            // lyrics bubble so the tools row reads as one weight.
            path(stroke = stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                for (y in listOf(4.5f, 12f, 19.5f)) {
                    moveTo(8.5f, y)
                    lineTo(20.5f, y)
                }
            }
            path(fill = stroke) {
                for (y in listOf(4.5f, 12f, 19.5f)) {
                    moveTo(4.4f, y)
                    arcToRelative(1.3f, 1.3f, 0f, true, true, -2.6f, 0f)
                    arcToRelative(1.3f, 1.3f, 0f, true, true, 2.6f, 0f)
                    close()
                }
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
                moveTo(8f, 3.5f)
                quadTo(3.5f, 3.5f, 3.5f, 8f)
                lineTo(3.5f, 13f)
                quadTo(3.5f, 17.5f, 8f, 17.5f)
                lineTo(7.2f, 20.8f)
                lineTo(12f, 17.5f)
                lineTo(16f, 17.5f)
                quadTo(20.5f, 17.5f, 20.5f, 13f)
                lineTo(20.5f, 8f)
                quadTo(20.5f, 3.5f, 16f, 3.5f)
                close()
            }
            path(fill = stroke) {
                // Two comma-shaped quote marks.
                for (x in listOf(7.8f, 12.8f)) {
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
            // Three concentric broadcast arcs either side of the center dot,
            // evenly spaced so the mark reads as one signal.
            path(
                stroke = stroke, strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round,
            ) {
                for ((radius, halfHeight) in listOf(1.7f to 1.6f, 3.4f to 3.1f, 5.1f to 4.9f)) {
                    moveTo(12f - radius, 9f + halfHeight)
                    quadTo(12f - radius - halfHeight * 0.75f, 9f, 12f - radius, 9f - halfHeight)
                    moveTo(12f + radius, 9f + halfHeight)
                    quadTo(12f + radius + halfHeight * 0.75f, 9f, 12f + radius, 9f - halfHeight)
                }
            }
            path(fill = stroke) {
                moveTo(12f, 7.8f)
                arcToRelative(1.2f, 1.2f, 0f, true, true, 0f, 2.4f)
                arcToRelative(1.2f, 1.2f, 0f, true, true, 0f, -2.4f)
                close()
            }
            path(
                stroke = stroke, strokeLineWidth = 1.7f, strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 14.2f)
                lineTo(18.7f, 21.5f)
                lineTo(5.3f, 21.5f)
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

    /**
     * The player's play and pause marks, imported verbatim from BitChord's
     * `composeResources/drawable/ic_player_play.xml` and `ic_player_pause.xml`
     * (GPL-3.0): a rounded-corner triangle and two rounded bars, on their 960
     * viewport.
     */
    val PlayerPlay: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_player_play", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 960f, viewportHeight = 960f,
        ).addPath(
            pathData = PathParser().parsePathString(
                "M406.6,242.0 L699.6,433.1 A56,56 0 0 1 699.6,526.9 L406.6,718.0 " +
                    "A56,56 0 0 1 320.0,671.0 L320.0,289.0 A56,56 0 0 1 406.6,242.0 Z",
            ).toNodes(),
            fill = stroke,
        ).build()
    }

    val PlayerPause: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_player_pause", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 960f, viewportHeight = 960f,
        ).addPath(
            pathData = PathParser().parsePathString(
                "M325,240 L405,240 A40,40 0 0 1 445,280 L445,680 A40,40 0 0 1 405,720 " +
                    "L325,720 A40,40 0 0 1 285,680 L285,280 A40,40 0 0 1 325,240 Z " +
                    "M555,240 L635,240 A40,40 0 0 1 675,280 L675,680 A40,40 0 0 1 635,720 " +
                    "L555,720 A40,40 0 0 1 515,680 L515,280 A40,40 0 0 1 555,240 Z",
            ).toNodes(),
            fill = stroke,
        ).build()
    }

    /** Player skip marks, imported from the reference's `ic_player_next.xml` / `ic_player_previous.xml`. */
    val PlayerNext: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_player_next", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 960f, viewportHeight = 960f,
        ).addPath(
            pathData = PathParser().parsePathString(
                "M144.5,207.9 L462.0,434.4 A56,56 0 0 1 462.0,525.6 L144.5,752.1 " +
                    "A56,56 0 0 1 55.9,706.5 L55.9,253.5 A56,56 0 0 1 144.5,207.9 Z " +
                    "M563.7,207.9 L881.3,434.4 A56,56 0 0 1 881.3,525.6 L563.7,752.1 " +
                    "A56,56 0 0 1 475.2,706.5 L475.2,253.5 A56,56 0 0 1 563.7,207.9 Z",
            ).toNodes(),
            fill = stroke,
        ).build()
    }

    val PlayerPrevious: ImageVector by lazy {
        ImageVector.Builder(
            name = "sn_player_previous", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 960f, viewportHeight = 960f,
        ).addPath(
            pathData = PathParser().parsePathString(
                "M814.2,207.9 L496.7,434.4 A56,56 0 0 0 496.7,525.6 L814.2,752.1 " +
                    "A56,56 0 0 0 902.7,706.5 L902.7,253.5 A56,56 0 0 0 814.2,207.9 Z " +
                    "M398.3,207.9 L80.7,434.4 A56,56 0 0 0 80.7,525.6 L398.3,752.1 " +
                    "A56,56 0 0 0 486.8,706.5 L486.8,253.5 A56,56 0 0 0 398.3,207.9 Z",
            ).toNodes(),
            fill = stroke,
        ).build()
    }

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
            // Proportions measured from the reference: two narrow bars, tall,
            // with a gap just over half a bar wide.
            path(
                stroke = stroke,
                strokeLineWidth = 3.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(9.15f, 5.6f); lineTo(9.15f, 18.4f)
                moveTo(14.85f, 5.6f); lineTo(14.85f, 18.4f)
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
            // Measured from the reference: the triangles are only about half
            // the pause bars' height, joined by a round pen so no corner is sharp.
            path(
                fill = stroke,
                stroke = stroke,
                strokeLineWidth = 1f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                val top = 8.6f
                val middle = 12f
                val bottom = 15.4f
                if (previous) {
                    moveTo(18.1f, top); lineTo(11.7f, middle); lineTo(18.1f, bottom); close()
                    moveTo(12.3f, top); lineTo(5.9f, middle); lineTo(12.3f, bottom); close()
                } else {
                    moveTo(5.9f, top); lineTo(12.3f, middle); lineTo(5.9f, bottom); close()
                    moveTo(11.7f, top); lineTo(18.1f, middle); lineTo(11.7f, bottom); close()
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
                strokeLineWidth = 1.2f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.5f, 9.2f)
                lineTo(6f, 9.2f)
                lineTo(10f, 5.2f)
                lineTo(10f, 18.8f)
                lineTo(6f, 14.8f)
                lineTo(2.5f, 14.8f)
                close()
            }
            // Waves grow outward from the cone, evenly spaced.
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                if (waves >= 1) {
                    moveTo(13f, 9.5f)
                    quadTo(15.4f, 12f, 13f, 14.5f)
                }
                if (waves >= 2) {
                    moveTo(15.6f, 6.9f)
                    quadTo(19.4f, 12f, 15.6f, 17.1f)
                }
            }
        }.build()
}
