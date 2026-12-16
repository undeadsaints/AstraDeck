package com.astradeck.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.model.Game
import com.astradeck.model.RomSystemCatalog
import com.astradeck.model.RomSystemCategory
import com.astradeck.ui.components.ConsoleBadge
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckChip
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckStyle

/**
 * Emulation is a category picker, not a second game library. Each tile maps to
 * a ROM platform key and opens the Library with that platform filter applied.
 * Emulator packages and core management remain behind the explicit setup chip.
 */
@Composable
fun EmulationScreen(
    controller: SpatialFocusController,
    games: List<Game>,
    installedEmulatorCount: Int,
    romFolderCount: Int,
    scanning: Boolean,
    onOpenSystems: () -> Unit,
    onOpenPlatform: (String) -> Unit,
    onAddRomFolder: () -> Unit,
    onRescan: () -> Unit,
    onSeeAllRoms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val romGames = remember(games) { games.filter { it.romUri != null } }
    val counts = remember(romGames) {
        romGames.groupingBy { it.romPlatformKey ?: "other" }.eachCount()
    }
    val categoriesWithRoms = RomSystemCatalog.entries.filter { (counts[it.key] ?: 0) > 0 }
    val firstSystem = categoriesWithRoms.firstOrNull()?.key

    InitialFocus(
        controller,
        firstSystem?.let { "emu-system-$it" } ?: "emu-add-folder",
        key = Unit,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Emulation",
                    style = DeckTypography.displaySmall,
                    color = DeckColors.TextPrimary,
                )
                Text(
                    text = buildString {
                        append(
                            if (romGames.size == 1) "1 ROM" else "${romGames.size} ROMs",
                        )
                        append(" · ")
                        append(
                            if (categoriesWithRoms.size == 1) {
                                "1 system category"
                            } else {
                                "${categoriesWithRoms.size} system categories"
                            },
                        )
                        append(" · ")
                        append(
                            if (installedEmulatorCount == 1) {
                                "1 emulator installed"
                            } else {
                                "$installedEmulatorCount emulators installed"
                            },
                        )
                        append(" · choose a system to open its shelf")
                    },
                    style = DeckTypography.labelMedium,
                    color = DeckColors.TextTertiary,
                )
            }
            Spacer(Modifier.width(16.dp))
            DeckChip(
                label = "All ROMs",
                selected = false,
                onClick = onSeeAllRoms,
                controller = controller,
                focusId = "emu-all-roms",
                group = "emu-header",
                icon = DeckIcon.Library,
            )
            Spacer(Modifier.width(8.dp))
            DeckChip(
                label = "Emulator setup",
                selected = false,
                onClick = onOpenSystems,
                controller = controller,
                focusId = "emu-systems",
                group = "emu-header",
                icon = DeckIcon.Settings,
            )
            Spacer(Modifier.width(8.dp))
            DeckChip(
                label = if (scanning) "Scanning…" else "Rescan",
                selected = false,
                onClick = onRescan,
                controller = controller,
                focusId = "emu-rescan",
                group = "emu-header",
                icon = DeckIcon.Refresh,
            )
        }

        if (romGames.isEmpty()) {
            EmptyCategories(
                controller = controller,
                scanning = scanning,
                romFolderCount = romFolderCount,
                onAddRomFolder = onAddRomFolder,
                onRescan = onRescan,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "CHOOSE A SYSTEM",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    letterSpacing = 1.6.sp,
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(DeckColors.StrokeSubtle),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "OPENS A FILTERED LIBRARY",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    letterSpacing = 0.8.sp,
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val columns = when {
                    maxWidth >= 1120.dp -> 5
                    maxWidth >= 900.dp -> 4
                    else -> 3
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 2.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RomSystemCatalog.entries.chunked(columns).forEach { rowSystems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowSystems.forEach { system ->
                                SystemTile(
                                    system = system,
                                    count = counts[system.key] ?: 0,
                                    controller = controller,
                                    onClick = { onOpenPlatform(system.key) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(columns - rowSystems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemTile(
    system: RomSystemCategory,
    count: Int,
    controller: SpatialFocusController,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalDeckStyle.current
    val shape = RoundedCornerShape(style.cardCorner)
    val enabled = count > 0
    Box(
        modifier = modifier
            .height(108.dp)
            .deckFocusable(
                controller = controller,
                id = "emu-system-${system.key}",
                group = "emu-systems-grid",
                cornerRadius = style.cardCorner + 4.dp,
                onClick = onClick,
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        DeckColors.Surface2.copy(alpha = 0.92f),
                        DeckColors.Surface1.copy(alpha = 0.84f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                color = if (enabled) DeckColors.StrokeMedium else DeckColors.StrokeSubtle,
                shape = shape,
            ),
    ) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = 0.dp)
                .width(3.dp)
                .height(46.dp)
                .background(
                    if (enabled) DeckColors.Accent else DeckColors.StrokeSubtle,
                    RoundedCornerShape(topStart = style.cardCorner, bottomEnd = 3.dp),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ConsoleBadge(system.key, size = 54.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = system.label,
                    style = DeckTypography.titleSmall,
                    color = if (enabled) DeckColors.TextPrimary else DeckColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = system.tagline,
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (count == 1) "1 ROM" else "$count ROMs",
                    style = DeckTypography.labelSmall,
                    color = if (enabled) DeckColors.Accent else DeckColors.TextTertiary,
                )
            }
            DeckIcon(
                icon = DeckIcon.ChevronRight,
                modifier = Modifier.size(16.dp),
                tint = if (enabled) DeckColors.Accent else DeckColors.TextTertiary,
            )
        }
        Text(
            text = system.key.take(2).uppercase(),
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary.copy(alpha = 0.42f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 5.dp, end = 8.dp),
            letterSpacing = 0.8.sp,
        )
    }
}

@Composable
private fun EmptyCategories(
    controller: SpatialFocusController,
    scanning: Boolean,
    romFolderCount: Int,
    onAddRomFolder: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassPanel(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("nes", "gba", "ps1", "genesis", "n64").forEach { key ->
                    ConsoleBadge(key, size = 48.dp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (scanning) "Scanning your ROM folders…" else "No ROM categories yet",
                style = DeckTypography.headlineSmall,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (romFolderCount == 0) {
                    "Grant read access to a folder of ROMs. Files stay where they are; " +
                        "Astra only reads names, sizes, and platform extensions."
                } else {
                    "The granted folders are scanned for NES, SNES, N64, Genesis, Game Boy, " +
                        "GBA, PlayStation, PSP, GameCube/Wii, and 3DS files. Categories appear " +
                        "here as soon as a ROM is matched."
                },
                style = DeckTypography.bodyMedium,
                color = DeckColors.TextSecondary,
                modifier = Modifier.fillMaxWidth(0.72f),
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DeckButton(
                    label = "Add ROM folder",
                    onClick = onAddRomFolder,
                    controller = controller,
                    focusId = "emu-add-folder",
                    group = "emu-empty",
                    primary = true,
                    icon = DeckIcon.Folder,
                )
                DeckButton(
                    label = "Rescan",
                    onClick = onRescan,
                    controller = controller,
                    focusId = "emu-empty-rescan",
                    group = "emu-empty",
                    primary = false,
                    icon = DeckIcon.Refresh,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Emulation setup and installed emulator packages live behind " +
                    "the Emulator setup chip, not in this category picker.",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
    }
}

// The tile code is intentionally deterministic; a tiny visual index avoids
// inventing a real manufacturer product code.
private fun systemCode(key: String): String =
    key.take(2).uppercase().padEnd(2, 'X')
