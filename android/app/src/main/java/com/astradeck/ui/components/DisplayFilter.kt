package com.astradeck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Shell-only display treatments. These draw over Astra's own UI; they do
 * not reach into an emulator's SurfaceView, so emulator video is never
 * filtered. The Appearance screen states this limitation next to the chips.
 */
enum class DeckDisplayFilter(
    val key: String,
    val label: String,
    val summary: String,
) {
    NONE("none", "None", "No shell treatment."),
    SCANLINES("scanlines", "Scanlines", "Fine horizontal lines across the shell."),
    APERTURE("aperture", "Aperture", "RGB grille and line mask."),
    PHOSPHOR("phosphor", "Phosphor", "Soft bloom tint and a deep vignette."),
    SOFT("soft", "Soft", "Gentle vignette and lifted blacks."),
    ;

    companion object {
        fun fromKey(key: String?): DeckDisplayFilter =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

@Composable
fun DisplayFilterOverlay(
    filter: DeckDisplayFilter,
    modifier: Modifier = Modifier,
) {
    if (filter == DeckDisplayFilter.NONE) return

    Canvas(modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        when (filter) {
            DeckDisplayFilter.NONE -> Unit
            DeckDisplayFilter.SCANLINES -> drawScanlines(
                alpha = 0.16f,
                step = 4.dp.toPx(),
            )
            DeckDisplayFilter.APERTURE -> {
                drawApertureGrille()
                drawScanlines(alpha = 0.10f, step = 3.dp.toPx())
                drawVignette(strength = 0.20f)
            }
            DeckDisplayFilter.PHOSPHOR -> {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF5BE4D2).copy(alpha = 0.045f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = size.width * 0.62f,
                    ),
                )
                drawScanlines(alpha = 0.055f, step = 3.dp.toPx())
                drawVignette(strength = 0.38f)
            }
            DeckDisplayFilter.SOFT -> {
                drawRect(Color.Black.copy(alpha = 0.035f))
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.025f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.06f),
                        ),
                    ),
                )
                drawVignette(strength = 0.26f)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawScanlines(
    alpha: Float,
    step: Float,
) {
    val line = 1.dp.toPx().coerceAtLeast(1f)
    var y = 0f
    while (y < size.height) {
        drawRect(
            color = Color.Black.copy(alpha = alpha),
            topLeft = Offset(0f, y),
            size = Size(size.width, line),
        )
        y += step.coerceAtLeast(line + 0.5f)
    }
    // A faint bright line under each dark line keeps the mask from looking
    // like a flat dimmer.
    var highlight = step * 0.55f
    while (highlight < size.height) {
        drawRect(
            color = Color.White.copy(alpha = alpha * 0.18f),
            topLeft = Offset(0f, highlight),
            size = Size(size.width, line * 0.6f),
        )
        highlight += step
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawApertureGrille() {
    val stripe = 2.dp.toPx().coerceAtLeast(1.5f)
    var x = 0f
    var index = 0
    val tint = arrayOf(
        Color(0xFFFF3B4E).copy(alpha = 0.030f),
        Color(0xFF37D67A).copy(alpha = 0.028f),
        Color(0xFF4C7DFF).copy(alpha = 0.034f),
    )
    while (x < size.width) {
        drawRect(
            color = tint[index % tint.size],
            topLeft = Offset(x, 0f),
            size = Size(stripe, size.height),
        )
        x += stripe
        index += 1
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawVignette(strength: Float) {
    drawRect(
        Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                Color.Black.copy(alpha = strength * 0.45f),
                Color.Black.copy(alpha = strength),
            ),
            center = Offset(size.width * 0.5f, size.height * 0.48f),
            radius = size.width * 0.72f,
        ),
    )
    drawRect(
        Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = strength * 0.55f),
                Color.Transparent,
                Color.Black.copy(alpha = strength * 0.55f),
            ),
        ),
    )
}
