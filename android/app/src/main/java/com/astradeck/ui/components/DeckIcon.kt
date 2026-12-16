package com.astradeck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.astradeck.ui.theme.DeckIconStyle
import com.astradeck.ui.theme.LocalDeckIconStyle
import kotlin.math.cos
import kotlin.math.sin

/** Original line-icon set for the Astra shell. No third-party icon assets. */
enum class DeckIcon {
    Home,
    Library,
    Grid,
    Download,
    Network,
    Settings,
    Play,
    Pause,
    Search,
    Back,
    Close,
    Check,
    ChevronLeft,
    ChevronRight,
    ChevronDown,
    Wifi,
    Battery,
    Gamepad,
    Shield,
    Chip,
    Gauge,
    Display,
    Sound,
    Storage,
    Info,
    Warning,
    More,
    Plus,
    Refresh,
    Star,
    Trophy,
    Profile,
    Globe,
    Power,
    Tune,
    Folder,
    Clock,
    Upload,
    Lock,
    Trash,
    Spark,
}

@Composable
fun DeckIcon(
    icon: DeckIcon,
    modifier: Modifier = Modifier.size(20.dp),
    tint: Color = LocalContentColor.current,
    style: DeckIconStyle = LocalDeckIconStyle.current,
) {
    Canvas(modifier) {
        val unit = size.minDimension / 24f
        if (style == DeckIconStyle.CARTOON) {
            translate(left = 0.8f * unit, top = 1.1f * unit) {
                drawDeckIcon(
                    icon = icon,
                    tint = Color.Black.copy(alpha = 0.42f),
                    unit = unit,
                    lineWidth = 2.9f * unit,
                )
            }
        }
        drawDeckIcon(
            icon = icon,
            tint = tint,
            unit = unit,
            lineWidth = if (style == DeckIconStyle.CARTOON) 2.1f * unit else 1.8f * unit,
        )
    }
}

private fun DrawScope.drawDeckIcon(
    icon: DeckIcon,
    tint: Color,
    unit: Float,
    lineWidth: Float = 1.8f * unit,
) {
    val stroke = lineWidth
    val strokeStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fillStyle = Fill

    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        drawLine(
            color = tint,
            start = Offset(x1 * unit, y1 * unit),
            end = Offset(x2 * unit, y2 * unit),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }

    fun path(points: List<Pair<Float, Float>>, close: Boolean = false, fill: Boolean = false) {
        if (points.isEmpty()) return
        val p = Path()
        p.moveTo(points.first().first * unit, points.first().second * unit)
        points.drop(1).forEach { (x, y) -> p.lineTo(x * unit, y * unit) }
        if (close) p.close()
        drawPath(p, tint, style = if (fill) fillStyle else strokeStyle)
    }

    fun circle(cx: Float, cy: Float, radius: Float, fill: Boolean = false) {
        drawCircle(
            color = tint,
            radius = radius * unit,
            center = Offset(cx * unit, cy * unit),
            style = if (fill) fillStyle else strokeStyle,
        )
    }

    fun roundRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float,
        fill: Boolean = false,
    ) {
        drawRoundRect(
            color = tint,
            topLeft = Offset(left * unit, top * unit),
            size = Size((right - left) * unit, (bottom - top) * unit),
            cornerRadius = CornerRadius(radius * unit, radius * unit),
            style = if (fill) fillStyle else strokeStyle,
        )
    }

    fun arc(cx: Float, cy: Float, radius: Float, start: Float, sweep: Float) {
        drawArc(
            color = tint,
            startAngle = start,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset((cx - radius) * unit, (cy - radius) * unit),
            size = Size(radius * 2f * unit, radius * 2f * unit),
            style = strokeStyle,
        )
    }

    when (icon) {
        DeckIcon.Home -> {
            path(
                listOf(
                    3f to 11f, 12f to 3.5f, 21f to 11f,
                ),
            )
            path(
                listOf(
                    5.5f to 9.5f, 5.5f to 20f, 10f to 20f, 10f to 14f,
                    14f to 14f, 14f to 20f, 18.5f to 20f, 18.5f to 9.5f,
                ),
            )
        }

        DeckIcon.Library -> {
            roundRect(3.5f, 3.5f, 10.5f, 10.5f, 1.6f)
            roundRect(13.5f, 3.5f, 20.5f, 10.5f, 1.6f)
            roundRect(3.5f, 13.5f, 10.5f, 20.5f, 1.6f)
            roundRect(13.5f, 13.5f, 20.5f, 20.5f, 1.6f)
        }

        DeckIcon.Download -> {
            line(12f, 3f, 12f, 15f)
            path(listOf(7f to 10f, 12f to 15f, 17f to 10f))
            path(listOf(4f to 17f, 4f to 20f, 20f to 20f, 20f to 17f))
        }

        DeckIcon.Network, DeckIcon.Globe -> {
            circle(12f, 12f, 8.5f)
            line(3.5f, 12f, 20.5f, 12f)
            drawOval(
                color = tint,
                topLeft = Offset(8f * unit, 3.5f * unit),
                size = Size(8f * unit, 17f * unit),
                style = strokeStyle,
            )
        }

        DeckIcon.Settings, DeckIcon.Tune -> {
            line(3f, 6f, 21f, 6f)
            circle(9f, 6f, 2.4f, fill = true)
            line(3f, 12f, 21f, 12f)
            circle(15f, 12f, 2.4f, fill = true)
            line(3f, 18f, 21f, 18f)
            circle(7f, 18f, 2.4f, fill = true)
        }

        DeckIcon.Play -> {
            path(listOf(8f to 5f, 19f to 12f, 8f to 19f), close = true, fill = true)
        }

        DeckIcon.Pause -> {
            roundRect(6.5f, 5f, 10f, 19f, 1.2f, fill = true)
            roundRect(14f, 5f, 17.5f, 19f, 1.2f, fill = true)
        }

        DeckIcon.Search -> {
            circle(10.5f, 10.5f, 6.5f)
            line(15.5f, 15.5f, 21f, 21f)
        }

        DeckIcon.Back -> {
            path(listOf(14.5f to 5f, 7.5f to 12f, 14.5f to 19f))
        }

        DeckIcon.Close -> {
            line(6f, 6f, 18f, 18f)
            line(18f, 6f, 6f, 18f)
        }

        DeckIcon.Check -> {
            path(listOf(5f to 12.5f, 10f to 17.5f, 19.5f to 7f))
        }

        DeckIcon.ChevronLeft -> {
            path(listOf(15f to 5f, 8f to 12f, 15f to 19f))
        }

        DeckIcon.ChevronRight -> {
            path(listOf(9f to 5f, 16f to 12f, 9f to 19f))
        }

        DeckIcon.ChevronDown -> {
            path(listOf(5f to 9f, 12f to 16f, 19f to 9f))
        }

        DeckIcon.Wifi -> {
            arc(12f, 18f, 3.2f, 225f, 90f)
            arc(12f, 18f, 7.2f, 225f, 90f)
            arc(12f, 18f, 11.2f, 225f, 90f)
            circle(12f, 18f, 1.4f, fill = true)
        }

        DeckIcon.Battery -> {
            roundRect(2.5f, 7f, 19.5f, 17f, 2.2f)
            roundRect(4.8f, 9.3f, 14.5f, 14.7f, 1.1f, fill = true)
            roundRect(20.2f, 10f, 21.8f, 14f, 0.9f, fill = true)
        }

        DeckIcon.Gamepad -> {
            val body = Path().apply {
                moveTo(7f * unit, 7f * unit)
                lineTo(17f * unit, 7f * unit)
                cubicTo(20f * unit, 7f * unit, 22f * unit, 9f * unit, 21f * unit, 13f * unit)
                lineTo(20f * unit, 17f * unit)
                cubicTo(19.5f * unit, 19f * unit, 17.5f * unit, 19f * unit, 16.5f * unit, 17.5f * unit)
                lineTo(15f * unit, 15f * unit)
                lineTo(9f * unit, 15f * unit)
                lineTo(7.5f * unit, 17.5f * unit)
                cubicTo(6.5f * unit, 19f * unit, 4.5f * unit, 19f * unit, 4f * unit, 17f * unit)
                lineTo(3f * unit, 13f * unit)
                cubicTo(2f * unit, 9f * unit, 4f * unit, 7f * unit, 7f * unit, 7f * unit)
                close()
            }
            drawPath(body, tint, style = strokeStyle)
            line(7f, 9.8f, 7f, 13.2f)
            line(5.3f, 11.5f, 8.7f, 11.5f)
            circle(16.2f, 10.5f, 1.1f, fill = true)
            circle(17.8f, 12.1f, 1.1f, fill = true)
        }

        DeckIcon.Shield -> {
            val shield = Path().apply {
                moveTo(12f * unit, 3f * unit)
                lineTo(20f * unit, 6f * unit)
                lineTo(20f * unit, 11f * unit)
                cubicTo(20f * unit, 16f * unit, 16.5f * unit, 19.5f * unit, 12f * unit, 21f * unit)
                cubicTo(7.5f * unit, 19.5f * unit, 4f * unit, 16f * unit, 4f * unit, 11f * unit)
                lineTo(4f * unit, 6f * unit)
                close()
            }
            drawPath(shield, tint, style = strokeStyle)
            path(listOf(8.5f to 12f, 11f to 14.5f, 15.5f to 9.5f))
        }

        DeckIcon.Chip -> {
            roundRect(6f, 6f, 18f, 18f, 2f)
            roundRect(9f, 9f, 15f, 15f, 1f)
            listOf(9f, 12f, 15f).forEach { y ->
                line(3f, y, 6f, y)
                line(18f, y, 21f, y)
            }
            listOf(9f, 12f, 15f).forEach { x ->
                line(x, 3f, x, 6f)
                line(x, 18f, x, 21f)
            }
        }

        DeckIcon.Gauge -> {
            arc(12f, 12f, 8.5f, 140f, 260f)
            line(12f, 12f, 16.2f, 8.2f)
            circle(12f, 12f, 1.3f, fill = true)
        }

        DeckIcon.Display -> {
            roundRect(3f, 4f, 21f, 16f, 2f)
            line(9f, 20f, 15f, 20f)
            line(12f, 16f, 12f, 20f)
        }

        DeckIcon.Sound -> {
            path(
                listOf(4f to 9f, 8f to 9f, 12f to 5f, 12f to 19f, 8f to 15f, 4f to 15f),
                close = true,
                fill = true,
            )
            arc(12f, 12f, 5f, -45f, 90f)
            arc(12f, 12f, 8f, -45f, 90f)
        }

        DeckIcon.Storage -> {
            drawOval(
                color = tint,
                topLeft = Offset(4f * unit, 4f * unit),
                size = Size(16f * unit, 5f * unit),
                style = strokeStyle,
            )
            line(4f, 6.5f, 4f, 17.5f)
            line(20f, 6.5f, 20f, 17.5f)
            drawArc(
                color = tint,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(4f * unit, 15f * unit),
                size = Size(16f * unit, 5f * unit),
                style = strokeStyle,
            )
        }

        DeckIcon.Info -> {
            circle(12f, 12f, 8.5f)
            line(12f, 11f, 12f, 16.5f)
            circle(12f, 7.8f, 1.2f, fill = true)
        }

        DeckIcon.Grid -> {
            roundRect(4f, 4f, 10.5f, 10.5f, 2f)
            roundRect(13.5f, 4f, 20f, 10.5f, 2f)
            roundRect(4f, 13.5f, 10.5f, 20f, 2f)
            roundRect(13.5f, 13.5f, 20f, 20f, 2f)
        }

        DeckIcon.Warning -> {
            path(listOf(12f to 3.5f, 21.5f to 20f, 2.5f to 20f), close = true)
            line(12f, 9f, 12f, 14f)
            circle(12f, 17f, 1.2f, fill = true)
        }

        DeckIcon.More -> {
            circle(5f, 12f, 1.7f, fill = true)
            circle(12f, 12f, 1.7f, fill = true)
            circle(19f, 12f, 1.7f, fill = true)
        }

        DeckIcon.Plus -> {
            line(12f, 5f, 12f, 19f)
            line(5f, 12f, 19f, 12f)
        }

        DeckIcon.Refresh -> {
            arc(12f, 12f, 8f, 40f, 280f)
            path(listOf(15.5f to 3.2f, 20.4f to 3.2f, 20.4f to 8.1f))
        }

        DeckIcon.Star -> {
            val star = Path()
            val outer = 9f
            val inner = 3.9f
            for (i in 0 until 10) {
                val angle = Math.toRadians((-90 + i * 36).toDouble())
                val radius = if (i % 2 == 0) outer else inner
                val x = (12f + cos(angle).toFloat() * radius) * unit
                val y = (12f + sin(angle).toFloat() * radius) * unit
                if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
            }
            star.close()
            drawPath(star, tint, style = fillStyle)
        }

        DeckIcon.Trophy -> {
            path(
                listOf(
                    7f to 4f, 17f to 4f, 16.4f to 9.5f, 14.6f to 12.4f,
                    12f to 13.4f, 9.4f to 12.4f, 7.6f to 9.5f,
                ),
                close = true,
            )
            path(listOf(7f to 5f, 4.4f to 5.6f, 4.4f to 8.2f, 7.8f to 10.6f))
            path(listOf(17f to 5f, 19.6f to 5.6f, 19.6f to 8.2f, 16.2f to 10.6f))
            line(12f, 13.4f, 12f, 17f)
            path(listOf(8f to 20f, 16f to 20f))
            path(listOf(9.2f to 17f, 14.8f to 17f))
        }

        DeckIcon.Profile -> {
            circle(12f, 8f, 3.8f)
            val shoulders = Path().apply {
                moveTo(4f * unit, 21f * unit)
                cubicTo(4f * unit, 16.2f * unit, 7.8f * unit, 14f * unit, 12f * unit, 14f * unit)
                cubicTo(16.2f * unit, 14f * unit, 20f * unit, 16.2f * unit, 20f * unit, 21f * unit)
            }
            drawPath(shoulders, tint, style = strokeStyle)
        }

        DeckIcon.Power -> {
            line(12f, 3f, 12f, 11f)
            arc(12f, 12f, 8f, 45f, 270f)
        }

        DeckIcon.Folder -> {
            path(
                listOf(
                    3f to 7f, 9f to 7f, 11f to 5f, 21f to 5f,
                    21f to 19f, 3f to 19f,
                ),
                close = true,
            )
        }

        DeckIcon.Clock -> {
            circle(12f, 12f, 8.5f)
            path(listOf(12f to 7f, 12f to 12f, 16f to 14f))
        }

        DeckIcon.Upload -> {
            line(12f, 16f, 12f, 4f)
            path(listOf(7f to 9f, 12f to 4f, 17f to 9f))
            path(listOf(4f to 17f, 4f to 20f, 20f to 20f, 20f to 17f))
        }

        DeckIcon.Lock -> {
            roundRect(5f, 11f, 19f, 21f, 2f)
            arc(12f, 11f, 4f, 180f, 180f)
        }

        DeckIcon.Trash -> {
            line(4f, 7f, 20f, 7f)
            path(listOf(9f to 7f, 9f to 4f, 15f to 4f, 15f to 7f))
            path(listOf(6f to 7f, 7f to 20f, 17f to 20f, 18f to 7f))
            line(10f, 11f, 10f, 17f)
            line(14f, 11f, 14f, 17f)
        }

        DeckIcon.Spark -> {
            path(
                listOf(
                    12f to 2f, 14f to 10f, 22f to 12f, 14f to 14f,
                    12f to 22f, 10f to 14f, 2f to 12f, 10f to 10f,
                ),
                close = true,
                fill = true,
            )
        }
    }
}
