package com.astradeck.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.astradeck.emulation.SaveStateStore
import com.astradeck.model.Game
import com.astradeck.model.RomSystemCatalog
import com.astradeck.ui.focus.DeckDirection
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Vertical cover-flow wheel used by the Library's carousel view.
 *
 * The selected cartridge sits still in the middle while the stack rolls past
 * it. Up/Down are handled by the component through [deckFocusable]'s
 * directional hook, so the focus ring never chases cards around the curve and
 * a held direction repeats cleanly. The left panel shows only real cached box
 * art; games without art keep a title-only card, never invented artwork.
 */
@Composable
fun LibraryWheel(
    games: List<Game>,
    controller: SpatialFocusController,
    onOpenGame: (Game) -> Unit,
    modifier: Modifier = Modifier,
    initialSelectedGameId: String? = null,
    onSelectedGameChange: (String) -> Unit = {},
    resumeStates: Map<String, SaveStateStore.Info> = emptyMap(),
) {
    if (games.isEmpty()) return

    val initialIndex = remember(games, initialSelectedGameId) {
        games.indexOfFirst { it.id == initialSelectedGameId }
            .takeIf { it >= 0 }
            ?: 0
    }
    var selectedIndex by remember(games, initialIndex) { mutableStateOf(initialIndex) }
    val safeIndex = selectedIndex.coerceIn(0, games.lastIndex)
    val selected = games[safeIndex]
    val scroll = remember(games, initialIndex) { Animatable(initialIndex.toFloat()) }

    LaunchedEffect(safeIndex) {
        scroll.animateTo(
            targetValue = safeIndex.toFloat(),
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        )
    }

    // Report the landing selection too, so ambient artwork has a game to show
    // before the first scroll.
    LaunchedEffect(selected.id) {
        onSelectedGameChange(selected.id)
    }

    fun select(index: Int) {
        val next = index.coerceIn(0, games.lastIndex)
        if (next == safeIndex) return
        selectedIndex = next
        onSelectedGameChange(games[next].id)
        controller.focus("lib-wheel")
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wheelWidth = (maxWidth * 0.36f).coerceIn(260.dp, 440.dp)
        val centerHeight = (maxHeight * 0.42f).coerceIn(140.dp, 240.dp)
        val step = centerHeight * 0.78f

        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            WheelMediaPanel(
                game = selected,
                index = safeIndex,
                count = games.size,
                resumeInfo = resumeStates[selected.id],
                onOpenGame = onOpenGame,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            Spacer(Modifier.width(22.dp))
            Box(
                modifier = Modifier
                    .width(wheelWidth)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                // Soft light behind the selected cartridge, tinted by its palette.
                Box(
                    Modifier
                        .size(centerHeight * 1.85f)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    selected.palette.getOrElse(2) { DeckColors.Accent }
                                        .copy(alpha = 0.16f),
                                    DeckColors.Accent.copy(alpha = 0.04f),
                                    Color.Transparent,
                                ),
                            ),
                            CircleShape,
                        ),
                )

                for (offset in -4..4) {
                    val index = safeIndex + offset
                    if (index !in games.indices) continue
                    val game = games[index]
                    key(game.id) {
                        val aspect = cartridgeAspectFor(game)
                        val cardHeight = centerHeight
                        val cardWidth = (cardHeight * aspect).coerceIn(70.dp, wheelWidth)
                        GameCartridge(
                            game = game,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(width = cardWidth, height = cardHeight)
                                .graphicsLayer {
                                    val delta = index - scroll.value
                                    val distance = abs(delta).coerceAtMost(3.4f)
                                    translationY = delta * step.toPx()
                                    translationX = distance * 26.dp.toPx()
                                    rotationX = (-delta).coerceIn(-2.8f, 2.8f) * 17f
                                    rotationZ = delta.coerceIn(-2f, 2f) * 1.2f
                                    val scale = 1f - distance * 0.085f
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = (1f - distance * 0.19f).coerceIn(0.22f, 1f)
                                    transformOrigin = TransformOrigin.Center
                                    cameraDistance = 14f * density
                                }
                                .zIndex(
                                    when (index) {
                                        safeIndex -> 20f
                                        else -> 10f - abs(offset).toFloat()
                                    },
                                )
                                .clickable { select(index) },
                            tilt = 0f,
                            statusBadge = index == safeIndex,
                            resumeSavedAtMs = resumeStates[game.id]?.savedAtMs,
                        )
                    }
                }

                // One stable focus target sits at the middle of the wheel. It is
                // transparent apart from the standard focus ring, so the ring
                // always frames the cartridge passing through the selection slot.
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(
                            width = (centerHeight * cartridgeAspectFor(selected))
                                .coerceIn(70.dp, wheelWidth),
                            height = centerHeight,
                        )
                        .zIndex(30f)
                        .semantics { contentDescription = "Selected ${selected.title}" }
                        .deckFocusable(
                            controller = controller,
                            id = "lib-wheel",
                            group = "lib-wheel",
                            layer = FocusLayers.MAIN,
                            cornerRadius = 14.dp,
                            onMoveDirection = { direction ->
                                when (direction) {
                                    DeckDirection.Up -> if (safeIndex > 0) {
                                        select(safeIndex - 1)
                                        true
                                    } else {
                                        false
                                    }
                                    DeckDirection.Down -> if (safeIndex < games.lastIndex) {
                                        select(safeIndex + 1)
                                        true
                                    } else {
                                        false
                                    }
                                    else -> false
                                }
                            },
                            onClick = { onOpenGame(selected) },
                        ),
                )
            }
        }
    }
}

@Composable
private fun WheelMediaPanel(
    game: Game,
    index: Int,
    count: Int,
    resumeInfo: SaveStateStore.Info?,
    onOpenGame: (Game) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(DeckColors.Surface1.copy(alpha = 0.40f))
            .border(1.dp, DeckColors.StrokeSubtle, shape)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "NOW SHOWING",
                style = DeckTypography.labelSmall,
                color = DeckColors.Accent,
                letterSpacing = 1.9.sp,
            )
            Spacer(Modifier.weight(1f))
            CarouselCounter(index = index, count = count)
        }
        Spacer(Modifier.height(14.dp))
        AnimatedContent(
            targetState = game,
            transitionSpec = {
                fadeIn(tween(210)) togetherWith fadeOut(tween(140))
            },
            label = "wheelMedia",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { current ->
            Row(Modifier.fillMaxSize()) {
                WheelArtwork(
                    game = current,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(0.70f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenGame(current) },
                )
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Text(
                        text = current.title,
                        style = DeckTypography.headlineSmall,
                        color = DeckColors.TextPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SourceBadge(current.source, compact = true)
                        if (current.romPlatformKey != null) {
                            PlatformTag(current.romPlatformKey)
                        }
                        if (resumeInfo != null) {
                            ResumeBadge(savedAtMs = resumeInfo.savedAtMs, compact = true)
                        }
                    }
                    if (resumeInfo != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Auto resume ready · ${SaveStateStore.relativeTime(resumeInfo.savedAtMs)}",
                            style = DeckTypography.labelSmall,
                            color = DeckColors.AccentBright,
                            letterSpacing = 0.5.sp,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = current.tagline,
                        style = DeckTypography.bodyMedium,
                        color = DeckColors.TextSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.weight(1f))
                    MetadataLine(
                        label = "PLATFORM",
                        value = RomSystemCatalog.get(current.romPlatformKey)?.label
                            ?: current.source.label,
                    )
                    MetadataLine(
                        label = "RELEASED",
                        value = if (current.releaseYear > 0) {
                            current.releaseYear.toString()
                        } else {
                            "Unknown"
                        },
                    )
                    MetadataLine(
                        label = "LIBRARY",
                        value = buildString {
                            append(sizeLabel(current.sizeGb))
                            if (current.playtimeMinutes > 0) {
                                append(" · ")
                                append(current.playtimeLabel)
                            }
                        },
                    )
                    if (resumeInfo != null) {
                        MetadataLine(
                            label = "RESUME",
                            value = "Auto · " + SaveStateStore.absoluteTime(resumeInfo.savedAtMs),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (resumeInfo != null) {
                            "D-pad up / down rolls the wheel · A opens · resume ready"
                        } else {
                            "D-pad up / down rolls the wheel · A opens"
                        },
                        style = DeckTypography.labelSmall,
                        color = if (resumeInfo != null) {
                            DeckColors.AccentBright
                        } else {
                            DeckColors.TextTertiary
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformTag(platformKey: String) {
    val label = RomSystemCatalog.label(platformKey)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(DeckColors.Accent.copy(alpha = 0.10f))
            .border(1.dp, DeckColors.Accent.copy(alpha = 0.24f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConsoleBadge(platformKey, size = 16.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label.uppercase(),
            style = DeckTypography.labelSmall,
            color = DeckColors.AccentBright,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
            letterSpacing = 1.1.sp,
            modifier = Modifier.width(92.dp),
        )
        Text(
            text = value,
            style = DeckTypography.bodySmall,
            color = DeckColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Real cached box art or a plain title card. Deliberately avoids GameArt's
 * procedural fallback so a missing cover never becomes invented artwork.
 */
@Composable
private fun WheelArtwork(game: Game, modifier: Modifier = Modifier) {
    val path = LocalBoxArtPaths.current[game.id]
    val maxDimension = 900
    var cover by remember(path) {
        mutableStateOf(path?.let { BoxArtBitmapCache.peek(it, maxDimension) })
    }
    LaunchedEffect(path) {
        if (path != null && cover == null) {
            cover = BoxArtBitmapCache.load(path, maxDimension)
        }
    }

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                listOf(DeckColors.Surface2, DeckColors.Background),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = cover
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        } else {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = game.title,
                    style = DeckTypography.titleMedium,
                    color = DeckColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "NO BOX ART",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    letterSpacing = 1.4.sp,
                )
            }
        }
    }
}

private fun sizeLabel(sizeGb: Double): String =
    if (sizeGb >= 0.1) {
        String.format(Locale.US, "%.2f GB", sizeGb)
    } else {
        "${(sizeGb * 1024).roundToInt()} MB"
    }
