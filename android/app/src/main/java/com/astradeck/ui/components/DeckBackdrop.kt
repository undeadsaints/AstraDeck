package com.astradeck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.astradeck.ui.theme.AmbientArtworkLevel
import com.astradeck.ui.theme.DeckArtwork
import com.astradeck.ui.theme.DeckBackdropStyle
import com.astradeck.ui.theme.LocalDeckPalette
import com.astradeck.ui.theme.LocalDeckStyle

/**
 * Theme-aware backdrop. The palette and geometry always come from the active
 * theme; optionally an original illustrated scene (or a user image from a theme
 * pack) sits underneath the procedural light, grid, scanline, petal, or halftone
 * layer. When [ambientLevel] is enabled and a focused game has cached cover art,
 * a blurred wash of that cover layers between the theme artwork and the
 * procedural light. Nothing is animated per frame.
 */
@Composable
fun DeckBackdrop(
    modifier: Modifier = Modifier,
    ambientCoverPath: String? = null,
    ambientLevel: AmbientArtworkLevel = AmbientArtworkLevel.OFF,
) {
    val palette = LocalDeckPalette.current
    val style = LocalDeckStyle.current
    val hasArtwork = style.artwork != DeckArtwork.NONE || !style.artworkPath.isNullOrBlank()

    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(palette.background)
        }

        if (hasArtwork) {
            ThemeArtwork(
                artwork = style.artwork,
                artworkPath = style.artworkPath,
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(Modifier.fillMaxSize()) {
                val scrim = style.artworkScrim.coerceIn(0f, 0.92f)
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.background.copy(alpha = scrim * 0.86f),
                            palette.background.copy(alpha = scrim * 0.93f),
                            palette.background.copy(alpha = scrim),
                            palette.background.copy(alpha = (scrim + 0.12f).coerceAtMost(0.96f)),
                        ),
                    ),
                )
            }
        }

        AmbientArtwork(
            coverPath = ambientCoverPath,
            level = ambientLevel,
            modifier = Modifier.fillMaxSize(),
        )

        Canvas(Modifier.fillMaxSize()) {
            when (style.backdrop) {
            DeckBackdropStyle.AURORA -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowA.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.10f, -size.height * 0.08f),
                        radius = size.width * 0.72f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowB.copy(alpha = 0.075f), Color.Transparent),
                        center = Offset(size.width * 0.96f, size.height * 0.10f),
                        radius = size.width * 0.62f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowC.copy(alpha = 0.05f), Color.Transparent),
                        center = Offset(size.width * 0.55f, size.height * 1.05f),
                        radius = size.width * 0.70f,
                    ),
                )
                drawGrid(palette.textPrimary.copy(alpha = 0.012f), 72f)
            }

            DeckBackdropStyle.STATION -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowA.copy(alpha = 0.13f), Color.Transparent),
                        center = Offset(size.width * 0.08f, -size.height * 0.04f),
                        radius = size.width * 0.78f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowB.copy(alpha = 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.98f, size.height * 0.06f),
                        radius = size.width * 0.66f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowC.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.42f, size.height * 1.02f),
                        radius = size.width * 0.62f,
                    ),
                )
                drawGrid(palette.strokeSubtle, 56f)

                // Receding station rails and cross-ties near the horizon.
                val horizon = size.height * 0.70f
                val rail = palette.accent.copy(alpha = 0.055f)
                var tie = 1
                while (tie <= 12) {
                    val t = tie / 12f
                    val y = horizon + (size.height - horizon) * t * t
                    drawLine(
                        color = rail,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.2f,
                    )
                    tie += 1
                }
                var railX = -size.width
                while (railX <= size.width * 2f) {
                    drawLine(
                        color = rail,
                        start = Offset(size.width * 0.5f, horizon),
                        end = Offset(railX, size.height),
                        strokeWidth = 1.2f,
                    )
                    railX += size.width / 11f
                }
                drawLine(
                    color = palette.accent.copy(alpha = 0.20f),
                    start = Offset(0f, horizon),
                    end = Offset(size.width, horizon),
                    strokeWidth = 1.2f,
                )
            }

            DeckBackdropStyle.CONSOLE -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowA.copy(alpha = 0.11f), Color.Transparent),
                        center = Offset(size.width * 0.18f, -size.height * 0.10f),
                        radius = size.width * 0.74f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowB.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.78f),
                        radius = size.width * 0.58f,
                    ),
                )
            }

            DeckBackdropStyle.ARCADE -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowA.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.08f, -size.height * 0.02f),
                        radius = size.width * 0.76f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowB.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.96f, size.height * 0.16f),
                        radius = size.width * 0.60f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowC.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.48f, size.height * 1.04f),
                        radius = size.width * 0.66f,
                    ),
                )

                // A receding cabinet floor plus faint CRT scanlines.
                val horizon = size.height * 0.66f
                val rail = palette.secondary.copy(alpha = 0.06f)
                var tie = 1
                while (tie <= 11) {
                    val t = tie / 11f
                    val y = horizon + (size.height - horizon) * t * t
                    drawLine(
                        color = rail,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.1f,
                    )
                    tie += 1
                }
                var railX = -size.width
                while (railX <= size.width * 2f) {
                    drawLine(
                        color = rail,
                        start = Offset(size.width * 0.5f, horizon),
                        end = Offset(railX, size.height),
                        strokeWidth = 1.1f,
                    )
                    railX += size.width / 12f
                }
                drawLine(
                    color = palette.accent.copy(alpha = 0.16f),
                    start = Offset(0f, horizon),
                    end = Offset(size.width, horizon),
                    strokeWidth = 1.2f,
                )
                drawScanlines(palette.textPrimary.copy(alpha = 0.015f), 4f)
            }

            DeckBackdropStyle.BLOOM -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowA.copy(alpha = 0.13f), Color.Transparent),
                        center = Offset(size.width * 0.10f, size.height * 0.04f),
                        radius = size.width * 0.80f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowB.copy(alpha = 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.94f, size.height * 0.34f),
                        radius = size.width * 0.62f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowC.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.42f, size.height * 1.02f),
                        radius = size.width * 0.68f,
                    ),
                )

                // Soft drifting petals, drawn as translucent ovals.
                val petal = palette.accent.copy(alpha = 0.05f)
                val petalLight = palette.textPrimary.copy(alpha = 0.025f)
                drawPetal(petal, 0.12f, 0.20f, 0.26f, 0.10f, -24f)
                drawPetal(petalLight, 0.86f, 0.14f, 0.18f, 0.07f, 32f)
                drawPetal(petal, 0.90f, 0.56f, 0.22f, 0.085f, -12f)
                drawPetal(petalLight, 0.16f, 0.78f, 0.30f, 0.11f, 18f)
                drawPetal(petal, 0.62f, 0.90f, 0.16f, 0.06f, -38f)
                drawCircle(
                    color = palette.glowB.copy(alpha = 0.035f),
                    radius = size.width * 0.20f,
                    center = Offset(size.width * 0.78f, size.height * 0.86f),
                )
                drawCircle(
                    color = palette.glowA.copy(alpha = 0.03f),
                    radius = size.width * 0.11f,
                    center = Offset(size.width * 0.30f, size.height * 0.52f),
                )
            }

            DeckBackdropStyle.HALFTONE -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowA.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.20f, -size.height * 0.06f),
                        radius = size.width * 0.78f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowB.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.96f, size.height * 0.54f),
                        radius = size.width * 0.64f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(palette.glowC.copy(alpha = 0.06f), Color.Transparent),
                        center = Offset(size.width * 0.34f, size.height * 1.02f),
                        radius = size.width * 0.60f,
                    ),
                )
                drawHalftone(palette.textPrimary.copy(alpha = 0.032f), 20f)
            }
        }

        drawRect(
            Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.34f)),
                startY = size.height * 0.56f,
            ),
        )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGrid(
    color: Color,
    stepDp: Float,
) {
    val step = stepDp * density
    var x = 0f
    while (x <= size.width) {
        drawLine(
            color = color,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1f,
        )
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f,
        )
        y += step
    }
}

/** Faint horizontal CRT lines for the Arcade theme. */
private fun DrawScope.drawScanlines(color: Color, stepDp: Float) {
    val step = stepDp * density
    var y = 0f
    while (y <= size.height) {
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f,
        )
        y += step
    }
}

/** Soft rotated blossom petal for the Hanami theme. */
private fun DrawScope.drawPetal(
    color: Color,
    centerX: Float,
    centerY: Float,
    widthFraction: Float,
    heightFraction: Float,
    degrees: Float,
) {
    val center = Offset(size.width * centerX, size.height * centerY)
    val width = size.width * widthFraction
    val height = size.width * heightFraction
    rotate(degrees, center) {
        drawOval(
            color = color,
            topLeft = Offset(center.x - width / 2f, center.y - height / 2f),
            size = Size(width, height),
        )
    }
}

/** Comic-print dot screen for the Toon theme. */
private fun DrawScope.drawHalftone(color: Color, stepDp: Float) {
    val step = stepDp * density
    var row = 0
    var y = 0f
    while (y <= size.height) {
        var x = if (row % 2 == 0) 0f else step / 2f
        val progress = (y / size.height).coerceIn(0f, 1f)
        val radius = step * (0.055f + progress * 0.075f)
        while (x <= size.width) {
            drawCircle(color = color, radius = radius, center = Offset(x, y))
            x += step
        }
        y += step
        row += 1
    }
}
