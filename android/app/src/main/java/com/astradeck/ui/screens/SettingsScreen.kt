package com.astradeck.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.DeviceState
import com.astradeck.data.GamepadInfo
import com.astradeck.data.AchievementStatus
import com.astradeck.data.RaCredentials
import com.astradeck.model.Game
import com.astradeck.model.formatBytes
import com.astradeck.ui.components.DeckChip
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckProgressBar
import com.astradeck.ui.components.DeckToggle
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.SettingRow
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.AmbientArtworkLevel
import com.astradeck.ui.theme.ClockFormat
import com.astradeck.ui.theme.DeckIconStyle
import com.astradeck.ui.theme.DeckTheme
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.HomeLayout
import com.astradeck.ui.theme.ThemePack
import java.util.Locale

private enum class SettingsCategory(
    val label: String,
    val icon: DeckIcon,
    val summary: String,
) {
    DEVICE("Device", DeckIcon.Chip, "Hardware, graphics, memory, thermal state"),
    PLAYBACK("Playback", DeckIcon.Gamepad, "Launch hand-off and emulator close protocol"),
    APPEARANCE("Appearance", DeckIcon.Display, "Themes, palette, and shell personality"),
    ACHIEVEMENTS("Achievements", DeckIcon.Trophy, "RetroAchievements account and progress"),
    STORAGE("Storage", DeckIcon.Storage, "App-private downloads and library size"),
    NETWORK("Network", DeckIcon.Network, "Profiles, kill switch, DNS"),
    SOURCES("Sources", DeckIcon.Refresh, "Drivers, runtimes, emulator releases"),
    ABOUT("About", DeckIcon.Info, "Version, license, architecture"),
    DEVELOPER("Developer", DeckIcon.Tune, "ADB bridge, diagnostics, onboarding"),
}

@Composable
fun SettingsScreen(
    controller: SpatialFocusController,
    device: DeviceState,
    games: List<Game>,
    gamepads: List<GamepadInfo> = emptyList(),
    theme: DeckTheme,
    onThemeChange: (DeckTheme) -> Unit,
    iconStyle: DeckIconStyle = DeckIconStyle.LINE,
    onIconStyleChange: (DeckIconStyle) -> Unit = {},
    uiScale: Float = 0.8f,
    onUiScaleChange: (Float) -> Unit = {},
    displayFilter: com.astradeck.ui.components.DeckDisplayFilter =
        com.astradeck.ui.components.DeckDisplayFilter.NONE,
    onDisplayFilterChange: (com.astradeck.ui.components.DeckDisplayFilter) -> Unit = {},
    customThemes: List<ThemePack> = emptyList(),
    activeCustomId: String? = null,
    onApplyCustomTheme: (ThemePack) -> Unit = {},
    onSaveCustomTheme: (ThemePack) -> Unit = {},
    onDeleteCustomTheme: (String) -> Unit = {},
    onImportThemePack: (Uri) -> Unit = {},
    onImportPegasusTheme: (Uri) -> Unit = {},
    onExportThemePack: (ThemePack, Uri) -> Unit = { _, _ -> },
    onStageThemeImage: suspend (Uri) -> Result<String> = {
        Result.failure(IllegalStateException("Theme images are unavailable"))
    },
    activeDriverName: String?,
    tunnelName: String?,
    killSwitch: Boolean,
    versionName: String,
    homeLayout: HomeLayout = HomeLayout.SHELVES,
    onHomeLayoutChange: (HomeLayout) -> Unit = {},
    clockFormat: ClockFormat = ClockFormat.H24,
    onClockFormatChange: (ClockFormat) -> Unit = {},
    ambientLevel: AmbientArtworkLevel = AmbientArtworkLevel.SUBTLE,
    onAmbientLevelChange: (AmbientArtworkLevel) -> Unit = {},
    achievementStatus: AchievementStatus = AchievementStatus(),
    achievementCredentials: RaCredentials? = null,
    onAchievementsSignIn: (String, String) -> Unit = { _, _ -> },
    onAchievementsSignOut: () -> Unit = {},
    onAchievementsRefresh: () -> Unit = {},
    onKillSwitchChange: (Boolean) -> Unit,
    onRefreshDevice: () -> Unit,
    onRefreshSources: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenDrivers: () -> Unit,
    onOpenEmulators: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onAction: (String) -> Unit,
    boxArtCached: Int = 0,
    boxArtBytes: Long = 0L,
    boxArtRunning: Boolean = false,
    boxArtProgress: String? = null,
    onFetchMissingBoxArt: () -> Unit = {},
    onClearBoxArtCache: () -> Unit = {},
    releaseEmulatorsAfterExit: Boolean = true,
    onReleaseEmulatorsChange: (Boolean) -> Unit = {},
    lastEmulatorName: String? = null,
    onCloseLastEmulator: () -> Unit = {},
    onOpenLastEmulatorSettings: () -> Unit = {},
    initialAppearance: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var category by remember(initialAppearance) {
        mutableStateOf(
            if (initialAppearance) SettingsCategory.APPEARANCE else SettingsCategory.DEVICE,
        )
    }
    val contentScroll = rememberScrollState()
    val installedGames = remember(games) { games.count { it.installed } }
    val emulatorGames = remember(games) { games.count { it.category == com.astradeck.model.GameCategory.EMULATOR } }
    val storageUsed = device.storageUsedGb
    val storageTotal = device.storageTotalGb

    InitialFocus(
        controller = controller,
        focusId = if (initialAppearance) "set-cat-appearance" else "set-cat-device",
        key = initialAppearance,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Settings",
                style = DeckTypography.displaySmall,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "v$versionName",
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "GPL-3.0 · no telemetry",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(
                modifier = Modifier
                    .width(214.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                SettingsCategory.entries.forEach { entry ->
                    CategoryRow(
                        category = entry,
                        selected = category == entry,
                        controller = controller,
                        onClick = { category = entry },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(contentScroll)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column {
                    Text(
                        text = category.label,
                        style = DeckTypography.headlineMedium,
                        color = DeckColors.TextPrimary,
                    )
                    Text(
                        text = category.summary,
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                    Spacer(Modifier.height(10.dp))
                }

                when (category) {
                    SettingsCategory.DEVICE -> {
                        DeviceSummary(device)
                        SettingRow(
                            title = "Refresh readings",
                            summary = "Read battery, memory, storage, network, and thermal state again.",
                            controller = controller,
                            focusId = "set-device-refresh",
                            group = "set-content",
                            onClick = onRefreshDevice,
                        )
                        SettingRow(
                            title = "Graphics driver",
                            summary = "Read from the active EGL context. Turnip packs stay in " +
                                "Astra's private staging area and are never injected into " +
                                "other apps.",
                            value = device.gpu.status,
                            controller = controller,
                            focusId = "set-device-gpu",
                            group = "set-content",
                            onClick = { onAction(device.gpu.statusDetail) },
                        )
                        SettingRow(
                            title = "Displayed sizes",
                            summary = "RAM values come from ActivityManager; storage comes from the " +
                                "data partition.",
                            value = String.format(
                                Locale.US,
                                "%.1f / %.1f GB RAM",
                                device.availableRamGb,
                                device.totalRamGb,
                            ),
                        )
                    }

                    SettingsCategory.PLAYBACK -> {
                        GlassPanel(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(DeckColors.Accent.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        DeckIcon(
                                            DeckIcon.Gamepad,
                                            Modifier.size(17.dp),
                                            DeckColors.Accent,
                                        )
                                    }
                                    Spacer(Modifier.width(11.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "CONTROLLERS",
                                            style = DeckTypography.labelSmall,
                                            color = DeckColors.Accent,
                                            letterSpacing = 1.1.sp,
                                        )
                                        Text(
                                            text = if (gamepads.isEmpty()) {
                                                "No gamepad detected. Switch the Odin 2 Portal's " +
                                                    "built-in pad to Xbox/gamepad mode, or connect a " +
                                                    "Bluetooth controller."
                                            } else {
                                                "LB and RB switch destinations from anywhere in " +
                                                    "Astra, even when no control is focused."
                                            },
                                            style = DeckTypography.bodySmall,
                                            color = DeckColors.TextSecondary,
                                        )
                                    }
                                }
                                if (gamepads.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    gamepads.forEach { pad ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = pad.displayName,
                                                style = DeckTypography.bodySmall,
                                                color = DeckColors.TextSecondary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = if (pad.isOdinBuiltIn) {
                                                    "BUILT-IN · LB/RB READY"
                                                } else {
                                                    pad.hardwareId
                                                },
                                                style = DeckTypography.labelSmall,
                                                color = DeckColors.TextTertiary,
                                                letterSpacing = 0.6.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        GlassPanel(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(DeckColors.Accent.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        DeckIcon(
                                            DeckIcon.Power,
                                            Modifier.size(17.dp),
                                            DeckColors.Accent,
                                        )
                                    }
                                    Spacer(Modifier.width(11.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "HAND-OFF SESSION",
                                            style = DeckTypography.labelSmall,
                                            color = DeckColors.Accent,
                                            letterSpacing = 1.1.sp,
                                        )
                                        Text(
                                            text = "Astra records the exact package it " +
                                                "launched, then treats the launch as ended when " +
                                                "Astra comes back to the front.",
                                            style = DeckTypography.bodySmall,
                                            color = DeckColors.TextSecondary,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Closing is a best-effort background reclaim " +
                                        "(ActivityManager.killBackgroundProcesses) for that one " +
                                        "package. Android does not allow one app to force-stop " +
                                        "another, so a process that is still in front, hosts a " +
                                        "foreground service, or is marked important may survive. " +
                                        "No root, Shizuku, or accessibility service is used.",
                                    style = DeckTypography.bodySmall,
                                    color = DeckColors.TextTertiary,
                                )
                            }
                        }
                        SettingRow(
                            title = "Release emulator after exit",
                            summary = "When Astra returns to the front, ask Android to reclaim " +
                                "the emulator's background process. Turn this off to keep the " +
                                "emulator cached for a quick return.",
                            value = if (releaseEmulatorsAfterExit) "On" else "Off",
                            trailing = {
                                DeckToggle(
                                    checked = releaseEmulatorsAfterExit,
                                    onCheckedChange = onReleaseEmulatorsChange,
                                    controller = controller,
                                    focusId = "set-play-release",
                                    group = "set-content",
                                )
                            },
                        )
                        SettingRow(
                            title = "Close last emulator",
                            summary = "Send a background release request for the last emulator " +
                                "Astra handed a game to. Useful if the emulator stayed cached " +
                                "after you quit inside it.",
                            value = lastEmulatorName ?: "None yet",
                            controller = controller,
                            focusId = "set-play-close",
                            group = "set-content",
                            onClick = onCloseLastEmulator,
                        )
                        SettingRow(
                            title = "Force stop in Android settings",
                            summary = "Open the system App info page for the last emulator. Android's " +
                                "Force stop button there is a real stop; Astra cannot press it " +
                                "for another app.",
                            value = if (lastEmulatorName != null) "Open" else "None yet",
                            controller = controller,
                            focusId = "set-play-appinfo",
                            group = "set-content",
                            onClick = onOpenLastEmulatorSettings,
                        )
                        Text(
                            text = "Quitting from inside RetroArch, Dolphin, PPSSPP, or Azahar " +
                                "remains that emulator's own responsibility. Astra cannot " +
                                "observe its menu actions or inject a quit command.",
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }

                    SettingsCategory.APPEARANCE -> {
                        GlassPanel(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    text = "HOME & CLOCK",
                                    style = DeckTypography.labelSmall,
                                    color = DeckColors.Accent,
                                    letterSpacing = 1.4.sp,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Choose the home composition and how the " +
                                        "always-visible clock is formatted. Both settings " +
                                        "apply to the shell and the console carousel.",
                                    style = DeckTypography.bodySmall,
                                    color = DeckColors.TextSecondary,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HomeLayout.entries.forEach { entry ->
                                        DeckChip(
                                            label = entry.label,
                                            selected = homeLayout == entry,
                                            onClick = { onHomeLayoutChange(entry) },
                                            controller = controller,
                                            focusId = "set-home-${entry.key}",
                                            group = "set-content",
                                            icon = if (entry == HomeLayout.CONSOLE) {
                                                DeckIcon.Grid
                                            } else {
                                                DeckIcon.Library
                                            },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ClockFormat.entries.forEach { entry ->
                                        DeckChip(
                                            label = entry.label,
                                            selected = clockFormat == entry,
                                            onClick = { onClockFormatChange(entry) },
                                            controller = controller,
                                            focusId = "set-clock-${entry.key}",
                                            group = "set-content",
                                            icon = DeckIcon.Clock,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = homeLayout.summary,
                                    style = DeckTypography.labelSmall,
                                    color = DeckColors.TextTertiary,
                                )
                            }
                        }
                        AppearanceSettings(
                            controller = controller,
                            theme = theme,
                            onThemeChange = onThemeChange,
                            iconStyle = iconStyle,
                            onIconStyleChange = onIconStyleChange,
                            uiScale = uiScale,
                            onUiScaleChange = onUiScaleChange,
                            displayFilter = displayFilter,
                            onDisplayFilterChange = onDisplayFilterChange,
                            ambientLevel = ambientLevel,
                            onAmbientLevelChange = onAmbientLevelChange,
                            customThemes = customThemes,
                            activeCustomId = activeCustomId,
                            onApplyCustomTheme = onApplyCustomTheme,
                            onSaveCustomTheme = onSaveCustomTheme,
                            onDeleteCustomTheme = onDeleteCustomTheme,
                            onImportThemePack = onImportThemePack,
                            onImportPegasusTheme = onImportPegasusTheme,
                            onExportThemePack = onExportThemePack,
                            onStageThemeImage = onStageThemeImage,
                            onAction = onAction,
                            contentScroll = contentScroll,
                        )
                    }

                    SettingsCategory.ACHIEVEMENTS -> {
                        AchievementsSettings(
                            controller = controller,
                            status = achievementStatus,
                            credentials = achievementCredentials,
                            onSignIn = onAchievementsSignIn,
                            onSignOut = onAchievementsSignOut,
                            onRefresh = onAchievementsRefresh,
                            onAction = onAction,
                        )
                    }

                    SettingsCategory.STORAGE -> {                        GlassPanel(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Internal storage",
                                        style = DeckTypography.titleSmall,
                                        color = DeckColors.TextPrimary,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%.1f / %.0f GB",
                                            storageUsed,
                                            storageTotal,
                                        ),
                                        style = DeckTypography.labelMedium,
                                        color = DeckColors.TextSecondary,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                DeckProgressBar(
                                    progress = if (storageTotal > 0) {
                                        (storageUsed / storageTotal).toFloat()
                                    } else {
                                        0f
                                    },
                                    height = 7.dp,
                                )
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.1f GB free on the data partition",
                                        device.storageFreeGb,
                                    ),
                                    style = DeckTypography.bodySmall,
                                    color = DeckColors.TextTertiary,
                                )
                            }
                        }
                        SettingRow(
                            title = "Fetch missing box art",
                            summary = buildString {
                                append(
                                    "Downloads covers for ROMs from the public " +
                                        "libretro-thumbnails catalog. Matching runs on-device; " +
                                        "nothing is uploaded.",
                                )
                                if (boxArtProgress != null) {
                                    append(" ")
                                    append(boxArtProgress)
                                }
                            },
                            value = if (boxArtRunning) "Scanning…" else "$boxArtCached cached",
                            controller = controller,
                            focusId = "set-storage-boxart-fetch",
                            group = "set-content",
                            onClick = onFetchMissingBoxArt,
                        )
                        SettingRow(
                            title = "Box art cache",
                            summary = "Downscaled WebP files in app-private storage. Remove them " +
                                "if a cover is wrong or the space is needed.",
                            value = formatBytes(boxArtBytes),
                            controller = controller,
                            focusId = "set-storage-boxart-clear",
                            group = "set-content",
                            onClick = onClearBoxArtCache,
                        )
                        SettingRow(
                            title = "Library items",
                            summary = "Installed Android games, apps, and emulators discovered by " +
                                "the package scan.",
                            value = "$installedGames items",
                        )
                        SettingRow(
                            title = "Emulators in library",
                            summary = "Packages matched to the Astra emulator registry.",
                            value = "$emulatorGames",
                            controller = controller,
                            focusId = "set-storage-emulators",
                            group = "set-content",
                            onClick = onOpenEmulators,
                        )
                        SettingRow(
                            title = "App-private downloads",
                            summary = "Driver ZIPs, runtime tarballs, and emulator APKs are stored " +
                                "under files/downloads. Completed APKs are removed after install; " +
                                "driver packs stay staged under files/drivers.",
                            controller = controller,
                            focusId = "set-storage-downloads",
                            group = "set-content",
                            onClick = { onAction("Use the Downloads tab to inspect and clear the queue") },
                        )
                    }

                    SettingsCategory.NETWORK -> {
                        SettingRow(
                            title = "Selected profile",
                            summary = "The profile is stored for the future routing engine. " +
                                "Reachability tests contact the endpoint; no packets are tunneled.",
                            value = tunnelName ?: "Direct connection",
                            controller = controller,
                            focusId = "set-network-profile",
                            group = "set-content",
                            onClick = onOpenNetwork,
                        )
                        SettingRow(
                            title = "Kill switch preference",
                            summary = "Persisted for the future tunnel engine. It cannot block " +
                                "traffic yet because no tunnel is running.",
                            trailing = {
                                DeckToggle(
                                    checked = killSwitch,
                                    onCheckedChange = onKillSwitchChange,
                                    controller = controller,
                                    focusId = "set-network-kill",
                                    group = "set-content",
                                )
                            },
                        )
                        SettingRow(
                            title = "DNS",
                            summary = "Resolvers currently reported by Android for the active network.",
                            value = device.network.dnsServers.take(2).joinToString(", ")
                                .ifBlank { "System resolver" },
                        )
                        SettingRow(
                            title = "Routing engine",
                            summary = "WireGuard and SOCKS5 packet routing is not part of this " +
                                "build. The app never claims an active tunnel.",
                            value = "Not installed",
                            controller = controller,
                            focusId = "set-network-diagnostics",
                            group = "set-content",
                            onClick = { onAction("Open Network to test profile reachability") },
                        )
                    }

                    SettingsCategory.SOURCES -> {
                        SettingRow(
                            title = "Driver packs",
                            summary = "AdrenoTools-format Turnip builds from K11MCH1/AdrenoToolsDrivers.",
                            value = activeDriverName ?: "None staged",
                            controller = controller,
                            focusId = "set-sources-drivers",
                            group = "set-content",
                            onClick = onOpenDrivers,
                        )
                        SettingRow(
                            title = "Emulators",
                            summary = "RetroArch, PPSSPP, Dolphin, and Azahar resolved from their " +
                                "official release sources.",
                            value = "$emulatorGames installed",
                            controller = controller,
                            focusId = "set-sources-emulators",
                            group = "set-content",
                            onClick = onOpenEmulators,
                        )
                        SettingRow(
                            title = "Runtime payloads",
                            summary = "Hangover ARM64 tarballs are downloaded and verified, then " +
                                "kept in staging. The PRoot/Wine execution engine is not installed.",
                            value = "Staging only",
                            controller = controller,
                            focusId = "set-sources-runtime",
                            group = "set-content",
                            onClick = { onAction("Use Drivers > Runtime payloads to download and verify") },
                        )
                        SettingRow(
                            title = "Refresh catalogs",
                            summary = "Re-read GitHub and F-Droid release metadata and installed " +
                                "package state.",
                            controller = controller,
                            focusId = "set-sources-refresh",
                            group = "set-content",
                            onClick = onRefreshSources,
                        )
                    }

                    SettingsCategory.ABOUT -> {
                        SettingRow(
                            title = "Astra",
                            summary = "Controller-first Android gaming frontend with an owned " +
                                "Wine/Proton runtime roadmap.",
                            value = versionName,
                        )
                        SettingRow(
                            title = "License",
                            summary = "Free software distributed under GPL-3.0. No account, no " +
                                "telemetry, no Play Services requirement.",
                            value = "GPL-3.0",
                        )
                        SettingRow(
                            title = "Native ABI",
                            summary = "The current build targets 64-bit Android devices.",
                            value = device.abi.ifBlank { "Unknown" },
                        )
                        SettingRow(
                            title = "Compatibility notes",
                            summary = "Turnip packs target Qualcomm Adreno. They are downloaded " +
                                "into private staging; no emulator import path exists yet, and " +
                                "native Android apps keep the system graphics driver.",
                            controller = controller,
                            focusId = "set-about-notes",
                            group = "set-content",
                            onClick = { onAction(device.gpu.statusDetail) },
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Astra is an independent project. It is not affiliated with, " +
                                "endorsed by, or sponsored by Valve. SteamOS is referenced only as " +
                                "design inspiration; no Valve fonts, icons, sounds, or artwork are used.",
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }

                    SettingsCategory.DEVELOPER -> {
                        SettingRow(
                            title = "ADB desktop bridge",
                            summary = "The companion Node service listens on 127.0.0.1:19444 on the " +
                                "desktop and talks to adb.exe. It is not exposed on the network and " +
                                "is not running on the handheld.",
                            value = "Desktop only",
                            controller = controller,
                            focusId = "set-dev-adb",
                            group = "set-content",
                            onClick = {
                                onAction("Start desktop/bridge with Node, then use the desktop app")
                            },
                        )
                        SettingRow(
                            title = "Logcat",
                            summary = "Astra does not read its own logcat in-app. Use the desktop " +
                                "bridge or Android Studio for device logs.",
                            controller = controller,
                            focusId = "set-dev-logcat",
                            group = "set-content",
                            onClick = { onAction("Logcat is available through the desktop ADB bridge") },
                        )
                        SettingRow(
                            title = "Replay onboarding",
                            summary = "Walk through first-run setup again without clearing app data.",
                            controller = controller,
                            focusId = "set-dev-onboarding",
                            group = "set-content",
                            onClick = onReplayOnboarding,
                        )
                        SettingRow(
                            title = "Build identity",
                            summary = "Package ${device.manufacturer} ${device.model} · SDK ${device.sdkInt} · " +
                                "thermal ${device.thermalStatus}",
                            value = versionName,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceSummary(device: DeviceState) {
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
                    DeckIcon(DeckIcon.Chip, Modifier.size(23.dp), DeckColors.Accent)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = device.displayName,
                        style = DeckTypography.titleMedium,
                        color = DeckColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${device.soc.ifBlank { "Unknown SoC" }} · Android ${device.androidRelease} " +
                            "(API ${device.sdkInt})",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${device.batteryPercent}%",
                    style = DeckTypography.headlineSmall,
                    color = when {
                        device.charging -> DeckColors.Success
                        device.batteryPercent <= 15 -> DeckColors.Danger
                        else -> DeckColors.TextPrimary
                    },
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DevStat("GPU", device.gpu.gpu, Modifier.weight(1.3f))
                DevStat("Vulkan", device.gpu.vulkan, Modifier.weight(0.7f))
                DevStat("RAM", String.format(Locale.US, "%.1f GB", device.totalRamGb), Modifier.weight(0.8f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DevStat("Network", device.network.label, Modifier.weight(1.2f))
                DevStat("Thermal", device.thermalStatus, Modifier.weight(1f))
                DevStat("VPN slot", if (device.vpnActive) "In use" else "Free", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DevStat(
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
private fun CategoryRow(
    category: SettingsCategory,
    selected: Boolean,
    controller: SpatialFocusController,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .deckFocusable(
                controller = controller,
                id = "set-cat-${category.name.lowercase()}",
                group = "set-cats",
                layer = FocusLayers.MAIN,
                cornerRadius = 12.dp,
                onClick = onClick,
            )
            .clip(shape)
            .background(if (selected) DeckColors.Surface1.copy(alpha = 0.82f) else Color.Transparent)
            .border(
                1.dp,
                if (selected) DeckColors.StrokeSubtle else Color.Transparent,
                shape,
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeckIcon(
            icon = category.icon,
            modifier = Modifier.size(17.dp),
            tint = if (selected) DeckColors.Accent else DeckColors.TextSecondary,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = category.label,
            style = DeckTypography.labelMedium,
            color = if (selected) DeckColors.TextPrimary else DeckColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(DeckColors.Accent, CircleShape),
            )
        }
    }
}

@Composable
private fun ThemeOptionCard(
    theme: DeckTheme,
    selected: Boolean,
    controller: SpatialFocusController,
    onClick: () -> Unit,
) {
    val palette = theme.palette
    val shape = RoundedCornerShape(theme.style.panelCorner)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .deckFocusable(
                controller = controller,
                id = "set-theme-${theme.key}",
                group = "set-themes",
                layer = FocusLayers.MAIN,
                cornerRadius = theme.style.panelCorner,
                onClick = onClick,
            )
            .clip(shape)
            .background(palette.background.copy(alpha = 0.92f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.accent else palette.strokeMedium,
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(94.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(theme.style.cardCorner))
                .background(
                    Brush.linearGradient(
                        listOf(
                            palette.accent.copy(alpha = 0.32f),
                            palette.surface2,
                            palette.background,
                        ),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(9.dp),
            ) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.accentBright),
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .width(54.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.textPrimary.copy(alpha = 0.55f)),
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier
                        .width(42.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.textTertiary.copy(alpha = 0.7f)),
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
            )
        }

        Spacer(Modifier.width(14.dp))

        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = theme.label,
                    style = DeckTypography.titleSmall,
                    color = palette.textPrimary,
                )
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ACTIVE",
                        style = DeckTypography.labelSmall,
                        color = palette.onAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.accent)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = theme.description,
                style = DeckTypography.bodySmall,
                color = palette.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    if (selected) palette.accent else palette.surface1,
                )
                .border(
                    1.dp,
                    if (selected) palette.accent else palette.strokeMedium,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                DeckIcon(DeckIcon.Check, Modifier.size(16.dp), palette.onAccent)
            }
        }
    }
}

@Composable
private fun IconStyleCard(
    style: DeckIconStyle,
    selected: Boolean,
    controller: SpatialFocusController,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val previewIcons = listOf(
        DeckIcon.Home,
        DeckIcon.Gamepad,
        DeckIcon.Spark,
        DeckIcon.Settings,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .deckFocusable(
                controller = controller,
                id = "set-icon-${style.key}",
                group = "set-icon-styles",
                layer = FocusLayers.MAIN,
                cornerRadius = 14.dp,
                onClick = onClick,
            )
            .clip(shape)
            .background(DeckColors.Surface1.copy(alpha = 0.52f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) DeckColors.Accent else DeckColors.StrokeMedium,
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(112.dp)
                .height(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(DeckColors.Background.copy(alpha = 0.72f))
                .border(1.dp, DeckColors.StrokeSubtle, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                previewIcons.forEachIndexed { index, icon ->
                    DeckIcon(
                        icon = icon,
                        modifier = Modifier.size(20.dp),
                        tint = if (index == 0) DeckColors.Accent else DeckColors.TextPrimary,
                        style = style,
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = style.label,
                    style = DeckTypography.titleSmall,
                    color = DeckColors.TextPrimary,
                )
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ACTIVE",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.OnAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(DeckColors.Accent)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = style.description,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    if (selected) DeckColors.Accent else DeckColors.Surface2,
                )
                .border(
                    1.dp,
                    if (selected) DeckColors.Accent else DeckColors.StrokeMedium,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                DeckIcon(DeckIcon.Check, Modifier.size(16.dp), DeckColors.OnAccent)
            }
        }
    }
}
