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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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

@Composable
fun LyricsGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        drawRoundRect(
            color,
            topLeft = Offset(size.width * 0.08f, size.height * 0.14f),
            size = Size(size.width * 0.84f, size.height * 0.62f),
            cornerRadius = CornerRadius(size.width * 0.22f),
            style = Stroke(width = 1.8.dp.toPx()),
        )
        val tail = Path().apply {
            moveTo(size.width * 0.3f, size.height * 0.72f)
            lineTo(size.width * 0.22f, size.height * 0.94f)
            lineTo(size.width * 0.48f, size.height * 0.72f)
            close()
        }
        drawPath(tail, color)
        drawCircle(color, radius = size.width * 0.055f, center = Offset(size.width * 0.36f, size.height * 0.45f))
        drawCircle(color, radius = size.width * 0.055f, center = Offset(size.width * 0.58f, size.height * 0.45f))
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

@Composable
fun AirPlayGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        drawRoundRect(
            color,
            topLeft = Offset(size.width * 0.08f, size.height * 0.12f),
            size = Size(size.width * 0.84f, size.height * 0.58f),
            cornerRadius = CornerRadius(size.width * 0.16f),
            style = Stroke(width = 1.8.dp.toPx()),
        )
        val triangle = Path().apply {
            moveTo(size.width * 0.5f, size.height * 0.42f)
            lineTo(size.width * 0.66f, size.height * 0.62f)
            lineTo(size.width * 0.34f, size.height * 0.62f)
            close()
        }
        drawPath(triangle, color)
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
            drawPath(path, color, style = Stroke(width = 1.6.dp.toPx()))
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

@Composable
fun SpeakerGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val body = Path().apply {
            moveTo(size.width * 0.1f, size.height * 0.38f)
            lineTo(size.width * 0.28f, size.height * 0.38f)
            lineTo(size.width * 0.46f, size.height * 0.2f)
            lineTo(size.width * 0.46f, size.height * 0.8f)
            lineTo(size.width * 0.28f, size.height * 0.62f)
            lineTo(size.width * 0.1f, size.height * 0.62f)
            close()
        }
        drawPath(body, color)
        drawArc(
            color = color,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(size.width * 0.42f, size.height * 0.3f),
            size = Size(size.width * 0.32f, size.height * 0.4f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = color,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(size.width * 0.42f, size.height * 0.16f),
            size = Size(size.width * 0.5f, size.height * 0.68f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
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
