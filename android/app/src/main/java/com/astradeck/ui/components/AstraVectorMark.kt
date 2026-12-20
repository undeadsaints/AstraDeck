package com.astradeck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.astradeck.ui.theme.DeckPalette
import com.astradeck.ui.theme.LocalDeckPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Astra's 0.8 vector mark, drawn entirely in Compose. It is a faceted "A" made
 * of two tapered blades and an angular crossbar, capped by a four-point star
 * in place of the apex. No raster artwork, video, or third-party assets are
 * bundled for it; the header badge and the cold-start sequence share the same
 * geometry in a 108 x 108 design space.
 */
internal const val ASTRA_MARK_SPACE = 108f
internal val ASTRA_STAR_CENTER = Offset(54f, 24f)

private const val ASTRA_BLADE_TIP_Y = 33f
private const val ASTRA_BLADE_BASE_Y = 93f
private const val ASTRA_BLADE_REVEAL_TOP = 30f

internal fun astraLeftBladePath(): Path = Path().apply {
    moveTo(52f, ASTRA_BLADE_TIP_Y)
    lineTo(15f, ASTRA_BLADE_BASE_Y)
    lineTo(31f, ASTRA_BLADE_BASE_Y)
    lineTo(54f, 42f)
    close()
}

internal fun astraRightBladePath(): Path = Path().apply {
    moveTo(56f, ASTRA_BLADE_TIP_Y)
    lineTo(93f, ASTRA_BLADE_BASE_Y)
    lineTo(77f, ASTRA_BLADE_BASE_Y)
    lineTo(54f, 42f)
    close()
}

internal fun astraCrossbarPath(): Path = Path().apply {
    moveTo(41f, 63f)
    lineTo(67f, 63f)
    lineTo(72f, 73f)
    lineTo(36f, 73f)
    close()
}

internal fun astraSparkPath(
    center: Offset = ASTRA_STAR_CENTER,
    outer: Float = 15f,
    inner: Float = 4.3f,
): Path {
    val path = Path()
    var angle = -90.0
    for (index in 0 until 8) {
        val radius = if (index % 2 == 0) outer else inner
        val radians = angle * PI / 180.0
        val x = center.x + radius * cos(radians).toFloat()
        val y = center.y + radius * sin(radians).toFloat()
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        angle += 45.0
    }
    path.close()
    return path
}

/**
 * Draws the emblem in the 108 x 108 design space. The stage parameters let the
 * boot sequence build it up in place: blades rise from their base, the
 * crossbar sweeps across, the star ignites, and a light sheen passes over the
 * finished mark. The static logo simply uses the defaults.
 */
internal fun DrawScope.drawAstraEmblem(
    palette: DeckPalette,
    bladeLeft: Float = 1f,
    bladeRight: Float = 1f,
    crossbar: Float = 1f,
    spark: Float = 1f,
    sheen: Float = -1f,
    glow: Float = 1f,
    pulse: Float = 0f,
) {
    if (glow > 0f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.accent.copy(alpha = 0.22f * glow + 0.05f * pulse * glow),
                    Color.Transparent,
                ),
                center = Offset(54f, 48f),
                radius = 62f,
            ),
            radius = 62f,
            center = Offset(54f, 48f),
        )
    }

    val leftPath = astraLeftBladePath()
    val rightPath = astraRightBladePath()
    val crossPath = astraCrossbarPath()
    val outline = Stroke(width = 0.85f, join = StrokeJoin.Round)

    if (bladeLeft > 0f) {
        val progress = bladeLeft.coerceIn(0f, 1f)
        val edgeY = ASTRA_BLADE_BASE_Y -
            (ASTRA_BLADE_BASE_Y - ASTRA_BLADE_REVEAL_TOP) * progress
        clipPath(leftPath) {
            clipRect(0f, edgeY, ASTRA_MARK_SPACE, ASTRA_MARK_SPACE) {
                drawPath(
                    path = leftPath,
                    brush = Brush.linearGradient(
                        colors = listOf(palette.accentBright, palette.accent, palette.accentDeep),
                        start = Offset(52f, ASTRA_BLADE_TIP_Y),
                        end = Offset(19f, ASTRA_BLADE_BASE_Y),
                    ),
                )
                drawPath(
                    path = leftPath,
                    color = palette.textPrimary.copy(alpha = 0.22f),
                    style = outline,
                )
                drawLine(
                    color = palette.textPrimary.copy(alpha = 0.16f),
                    start = Offset(50f, 42f),
                    end = Offset(24f, 90f),
                    strokeWidth = 0.8f,
                    cap = StrokeCap.Round,
                )
            }
            if (progress < 1f) {
                drawLine(
                    color = palette.textPrimary.copy(alpha = 0.78f),
                    start = Offset(0f, edgeY),
                    end = Offset(ASTRA_MARK_SPACE, edgeY),
                    strokeWidth = 1.3f,
                )
            }
        }
    }

    if (bladeRight > 0f) {
        val progress = bladeRight.coerceIn(0f, 1f)
        val edgeY = ASTRA_BLADE_BASE_Y -
            (ASTRA_BLADE_BASE_Y - ASTRA_BLADE_REVEAL_TOP) * progress
        clipPath(rightPath) {
            clipRect(0f, edgeY, ASTRA_MARK_SPACE, ASTRA_MARK_SPACE) {
                drawPath(
                    path = rightPath,
                    brush = Brush.linearGradient(
                        colors = listOf(palette.accentBright, palette.accent, palette.secondary),
                        start = Offset(56f, ASTRA_BLADE_TIP_Y),
                        end = Offset(89f, ASTRA_BLADE_BASE_Y),
                    ),
                )
                drawPath(
                    path = rightPath,
                    color = palette.textPrimary.copy(alpha = 0.22f),
                    style = outline,
                )
                drawLine(
                    color = palette.textPrimary.copy(alpha = 0.16f),
                    start = Offset(58f, 42f),
                    end = Offset(84f, 90f),
                    strokeWidth = 0.8f,
                    cap = StrokeCap.Round,
                )
            }
            if (progress < 1f) {
                drawLine(
                    color = palette.textPrimary.copy(alpha = 0.78f),
                    start = Offset(0f, edgeY),
                    end = Offset(ASTRA_MARK_SPACE, edgeY),
                    strokeWidth = 1.3f,
                )
            }
        }
    }

    if (crossbar > 0f) {
        val progress = crossbar.coerceIn(0f, 1f)
        val sweepX = 12f + (96f - 12f) * progress
        clipPath(crossPath) {
            clipRect(0f, 0f, sweepX, ASTRA_MARK_SPACE) {
                drawPath(
                    path = crossPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(palette.accent, palette.accentBright, palette.secondary),
                        startX = 36f,
                        endX = 72f,
                    ),
                )
                drawPath(
                    path = crossPath,
                    color = palette.textPrimary.copy(alpha = 0.24f),
                    style = outline,
                )
            }
            if (progress < 1f) {
                drawLine(
                    color = palette.textPrimary.copy(alpha = 0.78f),
                    start = Offset(sweepX, 0f),
                    end = Offset(sweepX, ASTRA_MARK_SPACE),
                    strokeWidth = 1.3f,
                )
            }
        }
    }

    if (spark > 0f) {
        val ignite = spark.coerceIn(0f, 1f)
        val starScale = 0.35f + 0.65f * ignite
        val center = ASTRA_STAR_CENTER
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.accentBright.copy(alpha = (0.42f + 0.14f * pulse) * ignite),
                    palette.accent.copy(alpha = 0.16f * ignite),
                    Color.Transparent,
                ),
                center = center,
                radius = 32f,
            ),
            radius = 32f,
            center = center,
        )
        withTransform({ scale(starScale, starScale, center) }) {
            drawPath(
                path = astraSparkPath(),
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, palette.accentBright, palette.accent),
                    center = center,
                    radius = 15f,
                ),
            )
        }
        if (ignite < 1f) {
            val reach = 16f + 16f * ignite
            val rayAlpha = (1f - ignite) * 0.75f
            drawLine(
                color = palette.textPrimary.copy(alpha = rayAlpha),
                start = Offset(center.x - reach, center.y),
                end = Offset(center.x + reach, center.y),
                strokeWidth = 1f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = palette.textPrimary.copy(alpha = rayAlpha),
                start = Offset(center.x, center.y - reach),
                end = Offset(center.x, center.y + reach),
                strokeWidth = 1f,
                cap = StrokeCap.Round,
            )
        }
    }

    if (sheen in 0f..1f) {
        val sweepX = -32f + 172f * sheen
        val band = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.46f),
                Color.Transparent,
            ),
            startX = sweepX - 25f,
            endX = sweepX + 25f,
        )
        listOf(leftPath, rightPath, crossPath).forEach { path ->
            clipPath(path) {
                drawRect(
                    brush = band,
                    topLeft = Offset(sweepX - 25f, 0f),
                    size = Size(50f, ASTRA_MARK_SPACE),
                )
            }
        }
    }
}

/** Full logo tile: deep plate, soft halo, emblem, gradient rim. 108-space. */
internal fun DrawScope.drawAstraMarkTile(palette: DeckPalette) {
    val corner = CornerRadius(24f, 24f)
    val platePath = Path().apply {
        addRoundRect(
            RoundRect(
                left = 2f,
                top = 2f,
                right = 106f,
                bottom = 106f,
                topLeftCornerRadius = corner,
                topRightCornerRadius = corner,
                bottomRightCornerRadius = corner,
                bottomLeftCornerRadius = corner,
            ),
        )
    }
    clipPath(platePath) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    lerp(palette.background, palette.accentDeep, 0.58f),
                    lerp(palette.background, Color.Black, 0.30f),
                ),
                start = Offset(0f, 0f),
                end = Offset(0f, 108f),
            ),
            topLeft = Offset.Zero,
            size = Size(ASTRA_MARK_SPACE, ASTRA_MARK_SPACE),
        )
        // Faint diagonal facet in the upper-left corner of the plate.
        drawPath(
            path = Path().apply {
                moveTo(2f, 2f)
                lineTo(62f, 2f)
                lineTo(2f, 62f)
                close()
            },
            color = palette.textPrimary.copy(alpha = 0.045f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.accent.copy(alpha = 0.26f), Color.Transparent),
                center = Offset(54f, 46f),
                radius = 56f,
            ),
            radius = 56f,
            center = Offset(54f, 46f),
        )
        drawAstraEmblem(palette, glow = 0f)
    }
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                palette.accentBright.copy(alpha = 0.65f),
                palette.textPrimary.copy(alpha = 0.14f),
                palette.secondary.copy(alpha = 0.36f),
            ),
            start = Offset(0f, 0f),
            end = Offset(108f, 108f),
        ),
        topLeft = Offset(2f, 2f),
        size = Size(104f, 104f),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 1.6f),
    )
}

/**
 * The 0.8 shell mark as a theme-aware vector tile. Replaces the old raster
 * badge wherever [AstraMark] or the default brand emblem is shown.
 */
@Composable
fun AstraVectorMark(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22),
) {
    val palette = LocalDeckPalette.current
    Canvas(modifier.clip(shape)) {
        val scale = size.minDimension / ASTRA_MARK_SPACE
        if (scale <= 0f) return@Canvas
        val dx = (size.width - ASTRA_MARK_SPACE * scale) / 2f
        val dy = (size.height - ASTRA_MARK_SPACE * scale) / 2f
        withTransform({
            translate(dx, dy)
            scale(scale, scale, Offset.Zero)
        }) {
            drawAstraMarkTile(palette)
        }
    }
}
