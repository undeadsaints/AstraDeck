package com.astradeck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.CatalogState
import com.astradeck.data.DriverCatalogEntry
import com.astradeck.data.InstalledDriver
import com.astradeck.data.RuntimeCatalogEntry
import com.astradeck.model.DownloadState
import com.astradeck.model.DownloadTask
import com.astradeck.model.Game
import com.astradeck.model.GpuInfo
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckIconButton
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.SectionHeader
import com.astradeck.ui.components.SettingRow
import com.astradeck.ui.components.StatTile
import com.astradeck.ui.components.StatusDot
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.LocalFocusLayer
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography

@Composable
fun DriversScreen(
    controller: SpatialFocusController,
    gpu: GpuInfo,
    catalog: CatalogState,
    installed: List<InstalledDriver>,
    activeDriverId: String?,
    downloads: List<DownloadTask>,
    games: List<Game>,
    overrides: Map<String, String>,
    onBack: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onDownloadDriver: (DriverCatalogEntry) -> Unit,
    onUseDriver: (String) -> Unit,
    onRemoveDriver: (String) -> Unit,
    onDownloadRuntime: (RuntimeCatalogEntry) -> Unit,
    onAssignDriver: (String, String?) -> Unit,
    onOpenInstallPermission: () -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var notesId by remember { mutableStateOf<String?>(null) }
    val installedIds = installed.map { it.id }.toSet()
    val activeName = installed.firstOrNull { it.id == activeDriverId }?.name ?: "None"
    val available = catalog.drivers.filter { entry ->
        entry.id !in installedIds && installed.none { it.sourceUrl == entry.url }
    }
    val overrideGames = games.filter { it.packageName != null }.take(10)
    val installedLabels = listOf("System graphics") + installed.map { it.name }

    InitialFocus(controller, "drv-back")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeckIconButton(
                icon = DeckIcon.Back,
                contentDescription = "Back",
                onClick = onBack,
                controller = controller,
                focusId = "drv-back",
                group = "drv-header",
                size = 38.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "SYSTEM",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "Drivers",
                    style = DeckTypography.displaySmall,
                    color = DeckColors.TextPrimary,
                )
            }
            Spacer(Modifier.weight(1f))
            DriverStatusPill(gpu.status)
            Spacer(Modifier.width(10.dp))
            DeckButton(
                label = if (catalog.loading) "Refreshing…" else "Refresh catalog",
                onClick = onRefreshCatalog,
                controller = controller,
                focusId = "drv-refresh",
                group = "drv-header",
                primary = false,
                icon = DeckIcon.Refresh,
            )
        }

        GpuSummaryCard(gpu = gpu, installedCount = installed.size, defaultName = activeName)

        catalog.driverError?.let { message ->
            CatalogError(message)
        }

        SectionHeader(title = "Installed packs", count = installed.size)
        if (installed.isEmpty()) {
            Text(
                text = "No driver packs staged yet. Download a Turnip build below; Astra " +
                    "verifies the digest and extracts it into private storage.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
        installed.forEach { driver ->
            InstalledDriverCard(
                driver = driver,
                active = driver.id == activeDriverId,
                notesOpen = notesId == driver.id,
                controller = controller,
                onUse = { onUseDriver(driver.id) },
                onRemove = { onRemoveDriver(driver.id) },
                onNotes = { notesId = if (notesId == driver.id) null else driver.id },
            )
        }

        SectionHeader(title = "Available", count = available.size)
        if (available.isEmpty()) {
            Text(
                text = if (catalog.loading) {
                    "Reading AdrenoToolsDrivers releases…"
                } else {
                    "No uninstalled packs in the current catalog."
                },
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
        available.forEach { entry ->
            val task = downloads.firstOrNull {
                it.sourceId == entry.id &&
                    it.state != DownloadState.COMPLETE &&
                    it.state != DownloadState.FAILED
            }
            AvailableDriverCard(
                entry = entry,
                task = task,
                notesOpen = notesId == entry.id,
                controller = controller,
                onNotes = { notesId = if (notesId == entry.id) null else entry.id },
                onDownload = { onDownloadDriver(entry) },
            )
        }

        SectionHeader(title = "Runtime payloads", count = catalog.runtimes.size)
        catalog.runtimeError?.let { CatalogError(it) }
        catalog.runtimes.forEach { entry ->
            RuntimeCard(
                entry = entry,
                task = downloads.firstOrNull { it.sourceId == entry.id },
                controller = controller,
                onDownload = { onDownloadRuntime(entry) },
            )
        }
        if (catalog.runtimes.isEmpty() && !catalog.loading) {
            Text(
                text = "Refresh the catalog to resolve the current Hangover ARM64 payload.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }

        SectionHeader(title = "Per-game overrides", count = overrides.size)
        if (overrideGames.isEmpty()) {
            Text(
                text = "Install a game or emulator to save a driver preference.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                overrideGames.forEach { game ->
                    val packageName = game.packageName ?: return@forEach
                    val currentId = overrides[packageName]
                    val currentLabel = installed.firstOrNull { it.id == currentId }?.name
                        ?: "System graphics"
                    val index = installedLabels.indexOf(currentLabel).coerceAtLeast(0)
                    val nextLabel = installedLabels[(index + 1) % installedLabels.size]
                    val nextId = installed.firstOrNull { it.name == nextLabel }?.id
                    SettingRow(
                        title = game.title,
                        summary = "Stored locally for the future runtime. Native Android launches keep the system driver and nothing is applied today.",
                        value = currentLabel,
                        controller = controller,
                        focusId = "drv-override-${game.id}",
                        group = "drv-overrides",
                        onClick = {
                            onAssignDriver(packageName, nextId)
                            onAction("${game.title} → $nextLabel")
                        },
                    )
                }
            }
        }

        DriverPolicyPanel(
            controller = controller,
            onOpenInstallPermission = onOpenInstallPermission,
        )
    }
}

@Composable
private fun CatalogError(message: String) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeckIcon(DeckIcon.Warning, Modifier.size(16.dp), DeckColors.Warning)
            Spacer(Modifier.width(9.dp))
            Text(
                text = message,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun GpuSummaryCard(
    gpu: GpuInfo,
    installedCount: Int,
    defaultName: String,
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(DeckColors.Accent.copy(alpha = 0.12f))
                        .border(1.dp, DeckColors.Accent.copy(alpha = 0.24f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(
                        icon = DeckIcon.Chip,
                        modifier = Modifier.size(23.dp),
                        tint = DeckColors.Accent,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${gpu.gpu} · ${gpu.soc}",
                        style = DeckTypography.titleMedium,
                        color = DeckColors.TextPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Vulkan ${gpu.vulkan} · GLES ${gpu.glEs}",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "STATUS",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                        letterSpacing = 0.8.sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = gpu.status,
                        style = DeckTypography.titleSmall,
                        color = driverStatusColor(gpu.status),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = gpu.statusDetail,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    label = "Staged packs",
                    value = "$installedCount",
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    label = "Selected pack",
                    value = defaultName,
                    modifier = Modifier.weight(1f),
                    accent = DeckColors.Success,
                )
                StatTile(
                    label = "Injection",
                    value = "Not performed",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun InstalledDriverCard(
    driver: InstalledDriver,
    active: Boolean,
    notesOpen: Boolean,
    controller: SpatialFocusController,
    onUse: () -> Unit,
    onRemove: () -> Unit,
    onNotes: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(DeckColors.Secondary.copy(alpha = 0.10f))
                        .border(1.dp, DeckColors.Secondary.copy(alpha = 0.22f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(DeckIcon.Chip, Modifier.size(19.dp), DeckColors.Secondary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = driver.name,
                            style = DeckTypography.titleMedium,
                            color = DeckColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (active) {
                            Spacer(Modifier.width(8.dp))
                            DriverBadge("Selected", DeckColors.Success)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DriverBadge("AdrenoTools", DeckColors.Secondary)
                        DriverBadge(
                            if (driver.sha256 != null) "SHA-256 verified" else "No upstream hash",
                            if (driver.sha256 != null) DeckColors.Success else DeckColors.Warning,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "${driver.vendor} ${driver.driverVersion} · ${driver.libraryName} · ${driver.sizeLabel}",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                    Text(
                        text = driver.directory,
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (notesOpen) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Private staging folder. Astra does not inject Vulkan libraries " +
                        "into other apps, and no emulator can read this path yet. An export " +
                        "handoff is future work; keep the emulator's stock driver available for " +
                        "rollback.\n\nSource: ${driver.sourceUrl.ifBlank { "local import" }}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeckColors.Background.copy(alpha = 0.45f))
                        .border(1.dp, DeckColors.StrokeSubtle, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextSecondary,
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!active) {
                    DriverAction(
                        label = "Select",
                        controller = controller,
                        focusId = "drv-use-${driver.id}",
                        group = "drv-actions-${driver.id}",
                        primary = true,
                        onClick = onUse,
                    )
                    Spacer(Modifier.width(7.dp))
                }
                DriverAction(
                    label = "Notes",
                    controller = controller,
                    focusId = "drv-notes-${driver.id}",
                    group = "drv-actions-${driver.id}",
                    onClick = onNotes,
                )
                Spacer(Modifier.width(7.dp))
                DriverAction(
                    label = "Remove",
                    controller = controller,
                    focusId = "drv-remove-${driver.id}",
                    group = "drv-actions-${driver.id}",
                    danger = true,
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun AvailableDriverCard(
    entry: DriverCatalogEntry,
    task: DownloadTask?,
    notesOpen: Boolean,
    controller: SpatialFocusController,
    onNotes: () -> Unit,
    onDownload: () -> Unit,
) {
    val variantColor = if (entry.experimental) DeckColors.Warning else DeckColors.Secondary
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(variantColor.copy(alpha = 0.10f))
                        .border(1.dp, variantColor.copy(alpha = 0.22f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(DeckIcon.Chip, Modifier.size(19.dp), variantColor)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = DeckTypography.titleMedium,
                        color = DeckColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DriverBadge("AdrenoTools", DeckColors.Secondary)
                        DriverBadge(
                            if (entry.experimental) "Experimental" else "Stable",
                            variantColor,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Mesa ${entry.version} · ${entry.sizeLabel} · ${entry.releaseTag}",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                    Text(
                        text = if (entry.sha256 != null) {
                            "SHA-256 available · verified after download"
                        } else {
                            "No upstream digest · integrity cannot be verified"
                        },
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                    )
                }
            }

            if (notesOpen) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = entry.notes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeckColors.Background.copy(alpha = 0.45f))
                        .border(1.dp, DeckColors.StrokeSubtle, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextSecondary,
                )
            }

            if (task != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "${task.state.name.lowercase().replaceFirstChar { it.uppercase() }} · " +
                        "${(task.progress * 100).toInt()}% · ${task.speedLabel}",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.Accent,
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DriverAction(
                    label = when {
                        task != null -> "In queue"
                        entry.experimental -> "Download experimental"
                        else -> "Download"
                    },
                    controller = controller,
                    focusId = "drv-download-${entry.id}",
                    group = "drv-actions-${entry.id}",
                    primary = task == null,
                    onClick = onDownload,
                )
                Spacer(Modifier.width(7.dp))
                DriverAction(
                    label = "Notes",
                    controller = controller,
                    focusId = "drv-notes-${entry.id}",
                    group = "drv-actions-${entry.id}",
                    onClick = onNotes,
                )
            }
        }
    }
}

@Composable
private fun RuntimeCard(
    entry: RuntimeCatalogEntry,
    task: DownloadTask?,
    controller: SpatialFocusController,
    onDownload: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(DeckColors.Accent.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(DeckIcon.Chip, Modifier.size(19.dp), DeckColors.Accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = DeckTypography.titleMedium,
                        color = DeckColors.TextPrimary,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${entry.sizeLabel} · Hangover · ARM64 tarball",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                }
                DriverBadge("Staging only", DeckColors.Warning)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = entry.notes,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            if (task != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${task.state.name.lowercase().replaceFirstChar { it.uppercase() }} · " +
                        "${(task.progress * 100).toInt()}% · ${task.detail}",
                    style = DeckTypography.labelSmall,
                    color = if (task.state == DownloadState.COMPLETE) {
                        DeckColors.Success
                    } else {
                        DeckColors.Accent
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
            DriverAction(
                label = if (task == null) "Download & verify" else "View in Downloads",
                controller = controller,
                focusId = "drv-runtime-${entry.id}",
                group = "drv-runtime",
                primary = task == null,
                onClick = onDownload,
            )
        }
    }
}

@Composable
private fun DriverAction(
    label: String,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    danger: Boolean = false,
) {
    val color = when {
        danger -> DeckColors.Danger
        primary -> DeckColors.Accent
        else -> DeckColors.TextSecondary
    }
    val background = when {
        danger -> DeckColors.Danger.copy(alpha = 0.08f)
        primary -> DeckColors.Accent.copy(alpha = 0.14f)
        else -> DeckColors.Surface2.copy(alpha = 0.55f)
    }
    val shape = RoundedCornerShape(9.dp)

    Row(
        modifier = Modifier
            .height(34.dp)
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = LocalFocusLayer.current,
                cornerRadius = 9.dp,
                onClick = onClick,
            )
            .clip(shape)
            .background(background)
            .border(1.dp, color.copy(alpha = if (primary) 0.40f else 0.18f), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = DeckTypography.labelMedium,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun DriverBadge(label: String, color: Color) {
    Text(
        text = label.uppercase(),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.09f))
            .border(1.dp, color.copy(alpha = 0.24f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        style = DeckTypography.labelSmall,
        color = color,
        letterSpacing = 0.5.sp,
        maxLines = 1,
    )
}

@Composable
private fun DriverStatusPill(status: String) {
    val color = driverStatusColor(status)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(color = color, size = 6.dp)
        Spacer(Modifier.width(7.dp))
        Text(
            text = status,
            style = DeckTypography.labelSmall,
            color = color,
        )
    }
}

@Composable
private fun DriverPolicyPanel(
    controller: SpatialFocusController,
    onOpenInstallPermission: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(DeckColors.Success.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(
                        icon = DeckIcon.Shield,
                        modifier = Modifier.size(16.dp),
                        tint = DeckColors.Success,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Private staging, no injection",
                    style = DeckTypography.titleSmall,
                    color = DeckColors.TextPrimary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Every pack is SHA-256 verified when the upstream release publishes a " +
                    "digest and extracted into Astra's private storage. Astra never " +
                    "mounts a driver into another Android process, and no emulator can import " +
                    "a pack from this path yet. Android 11+ scoped storage is also why libretro " +
                    "cores are not injected into RetroArch.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeckButton(
                    label = "Install permission",
                    onClick = onOpenInstallPermission,
                    controller = controller,
                    focusId = "drv-install-permission",
                    group = "drv-policy",
                    primary = false,
                    icon = DeckIcon.Lock,
                )
            }
        }
    }
}

@Composable
private fun driverStatusColor(status: String): Color = when (status) {
    "Verified" -> DeckColors.Success
    "Experimental" -> DeckColors.Warning
    "Supported" -> DeckColors.Success
    else -> DeckColors.Danger
}
