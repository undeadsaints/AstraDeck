package com.astradeck.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import com.astradeck.ui.theme.DeckBrand
import com.astradeck.ui.theme.LocalDeckPalette

/**
 * Astra's rocket-A mark for the default brand, plus generic, original brand
 * emblems. Each non-default glyph is a controller, handheld, arcade pad,
 * joystick, monitor, or cartridge drawn from scratch. None of them reproduce a
 * manufacturer logo, wordmark, or first-party icon.
 */
@Composable
fun BrandEmblem(
    brand: DeckBrand,
    modifier: Modifier = Modifier,
) {
    if (brand == DeckBrand.NONE) {
        AstraMark(modifier)
        return
    }
    val palette = LocalDeckPalette.current
    val ink = palette.textPrimary.copy(alpha = 0.95f)
    val shell = lerp(palette.surface2, palette.textPrimary, 0.22f)
    val shellLight = lerp(palette.surface3, palette.textPrimary, 0.30f)
    val screen = palette.background
    val accent = palette.accent
    val secondary = palette.secondary

    Canvas(modifier) {
        val scale = size.minDimension / 64f
        val offset = Offset(
            (size.width - 64f * scale) / 2f,
            (size.height - 64f * scale) / 2f,
        )
        translate(offset.x, offset.y) {
            drawBrandEmblem(
                brand = brand,
                scale = scale,
                ink = ink,
                shell = shell,
                shellLight = shellLight,
                screen = screen,
                accent = accent,
                secondary = secondary,
            )
        }
    }
}

private fun DrawScope.drawBrandEmblem(
    brand: DeckBrand,
    scale: Float,
    ink: Color,
    shell: Color,
    shellLight: Color,
    screen: Color,
    accent: Color,
    secondary: Color,
) {
    val stroke = (2.2f * scale).coerceAtLeast(1f)
    val fine = (1.35f * scale).coerceAtLeast(0.8f)
    val outline = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fineLine = Stroke(width = fine, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun point(x: Float, y: Float) = Offset(x * scale, y * scale)

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = ink, width: Float = stroke) {
        drawLine(color, point(x1, y1), point(x2, y2), width, StrokeCap.Round)
    }

    fun rounded(left: Float, top: Float, right: Float, bottom: Float, radius: Float, fill: Color, width: Float = stroke) {
        drawRoundRect(
            fill,
            topLeft = point(left, top),
            size = Size((right - left) * scale, (bottom - top) * scale),
            cornerRadius = CornerRadius(radius * scale),
        )
        drawRoundRect(
            ink,
            topLeft = point(left, top),
            size = Size((right - left) * scale, (bottom - top) * scale),
            cornerRadius = CornerRadius(radius * scale),
            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    fun dot(x: Float, y: Float, radius: Float, fill: Color, width: Float = fine) {
        drawCircle(fill, radius * scale, point(x, y))
        drawCircle(ink, radius * scale, point(x, y), style = Stroke(width = width))
    }

    fun body(points: List<Pair<Float, Float>>, fill: Color) {
        val path = Path().apply {
            moveTo(points.first().first * scale, points.first().second * scale)
            points.drop(1).forEach { (x, y) -> lineTo(x * scale, y * scale) }
            close()
        }
        drawPath(path, fill)
        drawPath(path, ink, style = outline)
    }

    when (brand) {
        DeckBrand.NONE -> Unit // The default brand is the raster AstraMark above.

        DeckBrand.NINTENDO -> {
            // Generic vertical handheld.
            rounded(18f, 7f, 46f, 57f, 5f, shell)
            rounded(23f, 13f, 41f, 30f, 2f, screen, fine)
            line(26f, 22f, 33f, 16f, Color.White.copy(alpha = 0.18f), fine)
            line(29f, 39f, 36f, 39f, ink, fine)
            line(32.5f, 35.5f, 32.5f, 42.5f, ink, fine)
            dot(40f, 38f, 2.4f, accent)
            dot(44f, 43f, 2.1f, secondary)
            line(27f, 49f, 33f, 49f, ink, fine)
            line(37f, 49f, 41f, 49f, ink, fine)
        }

        DeckBrand.XBOX -> {
            // Generic twin-grip controller.
            val pad = Path().apply {
                moveTo(9f * scale, 26f * scale)
                cubicTo(9f * scale, 18f * scale, 15f * scale, 17f * scale, 21f * scale, 22f * scale)
                lineTo(26f * scale, 26f * scale)
                lineTo(38f * scale, 26f * scale)
                lineTo(43f * scale, 22f * scale)
                cubicTo(49f * scale, 17f * scale, 55f * scale, 18f * scale, 55f * scale, 26f * scale)
                cubicTo(55f * scale, 36f * scale, 51f * scale, 46f * scale, 46f * scale, 51f * scale)
                cubicTo(43f * scale, 54f * scale, 39f * scale, 52f * scale, 37f * scale, 48f * scale)
                lineTo(32f * scale, 41f * scale)
                lineTo(27f * scale, 48f * scale)
                cubicTo(25f * scale, 52f * scale, 21f * scale, 54f * scale, 18f * scale, 51f * scale)
                cubicTo(13f * scale, 46f * scale, 9f * scale, 36f, 9f * scale, 26f * scale)
                close()
            }
            drawPath(pad, shell)
            drawPath(pad, ink, style = outline)
            // D-pad.
            line(17f, 32f, 25f, 32f, ink, fine)
            line(21f, 28f, 21f, 36f, ink, fine)
            // Face buttons.
            dot(41f, 30f, 2.3f, accent)
            dot(46f, 34f, 2.3f, secondary)
            dot(41f, 38f, 2.3f, secondary)
            dot(36f, 34f, 2.3f, accent)
            // Analog sticks.
            drawCircle(ink, 4.6f * scale, point(27f, 42f), style = fineLine)
            drawCircle(ink, 4.6f * scale, point(39f, 42f), style = fineLine)
            drawCircle(accent.copy(alpha = 0.55f), 2.6f * scale, point(27f, 42f))
            drawCircle(accent.copy(alpha = 0.55f), 2.6f * scale, point(39f, 42f))
        }

        DeckBrand.PLAYSTATION -> {
            // Generic flat pad with a symmetric button cluster.
            body(
                listOf(
                    6f to 28f, 58f to 28f, 56f to 42f, 52f to 49f,
                    46f to 52f, 41f to 46f, 38f to 40f, 26f to 40f,
                    23f to 46f, 18f to 52f, 12f to 49f, 8f to 42f,
                ),
                shell,
            )
            // Cross pad on the left.
            line(15f, 34f, 23f, 34f, ink, fine)
            line(19f, 30f, 19f, 38f, ink, fine)
            // Four-button cluster on the right.
            dot(46f, 30f, 2.1f, accent)
            dot(51f, 34f, 2.1f, secondary)
            dot(46f, 38f, 2.1f, secondary)
            dot(41f, 34f, 2.1f, accent)
            // Slim grips.
            line(14f, 44f, 19f, 46f, ink, fine)
            line(50f, 44f, 45f, 46f, ink, fine)
        }

        DeckBrand.SEGA -> {
            // Generic six-button arcade pad.
            rounded(6f, 23f, 58f, 50f, 7f, shell)
            drawCircle(accent.copy(alpha = 0.30f), 7.5f * scale, point(18f, 36f), style = fineLine)
            drawCircle(ink, 7.5f * scale, point(18f, 36f), style = fineLine)
            line(14f, 36f, 22f, 36f, ink, fine)
            line(18f, 32f, 18f, 40f, ink, fine)
            val columns = listOf(38f, 44f, 50f)
            val rows = listOf(30f, 40f)
            rows.forEachIndexed { row, y ->
                columns.forEachIndexed { column, x ->
                    dot(x, y, 2.1f, if ((row + column) % 2 == 0) accent else secondary)
                }
            }
            line(26f, 44f, 34f, 44f, ink, fine)
        }

        DeckBrand.ATARI -> {
            // Generic one-button joystick.
            rounded(16f, 43f, 48f, 55f, 4f, shell)
            line(32f, 43f, 32f, 24f, ink, 3.4f * scale)
            drawCircle(shellLight, 6.4f * scale, point(32f, 20f))
            drawCircle(ink, 6.4f * scale, point(32f, 20f), style = fineLine)
            drawCircle(accent.copy(alpha = 0.75f), 3.2f * scale, point(32f, 20f))
            drawCircle(secondary, 3.1f * scale, point(43f, 48f))
            drawCircle(ink, 3.1f * scale, point(43f, 48f), style = fineLine)
            line(20f, 49f, 24f, 49f, ink, fine)
        }

        DeckBrand.PC -> {
            // Generic monitor and tower.
            rounded(8f, 12f, 44f, 40f, 3f, shell)
            rounded(13f, 17f, 39f, 34f, 1.5f, screen, fine)
            line(26f, 40f, 26f, 46f, ink, fine)
            line(19f, 47f, 33f, 47f, ink, fine)
            rounded(47f, 12f, 57f, 48f, 2.5f, shellLight)
            line(50f, 18f, 54f, 18f, ink, fine)
            line(50f, 22f, 54f, 22f, ink, fine)
            dot(52f, 42f, 1.6f, accent)
        }

        DeckBrand.RETRO -> {
            // Generic cartridge with a label.
            rounded(18f, 8f, 46f, 44f, 3f, shell)
            rounded(22f, 14f, 42f, 31f, 1.5f, screen, fine)
            line(26f, 19f, 38f, 19f, ink, fine)
            line(26f, 23f, 35f, 23f, ink, fine)
            line(26f, 27f, 38f, 27f, ink, fine)
            val teeth = listOf(22f, 26f, 30f, 34f, 38f, 42f)
            teeth.forEachIndexed { index, x ->
                if (index % 2 == 0) {
                    drawRect(ink, topLeft = point(x - 0.9f, 36f), size = Size(1.8f * scale, 4.5f * scale))
                }
            }
            line(24f, 49f, 40f, 49f, ink, fine)
            dot(32f, 47f, 1.6f, accent)
        }
    }
}
