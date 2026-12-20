package com.astradeck.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.DeviceState
import com.astradeck.emulation.SaveStateStore
import com.astradeck.model.Game
import com.astradeck.model.GameSource
import com.astradeck.model.RomSystemCatalog
import com.astradeck.ui.components.ArtVariant
import com.astradeck.ui.components.ConsoleBadge
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.GameArt
import com.astradeck.ui.components.ResumeBadge
import com.astradeck.ui.focus.DeckDirection
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.ClockFormat
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private data class ConsoleSystem(
    val key: String,
    val label: String,
    val games: List<Game>,
)

/**
 * Optional console-style home. Original Astra artwork and typography, arranged
 * around a system-logo carousel: a full-bleed crossfading backdrop, a centred
 * snap carousel, a system/count strip, and controller prompts. The regular
 * wheel home stays available in Settings > Appearance.
 */
@Composable
fun ConsoleHomeScreen(
    controller: SpatialFocusController,
    games: List<Game>,
    device: DeviceState,
    clockFormat: ClockFormat,
    resumeStates: Map<String, SaveStateStore.Info> = emptyMap(),
    onSpotlightChange: (String?) -> Unit = {},
    onOpenGame: (Game) -> Unit,
    onResumeGame: (Game) -> Unit = onOpenGame,
    onOpenSystem: (String?) -> Unit,
    onSeeLibrary: () -> Unit,
    onRefresh: () -> Unit,
    scanning: Boolean,
    modifier: Modifier = Modifier,
) {
    val systems = remember(games) { buildSystems(games) }
    if (systems.isEmpty()) {
        ConsoleEmpty(
            device = device,
            scanning = scanning,
            controller = controller,
            onRefresh = onRefresh,
            modifier = modifier,
        )
        return
    }

    val resumeBySystem: Map<String, Pair<Game, SaveStateStore.Info>?> = remember(
        systems,
        resumeStates,
    ) {
        systems.associate { system ->
            system.key to system.games
                .mapNotNull { game -> resumeStates[game.id]?.let { game to it } }
                .maxByOrNull { it.second.savedAtMs }
        }
    }
    val initialIndex = remember(systems, resumeBySystem) {
        val newestKey = resumeBySystem.entries
            .mapNotNull { entry -> entry.value?.let { entry.key to it.second.savedAtMs } }
            .maxByOrNull { it.second }
            ?.first
        newestKey
            ?.let { key -> systems.indexOfFirst { it.key == key }.takeIf { it >= 0 } }
            ?: 0
    }
    var selectedIndex by rememberSaveable { mutableIntStateOf(initialIndex) }
    val safeIndex = selectedIndex.coerceIn(0, systems.lastIndex)
    val selected = systems[safeIndex]
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    var lastHapticIndex by remember { mutableIntStateOf(-1) }

    InitialFocus(
        controller = controller,
        focusId = "console-system-${systems[safeIndex].key}",
        key = systems.map { it.key },
    )

    LaunchedEffect(safeIndex, systems.size) {
        listState.animateScrollToItem(safeIndex)
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val itemWidth = 188.dp
        val sidePadding = ((maxWidth - itemWidth) / 2).coerceAtLeast(0.dp)

        AnimatedContent(
            targetState = selected.key,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                fadeIn(tween(520)) togetherWith fadeOut(tween(420))
            },
            label = "consoleBackdrop",
        ) { backdropKey ->
            val system = systems.firstOrNull { it.key == backdropKey } ?: selected
            val art = resumeBySystem[system.key]?.first
                ?: system.games.maxByOrNull { it.lastPlayedEpochMs }
                ?: system.games.firstOrNull()
            Box(Modifier.fillMaxSize()) {
                if (art != null) {
                    GameArt(
                        game = art,
                        variant = ArtVariant.Hero,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(DeckColors.Background, DeckColors.Surface1),
                                ),
                            ),
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.44f),
                                0.45f to Color.Black.copy(alpha = 0.58f),
                                1f to Color.Black.copy(alpha = 0.90f),
                            ),
                        ),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "CONSOLE",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.Accent,
                    letterSpacing = 2.6.sp,
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .width(1.dp)
                        .height(16.dp)
                        .background(DeckColors.StrokeMedium),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${systems.size} systems · ${games.count { it.romUri != null }} ROMs",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                )
                Spacer(Modifier.weight(1f))
                ConsoleStatus(device = device, clockFormat = clockFormat)
            }

            Spacer(Modifier.weight(1f))
            Text(
                text = "SELECT A SYSTEM",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextSecondary,
                letterSpacing = 2.2.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(16.dp))

            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = sidePadding,
                ),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(systems, key = { _, system -> system.key }) { index, system ->
                    val focused = index == safeIndex
                    val scale by animateFloatAsState(
                        targetValue = if (focused) 1.25f else 0.85f,
                        animationSpec = tween(180),
                        label = "consoleLogoScale",
                    )
                    val alpha by animateFloatAsState(
                        targetValue = if (focused) 1f else 0.5f,
                        animationSpec = tween(180),
                        label = "consoleLogoAlpha",
                    )
                    Column(
                        modifier = Modifier
                            .width(itemWidth)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                this.alpha = alpha
                            }
                            .deckFocusable(
                                controller = controller,
                                id = "console-system-${system.key}",
                                group = "console-carousel",
                                cornerRadius = 20.dp,
                                onFocusedChange = { isFocused ->
                                    if (isFocused) {
                                        selectedIndex = index
                                        if (lastHapticIndex != index) {
                                            lastHapticIndex = index
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.TextHandleMove,
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    if (system.key.isBlank()) onSeeLibrary()
                                    else onOpenSystem(system.key)
                                },
                            )
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val hasResume = resumeBySystem[system.key] != null
                        Box {
                            ConsoleBadge(system.key.ifBlank { "library" }, size = 68.dp)
                            if (hasResume) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 8.dp, y = (-4).dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(DeckColors.Accent)
                                        .border(
                                            1.dp,
                                            Color.Black.copy(alpha = 0.55f),
                                            RoundedCornerShape(50),
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "RESUME",
                                        style = DeckTypography.labelSmall,
                                        color = DeckColors.OnAccent,
                                        fontSize = 7.sp,
                                        letterSpacing = 0.5.sp,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Text(
                            text = system.label,
                            style = DeckTypography.titleSmall,
                            color = if (focused) DeckColors.TextPrimary else DeckColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 9.dp)
                    .align(Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selected.label,
                    style = DeckTypography.titleSmall,
                    color = DeckColors.TextPrimary,
                )
                Text(
                    text = "  •  ${selected.games.size} Games",
                    style = DeckTypography.labelMedium,
                    color = DeckColors.TextSecondary,
                )
            }

            Spacer(Modifier.height(18.dp))
            val spotlight = resumeBySystem[selected.key]?.first
                ?: selected.games.maxByOrNull { it.lastPlayedEpochMs }
                ?: selected.games.firstOrNull()
            LaunchedEffect(spotlight?.id) {
                onSpotlightChange(spotlight?.id)
            }
            val spotlightResume = spotlight?.let { resumeStates[it.id] }
            if (spotlight != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (spotlightResume != null) {
                                "RESUME IN ${selected.label.uppercase()}"
                            } else {
                                "LATEST IN ${selected.label.uppercase()}"
                            },
                            style = DeckTypography.labelSmall,
                            color = if (spotlightResume != null) {
                                DeckColors.Accent
                            } else {
                                DeckColors.TextTertiary
                            },
                            letterSpacing = 1.4.sp,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = spotlight.title,
                            style = DeckTypography.headlineSmall,
                            color = DeckColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (spotlightResume != null) {
                                "Auto resume · ${SaveStateStore.relativeTime(spotlightResume.savedAtMs)} · " +
                                    spotlight.activityLabel +
                                    spotlight.achievement?.let {
                                        " · ${it.label} achievements"
                                    }.orEmpty()
                            } else {
                                spotlight.activityLabel +
                                    spotlight.achievement?.let {
                                        " · ${it.label} achievements"
                                    }.orEmpty()
                            },
                            style = DeckTypography.labelSmall,
                            color = if (spotlightResume != null) {
                                DeckColors.TextSecondary
                            } else {
                                DeckColors.TextSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (spotlightResume != null) {
                        ResumeBadge(savedAtMs = spotlightResume.savedAtMs)
                        Spacer(Modifier.width(12.dp))
                    }
                    DeckButton(
                        label = if (spotlightResume != null) "Resume" else "Open",
                        onClick = {
                            if (spotlightResume != null) {
                                onResumeGame(spotlight)
                            } else {
                                onOpenGame(spotlight)
                            }
                        },
                        controller = controller,
                        focusId = "console-open-spotlight",
                        group = "console-actions",
                        primary = true,
                        icon = DeckIcon.Play,
                        onMoveDirection = { direction ->
                            // Resume sits on the right, so spatial scoring on Up
                            // would pick whichever system badge is aligned above
                            // it instead of the carousel's selected system.
                            if (direction == DeckDirection.Up) {
                                controller.focus("console-system-${selected.key}")
                            } else {
                                false
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            ConsoleFooter()
        }
    }
}

@Composable
private fun ConsoleStatus(device: DeviceState, clockFormat: ClockFormat) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    val formatter = remember(clockFormat) {
        DateTimeFormatter.ofPattern(
            if (clockFormat == ClockFormat.H12) "h:mm a" else "HH:mm",
        )
    }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(15_000)
        }
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = now.format(formatter),
            style = DeckTypography.labelMedium,
            color = DeckColors.TextPrimary,
        )
        Spacer(Modifier.width(10.dp))
        DeckIcon(DeckIcon.Wifi, Modifier.size(14.dp), DeckColors.TextSecondary)
        Spacer(Modifier.width(8.dp))
        DeckIcon(DeckIcon.Battery, Modifier.size(15.dp), DeckColors.TextSecondary)
        Spacer(Modifier.width(4.dp))
        Text(
            text = "${device.batteryPercent}%",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextSecondary,
        )
    }
}

@Composable
private fun ConsoleFooter() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KeyPrompt("A", "Select")
        Spacer(Modifier.width(18.dp))
        KeyPrompt("B", "Back")
        Spacer(Modifier.width(18.dp))
        KeyPrompt("START", "Menu")
        Spacer(Modifier.weight(1f))
        Text(
            text = "Astra console layout · inspired by system-carousel frontends",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun KeyPrompt(key: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = key,
                style = DeckTypography.labelSmall,
                color = DeckColors.TextPrimary,
                fontSize = if (key.length > 2) 7.sp else 10.sp,
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = DeckTypography.labelSmall,
            color = DeckColors.TextSecondary,
        )
    }
}

@Composable
private fun ConsoleEmpty(
    device: DeviceState,
    scanning: Boolean,
    controller: SpatialFocusController,
    onRefresh: () -> Unit,
    modifier: Modifier,
) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth(0.62f),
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
                text = "No systems yet",
                style = DeckTypography.headlineMedium,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = "Add a ROM folder and Astra will turn each system into a " +
                    "carousel entry. Apps and emulators remain available in the library.",
                style = DeckTypography.bodyMedium,
                color = DeckColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            DeckButton(
                label = if (scanning) "Scanning…" else "Rescan library",
                onClick = onRefresh,
                controller = controller,
                focusId = "console-refresh",
                group = "console-empty",
                primary = true,
                icon = DeckIcon.Refresh,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "${device.androidRelease} · ${device.abi} · ${device.gpu.gpu}",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
    }
}

private fun buildSystems(games: List<Game>): List<ConsoleSystem> {
    // Android packages belong to the App Drawer, not the console carousel.
    val libraryGames = games.filter { it.source != GameSource.ANDROID }
    val romGames = libraryGames.filter { it.romUri != null }
    if (romGames.isEmpty()) {
        return if (libraryGames.isEmpty()) {
            emptyList()
        } else {
            listOf(ConsoleSystem("", "Library", libraryGames))
        }
    }
    val grouped = romGames.groupBy { it.romPlatformKey ?: "other" }
    val ordered = RomSystemCatalog.entries.mapNotNull { entry ->
        grouped[entry.key]?.takeIf { it.isNotEmpty() }?.let {
            ConsoleSystem(entry.key, entry.label, it.sortedBy { game -> game.title })
        }
    }
    val known = RomSystemCatalog.entries.map { it.key }.toSet()
    val extras = grouped
        .filterKeys { it !in known && it != "other" }
        .map { (key, items) ->
            ConsoleSystem(key, RomSystemCatalog.label(key), items.sortedBy { it.title })
        }
        .sortedBy { it.label }
    val other = grouped["other"]?.let {
        ConsoleSystem("other", "Other systems", it.sortedBy { game -> game.title })
    }
    return ordered + extras + listOfNotNull(other)
}
