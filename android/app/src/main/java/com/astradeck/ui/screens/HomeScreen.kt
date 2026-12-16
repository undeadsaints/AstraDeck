package com.astradeck.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.DeviceState
import com.astradeck.model.Game
import com.astradeck.model.GameSource
import com.astradeck.ui.components.AppIcon
import com.astradeck.ui.components.ArtVariant
import com.astradeck.ui.components.CarouselCounter
import com.astradeck.ui.components.CarouselRail
import com.astradeck.ui.components.CompatibilityBadge
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckIconButton
import com.astradeck.ui.components.DeckProgressBar
import com.astradeck.ui.components.DeckShelf
import com.astradeck.ui.components.GameArt
import com.astradeck.ui.components.GameCardVariant
import com.astradeck.ui.components.GameCartridge
import com.astradeck.ui.components.SourceBadge
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckStyle

@Composable
fun HomeScreen(
    controller: SpatialFocusController,
    games: List<Game>,
    device: DeviceState,
    onOpenGame: (Game) -> Unit,
    onPlayGame: (Game) -> Unit,
    onSeeLibrary: () -> Unit,
    onRefresh: () -> Unit,
    scanning: Boolean,
    modifier: Modifier = Modifier,
    initialFocusId: String? = null,
) {
    // Android packages belong to the App Drawer, not Home shelves.
    val libraryGames = remember(games) { games.filter { it.source != GameSource.ANDROID } }
    val featured = libraryGames.firstOrNull()
    val spotlight = remember(libraryGames) {
        val installedRecent = libraryGames
            .filter { it.installed }
            .sortedByDescending { it.lastPlayedEpochMs }
        (installedRecent + libraryGames).distinctBy { it.id }.take(6)
    }
    var spotlightIndex by remember(spotlight) { mutableStateOf(0) }
    val heroGame = spotlight.getOrNull(spotlightIndex) ?: featured
    val recent = libraryGames
        .filter { it.lastPlayedEpochMs > 0L }
        .sortedByDescending { it.lastPlayedEpochMs }
        .take(10)
    val installed = libraryGames.take(12)
    val windowsGames = libraryGames.filter { it.source == GameSource.WINDOWS }
    val romGames = libraryGames.filter { it.romUri != null }
    val emulatorGames = libraryGames.filter {
        it.source == GameSource.EMULATOR && it.romUri == null
    }

    InitialFocus(
        controller,
        initialFocusId ?: if (heroGame != null) {
            "hero-continue-${heroGame.id}"
        } else {
            "home-refresh"
        },
        key = Unit,
    )

    if (featured == null || heroGame == null) {
        EmptyHome(
            device = device,
            scanning = scanning,
            onRefresh = onRefresh,
            controller = controller,
            modifier = modifier,
        )
        return
    }

    fun moveSpotlight(delta: Int) {
        if (spotlight.isEmpty()) return
        spotlightIndex = (spotlightIndex + delta + spotlight.size) % spotlight.size
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val heroHeight = minOf(maxWidth * 0.40f, maxHeight * 0.54f).coerceIn(240.dp, 340.dp)
        val panelShape = RoundedCornerShape(LocalDeckStyle.current.panelCorner)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(panelShape)
                    .background(DeckColors.Surface1)
                    .border(1.dp, DeckColors.StrokeSubtle, panelShape),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(heroHeight),
                ) {
                    AnimatedContent(
                        targetState = heroGame,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val from = spotlight.indexOf(initialState)
                            val to = spotlight.indexOf(targetState)
                            if (to >= from) {
                                (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(160)))
                            } else {
                                (slideInHorizontally(tween(260)) { -it / 3 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(160)))
                            }
                        },
                        label = "homeFeatured",
                    ) { active ->
                        HomeHero(
                            game = active,
                            controller = controller,
                            height = heroHeight,
                            index = spotlight.indexOf(active).coerceAtLeast(0),
                            total = spotlight.size,
                            onPlay = { onPlayGame(active) },
                            onDetails = { onOpenGame(active) },
                        )
                    }

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        DeckColors.Accent.copy(alpha = 0.9f),
                                        DeckColors.Secondary.copy(alpha = 0.55f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .background(DeckColors.Background.copy(alpha = 0.42f))
                        .border(1.dp, DeckColors.StrokeSubtle)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "BAY",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.Accent,
                        letterSpacing = 1.8.sp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(DeckColors.StrokeMedium),
                    )
                    Spacer(Modifier.width(14.dp))
                    CarouselRail(
                        games = spotlight,
                        selected = spotlightIndex,
                        onSelect = { index ->
                            if (index != spotlightIndex) spotlightIndex = index
                        },
                        controller = controller,
                        group = "home-carousel",
                        focusPrefix = "home-carousel",
                    )
                    Spacer(Modifier.weight(1f))
                    CarouselCounter(index = spotlightIndex, count = spotlight.size)
                    Spacer(Modifier.width(12.dp))
                    DeckIconButton(
                        icon = DeckIcon.ChevronLeft,
                        contentDescription = "Previous spotlight",
                        onClick = { moveSpotlight(-1) },
                        controller = controller,
                        focusId = "home-carousel-prev",
                        group = "home-carousel",
                        size = 34.dp,
                        background = DeckColors.Surface1,
                    )
                    Spacer(Modifier.width(8.dp))
                    DeckIconButton(
                        icon = DeckIcon.ChevronRight,
                        contentDescription = "Next spotlight",
                        onClick = { moveSpotlight(1) },
                        controller = controller,
                        focusId = "home-carousel-next",
                        group = "home-carousel",
                        size = 34.dp,
                        background = DeckColors.Surface1,
                    )
                }
            }
            DeckShelf(
                title = "Jump back in",
                games = recent,
                controller = controller,
                group = "home-jump",
                onOpenGame = onOpenGame,
                onSeeAll = onSeeLibrary,
            )
            DeckShelf(
                title = "Installed",
                games = installed,
                controller = controller,
                group = "home-installed",
                onOpenGame = onOpenGame,
                onSeeAll = onSeeLibrary,
            )
            DeckShelf(
                title = "Windows games",
                games = windowsGames,
                controller = controller,
                group = "home-windows",
                onOpenGame = onOpenGame,
                onSeeAll = onSeeLibrary,
            )
            DeckShelf(
                title = "ROM library",
                games = romGames,
                controller = controller,
                group = "home-roms",
                onOpenGame = onOpenGame,
                onSeeAll = onSeeLibrary,
            )
            DeckShelf(
                title = "Emulators",
                games = emulatorGames,
                controller = controller,
                group = "home-emu",
                onOpenGame = onOpenGame,
                onSeeAll = onSeeLibrary,
                variant = GameCardVariant.Portrait,
            )
        }
    }
}

@Composable
private fun EmptyHome(
    device: DeviceState,
    scanning: Boolean,
    onRefresh: () -> Unit,
    controller: SpatialFocusController,
    modifier: Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(0.68f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(DeckColors.Surface1)
                    .border(1.dp, DeckColors.StrokeMedium, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                DeckIcon(DeckIcon.Library, Modifier.size(28.dp), DeckColors.Accent)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "No launchable apps yet",
                style = DeckTypography.headlineMedium,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "Astra scanned ${device.displayName} and found no games, apps, or emulators. " +
                    "Install a title or an emulator, then scan again.",
                style = DeckTypography.bodyMedium,
                color = DeckColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            DeckButton(
                label = if (scanning) "Scanning…" else "Rescan library",
                onClick = onRefresh,
                controller = controller,
                focusId = "home-refresh",
                group = "home-empty",
                primary = true,
                icon = DeckIcon.Refresh,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "${device.androidRelease} · ${device.abi} · ${device.gpu.gpu}",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
    }
}

@Composable
private fun HomeHero(
    game: Game,
    controller: SpatialFocusController,
    height: Dp,
    index: Int,
    total: Int,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    val cartridgeHeight = (height * 0.76f).coerceIn(154.dp, 268.dp)
    Box(Modifier.fillMaxSize()) {
        GameArt(game, ArtVariant.Hero, Modifier.fillMaxSize())

        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to DeckColors.Background.copy(alpha = 0.97f),
                        0.38f to DeckColors.Background.copy(alpha = 0.82f),
                        0.68f to DeckColors.Background.copy(alpha = 0.42f),
                        1f to DeckColors.Background.copy(alpha = 0.10f),
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.52f to Color.Transparent,
                        1f to DeckColors.Background.copy(alpha = 0.74f),
                    ),
                ),
        )

        // Spotlight bay: a single cartridge sits on a glowing shelf, with a
        // large bay number as a watermark on the far right.
        Text(
            text = (index + 1).toString().padStart(2, '0'),
            style = DeckTypography.displayLarge.copy(fontSize = 86.sp, lineHeight = 86.sp),
            color = DeckColors.Accent.copy(alpha = 0.13f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 18.dp),
        )

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 46.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(cartridgeHeight * 1.34f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                game.palette.getOrElse(2) { DeckColors.Accent }
                                    .copy(alpha = 0.20f),
                                DeckColors.Accent.copy(alpha = 0.07f),
                                Color.Transparent,
                            ),
                        ),
                        CircleShape,
                    ),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GameCartridge(
                    game = game,
                    modifier = Modifier
                        .height(cartridgeHeight)
                        .width(cartridgeHeight * 0.68f),
                    tilt = 4.5f,
                )
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier
                        .width(cartridgeHeight * 0.92f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    DeckColors.Accent.copy(alpha = 0.75f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 26.dp, top = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(DeckColors.Accent, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "SPOTLIGHT BAY",
                style = DeckTypography.labelSmall,
                color = DeckColors.Accent,
                letterSpacing = 1.8.sp,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "· ${total.toString().padStart(2, '0')} CARTRIDGES",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.60f)
                .padding(start = 28.dp, end = 12.dp, bottom = if (height < 280.dp) 18.dp else 24.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceBadge(game.source)
                CompatibilityBadge(game.compatibility)
            }
            Spacer(Modifier.height(9.dp))
            Text(
                text = game.title,
                style = if (height < 280.dp) DeckTypography.displaySmall else DeckTypography.displayMedium,
                color = DeckColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${game.source.label} · ${game.playtimeLabel} · ${game.shortDriver}" +
                    (game.lastFps?.let { " · $it FPS last session" } ?: ""),
                style = DeckTypography.labelMedium,
                color = DeckColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            if (height >= 280.dp) {
                Text(
                    text = game.tagline,
                    style = DeckTypography.bodyMedium,
                    color = DeckColors.TextSecondary.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DeckButton(
                    label = "Continue",
                    onClick = onPlay,
                    controller = controller,
                    focusId = "hero-continue-${game.id}",
                    group = "hero-${game.id}",
                    primary = true,
                    icon = DeckIcon.Play,
                )
                DeckButton(
                    label = "Details",
                    onClick = onDetails,
                    controller = controller,
                    focusId = "hero-details-${game.id}",
                    group = "hero-${game.id}",
                    primary = false,
                    icon = DeckIcon.Info,
                )
            }
            if (game.resumePercent != null) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeckProgressBar(
                        progress = game.resumePercent / 100f,
                        modifier = Modifier.width(150.dp),
                        height = 4.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${game.resumePercent}% complete",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                    )
                }
            }
        }
    }
}
