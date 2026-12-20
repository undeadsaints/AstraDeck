package com.astradeck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.emulation.SaveStateStore
import com.astradeck.model.Game
import com.astradeck.model.AchievementProgress
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckStyle

enum class GameCardVariant(val width: Dp, val artAspect: Float) {
    Landscape(236.dp, 16f / 9f),
    Portrait(156.dp, 0.68f),
}

/**
 * Art-first library card. Artwork is procedural, badges stay quiet until the
 * card is focused, and the whole card (art + caption) is one focus target.
 */
@Composable
fun GameCard(
    game: Game,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    variant: GameCardVariant,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    layer: String = FocusLayers.MAIN,
    resumeSavedAtMs: Long? = null,
) {
    val style = LocalDeckStyle.current
    val artShape = RoundedCornerShape(style.cardCorner)

    Column(
        modifier = modifier
            .width(variant.width)
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = layer,
                cornerRadius = style.cardCorner + 4.dp,
                onClick = onClick,
            )
            .padding(5.dp),
    ) {
        if (variant == GameCardVariant.Portrait) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(variant.artAspect),
                contentAlignment = Alignment.Center,
            ) {
                GameCartridge(
                    game = game,
                    modifier = Modifier.fillMaxSize(),
                    statusBadge = true,
                    resumeSavedAtMs = resumeSavedAtMs,
                )
                if (game.resumePercent != null) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp)
                            .width(58.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.42f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(game.resumePercent / 100f)
                                .background(DeckColors.Accent),
                        )
                    }
                }
            }
        }

        if (variant == GameCardVariant.Landscape) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(variant.artAspect)
                .clip(artShape)
                .background(DeckColors.Surface1)
                .border(1.dp, DeckColors.StrokeSubtle, artShape),
        ) {
            GameArt(
                game = game,
                variant = ArtVariant.Landscape,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.62f),
                        ),
                    ),
            )

            val iconPackage = game.packageName ?: game.emulatorPackage
            if (iconPackage != null) {
                AppIcon(
                    packageName = iconPackage,
                    modifier = Modifier.align(Alignment.Center),
                    size = if (variant == GameCardVariant.Portrait) 54.dp else 44.dp,
                    cornerRadius = 13.dp,
                    background = Color.Black.copy(alpha = 0.38f),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceBadge(game.source, compact = true)
                if (resumeSavedAtMs != null) {
                    ResumeBadge(savedAtMs = resumeSavedAtMs, compact = true)
                }
                if (game.resumePercent != null) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.46f))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${game.resumePercent}%",
                            style = DeckTypography.labelSmall,
                            color = DeckColors.TextPrimary,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (game.installed) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(DeckColors.Success.copy(alpha = 0.18f))
                            .border(1.dp, DeckColors.Success.copy(alpha = 0.38f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(DeckIcon.Check, Modifier.size(12.dp), DeckColors.Success)
                    }
                } else {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.46f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(DeckIcon.Download, Modifier.size(12.dp), DeckColors.TextSecondary)
                    }
                }
                game.achievement?.let { progress ->
                    AchievementChip(progress = progress, compact = true)
                }
            }

            if (variant == GameCardVariant.Landscape) {
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = game.title,
                        style = DeckTypography.titleSmall,
                        color = DeckColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (game.romUri != null) {
                            "${game.developer} · ${if (game.installed) game.activityLabel else "Emulator missing"}"
                        } else {
                            "${game.genre} · ${if (game.installed) game.activityLabel else "Not installed"}"
                        },
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextSecondary.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (game.resumePercent != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.10f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(game.resumePercent / 100f)
                            .height(3.dp)
                            .background(DeckColors.Accent),
                    )
                }
            }
        }
        }

        if (variant == GameCardVariant.Portrait) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = game.title,
                style = DeckTypography.titleSmall,
                color = DeckColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildString {
                        append(if (game.romUri != null) game.developer else game.source.label)
                        append(" · ")
                        append(if (game.installed) game.activityLabel else "Not installed")
                    },
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                game.achievement?.let { progress ->
                    Spacer(Modifier.width(5.dp))
                    AchievementChip(progress = progress, compact = true)
                }
                Spacer(Modifier.width(5.dp))
                StatusDot(
                    color = DeckColors.compatibilityColor(game.compatibility),
                    size = 5.dp,
                )
            }
        } else {
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${game.source.label} · ${game.compatibility.label}",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                game.achievement?.let { progress ->
                    AchievementChip(progress = progress, compact = false)
                    Spacer(Modifier.width(6.dp))
                }
                if (game.lastFps != null) {
                    Text(
                        text = "${game.lastFps} fps",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary.copy(alpha = 0.85f),
                        letterSpacing = 0.4.sp,
                    )
                }
            }
        }
    }
}

/** Gold only when the set is mastered; otherwise quiet progress on black. */
@Composable
private fun AchievementChip(
    progress: AchievementProgress,
    compact: Boolean,
) {
    val gold = Color(0xFFE8B75D)
    val mastered = progress.mastered
    val background = if (mastered) {
        gold.copy(alpha = 0.92f)
    } else {
        Color.Black.copy(alpha = 0.52f)
    }
    val foreground = if (mastered) Color(0xFF2B1C05) else gold
    val border = if (mastered) gold else gold.copy(alpha = 0.34f)
    val shape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .padding(horizontal = if (compact) 6.dp else 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeckIcon(
            icon = DeckIcon.Trophy,
            modifier = Modifier.size(if (compact) 10.dp else 11.dp),
            tint = foreground,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (mastered) {
                "MASTERED"
            } else {
                progress.label
            },
            style = DeckTypography.labelSmall,
            color = foreground,
            letterSpacing = if (mastered) 0.7.sp else 0.2.sp,
            maxLines = 1,
        )
    }
}

/**
 * A horizontally scrolling home shelf with a section header and optional
 * "See all" target. Cards are composed eagerly so the custom focus engine can
 * reach off-screen targets; focus brings them into view.
 */
@Composable
fun DeckShelf(
    title: String,
    games: List<Game>,
    controller: SpatialFocusController,
    group: String,
    onOpenGame: (Game) -> Unit,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
    variant: GameCardVariant = GameCardVariant.Landscape,
    resumeStates: Map<String, SaveStateStore.Info> = emptyMap(),
) {
    if (games.isEmpty()) return

    Column(modifier.fillMaxWidth()) {
        SectionHeader(
            title = title,
            count = games.size,
            actionLabel = if (onSeeAll != null) "See all" else null,
            onAction = onSeeAll,
            controller = controller,
            actionFocusId = "$group-see-all",
            actionGroup = group,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            games.forEach { game ->
                GameCard(
                    game = game,
                    controller = controller,
                    focusId = "$group-${game.id}",
                    group = group,
                    variant = variant,
                    onClick = { onOpenGame(game) },
                    resumeSavedAtMs = resumeStates[game.id]?.savedAtMs,
                )
            }
        }
    }
}
