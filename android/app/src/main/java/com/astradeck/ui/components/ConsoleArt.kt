package com.astradeck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.R
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.LocalDeckPalette
import java.util.Locale
import kotlin.math.min

/**
 * Original hand-drawn console illustrations. Shapes evoke each system family
 * without copying logos, wordmarks, or first-party icon art. Every glyph is
 * drawn from scratch in a chunky ink style and picks up the active theme's
 * accent and neutral colors.
 */
@Composable
fun ConsoleArt(
    platformKey: String?,
    modifier: Modifier = Modifier,
) {
    val palette = LocalDeckPalette.current
    val ink = palette.textPrimary.copy(alpha = 0.94f)
    val shell = lerp(palette.surface2, palette.textPrimary, 0.20f)
    val shellLight = lerp(palette.surface3, palette.textPrimary, 0.28f)
    val screen = palette.background
    val accent = palette.accent
    val secondary = palette.secondary
    val warm = palette.warning

    Canvas(modifier) {
        val scale = size.minDimension / 64f
        val offset = Offset(
            (size.width - 64f * scale) / 2f,
            (size.height - 64f * scale) / 2f,
        )
        translate(offset.x, offset.y) {
            drawHandDrawnConsole(
                key = platformKey,
                scale = scale,
                ink = ink,
                shell = shell,
                shellLight = shellLight,
                screen = screen,
                accent = accent,
                secondary = secondary,
                warm = warm,
            )
        }
    }
}

private fun DrawScope.drawHandDrawnConsole(
    key: String?,
    scale: Float,
    ink: Color,
    shell: Color,
    shellLight: Color,
    screen: Color,
    accent: Color,
    secondary: Color,
    warm: Color,
) {
    val stroke = (2.1f * scale).coerceAtLeast(1f)
    val fine = (1.25f * scale).coerceAtLeast(0.8f)
    val outline = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fineLine = Stroke(width = fine, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun point(x: Float, y: Float) = Offset(x * scale, y * scale)

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = ink, width: Float = stroke) {
        drawLine(color, point(x1, y1), point(x2, y2), width, StrokeCap.Round)
    }

    fun body(
        points: List<Pair<Float, Float>>,
        fill: Color,
        close: Boolean = true,
        lineWidth: Float = stroke,
    ) {
        val path = Path().apply {
            moveTo(points.first().first * scale, points.first().second * scale)
            points.drop(1).forEach { (x, y) -> lineTo(x * scale, y * scale) }
            if (close) close()
        }
        drawPath(path, fill)
        drawPath(path, ink, style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    fun box(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float,
        fill: Color,
        lineWidth: Float = stroke,
    ) {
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
            style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    fun dot(x: Float, y: Float, radius: Float, fill: Color = ink) {
        drawCircle(fill, radius * scale, point(x, y))
        drawCircle(ink, radius * scale, point(x, y), style = fineLine)
    }

    // Soft ground shadow keeps the illustration grounded without a filled card.
    drawOval(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = point(10f, 52f),
        size = Size(44f * scale, 7f * scale),
    )

    when (key?.lowercase()) {
        "nes" -> {
            body(listOf(8f to 34f, 56f to 34f, 56f to 50f, 8f to 50f), shell)
            line(16f, 39f, 48f, 39f)
            box(12f, 43f, 30f, 48f, 1.5f, shellLight, fine)
            box(35f, 43f, 48f, 48f, 1.5f, shellLight, fine)
            // Two chunky pads.
            box(12f, 20f, 27f, 31f, 3f, shellLight)
            line(18f, 23f, 18f, 28f, ink, fine)
            line(15.5f, 25.5f, 20.5f, 25.5f, ink, fine)
            dot(24f, 27f, 1.4f, accent)
            box(37f, 20f, 52f, 31f, 3f, shellLight)
            dot(44.5f, 25.5f, 1.8f, accent)
            dot(48f, 24f, 1.5f, secondary)
            dot(48f, 27f, 1.5f, warm)
        }

        "snes" -> {
            body(listOf(7f to 33f, 15f to 33f, 18f to 29f, 46f to 29f, 49f to 33f, 57f to 33f, 57f to 46f, 49f to 50f, 15f to 50f, 7f to 46f), shell)
            line(18f, 37f, 46f, 37f)
            box(14f, 41f, 28f, 46f, 2f, shellLight, fine)
            box(36f, 41f, 50f, 46f, 2f, shellLight, fine)
            dot(24f, 43.5f, 1.5f, accent)
            dot(40f, 43.5f, 1.5f, secondary)
            dot(44f, 43.5f, 1.5f, warm)
            // Two front controller ports.
            dot(22f, 48.5f, 1.2f, shellLight)
            dot(42f, 48.5f, 1.2f, shellLight)
        }

        "n64" -> {
            val pad = Path().apply {
                moveTo(12f * scale, 26f * scale)
                lineTo(52f * scale, 26f * scale)
                lineTo(58f * scale, 33f * scale)
                lineTo(55f * scale, 47f * scale)
                lineTo(47f * scale, 54f * scale)
                lineTo(39f * scale, 47f * scale)
                lineTo(32f * scale, 54f * scale)
                lineTo(25f * scale, 47f * scale)
                lineTo(17f * scale, 54f * scale)
                lineTo(9f * scale, 47f * scale)
                lineTo(6f * scale, 33f * scale)
                close()
            }
            drawPath(pad, shell)
            drawPath(pad, ink, style = outline)
            line(20f, 39f, 44f, 39f)
            dot(32f, 35f, 2.2f, accent)
            dot(24f, 42f, 1.9f, secondary)
            dot(40f, 42f, 1.9f, warm)
            box(27f, 29f, 37f, 32f, 1f, shellLight, fine)
            // Center grip with the analog stick.
            body(listOf(28f to 45f, 36f to 45f, 34f to 52f, 30f to 52f), shellLight, lineWidth = fine)
            dot(32f, 47f, 1.7f, accent)
        }

        "genesis" -> {
            body(listOf(7f to 31f, 44f to 31f, 58f to 36f, 56f to 48f, 12f to 48f, 6f to 42f), Color(0xFF2A2D38))
            line(14f, 35f, 39f, 35f)
            line(18f, 40f, 46f, 40f, ink, fine)
            dot(48f, 40f, 3.4f, accent)
            dot(48f, 40f, 1.3f, shellLight)
            box(10f, 44f, 18f, 47f, 1f, shellLight, fine)
            dot(34f, 44f, 1.2f, secondary)
            dot(38f, 44f, 1.2f, secondary)
        }

        "gb", "gameboy" -> {
            box(17f, 8f, 47f, 56f, 5f, shell)
            box(22f, 14f, 42f, 31f, 2f, screen)
            line(22f, 33f, 42f, 33f, ink, fine)
            // D-pad.
            line(25f, 40f, 34f, 40f)
            line(29.5f, 35.5f, 29.5f, 44.5f)
            dot(40f, 40.5f, 2.5f, accent)
            dot(44f, 37.5f, 2.5f, accent)
            line(26f, 5f, 38f, 5f)
            // Screen glare.
            line(24f, 28f, 31f, 17f, Color.White.copy(alpha = 0.16f), fine)
        }

        "gba", "gameboyadvance" -> {
            body(listOf(9f to 22f, 55f to 22f, 60f to 29f, 58f to 47f, 52f to 53f, 12f to 53f, 6f to 47f, 4f to 29f), shell)
            box(20f, 26f, 44f, 41f, 2f, screen)
            line(22f, 38f, 32f, 28f, Color.White.copy(alpha = 0.14f), fine)
            // D-pad and buttons.
            line(12f, 35f, 17f, 35f, ink, fine)
            line(14.5f, 32.5f, 14.5f, 37.5f, ink, fine)
            dot(49f, 33f, 2.2f, accent)
            dot(54f, 37f, 2.2f, accent)
            line(8f, 45f, 16f, 45f, ink, fine)
            line(46f, 45f, 56f, 45f, ink, fine)
        }

        "ps1", "playstation" -> {
            body(listOf(8f to 27f, 56f to 27f, 59f to 35f, 55f to 43f, 9f to 43f, 5f to 35f), shell)
            drawCircle(accent.copy(alpha = 0.55f), 8.5f * scale, point(32f, 35f), style = fineLine)
            drawCircle(ink, 8.5f * scale, point(32f, 35f), style = fineLine)
            line(21f, 35f, 26f, 35f, ink, fine)
            line(38f, 35f, 43f, 35f, ink, fine)
            // Compact controller.
            box(18f, 47f, 46f, 54f, 4f, shellLight)
            line(23f, 50.5f, 28f, 50.5f, ink, fine)
            line(25.5f, 48f, 25.5f, 53f, ink, fine)
            dot(38f, 50f, 1.3f, accent)
            dot(42f, 50f, 1.3f, secondary)
        }

        "psp", "playstationportable" -> {
            body(listOf(5f to 24f, 59f to 24f, 61f to 30f, 59f to 47f, 52f to 52f, 12f to 52f, 5f to 47f, 3f to 30f), shell)
            box(18f, 26f, 46f, 41f, 2f, screen)
            line(20f, 39f, 30f, 28f, Color.White.copy(alpha = 0.14f), fine)
            dot(11f, 35f, 2.4f, shellLight)
            dot(11f, 35f, 1.0f, accent)
            line(46f, 34f, 51f, 34f, ink, fine)
            dot(49f, 38f, 1.8f, accent)
            dot(53.5f, 35f, 1.8f, secondary)
            line(28f, 46f, 36f, 46f, ink, fine)
        }

        "gamecube", "gc", "ngc" -> {
            box(12f, 20f, 47f, 50f, 4f, shell)
            // Handle on top.
            val handle = Path().apply {
                moveTo(22f * scale, 20f * scale)
                cubicTo(22f * scale, 10f * scale, 38f * scale, 10f * scale, 38f * scale, 20f * scale)
            }
            drawPath(handle, ink, style = Stroke(width = 3.2f * scale, cap = StrokeCap.Round))
            drawCircle(accent.copy(alpha = 0.65f), 10f * scale, point(29.5f, 32f), style = fineLine)
            drawCircle(ink, 10f * scale, point(29.5f, 32f), style = fineLine)
            dot(29.5f, 32f, 2f, accent)
            line(16f, 44f, 23f, 44f, ink, fine)
            dot(44f, 44f, 1.4f, secondary)
            dot(40f, 44f, 1.4f, warm)
            // Controller.
            box(41f, 46f, 59f, 53f, 3f, shellLight)
            line(46f, 49.5f, 49f, 49.5f, ink, fine)
        }

        "wii" -> {
            box(22f, 10f, 43f, 51f, 2.5f, Color(0xFFE8EAF0))
            line(26f, 16f, 39f, 16f, ink, fine)
            drawCircle(accent, 1.7f * scale, point(32.5f, 20f))
            box(27f, 26f, 38f, 34f, 1f, screen, fine)
            // Remote in front.
            box(7f, 32f, 16f, 54f, 3f, shellLight)
            dot(11.5f, 38f, 1.5f, accent)
            line(9f, 44f, 14f, 44f, ink, fine)
            line(9f, 47f, 14f, 47f, ink, fine)
            line(9f, 50f, 14f, 50f, ink, fine)
            // Nunchuk cable.
            val cable = Path().apply {
                moveTo(43f * scale, 38f * scale)
                cubicTo(54f * scale, 38f * scale, 57f * scale, 48f * scale, 51f * scale, 53f * scale)
            }
            drawPath(cable, ink, style = fineLine)
            dot(50f, 54f, 2.2f, shellLight)
        }

        "3ds" -> {
            // Open clamshell.
            box(12f, 9f, 52f, 27f, 2.5f, shell)
            box(16f, 12f, 48f, 24f, 1.5f, screen)
            line(19f, 21f, 29f, 14f, Color.White.copy(alpha = 0.14f), fine)
            line(12f, 30f, 52f, 30f, ink, stroke)
            box(12f, 31f, 52f, 49f, 2.5f, shellLight)
            box(24f, 34f, 40f, 43f, 1.5f, screen)
            line(16f, 40f, 20f, 40f, ink, fine)
            line(18f, 38f, 18f, 42f, ink, fine)
            dot(44f, 39f, 2f, accent)
            dot(46.5f, 42.5f, 1.7f, secondary)
            dot(45f, 46f, 1.5f, warm)
            // Hinge pins.
            dot(14.5f, 29.5f, 1.1f, ink)
            dot(49.5f, 29.5f, 1.1f, ink)
        }

        "archive", "zip" -> {
            box(10f, 30f, 50f, 52f, 3f, shell)
            line(18f, 37f, 42f, 37f, ink, fine)
            // Cartridge stack.
            body(listOf(17f to 18f, 45f to 18f, 49f to 30f, 13f to 30f), shellLight)
            line(20f, 22f, 42f, 22f, ink, fine)
            box(23f, 24f, 39f, 28f, 1f, screen, fine)
            dot(30f, 38f, 2f, accent)
            dot(34f, 38f, 2f, secondary)
            dot(38f, 38f, 2f, warm)
        }

        else -> {
            // Original Astra controller for unknown systems.
            val pad = Path().apply {
                moveTo(12f * scale, 25f * scale)
                cubicTo(5f * scale, 25f * scale, 4f * scale, 34f * scale, 7f * scale, 42f * scale)
                cubicTo(9f * scale, 48f * scale, 15f * scale, 48f * scale, 19f * scale, 42f * scale)
                lineTo(23f * scale, 36f * scale)
                lineTo(41f * scale, 36f * scale)
                lineTo(45f * scale, 42f * scale)
                cubicTo(49f * scale, 48f * scale, 55f * scale, 48f * scale, 57f * scale, 42f * scale)
                cubicTo(60f * scale, 34f * scale, 59f * scale, 25f * scale, 52f * scale, 25f * scale)
                close()
            }
            drawPath(pad, shell)
            drawPath(pad, ink, style = outline)
            line(14f, 32f, 22f, 32f, ink, fine)
            line(18f, 28f, 18f, 36f, ink, fine)
            dot(46f, 29f, 2f, accent)
            dot(50f, 33f, 2f, secondary)
            dot(46f, 35f, 1.7f, warm)
            dot(42f, 32f, 1.5f, accent)
        }
    }
}

/**
 * Public-domain wordmarks from Wikimedia Commons. They are rendered on a light
 * plate so both the black and color versions stay legible on the dark shell.
 * See docs/platform-logos.md for the per-file sources.
 */
private val PlatformLogoArt: Map<String, Int> = mapOf(
    "nes" to R.drawable.platform_nes,
    "snes" to R.drawable.platform_snes,
    "n64" to R.drawable.platform_n64,
    "gb" to R.drawable.platform_gb,
    "gba" to R.drawable.platform_gba,
    "genesis" to R.drawable.platform_genesis,
    "sms" to R.drawable.platform_sms,
    "gamegear" to R.drawable.platform_gamegear,
    "ps1" to R.drawable.platform_ps1,
    "gamecube" to R.drawable.platform_gamecube,
    "wii" to R.drawable.platform_wii,
    "3ds" to R.drawable.platform_3ds,
)

/** Letter marks for platforms without a usable public-domain wordmark. */
private val PlatformLetterMarks: Map<String, String> = mapOf(
    "psp" to "PSP",
    "gcwii" to "GC\nWii",
)

/**
 * Decorative platform badge used on the Emulation shelf and empty state. Real
 * wordmarks get a light plate; hand-drawn art keeps its own dark backing so it
 * stays readable on selected chips.
 */
@Composable
fun ConsoleBadge(
    platformKey: String?,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
) {
    val key = platformKey?.lowercase(Locale.US)
    val logo = key?.let(PlatformLogoArt::get)
    val letterMark = key?.let(PlatformLetterMarks::get)
    val shape = RoundedCornerShape(size * 0.28f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                if (logo != null || letterMark != null) {
                    Brush.verticalGradient(
                        listOf(Color(0xFFFDFEFF), Color(0xFFE7EBF3)),
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            DeckColors.Background.copy(alpha = 0.54f),
                            DeckColors.Background.copy(alpha = 0.54f),
                        ),
                    )
                },
            )
            .border(
                1.dp,
                if (logo != null || letterMark != null) {
                    Color.White.copy(alpha = 0.30f)
                } else {
                    DeckColors.StrokeMedium
                },
                shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            logo != null -> Image(
                painter = painterResource(logo),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.10f),
                contentScale = ContentScale.Fit,
            )

            letterMark != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = letterMark,
                    color = if (key == "psp") Color(0xFF0B63C5) else Color(0xFF232733),
                    fontSize = (size.value * if (letterMark.contains('\n')) 0.22f else 0.27f).sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = if (key == "psp") FontStyle.Italic else FontStyle.Normal,
                    lineHeight = (size.value * 0.21f).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }

            else -> ConsoleArt(platformKey, Modifier.size(size * 0.78f))
        }
    }
}
