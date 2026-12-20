package com.astradeck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.BoxArtRepository.BoxArtCandidate
import com.astradeck.data.InstalledDriver
import com.astradeck.data.RetroArchCore
import com.astradeck.emulation.EmbeddedCoreCatalog
import com.astradeck.emulation.SaveStateStore
import com.astradeck.model.Game
import com.astradeck.model.LaunchEvent
import com.astradeck.model.TunnelProfile
import com.astradeck.model.formatBytes
import com.astradeck.ui.components.AppIcon
import com.astradeck.ui.components.ArtVariant
import com.astradeck.ui.components.CompatibilityBadge
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckChip
import com.astradeck.ui.components.DeckDivider
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckIconButton
import com.astradeck.ui.components.DetailInfoRow
import com.astradeck.ui.components.GameArt
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.ResumeBadge
import com.astradeck.ui.components.SettingRow
import com.astradeck.ui.components.SourceBadge
import com.astradeck.ui.components.StatTile
import com.astradeck.ui.focus.DeckDirection
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckStyle
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private enum class DetailTab(val label: String) {
    OVERVIEW("Overview"),
    LAUNCH("Launch"),
    ACTIVITY("Activity"),
    SAVES("Saves"),
    FILES("Files"),
}

@Composable
fun GameDetailScreen(
    game: Game,
    controller: SpatialFocusController,
    events: List<LaunchEvent>,
    profiles: List<TunnelProfile>,
    assignedProfileId: String?,
    drivers: List<InstalledDriver>,
    assignedDriverId: String?,
    onBack: () -> Unit,
    onPlay: (Game) -> Unit,
    onAssignTunnel: (String?) -> Unit,
    onAssignDriver: (String?) -> Unit,
    onOpenAppInfo: () -> Unit,
    onVerify: () -> Unit,
    onUninstall: () -> Unit,
    onAction: (String) -> Unit,
    saveStates: List<SaveStateStore.Info?> = emptyList(),
    onDeleteSaveState: (Int) -> Unit = {},
    boxArtCached: Boolean = false,
    boxArtMatchedName: String? = null,
    boxArtBusy: Boolean = false,
    onFetchBoxArt: () -> Unit = {},
    onClearBoxArt: () -> Unit = {},
    boxArtCandidates: List<BoxArtCandidate> = emptyList(),
    boxArtCandidatesBusy: Boolean = false,
    boxArtCandidateMessage: String? = null,
    onFindBoxArtCandidates: (String) -> Unit = {},
    onPickBoxArtCandidate: (BoxArtCandidate) -> Unit = {},
    retroArchCores: List<RetroArchCore> = emptyList(),
    onAssignCore: (String?) -> Unit = {},
    embeddedCores: List<com.astradeck.emulation.EmbeddedCore> = emptyList(),
    onAssignEmbeddedCore: (String?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var tab by remember(game.id) { mutableStateOf(DetailTab.OVERVIEW) }

    // Slot 0 only counts as resumable when it was written by the core this
    // game launches with; a state from another core stays visible in the Saves
    // tab with a differing-core warning instead of promising a resume.
    val autoResume = if (game.usesEmbeddedCore) {
        saveStates.getOrNull(SaveStateStore.AUTO_SLOT)?.takeIf { info ->
            info.coreId.isBlank() || info.coreId == game.embeddedCoreId
        }
    } else {
        null
    }
    val savedSlotCount = saveStates.count { it != null }
    val visibleTabs = remember(game.usesEmbeddedCore) {
        DetailTab.entries.filter { it != DetailTab.SAVES || game.usesEmbeddedCore }
    }
    val primaryLabel = when {
        autoResume != null -> "Resume"
        game.usesEmbeddedCore -> "Play ROM"
        game.romUri != null && !game.installed -> "Emulator missing"
        !game.installed -> "Not installed"
        game.romUri != null -> "Play ROM"
        else -> "Play"
    }
    val gameEvents = remember(events, game.launchKey) {
        events.filter { it.packageName == game.launchKey }
    }
    val assignedProfile = profiles.firstOrNull { it.id == assignedProfileId }
    val assignedDriver = drivers.firstOrNull { it.id == assignedDriverId }

    InitialFocus(controller, "detail-primary")

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeckIconButton(
                icon = DeckIcon.Back,
                contentDescription = "Back",
                onClick = onBack,
                controller = controller,
                focusId = "detail-back",
                group = "detail-header",
                size = 38.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "GAME DETAILS",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = game.title,
                    style = DeckTypography.titleSmall,
                    color = DeckColors.TextPrimary,
                )
            }
            Spacer(Modifier.weight(1f))
            DeckIconButton(
                icon = DeckIcon.More,
                contentDescription = "More options",
                onClick = onOpenAppInfo,
                controller = controller,
                focusId = "detail-more",
                group = "detail-header",
                size = 38.dp,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            DetailHero(
                game = game,
                controller = controller,
                primaryLabel = primaryLabel,
                resumeInfo = autoResume,
                activeTabFocusId = "detail-tab-${tab.name.lowercase()}",
                onPlay = { onPlay(game) },
                onManage = onOpenAppInfo,
            )
            InfoPanel(game, assignedProfile, assignedDriver)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleTabs.forEach { entry ->
                    DeckChip(
                        label = if (entry == DetailTab.SAVES && savedSlotCount > 0) {
                            "${entry.label} · $savedSlotCount"
                        } else {
                            entry.label
                        },
                        selected = tab == entry,
                        onClick = { tab = entry },
                        controller = controller,
                        focusId = "detail-tab-${entry.name.lowercase()}",
                        group = "detail-tabs",
                        onMoveDirection = { direction ->
                            if (direction == DeckDirection.Up) {
                                controller.focus("detail-manage")
                            } else {
                                false
                            }
                        },
                    )
                }
            }
            when (tab) {
                DetailTab.OVERVIEW -> OverviewTab(
                    game = game,
                    controller = controller,
                    boxArtCached = boxArtCached,
                    boxArtMatchedName = boxArtMatchedName,
                    boxArtBusy = boxArtBusy,
                    onFetchBoxArt = onFetchBoxArt,
                    onClearBoxArt = onClearBoxArt,
                    boxArtCandidates = boxArtCandidates,
                    boxArtCandidatesBusy = boxArtCandidatesBusy,
                    boxArtCandidateMessage = boxArtCandidateMessage,
                    onFindBoxArtCandidates = onFindBoxArtCandidates,
                    onPickBoxArtCandidate = onPickBoxArtCandidate,
                )
                DetailTab.LAUNCH -> LaunchTab(
                    game = game,
                    controller = controller,
                    profiles = profiles,
                    drivers = drivers,
                    assignedProfile = assignedProfile,
                    assignedDriver = assignedDriver,
                    onAssignTunnel = onAssignTunnel,
                    onAssignDriver = onAssignDriver,
                    onAction = onAction,
                    retroArchCores = retroArchCores,
                    onAssignCore = onAssignCore,
                    embeddedCores = embeddedCores,
                    onAssignEmbeddedCore = onAssignEmbeddedCore,
                )
                DetailTab.ACTIVITY -> ActivityTab(
                    events = gameEvents,
                    controller = controller,
                    onAction = onAction,
                )
                DetailTab.SAVES -> SavesTab(
                    game = game,
                    controller = controller,
                    saveStates = saveStates,
                    onDeleteSaveState = onDeleteSaveState,
                )
                DetailTab.FILES -> FilesTab(
                    game = game,
                    controller = controller,
                    onOpenAppInfo = onOpenAppInfo,
                    onVerify = onVerify,
                    onUninstall = onUninstall,
                )
            }
        }
    }
}

@Composable
private fun DetailHero(
    game: Game,
    controller: SpatialFocusController,
    primaryLabel: String,
    resumeInfo: SaveStateStore.Info?,
    activeTabFocusId: String,
    onPlay: () -> Unit,
    onManage: () -> Unit,
) {
    val heroShape = RoundedCornerShape(LocalDeckStyle.current.panelCorner)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1.35f)
                .aspectRatio(16f / 9f)
                .clip(heroShape)
                .background(DeckColors.Surface1)
                .border(1.dp, DeckColors.StrokeSubtle, heroShape),
        ) {
            GameArt(game, ArtVariant.Landscape, Modifier.fillMaxSize())
            val heroIconPackage = game.packageName ?: game.emulatorPackage
            if (heroIconPackage != null) {
                AppIcon(
                    packageName = heroIconPackage,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                    size = 46.dp,
                    cornerRadius = 12.dp,
                    background = Color.Black.copy(alpha = 0.40f),
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompatibilityBadge(game.compatibility)
                SourceBadge(game.source)
            }
            if (game.lastFps != null) {
                Text(
                    text = "${game.lastFps} FPS",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.Success,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.48f))
                        .border(1.dp, DeckColors.Success.copy(alpha = 0.25f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }

        Column(Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceBadge(game.source)
                if (game.installed || game.usesEmbeddedCore) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DeckIcon(DeckIcon.Check, Modifier.size(13.dp), DeckColors.Success)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (game.installed) "INSTALLED" else "BUNDLED CORE",
                            style = DeckTypography.labelSmall,
                            color = DeckColors.Success,
                            letterSpacing = 0.8.sp,
                        )
                    }
                }
                if (resumeInfo != null) {
                    Spacer(Modifier.width(6.dp))
                    ResumeBadge(savedAtMs = resumeInfo.savedAtMs)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = game.title,
                style = DeckTypography.displaySmall,
                color = DeckColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = listOfNotNull(
                    game.developer.takeIf { it.isNotBlank() },
                    game.releaseYear.takeIf { it > 0 }?.toString(),
                    game.genre.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                style = DeckTypography.bodyMedium,
                color = DeckColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(9.dp))
            Text(
                text = when {
                    game.playtimeMinutes > 0 ->
                        "${game.playtimeLabel} played · Last played ${game.lastPlayed}"
                    game.lastPlayedEpochMs > 0L -> "Last played ${game.lastPlayed}"
                    else -> "Not played yet"
                },
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(9.dp))
            Text(
                text = game.tagline,
                style = DeckTypography.bodyMedium,
                color = DeckColors.TextSecondary.copy(alpha = 0.92f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            DeckButton(
                label = primaryLabel,
                onClick = onPlay,
                controller = controller,
                focusId = "detail-primary",
                group = "detail-actions",
                modifier = Modifier.fillMaxWidth(),
                primary = true,
                icon = DeckIcon.Play,
                onMoveDirection = { direction ->
                    if (direction == DeckDirection.Down) {
                        controller.focus("detail-manage")
                    } else {
                        false
                    }
                },
            )
            Spacer(Modifier.height(9.dp))
            DeckButton(
                label = when {
                    game.usesEmbeddedCore -> "On-device core"
                    game.romUri != null -> "Emulator info"
                    else -> "App info"
                },
                onClick = onManage,
                controller = controller,
                focusId = "detail-manage",
                group = "detail-actions",
                modifier = Modifier.fillMaxWidth(),
                primary = false,
                icon = DeckIcon.Info,
                onMoveDirection = { direction ->
                    when (direction) {
                        // The tab row sits far left under these full-width
                        // buttons; spatial scoring would skip it for aligned
                        // content below the fold.
                        DeckDirection.Down -> controller.focus(activeTabFocusId)
                        DeckDirection.Up -> controller.focus("detail-primary")
                        else -> false
                    }
                },
            )
        }
    }
}

@Composable
private fun InfoPanel(
    game: Game,
    assignedProfile: TunnelProfile?,
    assignedDriver: InstalledDriver?,
) {
    val isRom = game.romUri != null
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            DetailInfoRow(
                DeckIcon.Chip,
                if (isRom) "System" else "Package",
                if (isRom) game.developer else game.packageName ?: "Not an installed package",
            )
            if (isRom) {
                DeckDivider()
                DetailInfoRow(
                    DeckIcon.Folder,
                    "Emulator",
                    if (game.usesEmbeddedCore) {
                        "${game.embeddedCore?.name ?: "On-device core"} · in-process"
                    } else {
                        listOfNotNull(game.emulatorName, game.emulatorPackage)
                            .joinToString(" · ")
                            .ifBlank { "Not assigned" }
                    },
                )
                DeckDivider()
                DetailInfoRow(
                    DeckIcon.Storage,
                    "ROM file",
                    game.romFileName ?: "Scoped content URI",
                )
                if (game.usesRetroArch) {
                    DeckDivider()
                    DetailInfoRow(
                        DeckIcon.Chip,
                        "Core",
                        game.retroArchCoreName?.let { name ->
                            if (game.retroArchCoreIsOverride) "$name · per-game" else name
                        } ?: "Not mapped · choose in RetroArch",
                        valueColor = if (game.retroArchCoreIsOverride) {
                            DeckColors.Accent
                        } else {
                            DeckColors.TextPrimary
                        },
                    )
                }
            }
            DeckDivider()
            DetailInfoRow(
                DeckIcon.Gauge,
                "Driver",
                assignedDriver?.let { "${it.name} · staged" } ?: game.driver,
            )
            DeckDivider()
            DetailInfoRow(
                DeckIcon.Shield,
                "Network",
                assignedProfile?.let { "${it.name} · ${it.detail}" } ?: "Direct connection",
            )
            DeckDivider()
            DetailInfoRow(DeckIcon.Gamepad, "Controls", game.controls)
            DeckDivider()
            DetailInfoRow(DeckIcon.Storage, "Storage", game.storage)
        }
    }
}

@Composable
private fun OverviewTab(
    game: Game,
    controller: SpatialFocusController,
    boxArtCached: Boolean,
    boxArtMatchedName: String?,
    boxArtBusy: Boolean,
    onFetchBoxArt: () -> Unit,
    onClearBoxArt: () -> Unit,
    boxArtCandidates: List<BoxArtCandidate>,
    boxArtCandidatesBusy: Boolean,
    boxArtCandidateMessage: String?,
    onFindBoxArtCandidates: (String) -> Unit,
    onPickBoxArtCandidate: (BoxArtCandidate) -> Unit,
) {
    var candidateOpen by remember(game.id) { mutableStateOf(false) }
    var candidateQuery by remember(game.id) { mutableStateOf("") }
    val candidateFocus = remember { FocusRequester() }

    LaunchedEffect(boxArtCached) {
        if (boxArtCached) candidateOpen = false
    }

    Column {
        Text(
            text = "About",
            style = DeckTypography.headlineSmall,
            color = DeckColors.TextPrimary,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = game.description,
            style = DeckTypography.bodyLarge,
            color = DeckColors.TextSecondary,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Playtime",
                value = if (game.playtimeMinutes > 0) game.playtimeLabel else "Not tracked",
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Size",
                value = formatBytes((game.sizeGb * 1024.0 * 1024.0 * 1024.0).toLong()),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Version",
                value = game.versionName ?: "—",
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = if (game.romUri != null) "Emulator" else "Android",
                value = game.engine,
                modifier = Modifier.weight(1f),
            )
        }
        if (game.romUri != null) {
            Spacer(Modifier.height(12.dp))
            GlassPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DeckIcon(DeckIcon.Star, Modifier.size(17.dp), DeckColors.Accent)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "BOX ART",
                            style = DeckTypography.labelSmall,
                            color = DeckColors.TextTertiary,
                            letterSpacing = 1.1.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = when {
                                boxArtBusy -> "FETCHING"
                                boxArtCached -> "CACHED"
                                else -> "PROCEDURAL"
                            },
                            style = DeckTypography.labelSmall,
                            color = if (boxArtCached) DeckColors.Success else DeckColors.TextTertiary,
                            letterSpacing = 0.8.sp,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            boxArtBusy ->
                                "Contacting the public libretro-thumbnails catalog and " +
                                    "preparing the cover…"
                            boxArtCached && boxArtMatchedName != null ->
                                "Matched as \"$boxArtMatchedName\" in libretro-thumbnails. " +
                                    "Cached as WebP in app-private storage; the ROM stays in " +
                                    "its folder."
                            boxArtCached ->
                                "Cached as WebP in app-private storage. The ROM stays in its folder."
                            else ->
                                "Fetch a cover from the public libretro-thumbnails catalog. " +
                                    "Matching runs on-device and nothing is uploaded."
                        },
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DeckButton(
                            label = when {
                                boxArtBusy -> "Fetching…"
                                boxArtCached -> "Refresh cover"
                                else -> "Fetch cover"
                            },
                            onClick = onFetchBoxArt,
                            controller = controller,
                            focusId = "detail-boxart-fetch",
                            group = "detail-boxart",
                            modifier = Modifier.weight(1f),
                            primary = !boxArtCached,
                            enabled = !boxArtBusy,
                            icon = DeckIcon.Star,
                        )
                        if (boxArtCached) {
                            DeckButton(
                                label = "Remove",
                                onClick = onClearBoxArt,
                                controller = controller,
                                focusId = "detail-boxart-clear",
                                group = "detail-boxart",
                                modifier = Modifier.weight(1f),
                                primary = false,
                                danger = true,
                                icon = DeckIcon.Trash,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    DeckButton(
                        label = when {
                            boxArtCandidatesBusy -> "Reading catalog…"
                            candidateOpen -> "Reload near matches"
                            else -> "Find another cover"
                        },
                        onClick = {
                            candidateOpen = true
                            onFindBoxArtCandidates(candidateQuery)
                        },
                        controller = controller,
                        focusId = "detail-boxart-find",
                        group = "detail-boxart",
                        modifier = Modifier.fillMaxWidth(),
                        primary = false,
                        enabled = !boxArtCandidatesBusy,
                        icon = DeckIcon.Search,
                    )
                    if (candidateOpen) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "CATALOG CANDIDATES",
                                style = DeckTypography.labelSmall,
                                color = DeckColors.TextTertiary,
                                letterSpacing = 1.0.sp,
                            )
                            Spacer(Modifier.weight(1f))
                            DeckIconButton(
                                icon = DeckIcon.Close,
                                contentDescription = "Hide catalog candidates",
                                onClick = { candidateOpen = false },
                                controller = controller,
                                focusId = "detail-boxart-candidates-close",
                                group = "detail-boxart-candidates",
                                size = 30.dp,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val searchShape = RoundedCornerShape(50)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .deckFocusable(
                                        controller = controller,
                                        id = "detail-boxart-query",
                                        group = "detail-boxart-candidates",
                                        cornerRadius = 20.dp,
                                        onClick = { candidateFocus.requestFocus() },
                                    )
                                    .clip(searchShape)
                                    .background(DeckColors.Surface2.copy(alpha = 0.55f))
                                    .border(1.dp, DeckColors.StrokeMedium, searchShape)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DeckIcon(
                                    DeckIcon.Search,
                                    Modifier.size(15.dp),
                                    DeckColors.TextTertiary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.weight(1f)) {
                                    if (candidateQuery.isEmpty()) {
                                        Text(
                                            text = "Search this platform catalog",
                                            style = DeckTypography.bodySmall,
                                            color = DeckColors.TextTertiary,
                                        )
                                    }
                                    BasicTextField(
                                        value = candidateQuery,
                                        onValueChange = { candidateQuery = it },
                                        singleLine = true,
                                        textStyle = DeckTypography.bodySmall.copy(
                                            color = DeckColors.TextPrimary,
                                        ),
                                        cursorBrush = SolidColor(DeckColors.Accent),
                                        keyboardOptions = KeyboardOptions(
                                            imeAction = ImeAction.Search,
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onSearch = {
                                                onFindBoxArtCandidates(candidateQuery)
                                            },
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(candidateFocus),
                                    )
                                }
                            }
                            DeckIconButton(
                                icon = DeckIcon.Search,
                                contentDescription = "Search catalog",
                                onClick = { onFindBoxArtCandidates(candidateQuery) },
                                controller = controller,
                                focusId = "detail-boxart-search",
                                group = "detail-boxart-candidates",
                                size = 40.dp,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (candidateQuery.isBlank()) {
                                "Ranked against the ROM filename. Choose a real catalog entry " +
                                    "to replace the cached cover, or type a different title."
                            } else {
                                "Showing catalog titles that contain \"$candidateQuery\". " +
                                    "Nothing downloads until you choose a cover."
                            },
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                        if (boxArtCandidatesBusy) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Reading the public catalog. The first search for a " +
                                    "platform may download its index…",
                                style = DeckTypography.bodySmall,
                                color = DeckColors.Accent,
                            )
                        }
                        boxArtCandidateMessage?.let { message ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = message,
                                style = DeckTypography.bodySmall,
                                color = DeckColors.TextSecondary,
                            )
                        }
                        boxArtCandidates.forEachIndexed { index, candidate ->
                            Spacer(Modifier.height(6.dp))
                            SettingRow(
                                title = candidate.name,
                                summary = "${candidate.region} · ${candidate.sourceLabel}",
                                value = "${candidate.relevance}%",
                                controller = controller,
                                focusId = "detail-cand-$index",
                                group = "detail-boxart-candidates",
                                onClick = { onPickBoxArtCandidate(candidate) },
                            )
                        }
                        if (boxArtCandidates.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Percentages are on-device title relevance, not a " +
                                    "guarantee. Artwork comes from the public " +
                                    "libretro-thumbnails catalog and is cached only after you " +
                                    "choose it.",
                                style = DeckTypography.bodySmall,
                                color = DeckColors.TextTertiary,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeckIcon(DeckIcon.Info, Modifier.size(17.dp), DeckColors.Accent)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = when {
                        game.usesEmbeddedCore ->
                            "Astra runs the on-device core in this process. Save RAM is " +
                                "written to app-private storage when you exit; the automatic " +
                                "resume point is saved when you pause or exit, plus four manual " +
                                "slots from the pause menu. The ROM itself stays in the folder " +
                                "you granted."
                        game.romUri != null ->
                            "Astra records the ROM hand-off locally. The emulator owns " +
                                "cores, BIOS files, saves, and graphics settings; Astra " +
                                "does not inject drivers into another app."
                        else ->
                            "Launch history is recorded locally by Astra. Frame rate, " +
                                "runtime, and driver metrics appear once the Wine/PRoot runtime " +
                                "engine is installed; Android packages keep their own settings."
                    },
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LaunchTab(
    game: Game,
    controller: SpatialFocusController,
    profiles: List<TunnelProfile>,
    drivers: List<InstalledDriver>,
    assignedProfile: TunnelProfile?,
    assignedDriver: InstalledDriver?,
    onAssignTunnel: (String?) -> Unit,
    onAssignDriver: (String?) -> Unit,
    onAction: (String) -> Unit,
    retroArchCores: List<RetroArchCore>,
    onAssignCore: (String?) -> Unit,
    embeddedCores: List<com.astradeck.emulation.EmbeddedCore>,
    onAssignEmbeddedCore: (String?) -> Unit,
) {
    if (game.romUri != null) {
        val embeddedCore = game.embeddedCore
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingRow(
                title = "ROM hand-off",
                summary = when {
                    game.usesEmbeddedCore ->
                        "Astra opens the ROM in its on-device " +
                            (embeddedCore?.name ?: "libretro") +
                            " core inside this app. Video, audio, input, and save RAM " +
                            "stay in Astra; no external emulator is launched."
                    game.usesRetroArch ->
                        "Astra launches RetroArch's direct-play activity with a scoped " +
                            "SAF path and " +
                            (game.retroArchCoreName?.let { "the $it core" }
                                ?: "the core selected in RetroArch") +
                            ". RetroArch owns cores, BIOS files, and saves."
                    else ->
                        "Astra opens the selected file through Android's ACTION_VIEW " +
                            "intent with a read-only URI grant. " +
                            "${game.emulatorName ?: "The emulator"} owns cores, BIOS files, " +
                            "and saves."
                },
                value = if (game.usesEmbeddedCore) {
                    "${embeddedCore?.name ?: "On-device core"} · " +
                        if (embeddedCore?.isDownloaded == true) "downloaded pack" else "bundled"
                } else {
                    game.emulatorName ?: "No emulator"
                },
                controller = controller,
                focusId = "detail-launch-method",
                group = "detail-launch",
                onClick = { onAction("Launch hand-off: scoped ROM URI") },
            )
            if (embeddedCores.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "ON-DEVICE CORE",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DeckChip(
                        label = "Auto",
                        selected = !game.embeddedCoreIsOverride,
                        onClick = { onAssignEmbeddedCore(null) },
                        controller = controller,
                        focusId = "detail-embedded-auto",
                        group = "detail-embedded-cores",
                    )
                    embeddedCores.forEach { core ->
                        DeckChip(
                            label = core.name,
                            selected = game.embeddedCoreIsOverride &&
                                game.embeddedCoreId == core.id,
                            onClick = { onAssignEmbeddedCore(core.id) },
                            controller = controller,
                            focusId = "detail-embedded-${core.id}",
                            group = "detail-embedded-cores",
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (game.embeddedCoreIsOverride) {
                        "Selected: ${game.embeddedCoreName ?: "on-device core"} · " +
                            "Auto match: ${game.embeddedCoreDefaultName ?: "none"}. " +
                            "The chosen core is used only for this ROM."
                    } else {
                        "Auto: ${game.embeddedCoreDefaultName ?: "no core"} · " +
                            "installed packs come first, then bundled cores. " +
                            "Pick a different core if a ROM set matches another MAME " +
                            "version."
                    },
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextTertiary,
                )
            }
            SettingRow(
                title = "File",
                summary = "The ROM stays in the folder you granted. Astra never copies, " +
                    "renames, or modifies it.",
                value = game.romFileName ?: "Content URI",
                controller = controller,
                focusId = "detail-launch-file",
                group = "detail-launch",
                onClick = { onAction("ROM source stays under the selected folder") },
            )
            if (game.usesRetroArch) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "RETROARCH CORE",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.height(6.dp))
                if (retroArchCores.isEmpty()) {
                    Text(
                        text = "No curated core matches this content. Pick a core inside " +
                            "RetroArch; Astra has no core to pass.",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DeckChip(
                            label = "Auto",
                            selected = !game.retroArchCoreIsOverride,
                            onClick = { onAssignCore(null) },
                            controller = controller,
                            focusId = "detail-core-auto",
                            group = "detail-cores",
                        )
                        retroArchCores.forEach { core ->
                            DeckChip(
                                label = core.name,
                                selected = game.retroArchCoreIsOverride &&
                                    game.retroArchCore == core.file,
                                onClick = { onAssignCore(core.file) },
                                controller = controller,
                                focusId = "detail-core-" +
                                    core.file.substringBefore("_libretro"),
                                group = "detail-cores",
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val selectedCore = retroArchCores.firstOrNull {
                        it.file == game.retroArchCore
                    }
                    Text(
                        text = if (game.retroArchCoreIsOverride) {
                            "Selected: ${selectedCore?.name ?: "custom core"} · " +
                                (selectedCore?.note
                                    ?: "Install in RetroArch's Core Downloader") +
                                ". Auto match: ${game.retroArchCoreDefaultName ?: "none"}."
                        } else {
                            "Auto: ${game.retroArchCoreDefaultName ?: "no core"} · " +
                                "matched from the ${game.developer} platform. " +
                                (selectedCore?.note
                                    ?: "Choose a core installed in RetroArch.")
                        },
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Astra passes the selected core file to RetroArch. Install " +
                            "it in RetroArch's Core Downloader first; Astra cannot read " +
                            "RetroArch's private core folder.",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Network profiles and staged graphics drivers are emulator-managed in " +
                    "this build. Astra does not claim to inject either into another app.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
        return
    }

    val profileChoices: List<TunnelProfile?> = listOf(null) + profiles
    val driverChoices: List<InstalledDriver?> = listOf(null) + drivers
    val profileIndex = profileChoices.indexOfFirst { it?.id == assignedProfile?.id }.coerceAtLeast(0)
    val driverIndex = driverChoices.indexOfFirst { it?.id == assignedDriver?.id }.coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingRow(
            title = "Launch hand-off",
            summary = "Astra starts installed packages with Android's launcher intent.",
            value = if (game.category.label == "Emulator") "Emulator app" else "Application",
            controller = controller,
            focusId = "detail-launch-method",
            group = "detail-launch",
            onClick = { onAction("Launch hand-off: Android launcher intent") },
        )
        SettingRow(
            title = "Tunnel assignment",
            summary = "Stored per game. The routing engine is not installed, so no packets are tunneled yet.",
            value = assignedProfile?.name ?: "Direct",
            controller = controller,
            focusId = "detail-launch-tunnel",
            group = "detail-launch",
            onClick = {
                val next = profileChoices[(profileIndex + 1) % profileChoices.size]
                onAssignTunnel(next?.id)
                onAction(
                    if (next == null) {
                        "${game.title} → direct connection"
                    } else {
                        "${game.title} → ${next.name} (stored)"
                    },
                )
            },
        )
        SettingRow(
            title = "Driver override",
            summary = "AdrenoTools packs staged by Astra. Native Android launches keep the system driver.",
            value = assignedDriver?.name ?: "System graphics",
            controller = controller,
            focusId = "detail-launch-driver",
            group = "detail-launch",
            onClick = {
                val next = driverChoices[(driverIndex + 1) % driverChoices.size]
                onAssignDriver(next?.id)
                onAction(
                    if (next == null) {
                        "${game.title} → system graphics"
                    } else {
                        "${game.title} → ${next.name} (staged)"
                    },
                )
            },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Native Android apps do not accept resolution, FPS, or GPU overrides from " +
                "another app. Astra stores these assignments for the future runtime layer " +
                "instead of pretending to apply them.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun ActivityTab(
    events: List<LaunchEvent>,
    controller: SpatialFocusController,
    onAction: (String) -> Unit,
) {
    val formatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    Column {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                if (events.isEmpty()) {
                    Text(
                        text = "No Astra launches recorded for this title yet.",
                        style = DeckTypography.bodyMedium,
                        color = DeckColors.TextTertiary,
                        modifier = Modifier.padding(vertical = 14.dp),
                    )
                } else {
                    events.forEachIndexed { index, event ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = formatter.format(Date(event.launchedAtEpochMs)),
                                    style = DeckTypography.titleSmall,
                                    color = DeckColors.TextPrimary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = event.detail,
                                    style = DeckTypography.bodySmall,
                                    color = DeckColors.TextTertiary,
                                )
                            }
                            Text(
                                text = "LOCAL",
                                style = DeckTypography.labelSmall,
                                color = DeckColors.Success,
                                letterSpacing = 0.7.sp,
                            )
                        }
                        if (index != events.lastIndex) DeckDivider()
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DeckButton(
                label = "Undo last launch record",
                onClick = { onAction("Launch records are append-only in this build") },
                controller = controller,
                focusId = "detail-activity-share",
                group = "detail-activity",
                modifier = Modifier.weight(1f),
                primary = false,
                icon = DeckIcon.Clock,
            )
            DeckButton(
                label = "Open logcat",
                onClick = {
                    onAction("Use the desktop ADB bridge for logcat (127.0.0.1:19444)")
                },
                controller = controller,
                focusId = "detail-activity-open",
                group = "detail-activity",
                modifier = Modifier.weight(1f),
                primary = false,
                icon = DeckIcon.Folder,
            )
        }
    }
}

@Composable
private fun FilesTab(
    game: Game,
    controller: SpatialFocusController,
    onOpenAppInfo: () -> Unit,
    onVerify: () -> Unit,
    onUninstall: () -> Unit,
) {
    val isRom = game.romUri != null
    Column {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                if (isRom) {
                    DetailInfoRow(
                        icon = DeckIcon.Folder,
                        label = "ROM file",
                        value = game.romFileName ?: "Scoped content URI",
                    )
                    DeckDivider()
                    DetailInfoRow(
                        icon = DeckIcon.Gamepad,
                        label = "Emulator",
                        value = listOfNotNull(game.emulatorName, game.emulatorPackage)
                            .joinToString(" · ")
                            .ifBlank { "Not assigned" },
                    )
                    DeckDivider()
                    DetailInfoRow(
                        icon = DeckIcon.Chip,
                        label = "Content URI",
                        value = game.romUri.orEmpty(),
                    )
                    if (game.usesRetroArch) {
                        DeckDivider()
                        DetailInfoRow(
                            icon = DeckIcon.Chip,
                            label = "RetroArch core",
                            value = game.retroArchCoreName?.let { name ->
                                if (game.retroArchCoreIsOverride) {
                                    "$name · per-game override"
                                } else {
                                    "$name · platform match"
                                }
                            } ?: "Not mapped · choose in RetroArch",
                            valueColor = if (game.retroArchCoreIsOverride) {
                                DeckColors.Accent
                            } else {
                                DeckColors.TextPrimary
                            },
                        )
                    }
                    DeckDivider()
                    DetailInfoRow(
                        icon = DeckIcon.Storage,
                        label = "Size on disk",
                        value = formatBytes((game.sizeGb * 1024.0 * 1024.0 * 1024.0).toLong()),
                    )
                } else {
                    DetailInfoRow(
                        icon = DeckIcon.Folder,
                        label = "Package",
                        value = game.packageName ?: "Not an installed package",
                    )
                    DeckDivider()
                    DetailInfoRow(
                        icon = DeckIcon.Folder,
                        label = "APK path",
                        value = game.installPath ?: "Managed by Android",
                    )
                    DeckDivider()
                    DetailInfoRow(
                        icon = DeckIcon.Storage,
                        label = "Size on disk",
                        value = formatBytes((game.sizeGb * 1024.0 * 1024.0 * 1024.0).toLong()),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DeckButton(
                label = if (isRom) "Rescan library" else "Verify package",
                onClick = onVerify,
                controller = controller,
                focusId = "detail-files-verify",
                group = "detail-files",
                modifier = Modifier.weight(1f),
                primary = false,
                icon = DeckIcon.Shield,
            )
            DeckButton(
                label = if (isRom) "Emulator info" else "App info",
                onClick = onOpenAppInfo,
                controller = controller,
                focusId = "detail-files-open",
                group = "detail-files",
                modifier = Modifier.weight(1f),
                primary = false,
                icon = DeckIcon.Folder,
            )
        }
        if (!isRom) {
            Spacer(Modifier.height(10.dp))
            DeckButton(
                label = "Uninstall",
                onClick = onUninstall,
                controller = controller,
                focusId = "detail-files-uninstall",
                group = "detail-files",
                modifier = Modifier.fillMaxWidth(),
                primary = false,
                danger = true,
                icon = DeckIcon.Trash,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Uninstall opens Android's own confirmation sheet. Scoped storage keeps " +
                    "Astra out of other apps' private folders.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        } else {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "The ROM belongs to the folder you granted. Remove the folder in " +
                    "Emulators to stop scanning it; the files themselves are untouched.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
    }
}

@Composable
private fun SavesTab(
    game: Game,
    controller: SpatialFocusController,
    saveStates: List<SaveStateStore.Info?>,
    onDeleteSaveState: (Int) -> Unit,
) {
    var confirmSlot by remember(game.id) { mutableStateOf<Int?>(null) }
    val slots = remember(saveStates) {
        List(SaveStateStore.SLOT_COUNT) { index -> saveStates.getOrNull(index) }
    }
    val savedCount = slots.count { it != null }
    val autoInfo = slots[SaveStateStore.AUTO_SLOT]
    val currentCoreId = game.embeddedCore?.id
    val autoWrongCore = autoInfo != null &&
        autoInfo.coreId.isNotBlank() &&
        currentCoreId != null &&
        autoInfo.coreId != currentCoreId

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Save state timeline",
                    style = DeckTypography.headlineSmall,
                    color = DeckColors.TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        savedCount == 0 ->
                            "No save states yet. Slot 0 is written automatically when you pause " +
                                "or exit; slots 1–4 are manual checkpoints from the pause menu."
                        autoInfo == null ->
                            "$savedCount of ${SaveStateStore.SLOT_COUNT} slots in use · No auto " +
                                "resume point yet; it is written when you pause or exit."
                        autoWrongCore ->
                            "$savedCount of ${SaveStateStore.SLOT_COUNT} slots in use · Auto resume " +
                                "was saved with ${saveCoreLabel(autoInfo.coreId)}, so this core " +
                                "cannot resume it. Switch back to that core to load it."
                        else ->
                            "$savedCount of ${SaveStateStore.SLOT_COUNT} slots in use · Slot 0 " +
                                "resumes automatically when you press Resume."
                    },
                    style = DeckTypography.bodySmall,
                    color = if (autoWrongCore) DeckColors.Danger else DeckColors.TextSecondary,
                )
            }
            if (autoInfo != null && !autoWrongCore) {
                Spacer(Modifier.width(12.dp))
                ResumeBadge(savedAtMs = autoInfo.savedAtMs)
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            slots.forEachIndexed { slot, info ->
                SaveSlotCard(
                    slot = slot,
                    info = info,
                    currentCoreId = currentCoreId,
                    confirmingDelete = confirmSlot == slot,
                    onRequestDelete = { confirmSlot = slot },
                    onCancelDelete = { confirmSlot = null },
                    onConfirmDelete = {
                        confirmSlot = null
                        onDeleteSaveState(slot)
                    },
                    controller = controller,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Save states are stored only in Astra's app-private folder " +
                "(files/savestates). Deleting a state never touches in-game saves or save RAM. " +
                "Slots written by a different core are marked and cannot be loaded here.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun SaveSlotCard(
    slot: Int,
    info: SaveStateStore.Info?,
    currentCoreId: String?,
    confirmingDelete: Boolean,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    controller: SpatialFocusController,
) {
    val shape = RoundedCornerShape(16.dp)
    val isAuto = slot == SaveStateStore.AUTO_SLOT
    val wrongCore = info != null &&
        info.coreId.isNotBlank() &&
        currentCoreId != null &&
        info.coreId != currentCoreId
    val accent = if (isAuto) DeckColors.Accent else DeckColors.Secondary
    val cardShape = if (info != null) {
        DeckColors.Accent.copy(alpha = if (isAuto) 0.36f else 0.16f)
    } else {
        DeckColors.StrokeSubtle
    }
    // Inline delete confirmation swaps the Delete button for Keep / Delete
    // state. Move focus explicitly so the controller is never left on a
    // removed node with no visible ring.
    var focusRequest by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(focusRequest) {
        val target = focusRequest ?: return@LaunchedEffect
        repeat(12) {
            withFrameNanos { }
            if (controller.focus(target)) {
                focusRequest = null
                return@LaunchedEffect
            }
        }
        focusRequest = null
    }
    LaunchedEffect(confirmingDelete) {
        if (confirmingDelete) {
            focusRequest = "detail-save-$slot-keep"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DeckColors.Surface1.copy(alpha = 0.72f))
            .border(1.dp, cardShape, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (info != null) accent.copy(alpha = 0.16f) else DeckColors.Surface2,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                DeckIcon(
                    icon = if (isAuto) DeckIcon.Play else DeckIcon.Clock,
                    modifier = Modifier.size(16.dp),
                    tint = if (info != null) accent else DeckColors.TextTertiary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = SaveStateStore.slotName(slot),
                        style = DeckTypography.titleSmall,
                        color = if (info != null) {
                            DeckColors.TextPrimary
                        } else {
                            DeckColors.TextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    SlotStatusPill(
                        label = when {
                            wrongCore -> "DIFFERENT CORE"
                            info != null -> "READY"
                            else -> "EMPTY"
                        },
                        color = when {
                            wrongCore -> DeckColors.Danger
                            info != null -> DeckColors.Success
                            else -> DeckColors.TextTertiary
                        },
                    )
                }
                Spacer(Modifier.height(3.dp))
                if (info != null) {
                    Text(
                        text = listOf(
                            SaveStateStore.absoluteTime(info.savedAtMs),
                            SaveStateStore.relativeTime(info.savedAtMs),
                            formatBytes(info.sizeBytes),
                            saveCoreLabel(info.coreId),
                        ).joinToString(" · "),
                        style = DeckTypography.bodySmall,
                        color = if (wrongCore) DeckColors.Danger else DeckColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = if (isAuto) {
                            "No automatic resume point yet · saved when you pause or exit"
                        } else {
                            "No state saved in this slot yet · save from the pause menu"
                        },
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (info != null && !confirmingDelete) {
                Spacer(Modifier.width(10.dp))
                DeckButton(
                    label = "Delete",
                    onClick = onRequestDelete,
                    controller = controller,
                    focusId = "detail-save-$slot-delete",
                    group = "detail-saves",
                    primary = false,
                    danger = true,
                    icon = DeckIcon.Trash,
                )
            }
        }
        if (confirmingDelete) {
            Spacer(Modifier.height(10.dp))
            DeckDivider()
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Delete ${SaveStateStore.slotName(slot).lowercase()}? " +
                        "This cannot be undone.",
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                DeckButton(
                    label = "Keep",
                    onClick = {
                        focusRequest = "detail-save-$slot-delete"
                        onCancelDelete()
                    },
                    controller = controller,
                    focusId = "detail-save-$slot-keep",
                    group = "detail-saves",
                    primary = false,
                )
                Spacer(Modifier.width(8.dp))
                DeckButton(
                    label = "Delete state",
                    onClick = {
                        focusRequest = "detail-tab-saves"
                        onConfirmDelete()
                    },
                    controller = controller,
                    focusId = "detail-save-$slot-confirm",
                    group = "detail-saves",
                    primary = false,
                    danger = true,
                    icon = DeckIcon.Trash,
                )
            }
        }
    }
}

@Composable
private fun SlotStatusPill(label: String, color: Color) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.32f), shape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = DeckTypography.labelSmall,
            color = color,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
    }
}

private fun saveCoreLabel(coreId: String): String = when {
    coreId.isBlank() -> "Unknown core"
    else -> EmbeddedCoreCatalog.byId(coreId)?.name ?: coreId
}
