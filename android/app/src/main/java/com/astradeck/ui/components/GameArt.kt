package com.astradeck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import com.astradeck.model.ArtMotif
import com.astradeck.model.Game
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class ArtVariant {
    Hero,
    Landscape,
    Portrait,
}

/**
 * Cover art for a library item. When the box art scraper has cached a cover,
 * the real artwork is drawn over the procedural composition; otherwise the
 * deterministic art below remains the default. No artwork ships with the app.
 */
@Composable
fun GameArt(
    game: Game,
    variant: ArtVariant,
    modifier: Modifier = Modifier,
) {
    val path = LocalBoxArtPaths.current[game.id]
    if (path == null) {
        Canvas(modifier) {
            drawGameArt(game, variant)
        }
        return
    }

    val maxDimension = when (variant) {
        ArtVariant.Portrait -> 540
        ArtVariant.Landscape -> 720
        ArtVariant.Hero -> 1000
    }
    var cover by remember(path, maxDimension) {
        mutableStateOf(BoxArtBitmapCache.peek(path, maxDimension))
    }
    LaunchedEffect(path, maxDimension) {
        if (cover == null) {
            cover = BoxArtBitmapCache.load(path, maxDimension)
        }
    }

    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            drawGameArt(game, variant)
        }
        val bitmap = cover
        if (bitmap != null) {
            if (variant == ArtVariant.Hero) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 0.22f,
                )
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

private fun DrawScope.drawGameArt(game: Game, variant: ArtVariant) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val base = game.palette[0]
    val deep = game.palette[1]
    val accent = game.palette.getOrElse(2) { base }
    val random = Random(game.id.hashCode())

    drawRect(
        Brush.linearGradient(
            colors = listOf(base, lerp(base, deep, 0.62f), deep),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
    )

    when (game.motif) {
        ArtMotif.PEAKS -> drawPeaks(w, h, game, deep, accent, random)
        ArtMotif.CITY -> drawCity(w, h, game, base, deep, accent, random)
        ArtMotif.ORBIT -> drawOrbit(w, h, game, deep, accent, random)
        ArtMotif.FOREST -> drawForest(w, h, game, deep, accent, random)
        ArtMotif.WAVES -> drawWaves(w, h, game, deep, accent, random)
        ArtMotif.EMBER -> drawEmber(w, h, game, deep, accent, random)
    }

    // Universal light, vignette, and grain.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(w * 0.12f, h * 0.02f),
            radius = max(w, h) * 0.55f,
        ),
        radius = max(w, h) * 0.55f,
        center = Offset(w * 0.12f, h * 0.02f),
    )
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
            center = Offset(w * 0.5f, h * 0.45f),
            radius = max(w, h) * 0.78f,
        ),
    )
    drawRect(
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f)),
            startY = h * 0.55f,
        ),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.035f),
        start = Offset(w * 0.08f, -h * 0.1f),
        end = Offset(w * 0.52f, h * 1.1f),
        strokeWidth = w * 0.08f,
    )

    val grain = if (variant == ArtVariant.Portrait) 46 else 72
    repeat(grain) {
        val x = random.nextFloat() * w
        val y = random.nextFloat() * h
        val radius = (random.nextFloat() * 1.4f + 0.3f) * (w / 360f).coerceAtLeast(0.5f)
        drawCircle(
            color = Color.White.copy(alpha = random.nextFloat() * 0.05f),
            radius = radius,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawPeaks(
    w: Float,
    h: Float,
    game: Game,
    deep: Color,
    accent: Color,
    random: Random,
) {
    val sunCenter = Offset(w * (0.62f + random.nextFloat() * 0.12f), h * 0.30f)
    val sunRadius = min(w, h) * 0.16f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = 0.55f),
                accent.copy(alpha = 0.16f),
                Color.Transparent,
            ),
            center = sunCenter,
            radius = sunRadius * 2.8f,
        ),
        radius = sunRadius * 2.8f,
        center = sunCenter,
    )
    drawCircle(accent.copy(alpha = 0.92f), sunRadius, sunCenter)

    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, accent.copy(alpha = 0.14f), Color.Transparent),
            startX = 0f,
            endX = w,
        ),
        topLeft = Offset(0f, h * 0.42f),
        size = Size(w, h * 0.1f),
    )

    val layers = listOf(
        Triple(0.54f, 0.13f, lerp(game.palette[0], deep, 0.30f)),
        Triple(0.64f, 0.19f, lerp(deep, Color.Black, 0.08f)),
        Triple(0.76f, 0.24f, lerp(deep, Color.Black, 0.28f)),
        Triple(0.90f, 0.18f, Color.Black.copy(alpha = 0.62f)),
    )

    layers.forEachIndexed { index, layer ->
        val baseY = h * layer.first
        val amplitude = h * layer.second
        val path = Path()
        path.moveTo(0f, h)
        path.lineTo(0f, baseY)
        val steps = 9
        val ridgeRandom = Random(game.id.hashCode() + index * 97)
        var previousY = baseY
        for (step in 1..steps) {
            val x = w * step / steps
            val spike = if (step % 2 == 0) 1f else 0.52f
            val y = baseY - ridgeRandom.nextFloat() * amplitude * spike
            val controlX = w * (step - 0.5f) / steps
            path.quadraticBezierTo(controlX, previousY, x, y)
            previousY = y
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, layer.third)
    }

    // A thin snow line catches the light on the nearest ridge.
    val rim = Path()
    rim.moveTo(w * 0.05f, h * 0.86f)
    rim.quadraticBezierTo(w * 0.32f, h * 0.74f, w * 0.58f, h * 0.84f)
    rim.quadraticBezierTo(w * 0.82f, h * 0.92f, w, h * 0.80f)
    drawPath(
        rim,
        accent.copy(alpha = 0.16f),
        style = Stroke(width = (h * 0.008f).coerceAtLeast(1f)),
    )
}

private fun DrawScope.drawCity(
    w: Float,
    h: Float,
    game: Game,
    base: Color,
    deep: Color,
    accent: Color,
    random: Random,
) {
    val moonCenter = Offset(w * 0.72f, h * 0.24f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.32f), Color.Transparent),
            center = moonCenter,
            radius = min(w, h) * 0.5f,
        ),
        radius = min(w, h) * 0.5f,
        center = moonCenter,
    )
    drawCircle(accent.copy(alpha = 0.85f), min(w, h) * 0.08f, moonCenter)

    // Light beam behind the skyline.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
            startY = h * 0.12f,
            endY = h * 0.78f,
        ),
        topLeft = Offset(w * 0.44f, h * 0.12f),
        size = Size(w * 0.18f, h * 0.66f),
    )

    var x = -w * 0.02f
    while (x < w) {
        val buildingWidth = w * (0.035f + random.nextFloat() * 0.055f)
        val buildingHeight = h * (0.18f + random.nextFloat() * 0.44f)
        val top = h - buildingHeight
        val tone = lerp(deep, base, random.nextFloat() * 0.35f).copy(alpha = 0.92f)
        drawRect(
            color = tone,
            topLeft = Offset(x, top),
            size = Size(buildingWidth, buildingHeight),
        )
        drawLine(
            color = accent.copy(alpha = 0.18f),
            start = Offset(x + 1f, top),
            end = Offset(x + buildingWidth - 1f, top),
            strokeWidth = (h * 0.004f).coerceAtLeast(1f),
        )

        val columns = 2 + random.nextInt(3)
        val rows = (buildingHeight / (h * 0.055f)).toInt().coerceIn(1, 8)
        repeat(columns) { column ->
            repeat(rows) { row ->
                if (random.nextFloat() > 0.55f) {
                    val windowX = x + buildingWidth * (column + 1) / (columns + 1)
                    val windowY = top + h * 0.03f + row * h * 0.05f
                    drawRect(
                        color = accent.copy(alpha = 0.18f + random.nextFloat() * 0.45f),
                        topLeft = Offset(windowX - w * 0.004f, windowY),
                        size = Size(w * 0.008f, h * 0.012f),
                    )
                }
            }
        }
        x += buildingWidth + w * 0.008f
    }

    drawRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = Offset(0f, h * 0.94f),
        size = Size(w, h * 0.06f),
    )
    drawLine(
        color = accent.copy(alpha = 0.28f),
        start = Offset(0f, h * 0.94f),
        end = Offset(w, h * 0.94f),
        strokeWidth = (h * 0.006f).coerceAtLeast(1f),
    )
}

private fun DrawScope.drawOrbit(
    w: Float,
    h: Float,
    game: Game,
    deep: Color,
    accent: Color,
    random: Random,
) {
    repeat(80) {
        val x = random.nextFloat() * w
        val y = random.nextFloat() * h
        val radius = random.nextFloat() * 1.6f + 0.4f
        drawCircle(
            color = Color.White.copy(alpha = 0.2f + random.nextFloat() * 0.65f),
            radius = radius,
            center = Offset(x, y),
        )
    }

    val planetRadius = min(w, h) * 0.27f
    val planetCenter = Offset(w * 0.64f, h * 0.43f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lerp(accent, Color.White, 0.32f),
                accent,
                lerp(accent, deep, 0.72f),
                deep,
            ),
            center = Offset(planetCenter.x - planetRadius * 0.34f, planetCenter.y - planetRadius * 0.38f),
            radius = planetRadius * 1.55f,
        ),
        radius = planetRadius,
        center = planetCenter,
    )

    rotate(degrees = -18f, pivot = planetCenter) {
        drawOval(
            color = accent.copy(alpha = 0.38f),
            topLeft = Offset(planetCenter.x - planetRadius * 1.55f, planetCenter.y - planetRadius * 0.34f),
            size = Size(planetRadius * 3.1f, planetRadius * 0.68f),
            style = Stroke(width = (min(w, h) * 0.008f).coerceAtLeast(1f)),
        )
        drawOval(
            color = Color.White.copy(alpha = 0.12f),
            topLeft = Offset(planetCenter.x - planetRadius * 1.2f, planetCenter.y - planetRadius * 0.2f),
            size = Size(planetRadius * 2.4f, planetRadius * 0.4f),
            style = Stroke(width = (min(w, h) * 0.004f).coerceAtLeast(1f)),
        )
    }

    drawCircle(
        color = accent.copy(alpha = 0.85f),
        radius = min(w, h) * 0.024f,
        center = Offset(w * 0.28f, h * 0.22f),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = min(w, h) * 0.012f,
        center = Offset(w * 0.82f, h * 0.70f),
    )
}

private fun DrawScope.drawForest(
    w: Float,
    h: Float,
    game: Game,
    deep: Color,
    accent: Color,
    random: Random,
) {
    val moon = Offset(w * 0.70f, h * 0.24f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
            center = moon,
            radius = min(w, h) * 0.55f,
        ),
        radius = min(w, h) * 0.55f,
        center = moon,
    )
    drawCircle(accent.copy(alpha = 0.8f), min(w, h) * 0.10f, moon)

    val layers = listOf(
        Triple(0.60f, 0.16f, lerp(game.palette[0], deep, 0.25f)),
        Triple(0.74f, 0.22f, lerp(deep, Color.Black, 0.12f)),
        Triple(0.90f, 0.28f, Color.Black.copy(alpha = 0.66f)),
    )

    layers.forEachIndexed { index, layer ->
        val baseY = h * layer.first
        val treeHeight = h * layer.second
        val path = Path()
        path.moveTo(0f, h)
        path.lineTo(0f, baseY)
        var x = -w * 0.02f
        val layerRandom = Random(game.id.hashCode() + index * 41)
        while (x < w * 1.04f) {
            val halfWidth = w * (0.035f + layerRandom.nextFloat() * 0.045f)
            val height = treeHeight * (0.55f + layerRandom.nextFloat() * 0.75f)
            path.lineTo(x - halfWidth, baseY)
            path.lineTo(x, baseY - height)
            path.lineTo(x + halfWidth, baseY)
            x += halfWidth * (1.1f + layerRandom.nextFloat() * 0.6f)
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, layer.third)
    }

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, accent.copy(alpha = 0.10f), Color.Transparent),
            startY = h * 0.56f,
            endY = h * 0.86f,
        ),
        topLeft = Offset(0f, h * 0.56f),
        size = Size(w, h * 0.30f),
    )
}

private fun DrawScope.drawWaves(
    w: Float,
    h: Float,
    game: Game,
    deep: Color,
    accent: Color,
    random: Random,
) {
    val sun = Offset(w * 0.68f, h * 0.38f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.6f), accent.copy(alpha = 0.12f), Color.Transparent),
            center = sun,
            radius = min(w, h) * 0.55f,
        ),
        radius = min(w, h) * 0.55f,
        center = sun,
    )
    drawCircle(accent.copy(alpha = 0.92f), min(w, h) * 0.11f, sun)

    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, accent.copy(alpha = 0.16f), Color.Transparent),
            startX = sun.x - w * 0.1f,
            endX = sun.x + w * 0.1f,
        ),
        topLeft = Offset(sun.x - w * 0.1f, sun.y),
        size = Size(w * 0.2f, h * 0.62f),
    )

    for (index in 0..5) {
        val bandY = h * (0.48f + index * 0.085f)
        val wave = Path()
        wave.moveTo(0f, h)
        wave.lineTo(0f, bandY)
        var x = 0f
        val waveRandom = Random(game.id.hashCode() + index * 13)
        while (x < w) {
            val segment = w * (0.12f + waveRandom.nextFloat() * 0.08f)
            val next = (x + segment).coerceAtMost(w)
            val lift = h * (0.012f + waveRandom.nextFloat() * 0.025f)
            wave.cubicTo(
                x + segment * 0.33f,
                bandY - lift,
                x + segment * 0.66f,
                bandY + lift,
                next,
                bandY,
            )
            x = next
        }
        wave.lineTo(w, h)
        wave.close()
        val tone = lerp(deep, accent, 0.06f + index * 0.035f)
        drawPath(wave, tone.copy(alpha = 0.82f))
        drawLine(
            color = accent.copy(alpha = 0.10f + index * 0.02f),
            start = Offset(0f, bandY),
            end = Offset(w, bandY),
            strokeWidth = (h * 0.003f).coerceAtLeast(1f),
        )
    }
}

private fun DrawScope.drawEmber(
    w: Float,
    h: Float,
    game: Game,
    deep: Color,
    accent: Color,
    random: Random,
) {
    val glowCenter = Offset(w * 0.60f, h * 0.58f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.65f), accent.copy(alpha = 0.18f), Color.Transparent),
            center = glowCenter,
            radius = max(w, h) * 0.55f,
        ),
        radius = max(w, h) * 0.55f,
        center = glowCenter,
    )
    drawCircle(accent.copy(alpha = 0.9f), min(w, h) * 0.075f, glowCenter)

    val ridge = Path()
    ridge.moveTo(0f, h)
    ridge.lineTo(0f, h * 0.74f)
    var x = 0f
    val ridgeRandom = Random(game.id.hashCode() + 7)
    while (x < w) {
        val segment = w * (0.07f + ridgeRandom.nextFloat() * 0.08f)
        val next = (x + segment).coerceAtMost(w)
        ridge.lineTo(next, h * (0.68f + ridgeRandom.nextFloat() * 0.2f))
        x = next
    }
    ridge.lineTo(w, h)
    ridge.close()
    drawPath(ridge, Color.Black.copy(alpha = 0.72f))

    repeat(90) {
        val px = random.nextFloat() * w
        val py = h * (0.25f + random.nextFloat() * 0.7f)
        val radius = (random.nextFloat() * 2.2f + 0.4f) * (w / 480f).coerceAtLeast(0.6f)
        drawCircle(
            color = if (random.nextFloat() > 0.55f) {
                accent.copy(alpha = 0.25f + random.nextFloat() * 0.55f)
            } else {
                Color.White.copy(alpha = 0.15f + random.nextFloat() * 0.4f)
            },
            radius = radius,
            center = Offset(px, py),
        )
    }

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, deep.copy(alpha = 0.55f)),
            startY = h * 0.35f,
        ),
    )
}
