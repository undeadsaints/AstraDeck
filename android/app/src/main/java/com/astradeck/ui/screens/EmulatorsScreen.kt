package com.astradeck.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.EmulatorState
import com.astradeck.data.RomFolder
import com.astradeck.model.DownloadState
import com.astradeck.model.DownloadTask
import com.astradeck.model.formatBytes
import com.astradeck.ui.components.AppIcon
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckProgressBar
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.StatusDot
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography

/**
 * Standalone emulator management. Astra installs official APKs through
 * Android's own package installer and hands ROM files to the emulator with a
 * scoped content URI. It never writes into another app's private storage.
 */
@Composable
fun EmulatorsScreen(
    controller: SpatialFocusController,
    emulators: List<EmulatorState>,
    downloads: List<DownloadTask>,
    romFolders: List<RomFolder>,
    canInstallPackages: Boolean,
    onRefresh: () -> Unit,
    onAddRomFolder: () -> Unit,
    onRemoveRomFolder: (String) -> Unit,
    onInstall: (EmulatorState) -> Unit,
    onOpen: (EmulatorState) -> Unit,
    onOpenRom: (EmulatorState, Uri) -> Unit,
    onUninstall: (EmulatorState) -> Unit,
    onOpenInstallPermission: () -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var romTarget by remember { mutableStateOf<EmulatorState?>(null) }
    val romPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            romTarget?.let { target -> onOpenRom(target, uri) }
        }
        romTarget = null
    }

    val installedCount = emulators.count { it.installed }
    val busy = emulators.any { it.resolving }

    InitialFocus(controller, "emu-refresh")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(
                    text = "Emulators",
                    style = DeckTypography.displaySmall,
                    color = DeckColors.TextPrimary,
                )
                Text(
                    text = "$installedCount of ${emulators.size} standalone emulators installed",
                    style = DeckTypography.labelMedium,
                    color = DeckColors.TextTertiary,
                )
            }
            Spacer(Modifier.weight(1f))
            DeckButton(
                label = if (busy) "Resolving…" else "Refresh releases",
                onClick = onRefresh,
                controller = controller,
                focusId = "emu-refresh",
                group = "emu-header",
                primary = false,
                icon = DeckIcon.Refresh,
            )
        }

        if (!canInstallPackages) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(DeckColors.Warning.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(DeckIcon.Lock, Modifier.size(18.dp), DeckColors.Warning)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Allow Astra to install apps",
                            style = DeckTypography.titleSmall,
                            color = DeckColors.TextPrimary,
                        )
                        Text(
                            text = "Android requires a one-time unknown-sources permission. " +
                                "Every APK still opens Android's own confirmation sheet.",
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    DeckButton(
                        label = "Open permission",
                        onClick = onOpenInstallPermission,
                        controller = controller,
                        focusId = "emu-permission",
                        group = "emu-header",
                        primary = true,
                        icon = DeckIcon.Settings,
                    )
                }
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(DeckColors.Secondary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(DeckIcon.Folder, Modifier.size(18.dp), DeckColors.Secondary)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "ROM folders",
                            style = DeckTypography.titleSmall,
                            color = DeckColors.TextPrimary,
                        )
                        Text(
                            text = if (romFolders.isEmpty()) {
                                "No folders yet. Add one on this device or an SD card."
                            } else {
                                "${romFolders.size} folder${if (romFolders.size == 1) "" else "s"} " +
                                    "scanned into the Library"
                            },
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    EmulatorAction(
                        label = "Add folder",
                        controller = controller,
                        focusId = "emu-rom-add",
                        group = "emu-roms",
                        primary = true,
                        onClick = onAddRomFolder,
                    )
                }

                if (romFolders.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    romFolders.forEachIndexed { index, folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DeckIcon(
                                DeckIcon.Folder,
                                Modifier.size(14.dp),
                                DeckColors.TextTertiary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = DeckTypography.labelMedium,
                                    color = DeckColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Persisted read access · files stay in place",
                                    style = DeckTypography.labelSmall,
                                    color = DeckColors.TextTertiary,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            EmulatorAction(
                                label = "Remove",
                                controller = controller,
                                focusId = "emu-rom-remove-$index",
                                group = "emu-roms",
                                danger = true,
                                onClick = { onRemoveRomFolder(folder.uri) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Astra scans these folders for NES, SNES, N64, Genesis, " +
                        "Game Boy, GBA, PlayStation, PSP, GameCube/Wii, and 3DS files. " +
                        "Matches appear in Library and Home; Play hands the file to the " +
                        "matching installed emulator with a read-only content URI. The ROM " +
                        "is never copied into Astra storage.",
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextTertiary,
                )
            }
        }

        emulators.forEach { item ->
            val task = downloads.firstOrNull { it.sourceId == item.def.id }
            EmulatorCard(
                item = item,
                task = task,
                controller = controller,
                canInstallPackages = canInstallPackages,
                onInstall = { onInstall(item) },
                onOpen = { onOpen(item) },
                onOpenRom = {
                    romTarget = item
                    romPicker.launch(arrayOf("*/*"))
                },
                onUninstall = { onUninstall(item) },
                onOpenInstallPermission = onOpenInstallPermission,
                onAction = onAction,
            )
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(DeckColors.Secondary.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(DeckIcon.Shield, Modifier.size(16.dp), DeckColors.Secondary)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Official builds, scoped hand-off",
                        style = DeckTypography.titleSmall,
                        color = DeckColors.TextPrimary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Astra resolves each emulator from its official project source " +
                        "(GitHub, F-Droid, or the project download page), downloads the APK into " +
                        "private storage, and opens Android's package installer. ROMs and BIOS " +
                        "files stay in the folder you choose: the emulator receives a temporary " +
                        "read grant for one file at a time. Android 11+ scoped storage means " +
                        "Astra cannot place cores or data inside another app's private " +
                        "directories.",
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun EmulatorCard(
    item: EmulatorState,
    task: DownloadTask?,
    controller: SpatialFocusController,
    canInstallPackages: Boolean,
    onInstall: () -> Unit,
    onOpen: () -> Unit,
    onOpenRom: () -> Unit,
    onUninstall: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onAction: (String) -> Unit,
) {
    val latest = item.latest
    val updateAvailable = latest != null &&
        (!item.installed || item.installedVersion?.startsWith(latest.version) != true)
    val installing = task?.state == DownloadState.INSTALLING
    val downloading = task != null && task.state.isActive && !installing

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                AppIcon(
                    packageName = item.installedPackage ?: item.def.packageName,
                    size = 52.dp,
                    cornerRadius = 14.dp,
                    background = DeckColors.Surface2,
                )
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.def.name,
                            style = DeckTypography.titleMedium,
                            color = DeckColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        if (item.installed) {
                            EmulatorBadge("Installed", DeckColors.Success)
                        } else {
                            EmulatorBadge("Not installed", DeckColors.TextTertiary)
                        }
                        if (item.resolving) {
                            Spacer(Modifier.width(6.dp))
                            EmulatorBadge("Resolving", DeckColors.Accent)
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.def.systems,
                        style = DeckTypography.labelSmall,
                        color = DeckColors.Secondary,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = item.def.description,
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EmulatorStat(
                    label = "Installed",
                    value = item.installedVersion ?: "—",
                    modifier = Modifier.weight(1f),
                )
                EmulatorStat(
                    label = "Latest",
                    value = latest?.version ?: "—",
                    modifier = Modifier.weight(1f),
                )
                EmulatorStat(
                    label = "Size",
                    value = latest?.let { formatBytes(it.sizeBytes) } ?: "—",
                    modifier = Modifier.weight(1f),
                )
                EmulatorStat(
                    label = "Source",
                    value = latest?.sourceLabel ?: item.def.source::class.simpleName.orEmpty(),
                    modifier = Modifier.weight(1f),
                )
            }

            item.error?.let { message ->
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DeckIcon(DeckIcon.Warning, Modifier.size(14.dp), DeckColors.Warning)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = message,
                        style = DeckTypography.bodySmall,
                        color = DeckColors.Warning,
                    )
                }
            }

            if (task != null && task.state != DownloadState.COMPLETE) {
                Spacer(Modifier.height(10.dp))
                BoardingPass(task)
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    downloading -> {
                        EmulatorAction(
                            label = "Downloading ${(task.progress * 100).toInt()}%",
                            controller = controller,
                            focusId = "emu-${item.def.id}-progress",
                            group = "emu-actions-${item.def.id}",
                            primary = true,
                            onClick = { onAction("${item.def.name} is downloading in the background") },
                        )
                    }
                    installing -> {
                        EmulatorAction(
                            label = "Confirm in installer",
                            controller = controller,
                            focusId = "emu-${item.def.id}-installer",
                            group = "emu-actions-${item.def.id}",
                            primary = true,
                            onClick = { onAction("Finish the install in Android's package installer") },
                        )
                    }
                    updateAvailable -> {
                        EmulatorAction(
                            label = if (item.installed) "Update ${latest.version}" else "Install ${latest.version}",
                            controller = controller,
                            focusId = "emu-${item.def.id}-install",
                            group = "emu-actions-${item.def.id}",
                            primary = true,
                            onClick = {
                                if (canInstallPackages) onInstall() else onOpenInstallPermission()
                            },
                        )
                    }
                    !item.installed -> {
                        EmulatorAction(
                            label = if (latest == null) "Release unavailable" else "Install",
                            controller = controller,
                            focusId = "emu-${item.def.id}-install",
                            group = "emu-actions-${item.def.id}",
                            primary = true,
                            onClick = {
                                if (latest == null) {
                                    onAction("${item.def.name}: no release resolved yet")
                                } else if (canInstallPackages) {
                                    onInstall()
                                } else {
                                    onOpenInstallPermission()
                                }
                            },
                        )
                    }
                    else -> {
                        EmulatorAction(
                            label = "Open",
                            controller = controller,
                            focusId = "emu-${item.def.id}-open",
                            group = "emu-actions-${item.def.id}",
                            primary = true,
                            onClick = onOpen,
                        )
                        EmulatorAction(
                            label = "Open ROM",
                            controller = controller,
                            focusId = "emu-${item.def.id}-rom",
                            group = "emu-actions-${item.def.id}",
                            onClick = onOpenRom,
                        )
                    }
                }
                if (item.installed) {
                    EmulatorAction(
                        label = "Uninstall",
                        controller = controller,
                        focusId = "emu-${item.def.id}-uninstall",
                        group = "emu-actions-${item.def.id}",
                        danger = true,
                        onClick = onUninstall,
                    )
                }
            }
        }
    }
}

@Composable
private fun BoardingPass(task: DownloadTask) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(
                color = when (task.state) {
                    DownloadState.FAILED -> DeckColors.Danger
                    DownloadState.INSTALLING -> DeckColors.Warning
                    DownloadState.VERIFYING -> DeckColors.Secondary
                    else -> DeckColors.Accent
                },
                size = 6.dp,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "${task.state.name.lowercase().replaceFirstChar { it.uppercase() }} · ${task.detail}",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (task.speedBps > 0) task.speedLabel else task.sizeLabel,
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
        Spacer(Modifier.height(6.dp))
        DeckProgressBar(progress = task.progress, height = 5.dp)
    }
}

@Composable
private fun EmulatorStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(DeckColors.Background.copy(alpha = 0.32f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = DeckTypography.labelMedium,
            color = DeckColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmulatorBadge(label: String, color: Color) {
    Text(
        text = label.uppercase(),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.09f))
            .border(1.dp, color.copy(alpha = 0.24f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        style = DeckTypography.labelSmall,
        color = if (color == DeckColors.TextTertiary) DeckColors.TextTertiary else color,
        letterSpacing = 0.5.sp,
        maxLines = 1,
    )
}

@Composable
private fun EmulatorAction(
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
            .height(36.dp)
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = com.astradeck.ui.focus.LocalFocusLayer.current,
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

private fun EmulatorSourceLabel(item: EmulatorState): String = when (item.def.source) {
    is com.astradeck.data.EmulatorSource.Direct -> "Official download"
    is com.astradeck.data.EmulatorSource.Fdroid -> "F-Droid"
    is com.astradeck.data.EmulatorSource.GitHubLatest -> "GitHub release"
}
