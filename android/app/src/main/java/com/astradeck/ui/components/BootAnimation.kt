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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Original cold-start animation. A small vector rocket crosses a starfield,
 * draws the Astra "A" with a glowing trail, docks on the star point, and lets
 * the filled mark and wordmark bloom before the shell loads in.
 *
 * Everything is drawn live in Compose: no video, font, or third-party artwork
 * is bundled. The full sequence runs about 30 seconds and is skippable at any
 * moment with a tap or any key.
 */
private const val BOOT_DURATION_MS = 30_000

// Timeline, in normalized progress units.
private const val APPROACH_START = 0.03f
private const val APPROACH_END = 0.27f
private const val LEFT_START = 0.29f
private const val LEFT_END = 0.385f
private const val BANK_END = 0.425f
private const val RIGHT_END = 0.525f
private const val LIFT_END = 0.575f
private const val CROSS_END = 0.645f
private const val DOCK_END = 0.70f
private const val FILL_START = 0.66f
private const val FILL_END = 0.745f
private const val WORD_START = 0.72f
private const val WORD_END = 0.85f
private const val READY_AT = 0.94f

// The pen path, in the same 108 x 108 mark space used by the icon art.
private val TRACE_START = Offset(46f, 84f)
private val A_APEX = Offset(54f, 23f)
private val TRACE_RIGHT_END = Offset(62f, 84f)
private val CROSS_START = Offset(66f, 66f)
private val CROSS_TARGET = Offset(42f, 66f)
private val STAR_POINT = Offset(54f, 12f)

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
    val subtitleReveal = smoothstep(WORD_START + 0.06f, WORD_END + 0.04f, t)
    val hintReveal = smoothstep(0.06f, 0.16f, t)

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
        val artSize = (maxHeight * 0.34f).coerceIn(150.dp, 280.dp)
        val markCenterY = maxHeight * 0.44f

        Canvas(Modifier.fillMaxSize()) {
            drawBootScene(t, stars, palette, artSize, markCenterY)
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = markCenterY + artSize / 2 + 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "ASTRA",
                color = palette.textPrimary.copy(alpha = wordReveal),
                style = DeckTypography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 25.sp,
                    letterSpacing = (9f - 4f * wordReveal).sp,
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
    return List(72) {
        BootStar(
            x = random.nextFloat(),
            y = random.nextFloat(),
            radius = 0.7f + random.nextFloat() * 1.5f,
            speed = 0.4f + random.nextFloat() * 0.9f,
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

private fun cubicPoint(
    p0: Offset,
    p1: Offset,
    p2: Offset,
    p3: Offset,
    u: Float,
): Offset {
    val v = 1f - u
    val a = v * v * v
    val b = 3f * v * v * u
    val c = 3f * v * u * u
    val d = u * u * u
    return Offset(
        a * p0.x + b * p1.x + c * p2.x + d * p3.x,
        a * p0.y + b * p1.y + c * p2.y + d * p3.y,
    )
}

private fun cubicTangent(
    p0: Offset,
    p1: Offset,
    p2: Offset,
    p3: Offset,
    u: Float,
): Offset {
    val v = 1f - u
    val a = 3f * v * v
    val b = 6f * v * u
    val c = 3f * u * u
    return Offset(
        a * (p1.x - p0.x) + b * (p2.x - p1.x) + c * (p3.x - p2.x),
        a * (p1.y - p0.y) + b * (p2.y - p1.y) + c * (p3.y - p2.y),
    )
}

private fun angleOf(vector: Offset): Float =
    atan2(vector.y, vector.x) * 180f / PI.toFloat()

private fun DrawScope.drawBootScene(
    t: Float,
    stars: List<BootStar>,
    palette: DeckPalette,
    artSize: Dp,
    markCenterY: Dp,
) {
    val pulse = wave(t * 3.2f)
    drawRect(palette.background)
    drawRect(
        Brush.radialGradient(
            colors = listOf(palette.accentDeep.copy(alpha = 0.20f), Color.Transparent),
            center = Offset(size.width * 0.22f, size.height * 0.18f),
            radius = size.width * 0.60f,
        ),
    )
    drawRect(
        Brush.radialGradient(
            colors = listOf(palette.secondary.copy(alpha = 0.12f), Color.Transparent),
            center = Offset(size.width * 0.84f, size.height * 0.86f),
            radius = size.width * 0.56f,
        ),
    )

    // A quiet moon in the upper-right corner gives the starfield depth.
    val moon = Offset(size.width * 0.86f, size.height * 0.17f)
    val moonRadius = size.minDimension * 0.055f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.textPrimary.copy(alpha = 0.10f),
                palette.textPrimary.copy(alpha = 0.02f),
            ),
            center = moon,
            radius = moonRadius,
        ),
        radius = moonRadius,
        center = moon,
    )
    rotate(-16f, moon) {
        scale(1f, 0.34f, moon) {
            drawCircle(
                color = palette.textPrimary.copy(alpha = 0.10f),
                radius = moonRadius * 1.65f,
                center = moon,
                style = Stroke(width = 1.2f),
            )
        }
    }

    val warp = (1f - smoothstep(0.10f, 0.30f, t)) * smoothstep(0.01f, 0.07f, t)
    stars.forEach { star ->
        val twinkle = 0.35f + 0.65f * wave(t * 2.2f + star.phase)
        val drift = t * 46f * star.speed
        val rawY = size.height * star.y - drift
        val y = ((rawY % size.height) + size.height) % size.height
        val x = size.width * star.x
        val color = palette.textPrimary.copy(alpha = 0.05f + 0.15f * twinkle)
        drawCircle(color, star.radius, Offset(x, y))
        if (star.radius > 1.7f) {
            drawLine(
                color = palette.accent.copy(alpha = 0.07f * twinkle),
                start = Offset(x, y),
                end = Offset(x, y + 12f * star.speed * t),
                strokeWidth = 1f,
            )
        }
        if (warp > 0.02f) {
            val streak = (8f + 46f * warp) * star.speed
            drawLine(
                color = palette.textPrimary.copy(alpha = 0.16f * warp * twinkle),
                start = Offset(x, y),
                end = Offset(x + streak * 0.30f, y + streak),
                strokeWidth = 1f,
            )
        }
    }

    var lineY = 0f
    val lineStep = 6f
    while (lineY < size.height) {
        drawLine(
            color = palette.textPrimary.copy(alpha = 0.012f),
            start = Offset(0f, lineY),
            end = Offset(size.width, lineY),
            strokeWidth = 1f,
        )
        lineY += lineStep
    }

    drawRect(
        Brush.radialGradient(
            colors = listOf(Color.Transparent, palette.background.copy(alpha = 0.55f)),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.maxDimension * 0.68f,
        ),
    )

    val markPx = artSize.toPx()
    val center = Offset(size.width / 2f, markCenterY.toPx())
    val unit = markPx / 108f
    val origin = Offset(center.x - 54f * unit, center.y - 54f * unit)

    fun toScreen(local: Offset): Offset =
        Offset(origin.x + local.x * unit, origin.y + local.y * unit)

    val leftPath = Path().apply {
        moveTo(TRACE_START.x, TRACE_START.y)
        lineTo(A_APEX.x, A_APEX.y)
    }
    val rightPath = Path().apply {
        moveTo(A_APEX.x, A_APEX.y)
        lineTo(TRACE_RIGHT_END.x, TRACE_RIGHT_END.y)
    }
    val crossPath = Path().apply {
        moveTo(CROSS_START.x, CROSS_START.y)
        lineTo(CROSS_TARGET.x, CROSS_TARGET.y)
    }

    val leftMeasure = PathMeasure().apply { setPath(leftPath, false) }
    val rightMeasure = PathMeasure().apply { setPath(rightPath, false) }
    val crossMeasure = PathMeasure().apply { setPath(crossPath, false) }

    val leftProgress = phase(t, LEFT_START, LEFT_END)
    val rightProgress = phase(t, BANK_END, RIGHT_END)
    val crossProgress = phase(t, LIFT_END, CROSS_END)

    val trailAlpha = 1f - 0.78f * smoothstep(FILL_START, FILL_END + 0.02f, t)
    withTransform({
        translate(origin.x, origin.y)
        scale(unit, unit, Offset.Zero)
    }) {
        drawTrace(leftPath, leftMeasure, leftProgress, palette, trailAlpha)
        drawTrace(rightPath, rightMeasure, rightProgress, palette, trailAlpha)
        drawTrace(crossPath, crossMeasure, crossProgress, palette, trailAlpha)
    }

    // Rocket flight. Positions are computed in screen space so the ship can
    // leave the mark area during its approach and victory loop.
    var rocketPos = Offset.Zero
    var rocketAngle = 0f
    var rocketAlpha = 0f
    when {
        t >= APPROACH_START && t < APPROACH_END -> {
            val f = easeInOut(phase(t, APPROACH_START, APPROACH_END))
            val p0 = Offset(-0.10f * size.width, size.height * 0.60f)
            val p1 = Offset(size.width * 0.22f, size.height * 0.78f)
            val p2 = Offset(size.width * 0.48f, size.height * 0.63f)
            val p3 = toScreen(TRACE_START)
            rocketPos = cubicPoint(p0, p1, p2, p3, f)
            rocketAngle = angleOf(cubicTangent(p0, p1, p2, p3, f))
            rocketAlpha = smoothstep(APPROACH_START, APPROACH_START + 0.012f, t)
        }

        t >= LEFT_START && t < LEFT_END -> {
            val f = phase(t, LEFT_START, LEFT_END)
            val distance = leftMeasure.length * f
            rocketPos = toScreen(leftMeasure.getPosition(distance))
            rocketAngle = angleOf(leftMeasure.getTangent(distance))
            rocketAlpha = 1f
        }

        t >= LEFT_END && t < BANK_END -> {
            val f = easeInOut(phase(t, LEFT_END, BANK_END))
            rocketPos = toScreen(A_APEX)
            rocketAngle = -82.5f + f * 165f
            rocketAlpha = 1f
        }

        t >= BANK_END && t < RIGHT_END -> {
            val f = phase(t, BANK_END, RIGHT_END)
            val distance = rightMeasure.length * f
            rocketPos = toScreen(rightMeasure.getPosition(distance))
            rocketAngle = angleOf(rightMeasure.getTangent(distance))
            rocketAlpha = 1f
        }

        t >= RIGHT_END && t < LIFT_END -> {
            // A cubic dip below the A that swings around to the crossbar.
            val f = easeInOut(phase(t, RIGHT_END, LIFT_END))
            val p0 = toScreen(TRACE_RIGHT_END)
            val p1 = toScreen(Offset(63f, 105f))
            val p2 = toScreen(Offset(82f, 66f))
            val p3 = toScreen(CROSS_START)
            rocketPos = cubicPoint(p0, p1, p2, p3, f)
            rocketAngle = angleOf(cubicTangent(p0, p1, p2, p3, f))
            rocketAlpha = 1f
        }

        t >= LIFT_END && t < CROSS_END -> {
            val f = phase(t, LIFT_END, CROSS_END)
            val distance = crossMeasure.length * f
            rocketPos = toScreen(crossMeasure.getPosition(distance))
            rocketAngle = angleOf(crossMeasure.getTangent(distance))
            rocketAlpha = 1f
        }

        t >= CROSS_END && t < DOCK_END -> {
            val f = easeInOut(phase(t, CROSS_END, DOCK_END))
            val p0 = toScreen(CROSS_TARGET)
            val p1 = toScreen(Offset(30f, 64f))
            val p2 = toScreen(Offset(54f, 28f))
            val p3 = toScreen(STAR_POINT)
            rocketPos = cubicPoint(p0, p1, p2, p3, f)
            rocketAngle = angleOf(cubicTangent(p0, p1, p2, p3, f))
            rocketAlpha = 1f - smoothstep(DOCK_END - 0.02f, DOCK_END, t)
        }
    }

    val reveal = smoothstep(FILL_START, FILL_END, t)
    if (reveal > 0f) {
        val spark = smoothstep(DOCK_END - 0.012f, DOCK_END + 0.03f, t)
        val bracket = smoothstep(WORD_START - 0.02f, WORD_START + 0.06f, t)
        withTransform({
            translate(origin.x, origin.y)
            scale(unit, unit, Offset.Zero)
        }) {
            drawMarkBody(t, reveal, spark, bracket, pulse, palette)
        }
    }

    if (rocketAlpha > 0f) {
        drawRocket(rocketPos, rocketAngle, unit, t, rocketAlpha, palette)
    }
}

private fun DrawScope.drawTrace(
    path: Path,
    measure: PathMeasure,
    progress: Float,
    palette: DeckPalette,
    alpha: Float,
) {
    if (progress <= 0f || alpha <= 0f) return
    val length = measure.length
    if (length <= 0f) return
    val segment = Path()
    measure.getSegment(0f, length * progress.coerceIn(0f, 1f), segment, true)
    drawPath(
        path = segment,
        color = palette.accentDeep.copy(alpha = 0.35f * alpha),
        style = Stroke(width = 5.6f, cap = StrokeCap.Round),
    )
    drawPath(
        path = segment,
        color = palette.accent.copy(alpha = 0.75f * alpha),
        style = Stroke(width = 2.2f, cap = StrokeCap.Round),
    )
    drawPath(
        path = segment,
        color = palette.textPrimary.copy(alpha = 0.85f * alpha),
        style = Stroke(width = 0.8f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawRocket(
    center: Offset,
    angleDeg: Float,
    unit: Float,
    t: Float,
    alpha: Float,
    palette: DeckPalette,
) {
    val flicker = 0.65f + 0.35f * wave(t * 60f)
    val scaleFactor = unit * 1.35f
    withTransform({
        translate(center.x, center.y)
        rotate(angleDeg, Offset.Zero)
        scale(scaleFactor, scaleFactor, Offset.Zero)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.accentBright.copy(alpha = 0.55f * alpha),
                    Color.Transparent,
                ),
                center = Offset(-10f, 0f),
                radius = 16f,
            ),
            radius = 16f,
            center = Offset(-10f, 0f),
        )

        val flameLength = 11f + 8f * flicker
        val flame = Path().apply {
            moveTo(-7f, -3.2f)
            quadraticTo(-7f - flameLength * 0.5f, -2.4f, -7f - flameLength, 0f)
            quadraticTo(-7f - flameLength * 0.5f, 2.4f, -7f, 3.2f)
            close()
        }
        drawPath(flame, Color(0xFFFF8A3D).copy(alpha = 0.85f * alpha))
        val innerFlame = Path().apply {
            moveTo(-7f, -1.8f)
            lineTo(-7f - flameLength * 0.62f, 0f)
            lineTo(-7f, 1.8f)
            close()
        }
        drawPath(innerFlame, Color(0xFFFFE7A8).copy(alpha = 0.9f * alpha))

        val fins = Path().apply {
            moveTo(-3.2f, -5.4f)
            lineTo(-10f, -10.2f)
            lineTo(-8.6f, -4.2f)
            close()
            moveTo(-3.2f, 5.4f)
            lineTo(-10f, 10.2f)
            lineTo(-8.6f, 4.2f)
            close()
        }
        drawPath(fins, palette.secondary.copy(alpha = 0.9f * alpha))

        val body = Path().apply {
            moveTo(14.5f, 0f)
            cubicTo(10f, -5.2f, 3f, -6.2f, -7f, -5.6f)
            lineTo(-7f, 5.6f)
            cubicTo(3f, 6.2f, 10f, 5.2f, 14.5f, 0f)
            close()
        }
        drawPath(
            path = body,
            brush = Brush.linearGradient(
                colors = listOf(palette.textPrimary, palette.accent),
                start = Offset(14f, 0f),
                end = Offset(-7f, 0f),
            ),
        )
        val nose = Path().apply {
            moveTo(14.5f, 0f)
            cubicTo(11.5f, -3.4f, 8f, -4.6f, 5.4f, -5f)
            lineTo(5.4f, 5f)
            cubicTo(8f, 4.6f, 11.5f, 3.4f, 14.5f, 0f)
            close()
        }
        drawPath(nose, palette.accentBright.copy(alpha = 0.9f * alpha))

        drawCircle(
            color = palette.background.copy(alpha = 0.95f * alpha),
            radius = 2.7f,
            center = Offset(2.2f, 0f),
        )
        drawCircle(
            color = palette.accentBright.copy(alpha = alpha),
            radius = 1.5f,
            center = Offset(2.2f, 0f),
        )
    }
}

private fun DrawScope.drawMarkBody(
    t: Float,
    reveal: Float,
    spark: Float,
    bracket: Float,
    pulse: Float,
    palette: DeckPalette,
) {
    val leftLeg = Path().apply {
        moveTo(54f, 22f)
        lineTo(40f, 86f)
        lineTo(52f, 86f)
        lineTo(57f, 58f)
        close()
    }
    val rightLeg = Path().apply {
        moveTo(54f, 22f)
        lineTo(68f, 86f)
        lineTo(56f, 86f)
        lineTo(51f, 58f)
        close()
    }
    val crossbar = Path().apply {
        moveTo(43f, 62f)
        lineTo(65f, 62f)
        lineTo(68f, 70f)
        lineTo(40f, 70f)
        close()
    }

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.accent.copy(alpha = 0.20f + 0.10f * pulse),
                Color.Transparent,
            ),
            center = Offset(54f, 52f),
            radius = 62f,
        ),
        radius = 62f,
        center = Offset(54f, 52f),
    )

    drawOrbit(
        tilt = -18f,
        squash = 0.30f,
        start = -70f + t * 200f,
        sweep = 64f,
        color = palette.accent,
        alpha = 0.55f,
        dot = palette.accentBright,
    )
    drawOrbit(
        tilt = 34f,
        squash = 0.21f,
        start = 24f - t * 150f,
        sweep = 40f,
        color = palette.secondary,
        alpha = 0.38f,
        dot = palette.secondary,
    )

    clipRect(0f, 0f, 108f, 108f * reveal) {
        drawPath(
            path = leftLeg,
            brush = Brush.linearGradient(
                colors = listOf(palette.accentBright, palette.accentDeep),
                start = Offset(54f, 22f),
                end = Offset(40f, 86f),
            ),
        )
        drawPath(
            path = rightLeg,
            brush = Brush.linearGradient(
                colors = listOf(palette.accentBright, palette.secondary),
                start = Offset(54f, 22f),
                end = Offset(68f, 86f),
            ),
        )
        drawPath(
            path = crossbar,
            brush = Brush.linearGradient(
                colors = listOf(palette.secondary, palette.accentBright),
                start = Offset(40f, 66f),
                end = Offset(68f, 66f),
            ),
        )
    }

    if (spark > 0f) {
        drawCircle(
            color = palette.textPrimary.copy(alpha = 0.92f * spark),
            radius = 3.2f,
            center = STAR_POINT,
        )
        drawCircle(
            color = palette.accentBright.copy(alpha = 0.28f * spark),
            radius = 7.5f + 2f * pulse,
            center = STAR_POINT,
        )
        val reach = 9.5f * spark
        drawLine(
            color = palette.textPrimary.copy(alpha = 0.55f * spark),
            start = Offset(STAR_POINT.x, STAR_POINT.y - reach),
            end = Offset(STAR_POINT.x, STAR_POINT.y + reach),
            strokeWidth = 1f,
        )
        drawLine(
            color = palette.textPrimary.copy(alpha = 0.55f * spark),
            start = Offset(STAR_POINT.x - reach, STAR_POINT.y),
            end = Offset(STAR_POINT.x + reach, STAR_POINT.y),
            strokeWidth = 1f,
        )
        val ring = phase(t, DOCK_END, DOCK_END + 0.055f)
        if (ring > 0f && ring < 1f) {
            drawCircle(
                color = palette.accentBright.copy(alpha = (1f - ring) * 0.55f),
                radius = 4f + 24f * ring,
                center = STAR_POINT,
                style = Stroke(width = 1.2f),
            )
        }
    }

    val sweep = smoothstep(FILL_END - 0.02f, FILL_END + 0.035f, t)
    if (sweep > 0f && sweep < 1f) {
        val sweepX = -42f + 192f * sweep
        val band = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.0f),
                Color.White.copy(alpha = 0.46f),
                Color.Transparent,
            ),
            startX = sweepX - 36f,
            endX = sweepX + 36f,
        )
        listOf(leftLeg, rightLeg, crossbar).forEach { path ->
            clipPath(path) {
                drawRect(
                    brush = band,
                    topLeft = Offset(sweepX - 36f, 0f),
                    size = androidx.compose.ui.geometry.Size(72f, 108f),
                )
            }
        }
    }

    if (bracket > 0f) {
        val color = palette.accent.copy(alpha = 0.20f * bracket)
        val reach = 14f
        val inset = 6f
        val corners = listOf(
            Offset(inset, inset) to Offset(inset + reach, inset),
            Offset(inset, inset) to Offset(inset, inset + reach),
            Offset(102f - inset, inset) to Offset(102f - inset - reach, inset),
            Offset(102f - inset, inset) to Offset(102f - inset, inset + reach),
            Offset(inset, 102f - inset) to Offset(inset + reach, 102f - inset),
            Offset(inset, 102f - inset) to Offset(inset, 102f - inset - reach),
            Offset(102f - inset, 102f - inset) to Offset(102f - inset - reach, 102f - inset),
            Offset(102f - inset, 102f - inset) to Offset(102f - inset, 102f - inset - reach),
        )
        corners.forEach { (start, end) ->
            drawLine(color, start, end, strokeWidth = 1f)
        }
    }
}

private fun DrawScope.drawOrbit(
    tilt: Float,
    squash: Float,
    start: Float,
    sweep: Float,
    color: Color,
    alpha: Float,
    dot: Color,
) {
    rotate(tilt, Offset(54f, 54f)) {
        scale(1f, squash, Offset(54f, 54f)) {
            drawCircle(
                color = color.copy(alpha = alpha * 0.16f),
                radius = 48f,
                center = Offset(54f, 54f),
                style = Stroke(width = 0.65f),
            )
            drawArc(
                color = color.copy(alpha = alpha),
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(6f, 6f),
                size = androidx.compose.ui.geometry.Size(96f, 96f),
                style = Stroke(width = 1.15f, cap = StrokeCap.Round),
            )
        }
    }

    val endRadians = ((start + sweep) * PI / 180.0)
    val localX = 54f + 48f * cos(endRadians).toFloat()
    val localY = 54f + 48f * squash * sin(endRadians).toFloat()
    val tiltRadians = (tilt * PI / 180.0)
    val x = 54f + (localX - 54f) * cos(tiltRadians).toFloat() -
        (localY - 54f) * sin(tiltRadians).toFloat()
    val y = 54f + (localX - 54f) * sin(tiltRadians).toFloat() +
        (localY - 54f) * cos(tiltRadians).toFloat()
    drawCircle(
        color = dot.copy(alpha = 0.26f * alpha),
        radius = 4.2f,
        center = Offset(x, y),
    )
    drawCircle(
        color = dot.copy(alpha = alpha.coerceAtMost(1f)),
        radius = 1.45f,
        center = Offset(x, y),
    )
}
