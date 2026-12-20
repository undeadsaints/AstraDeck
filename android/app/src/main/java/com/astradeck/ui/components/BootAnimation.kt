package com.astradeck.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.ui.theme.DeckPalette
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckPalette
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Original cold-start sequence for 0.8. An observatory gate draws itself in
 * around Astra's star-A emblem: the two blades rise from their base, the
 * crossbar sweeps across, the star ignites at the apex, and a light sheen
 * passes over the finished mark before the wordmark settles.
 *
 * Everything is drawn live in Compose from the shared vector mark geometry:
 * no video, font, or third-party artwork is bundled. The sequence runs about
 * 14 seconds and is skippable at any moment with a tap or any key.
 */
private const val BOOT_DURATION_MS = 14_000

// Timeline, in normalized progress units.
private const val GATE_START = 0.02f
private const val GATE_END = 0.16f
private const val BLADE_LEFT_START = 0.10f
private const val BLADE_LEFT_END = 0.28f
private const val BLADE_RIGHT_START = 0.18f
private const val BLADE_RIGHT_END = 0.36f
private const val CROSS_START = 0.34f
private const val CROSS_END = 0.44f
private const val SPARK_START = 0.42f
private const val SPARK_END = 0.54f
private const val SHEEN_START = 0.56f
private const val SHEEN_END = 0.70f
private const val WORD_START = 0.60f
private const val WORD_END = 0.76f
private const val READY_AT = 0.94f

@Composable
fun BootAnimation(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalDeckPalette.current
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var finished by remember { mutableStateOf(false) }
    val stars = remember { bootStars() }

    fun finish() {
        if (finished) return
        finished = true
        onFinished()
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = BOOT_DURATION_MS, easing = LinearEasing),
        )
        finish()
    }

    val t = progress.value
    val wordReveal = smoothstep(WORD_START, WORD_END, t)
    val subtitleReveal = smoothstep(WORD_START + 0.05f, WORD_END + 0.04f, t)
    val hintReveal = smoothstep(0.05f, 0.14f, t)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        scope.launch {
                            progress.snapTo(1f)
                            finish()
                        }
                    },
                )
            },
    ) {
        val artSize = (maxHeight * 0.32f).coerceIn(140.dp, 264.dp)
        val markCenterY = maxHeight * 0.42f

        Canvas(Modifier.fillMaxSize()) {
            drawBootScene(t, stars, palette, artSize, markCenterY)
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = markCenterY + artSize * 0.74f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "ASTRA",
                color = palette.textPrimary.copy(alpha = wordReveal),
                style = DeckTypography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    letterSpacing = (11f - 4f * wordReveal).sp,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    translationY = (1f - wordReveal) * 12.dp.toPx()
                },
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "CONTROLLER-FIRST GAME SHELL",
                color = palette.textTertiary.copy(alpha = subtitleReveal * 0.9f),
                style = DeckTypography.labelSmall.copy(letterSpacing = 2.2.sp),
            )
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .width(58.dp)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                palette.accent.copy(alpha = 0.75f * subtitleReveal),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(
                Modifier
                    .width(210.dp)
                    .height(3.dp),
            ) {
                val trackY = size.height / 2f
                drawLine(
                    color = palette.strokeMedium.copy(alpha = 0.35f),
                    start = Offset(0f, trackY),
                    end = Offset(size.width, trackY),
                    strokeWidth = 1f,
                )
                val fill = t.coerceIn(0f, 1f)
                if (fill > 0f) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(palette.accentDeep, palette.accent, palette.accentBright),
                            startX = 0f,
                            endX = size.width,
                        ),
                        start = Offset(0f, trackY),
                        end = Offset(size.width * fill, trackY),
                        strokeWidth = 2f,
                    )
                    drawCircle(
                        color = palette.accentBright.copy(alpha = 0.9f),
                        radius = 2.2f,
                        center = Offset(size.width * fill, trackY),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (t >= READY_AT) "READY" else "LOADING SHELL",
                color = if (t >= READY_AT) palette.accent else palette.textTertiary.copy(alpha = 0.55f),
                style = DeckTypography.labelSmall.copy(letterSpacing = 2.4.sp),
            )
        }

        Text(
            text = "TAP OR PRESS ANY KEY TO SKIP",
            color = palette.textTertiary.copy(alpha = 0.38f * hintReveal),
            style = DeckTypography.labelSmall.copy(letterSpacing = 1.2.sp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 26.dp, bottom = 24.dp),
        )
    }
}

private data class BootStar(
    val x: Float,
    val y: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float,
)

private fun bootStars(): List<BootStar> {
    val random = Random(29)
    return List(84) {
        BootStar(
            x = random.nextFloat(),
            y = random.nextFloat(),
            radius = 0.6f + random.nextFloat() * 1.5f,
            speed = 0.35f + random.nextFloat() * 0.85f,
            phase = random.nextFloat() * (PI.toFloat() * 2f),
        )
    }
}

private fun smoothstep(edge0: Float, edge1: Float, value: Float): Float {
    if (edge1 <= edge0) return if (value >= edge1) 1f else 0f
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun wave(value: Float): Float =
    sin(value.toDouble() * 2.0 * PI).toFloat() * 0.5f + 0.5f

private fun phase(value: Float, start: Float, end: Float): Float =
    ((value - start) / (end - start)).coerceIn(0f, 1f)

private fun easeInOut(p: Float): Float = p * p * (3f - 2f * p)

private fun easeOutCubic(p: Float): Float {
    val inv = 1f - p.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}

private fun DrawScope.drawBootScene(
    t: Float,
    stars: List<BootStar>,
    palette: DeckPalette,
    artSize: Dp,
    markCenterY: Dp,
) {
    val appear = smoothstep(0f, 0.07f, t)
    val pulse = wave(t * 2.6f)
    drawRect(palette.background)

    // Deep-sky gradient: a faint accent tint at the top fades into near-black.
    drawRect(
        Brush.verticalGradient(
            colors = listOf(
                lerp(palette.background, palette.accentDeep, 0.26f * appear),
                palette.background,
                lerp(palette.background, Color.Black, 0.32f * appear),
            ),
        ),
    )
    drawRect(
        Brush.radialGradient(
            colors = listOf(palette.accentDeep.copy(alpha = 0.26f * appear), Color.Transparent),
            center = Offset(size.width * 0.20f, size.height * 0.16f),
            radius = size.width * 0.58f,
        ),
    )
    drawRect(
        Brush.radialGradient(
            colors = listOf(palette.secondary.copy(alpha = 0.14f * appear), Color.Transparent),
            center = Offset(size.width * 0.86f, size.height * 0.82f),
            radius = size.width * 0.54f,
        ),
    )
    drawRect(
        Brush.radialGradient(
            colors = listOf(palette.accent.copy(alpha = 0.10f * appear), Color.Transparent),
            center = Offset(size.width * 0.50f, markCenterY.toPx()),
            radius = size.width * 0.40f,
        ),
    )

    // Drifting starfield with sparse cross glints on the brightest stars.
    stars.forEach { star ->
        val twinkle = 0.35f + 0.65f * wave(t * 2.0f + star.phase)
        val drift = t * 52f * star.speed
        val rawY = size.height * star.y - drift
        val y = ((rawY % size.height) + size.height) % size.height
        val x = size.width * star.x
        val alpha = (0.06f + 0.16f * twinkle) * appear
        drawCircle(palette.textPrimary.copy(alpha = alpha), star.radius, Offset(x, y))
        if (star.radius > 1.7f) {
            val glint = 3f + 2.6f * twinkle
            drawLine(
                color = palette.textPrimary.copy(alpha = alpha * 0.55f),
                start = Offset(x - glint, y),
                end = Offset(x + glint, y),
                strokeWidth = 1f,
            )
            drawLine(
                color = palette.textPrimary.copy(alpha = alpha * 0.55f),
                start = Offset(x, y - glint),
                end = Offset(x, y + glint),
                strokeWidth = 1f,
            )
        }
    }

    // Soft horizon glow at the bottom keeps the footer grounded.
    drawRect(
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, palette.accentDeep.copy(alpha = 0.20f * appear)),
            startY = size.height * 0.74f,
            endY = size.height,
        ),
        topLeft = Offset(0f, size.height * 0.74f),
        size = Size(size.width, size.height * 0.26f),
    )

    // Fine scanlines and a vignette, matching the shell's glass texture.
    var lineY = 0f
    while (lineY < size.height) {
        drawLine(
            color = palette.textPrimary.copy(alpha = 0.012f),
            start = Offset(0f, lineY),
            end = Offset(size.width, lineY),
            strokeWidth = 1f,
        )
        lineY += 6f
    }
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.Transparent, palette.background.copy(alpha = 0.58f)),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.maxDimension * 0.68f,
        ),
    )

    val markPx = artSize.toPx()
    val center = Offset(size.width / 2f, markCenterY.toPx())
    val unit = markPx / ASTRA_MARK_SPACE
    val origin = Offset(center.x - 54f * unit, center.y - 54f * unit)

    // Observatory gate: hairline ring, inward ticks, and two counter-rotating arcs.
    val gate = smoothstep(GATE_START, GATE_END, t)
    if (gate > 0f) {
        val ringRadius = markPx * 0.60f
        drawCircle(
            color = palette.strokeMedium.copy(alpha = 0.45f * gate),
            radius = ringRadius,
            center = center,
            style = Stroke(width = 1.2f),
        )
        val tickRotation = t * 18f
        val tickCount = 72
        for (index in 0 until tickCount) {
            val angle = (index * (360f / tickCount) + tickRotation) * PI / 180.0
            val major = index % 6 == 0
            val outer = ringRadius
            val inner = ringRadius - (if (major) 0.052f else 0.028f) * markPx
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = if (major) {
                    palette.accent.copy(alpha = 0.72f * gate)
                } else {
                    palette.strokeMedium.copy(alpha = 0.46f * gate)
                },
                start = Offset(center.x + inner * cosA, center.y + inner * sinA),
                end = Offset(center.x + outer * cosA, center.y + outer * sinA),
                strokeWidth = if (major) 1.4f else 1f,
            )
        }
        val arcRadius = markPx * 0.66f
        val arcRotation = -t * 34f
        drawArc(
            color = palette.accent.copy(alpha = 0.60f * gate),
            startAngle = arcRotation,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
            size = Size(arcRadius * 2f, arcRadius * 2f),
            style = Stroke(width = 2f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
        drawArc(
            color = palette.secondary.copy(alpha = 0.48f * gate),
            startAngle = arcRotation + 180f,
            sweepAngle = 34f,
            useCenter = false,
            topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
            size = Size(arcRadius * 2f, arcRadius * 2f),
            style = Stroke(width = 1.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
        val arcEnd = ((arcRotation + 52f) * PI / 180.0)
        val dot = Offset(
            center.x + arcRadius * cos(arcEnd).toFloat(),
            center.y + arcRadius * sin(arcEnd).toFloat(),
        )
        drawCircle(palette.accentBright.copy(alpha = 0.22f * gate), markPx * 0.016f, dot)
        drawCircle(palette.accentBright.copy(alpha = 0.92f * gate), markPx * 0.006f, dot)
    }

    // Ignition shockwave expands from the star the moment it lights up.
    val shock = phase(t, SPARK_START, SPARK_START + 0.10f)
    if (t >= SPARK_START && shock < 1f) {
        val starScreen = Offset(
            origin.x + ASTRA_STAR_CENTER.x * unit,
            origin.y + ASTRA_STAR_CENTER.y * unit,
        )
        val radius = (0.10f + 0.62f * easeOutCubic(shock)) * markPx
        drawCircle(
            color = palette.accentBright.copy(alpha = 0.50f * (1f - shock) * (1f - shock)),
            radius = radius,
            center = starScreen,
            style = Stroke(width = 1.6f),
        )
    }

    // Staged assembly of the vector mark.
    val bladeLeft = easeInOut(phase(t, BLADE_LEFT_START, BLADE_LEFT_END))
    val bladeRight = easeInOut(phase(t, BLADE_RIGHT_START, BLADE_RIGHT_END))
    val crossbar = easeInOut(phase(t, CROSS_START, CROSS_END))
    val spark = easeOutCubic(phase(t, SPARK_START, SPARK_END))
    val sheen = if (t in SHEEN_START..SHEEN_END) phase(t, SHEEN_START, SHEEN_END) else -1f
    val assembled = smoothstep(BLADE_LEFT_START, SPARK_END, t)
    withTransform({
        translate(origin.x, origin.y)
        scale(unit, unit, Offset.Zero)
    }) {
        drawAstraEmblem(
            palette = palette,
            bladeLeft = bladeLeft,
            bladeRight = bladeRight,
            crossbar = crossbar,
            spark = if (t < SPARK_START) 0f else spark,
            sheen = sheen,
            glow = assembled,
            pulse = pulse,
        )
    }
}
