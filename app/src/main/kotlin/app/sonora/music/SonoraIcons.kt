package app.sonora.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

@Composable
fun HomeGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val roof = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.48f)
            lineTo(size.width * 0.5f, size.height * 0.14f)
            lineTo(size.width * 0.88f, size.height * 0.48f)
        }
        drawPath(roof, color, style = stroke)
        val body = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.42f)
            lineTo(size.width * 0.22f, size.height * 0.86f)
            lineTo(size.width * 0.78f, size.height * 0.86f)
            lineTo(size.width * 0.78f, size.height * 0.42f)
        }
        drawPath(body, color, style = stroke)
    }
}

/** Filled house silhouette with a doorway cut out, as used in the tab bar. */
@Composable
fun FilledHomeGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val house = Path().apply {
            fillType = PathFillType.EvenOdd
            moveTo(size.width * 0.5f, size.height * 0.06f)
            lineTo(size.width * 0.94f, size.height * 0.46f)
            lineTo(size.width * 0.83f, size.height * 0.46f)
            lineTo(size.width * 0.83f, size.height * 0.94f)
            lineTo(size.width * 0.17f, size.height * 0.94f)
            lineTo(size.width * 0.17f, size.height * 0.46f)
            lineTo(size.width * 0.06f, size.height * 0.46f)
            close()
            // Doorway cutout.
            moveTo(size.width * 0.38f, size.height * 0.95f)
            lineTo(size.width * 0.38f, size.height * 0.66f)
            lineTo(size.width * 0.62f, size.height * 0.66f)
            lineTo(size.width * 0.62f, size.height * 0.95f)
            close()
        }
        drawPath(house, color)
    }
}

/** Four rounded squares in a grid (the "New" tab icon). */
@Composable
fun GridGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val cell = size.width * 0.38f
        val corner = CornerRadius(size.width * 0.09f, size.width * 0.09f)
        for (x in listOf(0.08f, 0.54f)) {
            for (y in listOf(0.08f, 0.54f)) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(size.width * x, size.height * y),
                    size = Size(cell, cell),
                    cornerRadius = corner,
                )
            }
        }
    }
}

/** Broadcast arcs around a center dot (the "Radio" tab icon). */
@Composable
fun RadioGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(color, radius = size.width * 0.07f, center = center)
        for (fraction in listOf(0.18f, 0.31f, 0.44f)) {
            val diameter = size.width * fraction * 2f
            val topLeft = Offset(center.x - diameter / 2f, center.y - diameter / 2f)
            val arcSize = Size(diameter, diameter)
            // Left arcs bulge left; right arcs bulge right.
            drawArc(color, startAngle = 115f, sweepAngle = 130f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawArc(color, startAngle = -65f, sweepAngle = 130f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        }
    }
}

/**
 * Music bag (the "Library" tab icon): a filled rounded bag with two lines on
 * top and a music note knocked out in [cutout] (the bar/selected-pill color).
 */
@Composable
fun LibraryBagGlyph(color: Color, cutout: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        // Geometry measured from the reference icon: a square bag with two
        // short lines above it (48% and 70% of the bag width) and a beamed
        // note knocked out of the bag. All note/lines are bag-relative.
        val bagLeft = size.width * 0.13f
        val bagTop = size.height * 0.27f
        val bagW = size.width * 0.74f
        val bagH = size.height * 0.71f
        fun bx(fraction: Float) = bagLeft + fraction * bagW
        fun by(fraction: Float) = bagTop + fraction * bagH

        drawRoundRect(
            color = color,
            topLeft = Offset(bagLeft, bagTop),
            size = Size(bagW, bagH),
            cornerRadius = CornerRadius(bagW * 0.16f, bagW * 0.16f),
        )
        // Two thick bars above the bag, close to it and to each other.
        val lineHeight = bagH * 0.1f
        val lineCorner = CornerRadius(lineHeight / 2f, lineHeight / 2f)
        drawRoundRect(
            color = color,
            topLeft = Offset(bx(0.28f), by(-0.32f)),
            size = Size(bagW * (0.72f - 0.28f), lineHeight),
            cornerRadius = lineCorner,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(bx(0.16f), by(-0.17f)),
            size = Size(bagW * (0.84f - 0.16f), lineHeight),
            cornerRadius = lineCorner,
        )
        // Note knocked out of the bag: thick beam, two stems, two large heads.
        val beam = Path().apply {
            moveTo(bx(0.36f), by(0.27f))
            lineTo(bx(0.72f), by(0.19f))
            lineTo(bx(0.72f), by(0.34f))
            lineTo(bx(0.36f), by(0.42f))
            close()
        }
        drawPath(beam, cutout)
        drawRoundRect(cutout, Offset(bx(0.64f), by(0.19f)), Size(bagW * 0.09f, bagH * 0.47f), CornerRadius(bagW * 0.03f, bagW * 0.03f))
        drawRoundRect(cutout, Offset(bx(0.36f), by(0.27f)), Size(bagW * 0.09f, bagH * 0.41f), CornerRadius(bagW * 0.03f, bagW * 0.03f))
        drawOval(cutout, topLeft = Offset(bx(0.17f), by(0.58f)), size = Size(bagW * 0.27f, bagH * 0.24f))
        drawOval(cutout, topLeft = Offset(bx(0.46f), by(0.5f)), size = Size(bagW * 0.29f, bagH * 0.26f))
    }
}

@Composable
fun NoteGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.38f, size.height * 0.18f),
            end = Offset(size.width * 0.38f, size.height * 0.72f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.38f, size.height * 0.18f),
            end = Offset(size.width * 0.76f, size.height * 0.12f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.76f, size.height * 0.12f),
            end = Offset(size.width * 0.76f, size.height * 0.62f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(color, radius = size.width * 0.13f, center = Offset(size.width * 0.26f, size.height * 0.75f))
        drawCircle(color, radius = size.width * 0.13f, center = Offset(size.width * 0.64f, size.height * 0.65f))
    }
}

@Composable
fun SearchGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 2.2.dp.toPx()
        drawCircle(
            color = color,
            radius = size.minDimension * 0.32f,
            center = Offset(size.width * 0.42f, size.height * 0.42f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.64f, size.height * 0.64f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun PlayGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.16f)
            lineTo(size.width * 0.84f, size.height * 0.5f)
            lineTo(size.width * 0.28f, size.height * 0.84f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
fun PauseGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val barWidth = size.width * 0.18f
        val corner = CornerRadius(barWidth / 2f)
        drawRoundRect(
            color,
            topLeft = Offset(size.width * 0.26f, size.height * 0.16f),
            size = Size(barWidth, size.height * 0.68f),
            cornerRadius = corner,
        )
        drawRoundRect(
            color,
            topLeft = Offset(size.width * 0.56f, size.height * 0.16f),
            size = Size(barWidth, size.height * 0.68f),
            cornerRadius = corner,
        )
    }
}

@Composable
fun NextGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.06f, size.height * 0.2f)
            lineTo(size.width * 0.44f, size.height * 0.5f)
            lineTo(size.width * 0.06f, size.height * 0.8f)
            close()
            moveTo(size.width * 0.46f, size.height * 0.2f)
            lineTo(size.width * 0.84f, size.height * 0.5f)
            lineTo(size.width * 0.46f, size.height * 0.8f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
fun PreviousGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.94f, size.height * 0.2f)
            lineTo(size.width * 0.56f, size.height * 0.5f)
            lineTo(size.width * 0.94f, size.height * 0.8f)
            close()
            moveTo(size.width * 0.54f, size.height * 0.2f)
            lineTo(size.width * 0.16f, size.height * 0.5f)
            lineTo(size.width * 0.54f, size.height * 0.8f)
            close()
        }
        drawPath(path, color)
    }
}

/** Speech bubble with a bottom-left tail and two quote marks, as in the player tools row. */
@Composable
fun LyricsGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = Stroke(
            width = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.08f, size.height * 0.12f),
            size = Size(size.width * 0.84f, size.height * 0.6f),
            cornerRadius = CornerRadius(size.width * 0.2f),
            style = stroke,
        )
        // Tail at the bottom left.
        val tail = Path().apply {
            moveTo(size.width * 0.3f, size.height * 0.7f)
            lineTo(size.width * 0.2f, size.height * 0.92f)
            lineTo(size.width * 0.5f, size.height * 0.72f)
            close()
        }
        drawPath(tail, color)
        // Two quote marks inside.
        for (x in listOf(0.36f, 0.58f)) {
            drawLine(
                color = color,
                start = Offset(size.width * x, size.height * 0.3f),
                end = Offset(size.width * (x - 0.05f), size.height * 0.46f),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun TimerGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val center = Offset(size.width * 0.5f, size.height * 0.58f)
        drawCircle(
            color,
            radius = size.width * 0.34f,
            center = center,
            style = Stroke(width = 1.8.dp.toPx()),
        )
        drawLine(
            color,
            start = center,
            end = Offset(center.x, center.y - size.height * 0.2f),
            strokeWidth = 1.8.dp.toPx(),
        )
        drawLine(
            color,
            start = center,
            end = Offset(center.x + size.width * 0.14f, center.y + size.height * 0.06f),
            strokeWidth = 1.8.dp.toPx(),
        )
        drawLine(
            color,
            start = Offset(size.width * 0.38f, size.height * 0.1f),
            end = Offset(size.width * 0.62f, size.height * 0.1f),
            strokeWidth = 1.8.dp.toPx(),
        )
        drawLine(
            color,
            start = center.copy(y = size.height * 0.14f),
            end = Offset(center.x, center.y - size.width * 0.34f),
            strokeWidth = 1.8.dp.toPx(),
        )
    }
}

@Composable
fun DownloadGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.8.dp.toPx()
        drawLine(
            color,
            start = Offset(size.width * 0.5f, size.height * 0.12f),
            end = Offset(size.width * 0.5f, size.height * 0.58f),
            strokeWidth = stroke,
        )
        val head = Path().apply {
            moveTo(size.width * 0.3f, size.height * 0.42f)
            lineTo(size.width * 0.5f, size.height * 0.62f)
            lineTo(size.width * 0.7f, size.height * 0.42f)
        }
        drawPath(head, color, style = Stroke(width = stroke))
        val tray = Path().apply {
            moveTo(size.width * 0.14f, size.height * 0.62f)
            lineTo(size.width * 0.14f, size.height * 0.84f)
            lineTo(size.width * 0.86f, size.height * 0.84f)
            lineTo(size.width * 0.86f, size.height * 0.62f)
        }
        drawPath(tray, color, style = Stroke(width = stroke))
    }
}

/** Audio output: broadcast arcs around a dot with an AirPlay triangle below. */
@Composable
fun AirPlayGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
        val center = Offset(size.width * 0.5f, size.height * 0.4f)
        drawCircle(color, radius = size.width * 0.05f, center = center)
        for (fraction in listOf(0.3f, 0.52f)) {
            val radius = size.width * fraction * 0.5f
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)
            drawArc(color, 130f, 100f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawArc(color, -50f, 100f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        }
        // AirPlay triangle pointing down-out.
        val triangle = Path().apply {
            moveTo(size.width * 0.5f, size.height * 0.62f)
            lineTo(size.width * 0.68f, size.height * 0.88f)
            lineTo(size.width * 0.32f, size.height * 0.88f)
            close()
        }
        drawPath(triangle, color, style = Stroke(width = 1.7.dp.toPx(), join = StrokeJoin.Round))
    }
}

/** Queue: stacked lines with an infinity mark, as in the player tools row. */
@Composable
fun QueueGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.8.dp.toPx()
        drawLine(color, Offset(size.width * 0.1f, size.height * 0.22f), Offset(size.width * 0.9f, size.height * 0.22f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.1f, size.height * 0.46f), Offset(size.width * 0.9f, size.height * 0.46f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.1f, size.height * 0.7f), Offset(size.width * 0.48f, size.height * 0.7f), strokeWidth = stroke, cap = StrokeCap.Round)
        // Infinity: two small loops side by side.
        val radius = size.width * 0.085f
        val centerY = size.height * 0.72f
        drawCircle(color, radius = radius, center = Offset(size.width * 0.63f, centerY), style = Stroke(width = stroke))
        drawCircle(color, radius = radius, center = Offset(size.width * 0.81f, centerY), style = Stroke(width = stroke))
    }
}

@Composable
fun DragHandleGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val radius = size.width * 0.09f
        for (x in listOf(0.35f, 0.65f)) {
            for (y in listOf(0.25f, 0.5f, 0.75f)) {
                drawCircle(
                    color,
                    radius = radius,
                    center = Offset(size.width * x, size.height * y),
                )
            }
        }
    }
}

@Composable
fun StarGlyph(color: Color, modifier: Modifier = Modifier, filled: Boolean = true) {
    Canvas(modifier.size(22.dp)) {
        val path = Path()
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val outer = size.width * 0.46f
        val inner = outer * 0.45f
        for (index in 0 until 10) {
            val radius = if (index % 2 == 0) outer else inner
            val angle = Math.toRadians((-90 + index * 36).toDouble())
            val x = centerX + (radius * Math.cos(angle)).toFloat()
            val y = centerY + (radius * Math.sin(angle)).toFloat()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        if (filled) {
            drawPath(path, color)
        } else {
            drawPath(
                path,
                color,
                style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun ShuffleGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val top = Path().apply {
            moveTo(size.width * 0.1f, size.height * 0.32f)
            cubicTo(
                size.width * 0.45f, size.height * 0.32f,
                size.width * 0.55f, size.height * 0.68f,
                size.width * 0.82f, size.height * 0.68f,
            )
        }
        val bottom = Path().apply {
            moveTo(size.width * 0.1f, size.height * 0.68f)
            cubicTo(
                size.width * 0.45f, size.height * 0.68f,
                size.width * 0.55f, size.height * 0.32f,
                size.width * 0.82f, size.height * 0.32f,
            )
        }
        drawPath(top, color, style = stroke)
        drawPath(bottom, color, style = stroke)
        val arrowTop = Path().apply {
            moveTo(size.width * 0.68f, size.height * 0.56f)
            lineTo(size.width * 0.84f, size.height * 0.68f)
            lineTo(size.width * 0.68f, size.height * 0.8f)
        }
        val arrowBottom = Path().apply {
            moveTo(size.width * 0.68f, size.height * 0.2f)
            lineTo(size.width * 0.84f, size.height * 0.32f)
            lineTo(size.width * 0.68f, size.height * 0.44f)
        }
        drawPath(arrowTop, color, style = stroke)
        drawPath(arrowBottom, color, style = stroke)
    }
}

@Composable
fun RepeatGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val top = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.34f)
            lineTo(size.width * 0.72f, size.height * 0.34f)
            lineTo(size.width * 0.72f, size.height * 0.52f)
        }
        val bottom = Path().apply {
            moveTo(size.width * 0.72f, size.height * 0.66f)
            lineTo(size.width * 0.28f, size.height * 0.66f)
            lineTo(size.width * 0.28f, size.height * 0.48f)
        }
        drawPath(top, color, style = stroke)
        drawPath(bottom, color, style = stroke)
        val arrowTop = Path().apply {
            moveTo(size.width * 0.6f, size.height * 0.24f)
            lineTo(size.width * 0.74f, size.height * 0.36f)
            lineTo(size.width * 0.6f, size.height * 0.48f)
        }
        val arrowBottom = Path().apply {
            moveTo(size.width * 0.4f, size.height * 0.52f)
            lineTo(size.width * 0.26f, size.height * 0.64f)
            lineTo(size.width * 0.4f, size.height * 0.76f)
        }
        drawPath(arrowTop, color, style = stroke)
        drawPath(arrowBottom, color, style = stroke)
    }
}

/** Speaker with [waves] sound arcs (1 for the low-volume side, 2 for the high side). */
@Composable
fun SpeakerGlyph(color: Color, modifier: Modifier = Modifier, waves: Int = 2) {
    Canvas(modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val body = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.36f)
            lineTo(size.width * 0.26f, size.height * 0.36f)
            lineTo(size.width * 0.42f, size.height * 0.18f)
            lineTo(size.width * 0.42f, size.height * 0.82f)
            lineTo(size.width * 0.26f, size.height * 0.64f)
            lineTo(size.width * 0.08f, size.height * 0.64f)
            close()
        }
        drawPath(body, color)
        drawArc(
            color = color,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(size.width * 0.4f, size.height * 0.3f),
            size = Size(size.width * 0.3f, size.height * 0.4f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        if (waves >= 2) {
            drawArc(
                color = color,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(size.width * 0.4f, size.height * 0.16f),
                size = Size(size.width * 0.52f, size.height * 0.68f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
fun ListGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 2.dp
        val lineStroke = Stroke(width = stroke.toPx(), cap = StrokeCap.Round)
        listOf(0.26f, 0.5f, 0.74f).forEach { fraction ->
            drawLine(
                color = color,
                start = Offset(size.width * 0.36f, size.height * fraction),
                end = Offset(size.width * 0.9f, size.height * fraction),
                strokeWidth = stroke.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = color,
                radius = 2.dp.toPx(),
                center = Offset(size.width * 0.18f, size.height * fraction),
            )
        }
    }
}

@Composable
fun PersonGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        drawCircle(
            color = color,
            radius = size.width * 0.16f,
            center = Offset(size.width * 0.5f, size.height * 0.34f),
        )
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width * 0.2f, size.height * 0.52f),
            size = Size(size.width * 0.6f, size.height * 0.52f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun AlbumGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
            size = Size(size.width * 0.72f, size.height * 0.72f),
            cornerRadius = CornerRadius(size.width * 0.12f),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawCircle(
            color = color,
            radius = size.width * 0.09f,
            center = Offset(size.width * 0.5f, size.height * 0.5f),
        )
    }
}

@Composable
fun ChevronRightGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.36f, size.height * 0.22f)
            lineTo(size.width * 0.64f, size.height * 0.5f)
            lineTo(size.width * 0.36f, size.height * 0.78f)
        }
        drawPath(
            path,
            color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun ChevronDownGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.2f, size.height * 0.4f)
            lineTo(size.width * 0.5f, size.height * 0.68f)
            lineTo(size.width * 0.8f, size.height * 0.4f)
        }
        drawPath(
            path,
            color,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun CheckGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.52f)
            lineTo(size.width * 0.4f, size.height * 0.76f)
            lineTo(size.width * 0.84f, size.height * 0.26f)
        }
        drawPath(
            path,
            color,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun GearGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val stroke = 1.8.dp.toPx()
        val toothLength = size.width * 0.16f
        val toothWidth = size.width * 0.13f
        for (index in 0 until 8) {
            rotate(index * 45f, center) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(center.x - toothWidth / 2f, center.y - size.height * 0.47f),
                    size = Size(toothWidth, toothLength),
                    cornerRadius = CornerRadius(toothWidth / 2f, toothWidth / 2f),
                )
            }
        }
        drawCircle(color = color, radius = size.width * 0.31f, center = center, style = Stroke(width = stroke))
        drawCircle(color = color, radius = size.width * 0.11f, center = center, style = Stroke(width = stroke))
    }
}
