package com.astradeck.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astradeck.model.Game
import com.astradeck.model.GameSource
import com.astradeck.model.RomSystemCatalog
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckChip
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckIconButton
import com.astradeck.ui.components.GameCard
import com.astradeck.ui.components.GameCardVariant
import com.astradeck.ui.components.LibraryWheel
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckStyle

private enum class LibraryFilter(val label: String) {
    ALL("All"),
    WINDOWS("Windows"),
    ROMS("ROMs"),
    EMULATORS("Emulators"),
    INSTALLED("Installed"),
}

private enum class LibrarySort(val label: String) {
    RECENT("Recent"),
    TITLE("A-Z"),
    SIZE("Size"),
    PLAYTIME("Playtime"),
    ;

    fun next(): LibrarySort = entries[(ordinal + 1) % entries.size]
}

private enum class LibraryView {
    GRID,
    WHEEL,
}

@Composable
fun LibraryScreen(
    controller: SpatialFocusController,
    games: List<Game>,
    onOpenGame: (Game) -> Unit,
    modifier: Modifier = Modifier,
    initialFocusId: String? = null,
    initialRomFilter: Boolean = false,
    initialPlatform: String? = null,
    scanning: Boolean = false,
    wheelMode: Boolean = true,
    onWheelModeChange: (Boolean) -> Unit = {},
    initialSelectedGameId: String? = null,
    onSelectedGameChange: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    onAddRomFolder: () -> Unit = {},
    homeMode: Boolean = false,
    onOpenDownloads: () -> Unit = {},
    onOpenThemes: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    var filter by remember(initialRomFilter, initialPlatform) {
        mutableStateOf(
            if (homeMode) {
                LibraryFilter.ALL
            } else if (initialRomFilter || initialPlatform != null) {
                LibraryFilter.ROMS
            } else {
                LibraryFilter.ALL
            },
        )
    }
    var platformKey by remember(initialPlatform) { mutableStateOf(initialPlatform) }
    var sort by remember { mutableStateOf(LibrarySort.RECENT) }
    val view = if (homeMode || wheelMode) LibraryView.WHEEL else LibraryView.GRID
    var query by remember { mutableStateOf("") }
    val searchRequester = remember { FocusRequester() }

    val romGames = remember(games) { games.filter { it.romUri != null } }
    val platformCounts = remember(romGames) {
        romGames.groupingBy { it.romPlatformKey ?: "other" }.eachCount()
    }

    val filtered = remember(filter, sort, query, games, platformKey) {
        val bySource = when (filter) {
            // Installed Android packages live in the App Drawer, never the game Library.
            LibraryFilter.ALL -> games.filter { it.source != GameSource.ANDROID }
            LibraryFilter.WINDOWS -> games.filter { it.source == GameSource.WINDOWS }
            LibraryFilter.ROMS -> games.filter {
                it.romUri != null && (platformKey == null || it.romPlatformKey == platformKey)
            }
            LibraryFilter.EMULATORS -> games.filter {
                it.source == GameSource.EMULATOR && it.romUri == null
            }
            LibraryFilter.INSTALLED -> games.filter {
                it.installed && it.source != GameSource.ANDROID
            }
        }
        val trimmed = query.trim()
        val searched = if (trimmed.isEmpty()) {
            bySource
        } else {
            bySource.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.developer.contains(trimmed, ignoreCase = true) ||
                    it.genre.contains(trimmed, ignoreCase = true)
            }
        }
        when (sort) {
            LibrarySort.RECENT -> searched.sortedBy { games.indexOf(it) }
            LibrarySort.TITLE -> searched.sortedBy { it.title }
            LibrarySort.SIZE -> searched.sortedByDescending { it.sizeGb }
            LibrarySort.PLAYTIME -> searched.sortedByDescending { it.playtimeMinutes }
        }
    }

    val selectedGame = remember(filtered, initialSelectedGameId) {
        filtered.firstOrNull { it.id == initialSelectedGameId }
    }
    val defaultFocus = when {
        view == LibraryView.WHEEL -> "lib-wheel"
        initialFocusId != null && filtered.any { "lib-${it.id}" == initialFocusId } -> initialFocusId
        selectedGame != null -> "lib-${selectedGame.id}"
        filtered.isNotEmpty() -> "lib-${filtered.first().id}"
        else -> "lib-filter-all"
    }
    InitialFocus(controller, defaultFocus, key = view)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (homeMode) "Astra" else "Library",
                style = DeckTypography.displaySmall,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "${filtered.size.toString().padStart(2, '0')} titles",
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )
            Spacer(Modifier.weight(1f))
            if (homeMode) {
                DeckChip(
                    label = "Downloads",
                    selected = false,
                    onClick = onOpenDownloads,
                    controller = controller,
                    focusId = "home-nav-downloads",
                    group = "lib-header",
                    icon = DeckIcon.Download,
                )
                Spacer(Modifier.width(10.dp))
                DeckChip(
                    label = "Theme Store",
                    selected = false,
                    onClick = onOpenThemes,
                    controller = controller,
                    focusId = "home-nav-themes",
                    group = "lib-header",
                    icon = DeckIcon.Spark,
                )
                Spacer(Modifier.width(10.dp))
                DeckChip(
                    label = "Options",
                    selected = false,
                    onClick = onOpenSettings,
                    controller = controller,
                    focusId = "home-nav-options",
                    group = "lib-header",
                    icon = DeckIcon.Settings,
                )
                Spacer(Modifier.width(10.dp))
            }
            DeckIconButton(
                icon = DeckIcon.Folder,
                contentDescription = "Add a ROM folder",
                onClick = onAddRomFolder,
                controller = controller,
                focusId = "lib-add-roms",
                group = "lib-header",
                size = 38.dp,
            )
            Spacer(Modifier.width(10.dp))
            LibrarySearchField(
                query = query,
                onQueryChange = { query = it },
                controller = controller,
                focusRequester = searchRequester,
            )
            Spacer(Modifier.width(10.dp))
            DeckChip(
                label = "Sort: ${sort.label}",
                selected = false,
                onClick = { sort = sort.next() },
                controller = controller,
                focusId = "lib-sort",
                group = "lib-header",
                icon = DeckIcon.Tune,
            )
            Spacer(Modifier.width(10.dp))
            DeckChip(
                label = if (scanning) "Scanning…" else "Rescan",
                selected = false,
                onClick = onRefresh,
                controller = controller,
                focusId = "lib-refresh",
                group = "lib-header",
                icon = DeckIcon.Refresh,
            )
        }
        if (!homeMode) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryFilter.entries.forEach { entry ->
                    DeckChip(
                        label = entry.label,
                        selected = filter == entry,
                        onClick = {
                            filter = entry
                            if (entry != LibraryFilter.ROMS) platformKey = null
                        },
                        controller = controller,
                        focusId = "lib-filter-${entry.name.lowercase()}",
                        group = "lib-filters",
                    )
                }
                Spacer(Modifier.weight(1f))
                DeckChip(
                    label = if (view == LibraryView.GRID) "Wheel" else "Grid",
                    selected = view == LibraryView.WHEEL,
                    onClick = {
                        onWheelModeChange(view == LibraryView.GRID)
                    },
                    controller = controller,
                    focusId = "lib-view",
                    group = "lib-filters",
                    icon = DeckIcon.Display,
                )
            }
        }

        if (filter == LibraryFilter.ROMS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeckChip(
                    label = "All systems",
                    selected = platformKey == null,
                    onClick = { platformKey = null },
                    controller = controller,
                    focusId = "lib-platform-all",
                    group = "lib-platforms",
                )
                RomSystemCatalog.entries.forEach { system ->
                    val count = platformCounts[system.key] ?: 0
                    if (count > 0 || platformKey == system.key) {
                        DeckChip(
                            label = "${system.label} · $count",
                            selected = platformKey == system.key,
                            onClick = { platformKey = system.key },
                            controller = controller,
                            focusId = "lib-platform-${system.key}",
                            group = "lib-platforms",
                            consoleKey = system.key,
                        )
                    }
                }
                val otherCount = platformCounts["other"] ?: 0
                if (otherCount > 0) {
                    DeckChip(
                        label = "Other · $otherCount",
                        selected = platformKey == "other",
                        onClick = { platformKey = "other" },
                        controller = controller,
                        focusId = "lib-platform-other",
                        group = "lib-platforms",
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(0.6f),
                ) {
                    DeckIcon(
                        icon = if (homeMode) DeckIcon.Library else DeckIcon.Search,
                        modifier = Modifier.size(34.dp),
                        tint = DeckColors.TextTertiary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (homeMode) "Your wheel is empty" else "No games match that filter",
                        style = DeckTypography.headlineSmall,
                        color = DeckColors.TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (homeMode) {
                            "Add a ROM folder or install a game. The carousel fills in automatically."
                        } else {
                            "Try a different source or clear the search field."
                        },
                        style = DeckTypography.bodyMedium,
                        color = DeckColors.TextSecondary,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DeckButton(
                            label = if (homeMode) "Add ROM folder" else "Reset filters",
                            onClick = {
                                if (homeMode) {
                                    onAddRomFolder()
                                } else {
                                    filter = LibraryFilter.ALL
                                    platformKey = null
                                    query = ""
                                }
                            },
                            controller = controller,
                            focusId = "lib-reset",
                            group = "lib-empty",
                            primary = true,
                            icon = if (homeMode) DeckIcon.Folder else DeckIcon.Refresh,
                        )
                        if (homeMode) {
                            DeckButton(
                                label = "Downloads",
                                onClick = onOpenDownloads,
                                controller = controller,
                                focusId = "lib-empty-downloads",
                                group = "lib-empty",
                                primary = false,
                                icon = DeckIcon.Download,
                            )
                        }
                    }
                }
            }
        } else {
            when (view) {
                LibraryView.GRID -> BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    val columns = ((maxWidth + 14.dp) / 170.dp).toInt().coerceAtLeast(2)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        filtered.chunked(columns).forEach { rowGames ->
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                rowGames.forEach { game ->
                                    GameCard(
                                        game = game,
                                        controller = controller,
                                        focusId = "lib-${game.id}",
                                        group = "lib-grid",
                                        variant = GameCardVariant.Portrait,
                                        onClick = { onOpenGame(game) },
                                    )
                                }
                            }
                        }
                    }
                }

                LibraryView.WHEEL -> LibraryWheel(
                    games = filtered,
                    controller = controller,
                    onOpenGame = onOpenGame,
                    initialSelectedGameId = initialSelectedGameId,
                    onSelectedGameChange = onSelectedGameChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    controller: SpatialFocusController,
    focusRequester: FocusRequester,
) {
    val shape = RoundedCornerShape(50)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .width(232.dp)
            .height(38.dp)
            .deckFocusable(
                controller = controller,
                id = "lib-search",
                group = "lib-header",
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
                    text = "Search library",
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

