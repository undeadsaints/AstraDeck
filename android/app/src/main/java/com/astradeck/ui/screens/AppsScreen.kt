package com.astradeck.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astradeck.model.Game
import com.astradeck.model.GameCategory
import com.astradeck.model.GameSource
import com.astradeck.ui.components.AppIcon
import com.astradeck.ui.components.CarouselCounter
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckChip
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class AppFilter(val label: String) {
    ALL("All"),
    GAMES("Games"),
    APPS("Apps"),
}

/**
 * Android app drawer. Installed launcher packages live here and stay out of the
 * game Library, Home shelves, and console carousel; this is the only place that
 * lists both Android games and utility apps. The launcher is a console-style
 * horizontal shelf: one enlarged tile, dimmed neighbours, and an A–Z jump strip.
 * Tapping a tile launches the package directly, without a game-detail detour.
 */
@Composable
fun AppsScreen(
    controller: SpatialFocusController,
    games: List<Game>,
    scanning: Boolean,
    onLaunchApp: (Game) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val android = remember(games) {
        games
            .filter { it.source == GameSource.ANDROID && it.romUri == null }
            .sortedBy { it.title.lowercase() }
    }
    var filter by remember { mutableStateOf(AppFilter.ALL) }
    var query by remember { mutableStateOf("") }
    var selectedIndex by remember { mutableStateOf(0) }
    var pendingFocusId by remember { mutableStateOf<String?>(null) }
    val searchRequester = remember { FocusRequester() }
    val filtered = remember(android, filter, query) {
        val byType = when (filter) {
            AppFilter.ALL -> android
            AppFilter.GAMES -> android.filter { it.category == GameCategory.GAME }
            AppFilter.APPS -> android.filter { it.category == GameCategory.APP }
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            byType
        } else {
            byType.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.packageName.orEmpty().contains(trimmed, ignoreCase = true)
            }
        }
    }
    val letters = remember(filtered) {
        filtered.map { appSectionKey(it.title) }.distinct()
    }
    val selected = filtered.getOrNull(selectedIndex) ?: filtered.firstOrNull()

    LaunchedEffect(filter, query) {
        selectedIndex = 0
    }
    LaunchedEffect(filtered) {
        if (selectedIndex > filtered.lastIndex) selectedIndex = 0
    }
    LaunchedEffect(pendingFocusId) {
        val target = pendingFocusId ?: return@LaunchedEffect
        repeat(8) {
            withFrameNanos { }
            if (controller.focus(target)) {
                pendingFocusId = null
                return@LaunchedEffect
            }
            delay(16)
        }
        pendingFocusId = null
    }

    val defaultFocus = filtered.firstOrNull()?.let { "apps-${it.id}" } ?: "apps-rescan"
    InitialFocus(controller, defaultFocus, key = filter)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(
                    text = "App Drawer",
                    style = DeckTypography.displaySmall,
                    color = DeckColors.TextPrimary,
                )
                Text(
                    text = when {
                        android.isEmpty() -> "Installed Android apps appear here after a scan"
                        query.isNotBlank() -> "${filtered.size} of ${android.size} apps"
                        else -> "${android.size} Android apps · separate from your game library"
                    },
                    style = DeckTypography.labelMedium,
                    color = DeckColors.TextTertiary,
                )
            }
            Spacer(Modifier.weight(1f))
            DeckChip(
                label = if (scanning) "Scanning…" else "Rescan",
                selected = false,
                onClick = onRefresh,
                controller = controller,
                focusId = "apps-rescan",
                group = "apps-header",
                icon = DeckIcon.Refresh,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppSearchField(
                query = query,
                onQueryChange = { query = it },
                controller = controller,
                focusRequester = searchRequester,
            )
            Spacer(Modifier.width(4.dp))
            AppFilter.entries.forEach { entry ->
                val count = when (entry) {
                    AppFilter.ALL -> android.size
                    AppFilter.GAMES -> android.count { it.category == GameCategory.GAME }
                    AppFilter.APPS -> android.count { it.category == GameCategory.APP }
                }
                DeckChip(
                    label = "${entry.label} · $count",
                    selected = filter == entry,
                    onClick = { filter = entry },
                    controller = controller,
                    focusId = "apps-filter-${entry.name.lowercase()}",
                    group = "apps-filters",
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DeckIcon(DeckIcon.Grid, Modifier.size(34.dp), DeckColors.TextTertiary)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = when {
                            android.isEmpty() -> "Your app drawer is empty"
                            query.isNotBlank() -> "No apps match “${query.trim()}”"
                            else -> "No ${filter.label.lowercase()} in this view"
                        },
                        style = DeckTypography.headlineSmall,
                        color = DeckColors.TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            android.isEmpty() ->
                                "Installed launcher apps appear here after a library scan. " +
                                    "Games, ROMs, and emulators stay in Library and Emulation."
                            query.isNotBlank() ->
                                "Try a shorter search, or clear it to browse every app."
                            else ->
                                "Switch back to All to see every installed package."
                        },
                        style = DeckTypography.bodyMedium,
                        color = DeckColors.TextSecondary,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (query.isNotBlank()) {
                            DeckButton(
                                label = "Clear search",
                                onClick = { query = "" },
                                controller = controller,
                                focusId = "apps-empty-clear",
                                group = "apps-empty",
                                primary = true,
                                icon = DeckIcon.Close,
                            )
                        }
                        DeckButton(
                            label = if (android.isEmpty()) {
                                "Rescan library"
                            } else if (filter != AppFilter.ALL) {
                                "Show all"
                            } else {
                                "Rescan library"
                            },
                            onClick = {
                                if (android.isEmpty() || filter == AppFilter.ALL) {
                                    onRefresh()
                                } else {
                                    filter = AppFilter.ALL
                                }
                            },
                            controller = controller,
                            focusId = "apps-empty-rescan",
                            group = "apps-empty",
                            primary = query.isBlank(),
                            icon = if (android.isEmpty() || filter == AppFilter.ALL) {
                                DeckIcon.Refresh
                            } else {
                                DeckIcon.Grid
                            },
                        )
                    }
                }
            }
        } else {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val density = LocalDensity.current
                val railScroll = rememberScrollState()
                val sidePadding = ((maxWidth - APP_RAIL_CELL) / 2).coerceAtLeast(0.dp)

                LaunchedEffect(selectedIndex, filtered) {
                    if (filtered.isEmpty()) return@LaunchedEffect
                    val index = selectedIndex.coerceIn(0, filtered.lastIndex)
                    val target = with(density) {
                        ((APP_RAIL_CELL + APP_RAIL_GAP) * index.toFloat()).roundToPx()
                    }
                    // Snap to the fixed centre slot. Animated scrolling gets
                    // interrupted by the focus system's own edge bring-into-view.
                    railScroll.scrollTo(target)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 2.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    selected?.let { AppHero(it) }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(APP_RAIL_HEIGHT),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(railScroll)
                                .padding(horizontal = sidePadding),
                            horizontalArrangement = Arrangement.spacedBy(APP_RAIL_GAP),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            filtered.forEachIndexed { index, app ->
                                AppSwitchTile(
                                    game = app,
                                    selected = index == selectedIndex,
                                    controller = controller,
                                    onFocused = { selectedIndex = index },
                                    onClick = { onLaunchApp(app) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    if (letters.size > 1 && selected != null) {
                        val activeLetter = appSectionKey(selected.title)
                        AppAlphabetStrip(
                            letters = letters,
                            activeLetter = activeLetter,
                            controller = controller,
                            onJump = { letter ->
                                val index = filtered.indexOfFirst {
                                    appSectionKey(it.title) == letter
                                }
                                if (index >= 0) {
                                    selectedIndex = index
                                    pendingFocusId = "apps-${filtered[index].id}"
                                }
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    AppRailFooter(
                        index = selectedIndex.coerceIn(
                            0,
                            (filtered.size - 1).coerceAtLeast(0),
                        ),
                        count = filtered.size,
                    )
                }
            }
        }
    }
}

/** Section key used by the drawer's A–Z jumps; symbols and digits collect under #. */
private fun appSectionKey(title: String): String {
    val first = title.trim().firstOrNull()?.uppercaseChar()
    return if (first != null && first in 'A'..'Z') first.toString() else "#"
}

private val APP_RAIL_CELL = 168.dp
private val APP_RAIL_GAP = 12.dp
private val APP_RAIL_HEIGHT = 186.dp
private val APP_PLATE_SELECTED = 158.dp
private val APP_PLATE_REST = 108.dp

@Composable
private fun AppSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    controller: SpatialFocusController,
    focusRequester: FocusRequester,
) {
    val shape = RoundedCornerShape(50)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .width(252.dp)
            .height(38.dp)
            .deckFocusable(
                controller = controller,
                id = "apps-search",
                group = "apps-header",
                layer = FocusLayers.MAIN,
                cornerRadius = 19.dp,
                onClick = { focusRequester.requestFocus() },
            )
            .clip(shape)
            .background(DeckColors.Surface1)
            .border(1.dp, DeckColors.StrokeMedium, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeckIcon(DeckIcon.Search, Modifier.size(15.dp), DeckColors.TextTertiary)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search apps",
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextTertiary,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = DeckTypography.bodySmall.copy(color = DeckColors.TextPrimary),
                cursorBrush = SolidColor(DeckColors.Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        if (it.isFocused) controller.onFocused("apps-search")
                    }
                    .focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onQueryChange("") },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                DeckIcon(DeckIcon.Close, Modifier.size(12.dp), DeckColors.TextTertiary)
            }
        }
    }
}

/**
 * Console-style hero for the focused app. It carries the A–Z letter, category,
 * title, and install/playtime line, so the rail itself can stay icon-first.
 */
@Composable
private fun AppHero(game: Game) {
    val meta = if (game.installed) {
        "Installed · ${game.activityLabel}"
    } else {
        "Not installed"
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = appSectionKey(game.title),
                style = DeckTypography.labelSmall,
                color = DeckColors.Accent,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${game.category.label.uppercase()} · ANDROID",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = game.title,
            style = DeckTypography.displaySmall,
            color = DeckColors.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(0.86f),
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = meta,
            style = DeckTypography.bodySmall,
            color = DeckColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One cell on the horizontal shelf. The focus target stays a constant 168 dp so
 * D-pad bounds do not wobble while the visible plate grows; only the artwork
 * scales. [onFocused] drives the hero, alphabet highlight, and centred scroll.
 */
@Composable
private fun AppSwitchTile(
    game: Game,
    selected: Boolean,
    controller: SpatialFocusController,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    val plateSize by animateDpAsState(
        targetValue = if (selected) APP_PLATE_SELECTED else APP_PLATE_REST,
        animationSpec = tween(180),
        label = "appTilePlateSize",
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 30.dp else 22.dp,
        animationSpec = tween(180),
        label = "appTileCorner",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.62f,
        animationSpec = tween(180),
        label = "appTileContentAlpha",
    )
    val glow by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(220),
        label = "appTileGlow",
    )
    val shape = RoundedCornerShape(corner)
    val style = LocalDeckStyle.current

    Box(
        modifier = Modifier
            .width(APP_RAIL_CELL)
            .height(APP_RAIL_CELL)
            .semantics { contentDescription = "${game.title}, ${game.category.label}" }
            .deckFocusable(
                controller = controller,
                id = "apps-${game.id}",
                group = "apps-grid",
                cornerRadius = style.cardCorner + 14.dp,
                autoBringIntoView = false,
                onFocusedChange = { focused -> if (focused) onFocused() },
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(plateSize + 44.dp)
                .graphicsLayer { alpha = glow }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            DeckColors.Accent.copy(alpha = 0.20f),
                            Color.Transparent,
                        ),
                    ),
                    CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .size(plateSize)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            DeckColors.Surface2.copy(
                                alpha = if (selected) 0.96f else 0.52f,
                            ),
                            DeckColors.Surface1.copy(
                                alpha = if (selected) 0.96f else 0.62f,
                            ),
                        ),
                    ),
                )
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) {
                        DeckColors.Accent.copy(alpha = 0.72f)
                    } else {
                        DeckColors.StrokeSubtle
                    },
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                packageName = game.packageName,
                size = plateSize - 18.dp,
                cornerRadius = corner * 0.55f,
                background = Color.Transparent,
                modifier = Modifier.graphicsLayer { alpha = contentAlpha },
            )
        }
    }
}

/**
 * Compact A–Z rail. Every letter that exists in the current filter is a focus
 * target, so a controller can jump straight to that section without scrolling
 * through the shelf one tile at a time.
 */
@Composable
private fun AppAlphabetStrip(
    letters: List<String>,
    activeLetter: String,
    controller: SpatialFocusController,
    onJump: (String) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        letters.forEach { letter ->
            val active = letter == activeLetter
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(26.dp)
                    .semantics { contentDescription = "Jump to $letter" }
                    .deckFocusable(
                        controller = controller,
                        id = "apps-letter-${letter.lowercase()}",
                        group = "apps-alpha",
                        cornerRadius = 7.dp,
                        onClick = { onJump(letter) },
                    )
                    .clip(RoundedCornerShape(7.dp))
                    .background(
                        if (active) {
                            DeckColors.Accent.copy(alpha = 0.12f)
                        } else {
                            Color.Transparent
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter,
                    style = DeckTypography.labelSmall,
                    color = if (active) DeckColors.Accent else DeckColors.TextTertiary,
                )
                if (active) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                            .width(10.dp)
                            .height(2.dp)
                            .background(DeckColors.Accent, RoundedCornerShape(50)),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRailFooter(index: Int, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(DeckColors.Surface2)
                .border(1.dp, DeckColors.StrokeMedium, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "A",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextPrimary,
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Launch",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
        )
        Spacer(Modifier.width(18.dp))
        Text(
            text = "D-pad browse",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
        )
        Spacer(Modifier.width(16.dp))
        CarouselCounter(index = index, count = count)
    }
}
