package com.astradeck.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.astradeck.ui.theme.AmbientArtworkLevel
import com.astradeck.ui.theme.LocalDeckPalette
import kotlin.math.max

/** A loaded cover paired with its path so stale art never lingers for a new selection. */
private data class AmbientFrame(val path: String, val bitmap: ImageBitmap)

/**
 * Game-aware ambient wash for the shell backdrop. Reads the selected game's
 * cached cover through [BoxArtBitmapCache] at a small decode size, blurs it,
 * and lays a palette scrim over it so foreground text keeps its contrast.
 * Crossfades when the selection changes and renders nothing for a missing
 * cover, so items without art simply keep the theme backdrop. Nothing is
 * fetched here: ambient artwork only reuses covers already in the cache.
 */
@Composable
fun AmbientArtwork(
    coverPath: String?,
    level: AmbientArtworkLevel,
    modifier: Modifier = Modifier,
) {
    if (level == AmbientArtworkLevel.OFF) return
    val background = LocalDeckPalette.current.background
    var frame by remember { mutableStateOf<AmbientFrame?>(null) }
    LaunchedEffect(coverPath) {
        val path = coverPath
        if (path.isNullOrBlank()) {
            frame = null
            return@LaunchedEffect
        }
        val bitmap = BoxArtBitmapCache.peek(path, AMBIENT_DECODE_SIZE)
            ?: BoxArtBitmapCache.load(path, AMBIENT_DECODE_SIZE)
        if (bitmap != null) {
            frame = AmbientFrame(path, bitmap)
        } else if (frame?.path != path) {
            // The newly selected game has no usable cover: fade the old wash out
            // instead of leaving the previous game's colors behind.
            frame = null
        }
    }
    Crossfade(
        targetState = frame,
        animationSpec = tween(durationMillis = 560),
        label = "ambientArtwork",
        modifier = modifier,
    ) { current ->
        if (current == null) return@Crossfade
        AmbientCover(current.bitmap, level, background)
    }
}

@Composable
private fun AmbientCover(bitmap: ImageBitmap, level: AmbientArtworkLevel, background: Color) {
    Box(Modifier.fillMaxSize()) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .blur(level.blurDp.dp, BlurredEdgeTreatment.Unbounded),
            contentScale = ContentScale.Crop,
            alpha = level.washAlpha,
        )
        Canvas(Modifier.fillMaxSize()) {
            // Readability scrim, plus a soft vignette so edges melt into the shell.
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(
                        background.copy(alpha = level.scrimTop * 0.84f),
                        background.copy(alpha = level.scrimTop),
                        background.copy(alpha = level.scrimBottom),
                        background.copy(alpha = (level.scrimBottom + 0.08f).coerceAtMost(1f)),
                    ),
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color.Transparent, background.copy(alpha = 0.50f)),
                    center = Offset(size.width * 0.5f, size.height * 0.44f),
                    radius = max(size.width, size.height) * 0.74f,
                ),
            )
        }
    }
}

/** Small decode target: the blur hides pixelation and keeps memory negligible. */
private const val AMBIENT_DECODE_SIZE = 320
