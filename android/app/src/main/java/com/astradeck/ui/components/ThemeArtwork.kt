package com.astradeck.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import com.astradeck.ui.theme.DeckArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Original illustrated theme scenery. The three bundled scenes are drawn as
 * vectors, so they scale to any panel and add no third-party artwork. A theme
 * pack may instead carry its own image; that path is decoded off the main
 * thread and cached like box art.
 */
@Composable
fun ThemeArtwork(
    artwork: DeckArtwork,
    artworkPath: String?,
    modifier: Modifier = Modifier,
) {
    if (!artworkPath.isNullOrBlank()) {
        ImportedThemeArtwork(artworkPath, modifier)
        return
    }
    Canvas(modifier) {
        drawArtworkScene(artwork)
    }
}

@Composable
private fun ImportedThemeArtwork(path: String, modifier: Modifier) {
    var cover by remember(path) { mutableStateOf(ThemeArtworkCache.peek(path)) }
    LaunchedEffect(path) {
        if (cover == null) cover = ThemeArtworkCache.load(path)
    }
    Box(modifier.background(Color(0xFF0B1018))) {
        val bitmap = cover
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

fun DrawScope.drawArtworkScene(artwork: DeckArtwork) {
    when (artwork) {
        DeckArtwork.NONE -> Unit
        DeckArtwork.SAKURA_SHRINE -> drawSakuraShrine()
        DeckArtwork.NEON_ALLEY -> drawNeonAlley()
        DeckArtwork.TOON_TOWN -> drawToonTown()
    }
}

private fun DrawScope.drawSakuraShrine() {
    val w = size.width
    val h = size.height
    val u = min(w, h)
    val skyline = h * 0.62f

    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFF140E2B),
            0.38f to Color(0xFF4A2459),
            0.64f to Color(0xFFC05C83),
            0.82f to Color(0xFFF3A1A0),
            1f to Color(0xFFF7C9A9),
        ),
    )

    // Stars and a low spring moon.
    repeat(44) { index ->
        val random = Random(7301 + index * 53)
        drawCircle(
            color = Color(0xFFFFF3EA).copy(alpha = 0.16f + random.nextFloat() * 0.48f),
            radius = (0.6f + random.nextFloat() * 1.3f) * (u / 640f).coerceAtLeast(0.6f),
            center = Offset(random.nextFloat() * w, random.nextFloat() * h * 0.46f),
        )
    }
    val moon = Offset(w * 0.76f, skyline * 0.38f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE9D8).copy(alpha = 0.34f), Color.Transparent),
            center = moon,
            radius = u * 0.23f,
        ),
        radius = u * 0.23f,
        center = moon,
    )
    drawCircle(Color(0xFFFFF0DD).copy(alpha = 0.92f), u * 0.055f, moon)

    // Layered mountains and a sliver of sea.
    val farMountain = Path().apply {
        moveTo(0f, skyline)
        lineTo(w * 0.14f, skyline - h * 0.14f)
        lineTo(w * 0.29f, skyline - h * 0.03f)
        lineTo(w * 0.43f, skyline - h * 0.17f)
        lineTo(w * 0.60f, skyline)
        close()
    }
    drawPath(farMountain, Color(0xFF392247).copy(alpha = 0.86f))
    val nearMountain = Path().apply {
        moveTo(w * 0.34f, skyline)
        lineTo(w * 0.55f, skyline - h * 0.12f)
        lineTo(w * 0.70f, skyline - h * 0.02f)
        lineTo(w * 0.84f, skyline - h * 0.13f)
        lineTo(w, skyline - h * 0.02f)
        lineTo(w, skyline)
        close()
    }
    drawPath(nearMountain, Color(0xFF281C3F).copy(alpha = 0.9f))

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFB96183), Color(0xFF624677), Color(0xFF241A3D)),
            startY = skyline,
            endY = h,
        ),
        topLeft = Offset(0f, skyline),
        size = Size(w, h - skyline),
    )
    repeat(7) { index ->
        val y = skyline + h * (0.012f + index * 0.014f)
        drawLine(
            color = Color(0xFFFFD9C9).copy(alpha = 0.16f - index * 0.014f),
            start = Offset(w * 0.08f, y),
            end = Offset(w * 0.92f, y + h * 0.004f),
            strokeWidth = (u * 0.002f).coerceAtLeast(1f),
        )
    }

    // Rolling foreground hill.
    val hill = Path().apply {
        moveTo(0f, h * 0.86f)
        cubicTo(w * 0.18f, h * 0.72f, w * 0.36f, h * 0.74f, w * 0.54f, h * 0.82f)
        cubicTo(w * 0.72f, h * 0.9f, w * 0.86f, h * 0.8f, w, h * 0.86f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(hill, Color(0xFF171128))
    drawLine(
        color = Color(0xFFC77792).copy(alpha = 0.32f),
        start = Offset(0f, h * 0.859f),
        end = Offset(w, h * 0.859f),
        strokeWidth = (u * 0.003f).coerceAtLeast(1f),
    )

    // Torii gate silhouette, drawn with the plain geometry of a shrine gate.
    val gateX = w * 0.255f
    val gateTop = h * 0.42f
    val gateBase = h * 0.83f
    val gateInk = Color(0xFF190F24)
    val pillar = u * 0.018f
    drawRoundRect(
        color = gateInk,
        topLeft = Offset(gateX - u * 0.085f, gateTop + h * 0.045f),
        size = Size(pillar, gateBase - gateTop - h * 0.045f),
        cornerRadius = CornerRadius(pillar * 0.3f),
    )
    drawRoundRect(
        color = gateInk,
        topLeft = Offset(gateX + u * 0.065f, gateTop + h * 0.045f),
        size = Size(pillar, gateBase - gateTop - h * 0.045f),
        cornerRadius = CornerRadius(pillar * 0.3f),
    )
    drawRoundRect(
        color = gateInk,
        topLeft = Offset(gateX - u * 0.13f, gateTop),
        size = Size(u * 0.26f, h * 0.032f),
        cornerRadius = CornerRadius(h * 0.012f),
    )
    drawRoundRect(
        color = gateInk,
        topLeft = Offset(gateX - u * 0.10f, gateTop + h * 0.062f),
        size = Size(u * 0.20f, h * 0.022f),
        cornerRadius = CornerRadius(h * 0.008f),
    )
    drawRoundRect(
        color = gateInk,
        topLeft = Offset(gateX - u * 0.006f, gateTop + h * 0.04f),
        size = Size(u * 0.012f, h * 0.052f),
        cornerRadius = CornerRadius(u * 0.003f),
    )

    // Shrine roof tucked behind the gate.
    val roof = Path().apply {
        moveTo(gateX - u * 0.22f, gateTop + h * 0.07f)
        lineTo(gateX, gateTop + h * 0.012f)
        lineTo(gateX + u * 0.22f, gateTop + h * 0.07f)
        lineTo(gateX + u * 0.17f, gateTop + h * 0.11f)
        lineTo(gateX - u * 0.17f, gateTop + h * 0.11f)
        close()
    }
    drawPath(roof, Color(0xFF100B18))

    // Cherry branch from the upper left with clustered blossom.
    val branch = Path().apply {
        moveTo(-w * 0.04f, h * 0.08f)
        cubicTo(w * 0.10f, h * 0.10f, w * 0.16f, h * 0.23f, w * 0.27f, h * 0.20f)
        cubicTo(w * 0.34f, h * 0.18f, w * 0.37f, h * 0.26f, w * 0.44f, h * 0.24f)
    }
    drawPath(
        branch,
        Color(0xFF241323),
        style = Stroke(width = u * 0.017f, cap = StrokeCap.Round),
    )
    val twig = Path().apply {
        moveTo(w * 0.14f, h * 0.15f)
        cubicTo(w * 0.16f, h * 0.28f, w * 0.22f, h * 0.33f, w * 0.28f, h * 0.37f)
    }
    drawPath(twig, Color(0xFF241323), style = Stroke(width = u * 0.008f, cap = StrokeCap.Round))

    val blossoms = listOf(
        Triple(0.03f, 0.10f, 0.060f), Triple(0.10f, 0.13f, 0.052f),
        Triple(0.17f, 0.17f, 0.045f), Triple(0.24f, 0.19f, 0.050f),
        Triple(0.31f, 0.21f, 0.042f), Triple(0.38f, 0.23f, 0.038f),
        Triple(0.20f, 0.30f, 0.034f), Triple(0.26f, 0.35f, 0.030f),
    )
    blossoms.forEachIndexed { index, (x, y, r) ->
        val center = Offset(w * x, h * y)
        val radius = u * r
        drawCircle(Color(0xFFFFB7C9).copy(alpha = 0.24f), radius * 1.35f, center)
        repeat(5) { petal ->
            val angle = petal * (Math.PI * 2 / 5).toFloat() + index * 0.4f
            drawCircle(
                color = Color(0xFFFFD3DE).copy(alpha = 0.82f),
                radius = radius * 0.46f,
                center = Offset(
                    center.x + cos(angle) * radius * 0.46f,
                    center.y + sin(angle) * radius * 0.46f,
                ),
            )
        }
        drawCircle(Color(0xFFFFF0E4).copy(alpha = 0.85f), radius * 0.20f, center)
    }

    repeat(28) { index ->
        val random = Random(991 + index * 41)
        val x = w * random.nextFloat()
        val y = h * (0.12f + random.nextFloat() * 0.7f)
        rotate(-22f + random.nextFloat() * 44f, Offset(x, y)) {
            drawOval(
                color = Color(0xFFFFC6D6).copy(alpha = 0.20f + random.nextFloat() * 0.3f),
                topLeft = Offset(x, y),
                size = Size(u * 0.012f, u * 0.005f),
            )
        }
    }
}

private fun DrawScope.drawNeonAlley() {
    val w = size.width
    val h = size.height
    val u = min(w, h)
    val horizon = h * 0.56f
    val vanish = Offset(w * 0.52f, horizon)

    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFF060A1A),
            0.55f to Color(0xFF14132D),
            1f to Color(0xFF090D1C),
        ),
    )

    // Distant skyline and a hazy moon behind the rain.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF7AD9E8).copy(alpha = 0.14f), Color.Transparent),
            center = Offset(w * 0.70f, h * 0.22f),
            radius = u * 0.36f,
        ),
        radius = u * 0.36f,
        center = Offset(w * 0.70f, h * 0.22f),
    )
    var skylineX = 0f
    val skyRandom = Random(417)
    while (skylineX < w) {
        val bw = w * (0.03f + skyRandom.nextFloat() * 0.05f)
        val bh = h * (0.08f + skyRandom.nextFloat() * 0.18f)
        drawRect(
            color = Color(0xFF10162B).copy(alpha = 0.9f),
            topLeft = Offset(skylineX, horizon - bh),
            size = Size(bw, bh),
        )
        repeat(3) { row ->
            if (skyRandom.nextFloat() > 0.45f) {
                drawRect(
                    color = Color(0xFF6ED9E0).copy(alpha = 0.16f + skyRandom.nextFloat() * 0.2f),
                    topLeft = Offset(skylineX + bw * 0.18f, horizon - bh + h * (0.018f + row * 0.035f)),
                    size = Size(bw * 0.12f, h * 0.012f),
                )
            }
        }
        skylineX += bw + w * 0.008f
    }

    // Perspective street bed.
    val street = Path().apply {
        moveTo(0f, h)
        lineTo(vanish.x, horizon)
        lineTo(w, h)
        close()
    }
    drawPath(
        street,
        Brush.verticalGradient(
            colors = listOf(Color(0xFF101528), Color(0xFF070A12)),
            startY = horizon,
            endY = h,
        ),
    )

    // Side facades with windows.
    fun facade(side: Int) {
        val inner = if (side < 0) w * 0.27f else w * 0.73f
        val outer = if (side < 0) -w * 0.05f else w * 1.05f
        val path = Path().apply {
            moveTo(outer, h)
            lineTo(outer, h * 0.06f)
            lineTo(inner, horizon)
            lineTo(inner, h * 0.86f)
            lineTo(outer, h)
            close()
        }
        drawPath(path, Color(0xFF12162A).copy(alpha = 0.96f))
        val rows = 8
        repeat(rows) { row ->
            val t = row / rows.toFloat()
            val y = h * 0.10f + (horizon - h * 0.10f) * t
            val xStart = outer + (inner - outer) * (1f - t)
            val count = 3
            repeat(count) { column ->
                val x = xStart + (inner - xStart) * (column + 0.35f) / (count + 0.4f)
                val windowColor = when ((row + column + side) % 3) {
                    0 -> Color(0xFF67E6E0)
                    1 -> Color(0xFFFF5CA8)
                    else -> Color(0xFFFFC15E)
                }
                drawRoundRect(
                    color = windowColor.copy(alpha = 0.24f + (row % 3) * 0.10f),
                    topLeft = Offset(x, y),
                    size = Size((w * 0.035f) * (1f - t * 0.55f), (h * 0.025f) * (1f - t * 0.4f)),
                    cornerRadius = CornerRadius(u * 0.004f),
                )
            }
        }
    }
    facade(-1)
    facade(1)

    // Cables and awnings crossing overhead.
    repeat(3) { index ->
        val y = h * (0.08f + index * 0.055f)
        val cable = Path().apply {
            moveTo(-w * 0.02f, y)
            cubicTo(w * 0.28f, y + h * 0.055f, w * 0.62f, y + h * 0.02f, w * 1.02f, y + h * 0.06f)
        }
        drawPath(
            cable,
            Color(0xFF05070D).copy(alpha = 0.86f),
            style = Stroke(width = (u * 0.006f).coerceAtLeast(1f), cap = StrokeCap.Round),
        )
    }
    repeat(2) { index ->
        val left = w * (0.08f + index * 0.62f)
        val awning = Path().apply {
            moveTo(left, h * 0.26f)
            lineTo(left + w * 0.22f, h * 0.30f)
            lineTo(left + w * 0.19f, h * 0.34f)
            lineTo(left + w * 0.02f, h * 0.31f)
            close()
        }
        drawPath(awning, if (index == 0) Color(0xFFB93466) else Color(0xFF1D8E96))
        repeat(4) { stripe ->
            val t = stripe / 4f
            drawLine(
                color = Color(0xFF0B0E19).copy(alpha = 0.5f),
                start = Offset(left + w * 0.22f * t, h * 0.26f + h * 0.04f * t),
                end = Offset(left + w * 0.19f * t, h * 0.34f + h * 0.005f * t),
                strokeWidth = (u * 0.004f).coerceAtLeast(1f),
            )
        }
    }

    // Vending machine on the left and glowing cabinets on the right.
    drawRoundRect(
        color = Color(0xFF1A2440),
        topLeft = Offset(w * 0.06f, h * 0.52f),
        size = Size(w * 0.13f, h * 0.28f),
        cornerRadius = CornerRadius(u * 0.012f),
    )
    drawRoundRect(
        color = Color(0xFF9AF2E8).copy(alpha = 0.72f),
        topLeft = Offset(w * 0.075f, h * 0.55f),
        size = Size(w * 0.10f, h * 0.12f),
        cornerRadius = CornerRadius(u * 0.008f),
    )
    repeat(3) { row ->
        repeat(4) { column ->
            drawCircle(
                color = if ((row + column) % 2 == 0) Color(0xFFFF6E9D) else Color(0xFFFFD479),
                radius = u * 0.006f,
                center = Offset(w * (0.086f + column * 0.021f), h * (0.575f + row * 0.028f)),
            )
        }
    }
    drawRect(
        color = Color(0xFF060A12),
        topLeft = Offset(w * 0.075f, h * 0.70f),
        size = Size(w * 0.10f, h * 0.055f),
    )

    repeat(3) { index ->
        val left = w * (0.62f + index * 0.10f)
        val top = h * (0.48f + index * 0.025f)
        val cabinetW = w * 0.085f
        val cabinetH = h * 0.34f
        drawRoundRect(
            color = Color(0xFF151C36),
            topLeft = Offset(left, top),
            size = Size(cabinetW, cabinetH),
            cornerRadius = CornerRadius(u * 0.01f),
        )
        drawRoundRect(
            color = when (index) {
                0 -> Color(0xFFFF4F9E)
                1 -> Color(0xFF49E8D8)
                else -> Color(0xFFFFC75E)
            }.copy(alpha = 0.78f),
            topLeft = Offset(left + cabinetW * 0.12f, top + cabinetH * 0.08f),
            size = Size(cabinetW * 0.76f, cabinetH * 0.32f),
            cornerRadius = CornerRadius(u * 0.006f),
        )
        drawRect(
            color = Color(0xFF0A0D18),
            topLeft = Offset(left + cabinetW * 0.10f, top + cabinetH * 0.46f),
            size = Size(cabinetW * 0.80f, cabinetH * 0.055f),
        )
        drawCircle(
            color = Color(0xFFFFE3A8).copy(alpha = 0.8f),
            radius = cabinetW * 0.045f,
            center = Offset(left + cabinetW * 0.28f, top + cabinetH * 0.56f),
        )
        drawCircle(
            color = Color(0xFF77F2DE).copy(alpha = 0.8f),
            radius = cabinetW * 0.04f,
            center = Offset(left + cabinetW * 0.64f, top + cabinetH * 0.56f),
        )
    }

    // Abstract neon signs: no text, only shapes.
    drawRoundRect(
        color = Color(0xFF10152A),
        topLeft = Offset(w * 0.42f, h * 0.20f),
        size = Size(w * 0.14f, h * 0.12f),
        cornerRadius = CornerRadius(u * 0.008f),
    )
    drawRoundRect(
        color = Color(0xFFFF5CA8).copy(alpha = 0.82f),
        topLeft = Offset(w * 0.44f, h * 0.225f),
        size = Size(w * 0.10f, h * 0.018f),
        cornerRadius = CornerRadius(u * 0.009f),
    )
    drawRoundRect(
        color = Color(0xFF67E6E0).copy(alpha = 0.82f),
        topLeft = Offset(w * 0.44f, h * 0.255f),
        size = Size(w * 0.075f, h * 0.014f),
        cornerRadius = CornerRadius(u * 0.007f),
    )
    drawCircle(
        color = Color(0xFFFFC15E).copy(alpha = 0.9f),
        radius = u * 0.012f,
        center = Offset(w * 0.53f, h * 0.285f),
    )
    drawCircle(
        color = Color(0xFFFF5CA8).copy(alpha = 0.16f),
        radius = u * 0.10f,
        center = Offset(w * 0.48f, h * 0.25f),
    )

    // Wet pavement reflections.
    fun reflection(x: Float, width: Float, color: Color) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.28f), Color.Transparent),
                startY = horizon,
                endY = h,
            ),
            topLeft = Offset(x, horizon),
            size = Size(width, h - horizon),
        )
    }
    reflection(w * 0.63f, w * 0.07f, Color(0xFFFF4F9E))
    reflection(w * 0.74f, w * 0.06f, Color(0xFF49E8D8))
    reflection(w * 0.84f, w * 0.05f, Color(0xFFFFC75E))
    repeat(5) { index ->
        val y = horizon + (h - horizon) * (0.10f + index * 0.13f)
        drawLine(
            color = Color(0xFF7AD9E8).copy(alpha = 0.12f),
            start = Offset(w * 0.36f, y),
            end = Offset(w * 0.68f, y + h * 0.01f),
            strokeWidth = (u * 0.002f).coerceAtLeast(1f),
        )
    }

    repeat(80) { index ->
        val random = Random(1601 + index * 29)
        val x = w * random.nextFloat()
        val y = h * random.nextFloat()
        val length = h * (0.03f + random.nextFloat() * 0.08f)
        drawLine(
            color = Color(0xFF9CEAF0).copy(alpha = 0.05f + random.nextFloat() * 0.14f),
            start = Offset(x, y),
            end = Offset(x - w * 0.008f, y + length),
            strokeWidth = (u * 0.0018f).coerceAtLeast(0.8f),
        )
    }
}

private fun DrawScope.drawToonTown() {
    val w = size.width
    val h = size.height
    val u = min(w, h)
    val horizon = h * 0.58f
    val ink = Color(0xFF25324A)

    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFFFFDFA1),
            0.42f to Color(0xFFFFA982),
            0.64f to Color(0xFFF67C88),
            1f to Color(0xFF7FC8C9),
        ),
    )

    val sun = Offset(w * 0.72f, h * 0.25f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF4C2).copy(alpha = 0.7f), Color.Transparent),
            center = sun,
            radius = u * 0.32f,
        ),
        radius = u * 0.32f,
        center = sun,
    )
    drawCircle(Color(0xFFFFF1AE), u * 0.085f, sun)

    fun cloud(cx: Float, cy: Float, scale: Float) {
        val puff = u * 0.065f * scale
        val cloudPath = Path().apply {
            moveTo(cx - puff * 2.3f, cy + puff * 0.8f)
            cubicTo(cx - puff * 3.1f, cy - puff * 0.4f, cx - puff * 1.8f, cy - puff * 1.2f, cx - puff * 0.9f, cy - puff * 0.6f)
            cubicTo(cx - puff * 0.2f, cy - puff * 1.6f, cx + puff * 1.2f, cy - puff * 1.3f, cx + puff * 1.3f, cy - puff * 0.5f)
            cubicTo(cx + puff * 2.4f, cy - puff * 0.9f, cx + puff * 3.1f, cy + puff * 0.2f, cx + puff * 2.1f, cy + puff * 0.8f)
            close()
        }
        drawPath(cloudPath, Color(0xFFFFF7E8))
        drawPath(
            cloudPath,
            ink.copy(alpha = 0.72f),
            style = Stroke(width = (u * 0.004f * scale).coerceAtLeast(1f), join = StrokeJoin.Round),
        )
    }
    cloud(w * 0.16f, h * 0.17f, 1.0f)
    cloud(w * 0.46f, h * 0.10f, 0.7f)
    cloud(w * 0.86f, h * 0.14f, 1.15f)

    // Sea.
    drawRect(
        Brush.verticalGradient(
            colors = listOf(Color(0xFF7CCBD2), Color(0xFF3A8FAD)),
            startY = horizon,
            endY = h,
        ),
        topLeft = Offset(0f, horizon),
        size = Size(w, h - horizon),
    )
    repeat(6) { index ->
        val y = horizon + h * (0.02f + index * 0.026f)
        val wave = Path().apply {
            moveTo(0f, y)
            var x = 0f
            while (x < w) {
                val segment = w * 0.18f
                val next = (x + segment).coerceAtMost(w)
                cubicTo(x + segment * 0.25f, y - h * 0.012f, x + segment * 0.75f, y + h * 0.012f, next, y)
                x = next
            }
        }
        drawPath(
            wave,
            Color(0xFFFFFFFF).copy(alpha = 0.30f - index * 0.03f),
            style = Stroke(width = (u * 0.0035f).coerceAtLeast(1f), cap = StrokeCap.Round),
        )
    }

    // Ferris wheel on the right, drawn in flat cartoon linework.
    val wheel = Offset(w * 0.78f, h * 0.48f)
    val radius = u * 0.17f
    drawLine(
        color = ink,
        start = Offset(wheel.x - radius * 0.52f, h * 0.79f),
        end = wheel,
        strokeWidth = (u * 0.006f).coerceAtLeast(1f),
    )
    drawLine(
        color = ink,
        start = Offset(wheel.x + radius * 0.52f, h * 0.79f),
        end = wheel,
        strokeWidth = (u * 0.006f).coerceAtLeast(1f),
    )
    drawCircle(
        color = Color(0xFFFFF3D3),
        radius = radius,
        center = wheel,
        style = Stroke(width = (u * 0.005f).coerceAtLeast(1f)),
    )
    drawCircle(
        color = ink,
        radius = radius,
        center = wheel,
        style = Stroke(width = (u * 0.0025f).coerceAtLeast(1f)),
    )
    repeat(8) { index ->
        val angle = index * (Math.PI / 4).toFloat()
        val end = Offset(wheel.x + cos(angle) * radius, wheel.y + sin(angle) * radius)
        drawLine(
            color = ink.copy(alpha = 0.72f),
            start = wheel,
            end = end,
            strokeWidth = (u * 0.0025f).coerceAtLeast(1f),
        )
        val cabinColor = when (index % 4) {
            0 -> Color(0xFFFF7A8A)
            1 -> Color(0xFFFFC75E)
            2 -> Color(0xFF6ED9C6)
            else -> Color(0xFFFFF3D3)
        }
        drawCircle(cabinColor, u * 0.018f, end)
        drawCircle(ink, u * 0.018f, end, style = Stroke(width = (u * 0.003f).coerceAtLeast(1f)))
    }

    // Chunky seaside rooftops.
    fun house(left: Float, top: Float, width: Float, height: Float, wall: Color, roof: Color) {
        val body = Path().apply {
            moveTo(left, top + height)
            lineTo(left, top + height * 0.28f)
            lineTo(left + width, top + height * 0.22f)
            lineTo(left + width, top + height)
            close()
        }
        drawPath(body, wall)
        drawPath(
            body,
            ink,
            style = Stroke(width = (u * 0.0045f).coerceAtLeast(1f), join = StrokeJoin.Round),
        )
        val cap = Path().apply {
            moveTo(left - width * 0.06f, top + height * 0.30f)
            lineTo(left + width * 0.46f, top)
            lineTo(left + width * 1.06f, top + height * 0.24f)
            lineTo(left + width * 0.92f, top + height * 0.32f)
            close()
        }
        drawPath(cap, roof)
        drawPath(
            cap,
            ink,
            style = Stroke(width = (u * 0.0045f).coerceAtLeast(1f), join = StrokeJoin.Round),
        )
        val window = Size(width * 0.16f, height * 0.20f)
        drawRoundRect(
            color = Color(0xFFFFE9A6),
            topLeft = Offset(left + width * 0.18f, top + height * 0.42f),
            size = window,
            cornerRadius = CornerRadius(u * 0.006f),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(left + width * 0.18f, top + height * 0.42f),
            size = window,
            cornerRadius = CornerRadius(u * 0.006f),
            style = Stroke(width = (u * 0.0025f).coerceAtLeast(1f)),
        )
    }
    house(w * 0.02f, h * 0.66f, w * 0.22f, h * 0.26f, Color(0xFFFFE8C9), Color(0xFFFF7A8A))
    house(w * 0.24f, h * 0.71f, w * 0.20f, h * 0.22f, Color(0xFFFFD9AE), Color(0xFF6ED9C6))
    house(w * 0.45f, h * 0.68f, w * 0.17f, h * 0.25f, Color(0xFFFFF0D6), Color(0xFFFFB35C))
    house(w * 0.60f, h * 0.74f, w * 0.16f, h * 0.19f, Color(0xFFFFE1B8), Color(0xFFFF7A8A))

    // Palm on the left with broad cartoon fronds.
    val trunk = Path().apply {
        moveTo(w * 0.10f, h)
        cubicTo(w * 0.09f, h * 0.90f, w * 0.14f, h * 0.82f, w * 0.12f, h * 0.70f)
    }
    drawPath(
        trunk,
        Color(0xFF7A4B3A),
        style = Stroke(width = (u * 0.012f).coerceAtLeast(2f), cap = StrokeCap.Round),
    )
    val crown = Offset(w * 0.12f, h * 0.70f)
    repeat(5) { index ->
        val angle = -150f + index * 45f
        rotate(angle, crown) {
            val frond = Path().apply {
                moveTo(crown.x, crown.y)
                cubicTo(
                    crown.x - u * 0.05f, crown.y - u * 0.10f,
                    crown.x - u * 0.13f, crown.y - u * 0.11f,
                    crown.x - u * 0.16f, crown.y - u * 0.05f,
                )
            }
            drawPath(
                frond,
                Color(0xFF4BAE86),
                style = Stroke(width = (u * 0.010f).coerceAtLeast(2f), cap = StrokeCap.Round),
            )
        }
    }

    // Foreground beach and grass.
    val beach = Path().apply {
        moveTo(0f, h * 0.88f)
        cubicTo(w * 0.22f, h * 0.84f, w * 0.44f, h * 0.92f, w * 0.66f, h * 0.88f)
        cubicTo(w * 0.80f, h * 0.86f, w * 0.92f, h * 0.91f, w, h * 0.87f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(beach, Color(0xFFFFD9A0))
    drawPath(
        beach,
        ink.copy(alpha = 0.8f),
        style = Stroke(width = (u * 0.005f).coerceAtLeast(1f), join = StrokeJoin.Round),
    )

    repeat(140) { index ->
        val random = Random(8801 + index * 17)
        val x = random.nextFloat() * w
        val y = random.nextFloat() * h * 0.55f
        drawCircle(
            color = Color(0xFFB55C63).copy(alpha = 0.07f + random.nextFloat() * 0.09f),
            radius = (u * 0.0022f).coerceAtLeast(0.7f),
            center = Offset(x, y),
        )
    }
}

private object ThemeArtworkCache {
    private const val MAX_DIMENSION = 2048
    private const val MAX_BYTES = 32 * 1024 * 1024

    private val cache = object : LruCache<String, ImageBitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            value.asAndroidBitmap().byteCount
    }

    fun peek(path: String): ImageBitmap? = cache.get(path)

    suspend fun load(path: String): ImageBitmap? {
        cache.get(path)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(path)?.let { return@withContext it }
            val bitmap = decode(path) ?: return@withContext null
            val image = bitmap.asImageBitmap()
            cache.put(path, image)
            image
        }
    }

    private fun decode(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DIMENSION) {
            sample *= 2
        }
        val bitmap = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        ) ?: return null
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= MAX_DIMENSION) return bitmap
        val scale = MAX_DIMENSION.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
