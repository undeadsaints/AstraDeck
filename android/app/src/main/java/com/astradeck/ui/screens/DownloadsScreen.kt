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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.ArcadeBiosFinding
import com.astradeck.data.BiosAsset
import com.astradeck.data.BiosFileState
import com.astradeck.data.BiosRequirement
import com.astradeck.data.CatalogState
import com.astradeck.data.CoreDownloadGroup
import com.astradeck.data.DownloadableCore
import com.astradeck.data.DownloadableCoreCatalog
import com.astradeck.data.DriverCatalogEntry
import com.astradeck.data.InstalledDriver
import com.astradeck.data.RuntimeCatalogEntry
import com.astradeck.emulation.EmbeddedCore
import com.astradeck.model.DownloadKind
import com.astradeck.model.DownloadState
import com.astradeck.model.DownloadTask
import com.astradeck.model.GpuInfo
import com.astradeck.model.formatBytes
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckChip
import com.astradeck.ui.components.DeckDivider
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckIconButton
import com.astradeck.ui.components.DeckProgressBar
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.SectionHeader
import com.astradeck.ui.components.StatusDot
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.LocalFocusLayer
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import java.util.Locale

private enum class DownloadsTab(val label: String, val icon: DeckIcon) {
    CORES("Cores", DeckIcon.Gamepad),
    BIOS("BIOS", DeckIcon.Chip),
    DRIVERS("Drivers", DeckIcon.Display),
    ACTIVITY("Activity", DeckIcon.Clock),
}

@Composable
fun DownloadsScreen(
    controller: SpatialFocusController,
    tasks: List<DownloadTask>,
    storageUsedGb: Double,
    storageTotalGb: Double,
    installedCores: Set<String>,
    includedCores: List<EmbeddedCore>,
    biosFiles: List<BiosFileState>,
    arcadeFindings: List<ArcadeBiosFinding>,
    arcadeScanning: Boolean,
    gpu: GpuInfo,
    catalog: CatalogState,
    installedDrivers: List<InstalledDriver>,
    activeDriverId: String?,
    onImportBios: () -> Unit,
    onRemoveBios: (BiosAsset) -> Unit,
    onScanArcadeBios: () -> Unit,
    onImportArcadeBios: (ArcadeBiosFinding) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onClearCompleted: () -> Unit,
    onInstallCore: (DownloadableCore) -> Unit,
    onRemoveCore: (DownloadableCore) -> Unit,
    onInstallEssentials: () -> Unit,
    onDownloadDriver: (DriverCatalogEntry) -> Unit,
    onDownloadRuntime: (RuntimeCatalogEntry) -> Unit,
    onRefreshDriverCatalog: () -> Unit,
    onOpenDrivers: () -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(DownloadsTab.CORES) }
    val running = tasks.filter { it.state.isActive }
    val queued = tasks.filter { it.state == DownloadState.PAUSED || it.state == DownloadState.FAILED }
    val completed = tasks.filter { it.state == DownloadState.COMPLETE }
    val coreTasks = tasks.filter { it.kind == DownloadKind.CORE }
    val driverTasks = tasks.filter { it.kind == DownloadKind.DRIVER }
    val runtimeTasks = tasks.filter { it.kind == DownloadKind.RUNTIME }
    val canResumeAll = running.isEmpty() && queued.any {
        it.state == DownloadState.PAUSED || it.state == DownloadState.FAILED
    }
    val includedIds = includedCores.map { it.id }.toSet()
    val downloadable = DownloadableCoreCatalog.cores.filterNot { it.id in includedIds }
    val missingBios = biosFiles.count { !it.installed }
    val installedBios = biosFiles.size - missingBios

    InitialFocus(controller, "dl-tab-cores")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Downloads",
                style = DeckTypography.displaySmall,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "${running.size + queued.size} active · ${completed.size} completed",
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )
            Spacer(Modifier.weight(1f))
            DeckButton(
                label = when {
                    running.isNotEmpty() -> "Pause all"
                    canResumeAll -> "Resume all"
                    else -> "All caught up"
                },
                onClick = {
                    if (running.isNotEmpty()) {
                        onPauseAll()
                        onAction("All downloads paused")
                    } else if (canResumeAll) {
                        onResumeAll()
                        onAction("Resuming queued downloads")
                    }
                },
                controller = controller,
                focusId = "dl-pause-all",
                group = "dl-header",
                primary = false,
                icon = if (running.isNotEmpty()) DeckIcon.Pause else DeckIcon.Play,
                enabled = running.isNotEmpty() || canResumeAll,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DownloadsTab.entries.forEach { entry ->
                val count = when (entry) {
                    DownloadsTab.CORES -> installedCores.size + includedCores.size
                    DownloadsTab.BIOS -> missingBios
                    DownloadsTab.DRIVERS -> null
                    DownloadsTab.ACTIVITY -> tasks.count { it.state.isActive }
                }
                DeckChip(
                    label = if (count != null && count > 0) {
                        "${entry.label} · $count"
                    } else {
                        entry.label
                    },
                    selected = selectedTab == entry,
                    onClick = { selectedTab = entry },
                    controller = controller,
                    focusId = "dl-tab-${entry.name.lowercase(Locale.US)}",
                    group = "dl-tabs",
                    icon = entry.icon,
                )
            }
        }

        when (selectedTab) {
            DownloadsTab.CORES -> CoresTab(
                controller = controller,
                installedCores = installedCores,
                includedCores = includedCores,
                downloadable = downloadable,
                coreTasks = coreTasks,
                onInstallCore = onInstallCore,
                onRemoveCore = onRemoveCore,
                onInstallEssentials = onInstallEssentials,
                onAction = onAction,
            )

            DownloadsTab.BIOS -> BiosTab(
                controller = controller,
                biosFiles = biosFiles,
                installedBios = installedBios,
                arcadeFindings = arcadeFindings,
                arcadeScanning = arcadeScanning,
                onImportBios = onImportBios,
                onRemoveBios = onRemoveBios,
                onScanArcadeBios = onScanArcadeBios,
                onImportArcadeBios = onImportArcadeBios,
            )

            DownloadsTab.DRIVERS -> DriversTab(
                controller = controller,
                gpu = gpu,
                catalog = catalog,
                installedDrivers = installedDrivers,
                activeDriverId = activeDriverId,
                driverTasks = driverTasks,
                runtimeTasks = runtimeTasks,
                onDownloadDriver = onDownloadDriver,
                onDownloadRuntime = onDownloadRuntime,
                onRefresh = onRefreshDriverCatalog,
                onOpenDrivers = onOpenDrivers,
            )

            DownloadsTab.ACTIVITY -> ActivityTab(
                controller = controller,
                running = running,
                queued = queued,
                completed = completed,
                storageUsedGb = storageUsedGb,
                storageTotalGb = storageTotalGb,
                onPause = onPause,
                onResume = onResume,
                onCancel = onCancel,
                onClearCompleted = onClearCompleted,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun CoresTab(
    controller: SpatialFocusController,
    installedCores: Set<String>,
    includedCores: List<EmbeddedCore>,
    downloadable: List<DownloadableCore>,
    coreTasks: List<DownloadTask>,
    onInstallCore: (DownloadableCore) -> Unit,
    onRemoveCore: (DownloadableCore) -> Unit,
    onInstallEssentials: () -> Unit,
    onAction: (String) -> Unit,
) {
    SectionHeader(
        title = "Core packs",
        count = installedCores.size + includedCores.size,
        actionLabel = "Install essentials",
        onAction = {
            onInstallEssentials()
            onAction("Queueing the recommended cores…")
        },
        controller = controller,
        actionFocusId = "dl-cores-essentials",
        actionGroup = "dl-cores-header",
    )

    if (includedCores.isNotEmpty()) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeckIcon(DeckIcon.Check, Modifier.size(16.dp), DeckColors.Success)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "Included in this build",
                        style = DeckTypography.titleSmall,
                        color = DeckColors.TextPrimary,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${includedCores.size} cores",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = includedCores.joinToString(" · ") { it.name },
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextSecondary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "No download or setup needed. These load from the APK's " +
                        "read-only native library folder.",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                )
            }
        }
    }

    CoreDownloadGroup.entries.forEach { group ->
        val entries = downloadable.filter { it.group == group }
        if (entries.isEmpty()) return@forEach
        SectionHeader(
            title = group.label,
            count = entries.size,
            modifier = Modifier.padding(top = 4.dp),
        )
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                entries.forEachIndexed { index, core ->
                    CoreOptionRow(
                        core = core,
                        installed = core.id in installedCores,
                        task = coreTasks.lastOrNull { it.sourceId == core.id },
                        controller = controller,
                        onInstall = { onInstallCore(core) },
                        onRemove = { onRemoveCore(core) },
                    )
                    if (index != entries.lastIndex) DeckDivider()
                }
            }
        }
    }

    Text(
        text = "Core packs are signed on this device and installed through Android's " +
            "package installer. The core stays inside the pack's read-only native " +
            "library folder; Astra never loads code from Downloads.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
    )
}

@Composable
private fun BiosTab(
    controller: SpatialFocusController,
    biosFiles: List<BiosFileState>,
    installedBios: Int,
    arcadeFindings: List<ArcadeBiosFinding>,
    arcadeScanning: Boolean,
    onImportBios: () -> Unit,
    onRemoveBios: (BiosAsset) -> Unit,
    onScanArcadeBios: () -> Unit,
    onImportArcadeBios: (ArcadeBiosFinding) -> Unit,
) {
    val installedNames = biosFiles
        .filter { it.installed }
        .flatMap { it.asset.fileNames }
        .map { it.lowercase(Locale.US) }
        .toSet()

    SectionHeader(
        title = "BIOS files",
        count = installedBios,
        actionLabel = "Add files",
        onAction = onImportBios,
        controller = controller,
        actionFocusId = "dl-bios-add",
        actionGroup = "dl-bios-header",
    )

    GlassPanel(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeckIcon(DeckIcon.Warning, Modifier.size(16.dp), DeckColors.Warning)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Astra never ships or downloads BIOS files. Dump them from hardware " +
                    "you own, then import them here. Files stay in app-private storage and " +
                    "are copied beside MAME sets when needed.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
        }
    }

    SectionHeader(
        title = "Local arcade archives",
        count = arcadeFindings.count { it.verified },
        actionLabel = if (arcadeScanning) "Scanning…" else "Scan folders",
        onAction = { if (!arcadeScanning) onScanArcadeBios() },
        controller = controller,
        actionFocusId = "dl-bios-scan",
        actionGroup = "dl-bios-finder-header",
        modifier = Modifier.padding(top = 4.dp),
    )

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "Scans the ROM folders you granted Astra for neogeo.zip, naomi.zip, " +
                    "awbios.zip, mie.zip, and jvs13551.zip, then checks the entries MAME " +
                    "needs. This is read-only: nothing is downloaded or moved. Import copies " +
                    "an archive into Astra's private system folder.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            when {
                arcadeScanning -> {
                    Text(
                        text = "Scanning granted folders…",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }

                arcadeFindings.isEmpty() -> {
                    Text(
                        text = "No arcade archives found yet. Add the folder that holds your " +
                            "MAME sets as a ROM folder, then scan again.",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }

                else -> {
                    arcadeFindings.forEachIndexed { index, finding ->
                        if (index != 0) DeckDivider()
                        ArcadeBiosFindingRow(
                            finding = finding,
                            installed = finding.fileName.lowercase(Locale.US) in installedNames,
                            controller = controller,
                            onImport = { onImportArcadeBios(finding) },
                        )
                    }
                }
            }
        }
    }

    biosFiles.groupBy { it.asset.system }.forEach { (system, entries) ->
        SectionHeader(
            title = system,
            count = entries.count { it.installed },
            modifier = Modifier.padding(top = 4.dp),
        )
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                entries.forEachIndexed { index, state ->
                    BiosRow(
                        state = state,
                        controller = controller,
                        onImport = onImportBios,
                        onRemove = { onRemoveBios(state.asset) },
                    )
                    if (index != entries.lastIndex) DeckDivider()
                }
            }
        }
    }

    Text(
        text = "Accepted names: " + biosFiles
            .flatMap { it.asset.fileNames }
            .distinct()
            .joinToString(", ") + ". Other BIOS dumps are not recognized yet.",
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
    )
}

@Composable
private fun BiosRow(
    state: BiosFileState,
    controller: SpatialFocusController,
    onImport: () -> Unit,
    onRemove: () -> Unit,
) {
    val installed = state.installed
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.asset.label,
                    style = DeckTypography.titleMedium,
                    color = DeckColors.TextPrimary,
                )
                Spacer(Modifier.width(9.dp))
                DownloadsBadge(
                    label = state.asset.requirement.label,
                    color = if (state.asset.requirement == BiosRequirement.REQUIRED) {
                        DeckColors.Warning
                    } else {
                        DeckColors.Secondary
                    },
                )
                if (installed) {
                    Spacer(Modifier.width(9.dp))
                    StatusDot(DeckColors.Success)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Ready",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.Success,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.asset.summary,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (installed) {
                    "Found ${state.installedFile?.name} · ${formatBytes(state.bytes)}"
                } else {
                    "Missing · ${state.asset.fileNames.joinToString(" or ")}"
                },
                style = DeckTypography.labelSmall,
                color = if (installed) DeckColors.TextTertiary else DeckColors.Warning,
            )
        }
        Spacer(Modifier.width(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            DownloadsAction(
                label = if (installed) "Replace" else "Import",
                controller = controller,
                focusId = "dl-bios-import-${state.asset.id}",
                group = "dl-bios-${state.asset.id}",
                primary = !installed,
                onClick = onImport,
            )
            if (installed) {
                DownloadsAction(
                    label = "Remove",
                    controller = controller,
                    focusId = "dl-bios-remove-${state.asset.id}",
                    group = "dl-bios-${state.asset.id}",
                    danger = true,
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun ArcadeBiosFindingRow(
    finding: ArcadeBiosFinding,
    installed: Boolean,
    controller: SpatialFocusController,
    onImport: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = finding.asset?.label ?: finding.fileName,
                    style = DeckTypography.titleMedium,
                    color = DeckColors.TextPrimary,
                )
                Spacer(Modifier.width(9.dp))
                DownloadsBadge(
                    label = when {
                        installed -> "Installed"
                        finding.verified -> "Verified"
                        finding.readable -> "Partial"
                        else -> "Unreadable"
                    },
                    color = when {
                        installed || finding.verified -> DeckColors.Success
                        finding.readable -> DeckColors.Warning
                        else -> DeckColors.Danger
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${finding.fileName} · ${formatBytes(finding.bytes)} · " +
                    "${finding.entryCount} entries",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = when {
                    !finding.readable -> "Could not read this archive · ${finding.location}"
                    finding.verified ->
                        "Contains ${finding.matchedMarkers.joinToString(", ")} · " +
                            finding.location
                    else ->
                        "Missing ${finding.missingMarkers.joinToString(", ")} · " +
                            finding.location
                },
                style = DeckTypography.labelSmall,
                color = if (finding.verified) {
                    DeckColors.TextTertiary
                } else {
                    DeckColors.Warning
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(16.dp))
        if (installed) {
            Text(
                text = "Ready",
                style = DeckTypography.labelSmall,
                color = DeckColors.Success,
            )
        } else {
            DownloadsAction(
                label = "Import",
                controller = controller,
                focusId = "dl-arcade-import-${finding.assetId}",
                group = "dl-arcade-${finding.assetId}",
                primary = finding.verified,
                onClick = onImport,
            )
        }
    }
}

@Composable
private fun DriversTab(
    controller: SpatialFocusController,
    gpu: GpuInfo,
    catalog: CatalogState,
    installedDrivers: List<InstalledDriver>,
    activeDriverId: String?,
    driverTasks: List<DownloadTask>,
    runtimeTasks: List<DownloadTask>,
    onDownloadDriver: (DriverCatalogEntry) -> Unit,
    onDownloadRuntime: (RuntimeCatalogEntry) -> Unit,
    onRefresh: () -> Unit,
    onOpenDrivers: () -> Unit,
) {
    val available = catalog.drivers.filter { entry ->
        installedDrivers.none { it.id == entry.id || it.sourceUrl == entry.url }
    }
    val selectedName = installedDrivers.firstOrNull { it.id == activeDriverId }?.name
        ?: "System graphics"

    SectionHeader(
        title = "GPU drivers",
        count = installedDrivers.size,
        actionLabel = if (catalog.loading) "Refreshing…" else "Refresh",
        onAction = onRefresh,
        controller = controller,
        actionFocusId = "dl-drv-refresh",
        actionGroup = "dl-drv-header",
    )

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeckColors.Accent.copy(alpha = 0.12f))
                        .border(
                            1.dp,
                            DeckColors.Accent.copy(alpha = 0.24f),
                            RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(DeckIcon.Chip, Modifier.size(22.dp), DeckColors.Accent)
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "${gpu.gpu} · ${gpu.soc}",
                        style = DeckTypography.titleMedium,
                        color = DeckColors.TextPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Vulkan ${gpu.vulkan} · GLES ${gpu.glEs} · $selectedName",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                }
                Text(
                    text = gpu.status,
                    style = DeckTypography.titleSmall,
                    color = gpuStatusColor(gpu.status),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = gpu.statusDetail,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeckButton(
                    label = "Open driver manager",
                    onClick = onOpenDrivers,
                    controller = controller,
                    focusId = "dl-drv-manage",
                    group = "dl-drv-header",
                    primary = false,
                    icon = DeckIcon.Tune,
                )
            }
        }
    }

    catalog.driverError?.let { message ->
        DownloadsNotice(message = message, color = DeckColors.Warning)
    }

    SectionHeader(
        title = "Available packs",
        count = available.size,
        modifier = Modifier.padding(top = 4.dp),
    )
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
    } else {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                available.forEachIndexed { index, entry ->
                    DriverCatalogRow(
                        entry = entry,
                        task = driverTasks.firstOrNull {
                            it.sourceId == entry.id && it.state != DownloadState.COMPLETE
                        },
                        controller = controller,
                        onDownload = { onDownloadDriver(entry) },
                    )
                    if (index != available.lastIndex) DeckDivider()
                }
            }
        }
    }

    if (catalog.runtimes.isNotEmpty()) {
        SectionHeader(
            title = "Runtime payloads",
            count = catalog.runtimes.size,
            modifier = Modifier.padding(top = 4.dp),
        )
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                catalog.runtimes.forEachIndexed { index, entry ->
                    RuntimeCatalogRow(
                        entry = entry,
                        task = runtimeTasks.firstOrNull { it.sourceId == entry.id },
                        controller = controller,
                        onDownload = { onDownloadRuntime(entry) },
                    )
                    if (index != catalog.runtimes.lastIndex) DeckDivider()
                }
            }
        }
    }

    Text(
        text = "Driver packs are verified and staged in private storage. Astra does not " +
            "inject Vulkan libraries into other apps, so the system driver stays active.",
        style = DeckTypography.bodySmall,
        color = DeckColors.TextTertiary,
        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
    )
}

@Composable
private fun DriverCatalogRow(
    entry: DriverCatalogEntry,
    task: DownloadTask?,
    controller: SpatialFocusController,
    onDownload: () -> Unit,
) {
    val active = task?.state?.isActive == true
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.name,
                    style = DeckTypography.titleMedium,
                    color = DeckColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(9.dp))
                DownloadsBadge(
                    label = if (entry.experimental) "Experimental" else "Stable",
                    color = if (entry.experimental) DeckColors.Warning else DeckColors.Secondary,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Mesa ${entry.version} · ${entry.sizeLabel} · ${entry.releaseTag}",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            if (active) {
                Spacer(Modifier.height(7.dp))
                DeckProgressBar(progress = task.progress, height = 5.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = task.detail.ifEmpty { "Working…" },
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        if (active) {
            Text(
                text = String.format(Locale.US, "%d%%", (task.progress * 100).toInt()),
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )
        } else {
            DownloadsAction(
                label = if (task?.state == DownloadState.FAILED) "Retry" else "Download",
                controller = controller,
                focusId = "dl-drv-download-${entry.id}",
                group = "dl-drivers",
                primary = true,
                onClick = onDownload,
            )
        }
    }
}

@Composable
private fun RuntimeCatalogRow(
    entry: RuntimeCatalogEntry,
    task: DownloadTask?,
    controller: SpatialFocusController,
    onDownload: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = DeckTypography.titleMedium,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${entry.sizeLabel} · ${entry.version} · staged only",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            if (task != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${task.state.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() }} · " +
                        "${(task.progress * 100).toInt()}%",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.Accent,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        DownloadsAction(
            label = if (task == null) "Download" else "Queued",
            controller = controller,
            focusId = "dl-runtime-${entry.id}",
            group = "dl-runtimes",
            primary = task == null,
            onClick = onDownload,
        )
    }
}

@Composable
private fun ActivityTab(
    controller: SpatialFocusController,
    running: List<DownloadTask>,
    queued: List<DownloadTask>,
    completed: List<DownloadTask>,
    storageUsedGb: Double,
    storageTotalGb: Double,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onClearCompleted: () -> Unit,
    onAction: (String) -> Unit,
) {
    if (running.isEmpty() && queued.isEmpty()) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeckIcon(DeckIcon.Download, Modifier.size(17.dp), DeckColors.Accent)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Nothing in the queue. Core, BIOS, driver, runtime, and emulator " +
                        "downloads land here.",
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextSecondary,
                )
            }
        }
    }

    running.forEach { entry ->
        DownloadCard(
            entry = entry,
            controller = controller,
            onTogglePause = {
                if (entry.state == DownloadState.PAUSED) {
                    onResume(entry.id)
                    onAction("Resuming ${entry.name}")
                } else {
                    onPause(entry.id)
                    onAction("${entry.name} paused")
                }
            },
            onCancel = {
                onCancel(entry.id)
                onAction("Removed ${entry.name}")
            },
        )
    }

    queued.forEach { entry ->
        PausedCard(
            entry = entry,
            controller = controller,
            onResume = {
                onResume(entry.id)
                onAction("Resuming ${entry.name}")
            },
            onCancel = {
                onCancel(entry.id)
                onAction("Removed ${entry.name}")
            },
        )
    }

    SectionHeader(
        title = "Completed",
        count = completed.size,
        actionLabel = if (completed.isNotEmpty()) "Clear list" else null,
        onAction = if (completed.isNotEmpty()) onClearCompleted else null,
        controller = controller,
        actionFocusId = "dl-clear",
        actionGroup = "dl-completed-header",
        modifier = Modifier.padding(top = 4.dp),
    )

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            if (completed.isEmpty()) {
                Text(
                    text = "No completed downloads yet.",
                    style = DeckTypography.bodyMedium,
                    color = DeckColors.TextTertiary,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            } else {
                completed.forEachIndexed { index, entry ->
                    CompletedRow(
                        entry = entry,
                        controller = controller,
                        onRemove = {
                            onCancel(entry.id)
                            onAction("Removed ${entry.name} from the download list")
                        },
                    )
                    if (index != completed.lastIndex) DeckDivider()
                }
            }
        }
    }

    StoragePanel(storageUsedGb = storageUsedGb, storageTotalGb = storageTotalGb)
}

@Composable
private fun StoragePanel(storageUsedGb: Double, storageTotalGb: Double) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Storage",
                    style = DeckTypography.titleMedium,
                    color = DeckColors.TextPrimary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = String.format(
                        Locale.US,
                        "%.1f GB of %.0f GB",
                        storageUsedGb,
                        storageTotalGb,
                    ),
                    style = DeckTypography.labelMedium,
                    color = DeckColors.TextSecondary,
                )
            }
            Spacer(Modifier.height(10.dp))
            DeckProgressBar(
                progress = if (storageTotalGb > 0) {
                    (storageUsedGb / storageTotalGb).toFloat()
                } else {
                    0f
                },
                height = 7.dp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = String.format(
                    Locale.US,
                    "%.1f GB free · verified files stay in app-private storage",
                    (storageTotalGb - storageUsedGb).coerceAtLeast(0.0),
                ),
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
    }
}

@Composable
private fun DownloadsNotice(message: String, color: Color) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeckIcon(DeckIcon.Warning, Modifier.size(16.dp), color)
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
private fun DownloadsBadge(label: String, color: Color) {
    Text(
        text = label.uppercase(Locale.US),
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
private fun DownloadsAction(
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
private fun gpuStatusColor(status: String): Color = when {
    status.contains("ready", ignoreCase = true) ||
        status.contains("active", ignoreCase = true) -> DeckColors.Success
    status.contains("missing", ignoreCase = true) ||
        status.contains("unavailable", ignoreCase = true) -> DeckColors.Warning
    else -> DeckColors.TextSecondary
}

@Composable
private fun CoreOptionRow(
    core: DownloadableCore,
    installed: Boolean,
    task: DownloadTask?,
    controller: SpatialFocusController,
    onInstall: () -> Unit,
    onRemove: () -> Unit,
) {
    val active = task?.state?.isActive == true
    val failed = task?.state == DownloadState.FAILED

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = core.name,
                    style = DeckTypography.titleMedium,
                    color = DeckColors.TextPrimary,
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = core.group.label.uppercase(Locale.US),
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    letterSpacing = 1.1.sp,
                )
                if (installed) {
                    Spacer(Modifier.width(9.dp))
                    StatusDot(DeckColors.Success)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Installed",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.Success,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = core.note,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = buildString {
                    append(core.approxSize)
                    append(" · ")
                    append(core.license)
                    core.caveat?.let {
                        append(" · ")
                        append(it)
                    }
                },
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
            if (active) {
                Spacer(Modifier.height(8.dp))
                DeckProgressBar(progress = task.progress, height = 5.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = task.detail.ifEmpty { "Working…" },
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (failed && !active) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = task.error ?: "The core download failed",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.Danger,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        when {
            active -> Text(
                text = String.format(Locale.US, "%d%%", (task.progress * 100).toInt()),
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )

            installed -> DeckButton(
                label = "Remove",
                onClick = onRemove,
                controller = controller,
                focusId = "core-remove-${core.id}",
                group = "dl-cores",
                primary = false,
                danger = true,
                icon = DeckIcon.Trash,
            )

            else -> DeckButton(
                label = if (failed) "Retry" else "Install",
                onClick = onInstall,
                controller = controller,
                focusId = "core-install-${core.id}",
                group = "dl-cores",
                primary = true,
                icon = DeckIcon.Download,
            )
        }
    }
}

@Composable
private fun DownloadCard(
    entry: DownloadTask,
    controller: SpatialFocusController,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit,
) {
    val canPause = entry.state == DownloadState.DOWNLOADING ||
        entry.state == DownloadState.QUEUED ||
        entry.state == DownloadState.VERIFYING
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = DeckTypography.titleMedium,
                        color = DeckColors.TextPrimary,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = entry.detail,
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                DownloadStateBadge(entry.state)
            }
            Spacer(Modifier.height(12.dp))
            DeckProgressBar(progress = entry.progress, height = 6.dp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.sizeLabel,
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextSecondary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (entry.speedBps > 0) "${entry.speedLabel} · ${entry.etaLabel}"
                    else entry.state.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() },
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeckButton(
                    label = "Pause",
                    onClick = onTogglePause,
                    controller = controller,
                    focusId = "dl-${entry.id}-toggle",
                    group = "dl-active",
                    primary = false,
                    icon = DeckIcon.Pause,
                    enabled = canPause,
                )
                DeckButton(
                    label = "Cancel",
                    onClick = onCancel,
                    controller = controller,
                    focusId = "dl-${entry.id}-cancel",
                    group = "dl-active",
                    primary = false,
                    icon = DeckIcon.Close,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Foreground service · resumes with Range",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
    }
}

@Composable
private fun PausedCard(
    entry: DownloadTask,
    controller: SpatialFocusController,
    onResume: () -> Unit,
    onCancel: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = DeckTypography.titleMedium,
                        color = DeckColors.TextPrimary,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = entry.error ?: entry.detail,
                        style = DeckTypography.bodySmall,
                        color = if (entry.state == DownloadState.FAILED) {
                            DeckColors.Danger
                        } else {
                            DeckColors.TextTertiary
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                DownloadStateBadge(entry.state)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${formatBytes(entry.bytesDownloaded)} already on disk",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeckButton(
                    label = if (entry.state == DownloadState.FAILED) "Retry" else "Resume",
                    onClick = onResume,
                    controller = controller,
                    focusId = "dl-${entry.id}-resume",
                    group = "dl-paused",
                    primary = true,
                    icon = DeckIcon.Play,
                )
                DeckButton(
                    label = "Remove",
                    onClick = onCancel,
                    controller = controller,
                    focusId = "dl-${entry.id}-remove",
                    group = "dl-paused",
                    primary = false,
                    icon = DeckIcon.Close,
                )
            }
        }
    }
}

@Composable
private fun DownloadStateBadge(state: DownloadState) {
    val color = when (state) {
        DownloadState.DOWNLOADING -> DeckColors.Accent
        DownloadState.VERIFYING -> DeckColors.Secondary
        DownloadState.EXTRACTING -> DeckColors.Secondary
        DownloadState.INSTALLING -> DeckColors.Warning
        DownloadState.COMPLETE -> DeckColors.Success
        DownloadState.FAILED -> DeckColors.Danger
        DownloadState.PAUSED -> DeckColors.Warning
        DownloadState.QUEUED -> DeckColors.TextTertiary
    }
    val label = when (state) {
        DownloadState.DOWNLOADING -> "Downloading"
        DownloadState.VERIFYING -> "Verifying"
        DownloadState.EXTRACTING -> "Extracting"
        DownloadState.INSTALLING -> "Installing"
        DownloadState.COMPLETE -> "Complete"
        DownloadState.FAILED -> "Failed"
        DownloadState.PAUSED -> "Paused"
        DownloadState.QUEUED -> "Queued"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.26f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(color, size = 5.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = DeckTypography.labelSmall,
            color = color,
            letterSpacing = 0.4.sp,
        )
    }
}

@Composable
private fun CompletedRow(
    entry: DownloadTask,
    controller: SpatialFocusController,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(DeckColors.Success.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            DeckIcon(DeckIcon.Check, Modifier.size(14.dp), DeckColors.Success)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = DeckTypography.titleSmall,
                color = DeckColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = entry.detail,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = formatBytes(entry.bytesDownloaded),
            style = DeckTypography.labelSmall,
            color = DeckColors.TextSecondary,
        )
        Spacer(Modifier.width(8.dp))
        DeckIconButton(
            icon = DeckIcon.Trash,
            contentDescription = "Remove ${entry.name}",
            onClick = onRemove,
            controller = controller,
            focusId = "dl-remove-${entry.id}",
            group = "dl-completed",
            size = 34.dp,
            tint = DeckColors.TextSecondary,
            background = Color.Transparent,
        )
    }
}
