package com.astradeck.ui.components

import android.content.Context
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.DeviceState
import com.astradeck.emulation.ControllerInputMonitor
import com.astradeck.emulation.ControllerInputState
import com.astradeck.emulation.ControllerMappingStore
import com.astradeck.emulation.EmbeddedCoreCatalog
import com.astradeck.model.Game
import com.astradeck.ui.focus.DeckDirection
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.LocalFocusLayer
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckStyle
import java.util.Locale
import kotlin.math.abs

/**
 * In-game overlay state survives closing and reopening the overlay while the
 * app stays alive, so the selected tab does not reset between visits.
 */
class QuickAccessState {
    var tab by mutableStateOf(0)

    /** Embedded core whose profile the Input tab is editing. */
    var remapCoreId by mutableStateOf<String?>(null)

    /** RetroPad action waiting for the next key press, or null. */
    var remapAction by mutableStateOf<Int?>(null)

    /** Bumped after a bind/reset so the editor reloads the saved profile. */
    var remapGeneration by mutableStateOf(0)

    var remapMessage by mutableStateOf<String?>(null)

    /** Key-up for the captured key must not activate the focused control. */
    var swallowKeyUp: Int = -1

    /**
     * Set when Back cancelled a capture. The activity-level [BackHandler] also
     * sees the same Back press after the preview consumed it, so it must eat
     * this flag instead of closing Quick Access.
     */
    var remapCancelPending by mutableStateOf(false)

    fun beginRemap(action: Int) {
        remapAction = action
        remapMessage = null
        remapCancelPending = false
    }

    fun cancelRemap() {
        remapAction = null
        remapMessage = null
        remapCancelPending = false
    }

    fun consumeBackCancel(): Boolean {
        if (!remapCancelPending) return false
        remapCancelPending = false
        return true
    }

    /**
     * Consumes one key-down while a remap row is waiting. Back or the guide
     * button cancels; any other bindable key replaces that action's binding and
     * steals the physical key from whichever action held it before.
     */
    fun captureKey(context: Context, keyCode: Int): Boolean {
        val action = remapAction ?: return false
        val coreId = remapCoreId ?: run {
            remapAction = null
            return true
        }
        swallowKeyUp = keyCode
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            remapAction = null
            remapMessage = "Remap cancelled"
            remapCancelPending = keyCode == KeyEvent.KEYCODE_BACK
            return true
        }
        if (!ControllerMappingStore.isBindableKey(keyCode)) {
            remapMessage = "That key stays reserved"
            return true
        }
        val mapping = ControllerMappingStore.load(context, coreId)
        val oldKey = ControllerMappingStore.boundKey(mapping, action)
        if (oldKey != null && oldKey != keyCode) mapping.remove(oldKey)
        mapping[keyCode] = action
        ControllerMappingStore.save(context, coreId, mapping)
        remapAction = null
        remapGeneration++
        remapMessage = "${ControllerMappingStore.actionLabel(coreId, action)} bound to " +
            ControllerMappingStore.keyLabel(keyCode)
        ControllerMappingStore.rememberCore(context, coreId)
        return true
    }
}

private val overlayTabs = listOf("Status", "Device", "Net", "Lab", "Nav")

/**
 * Quick Access deliberately reports only what Astra can read. There is no
 * FPS counter, frame-time graph, or tunnel status because neither execution
 * engine nor packet router exists in this build.
 */
@Composable
fun QuickAccessOverlay(
    visible: Boolean,
    game: Game?,
    controller: SpatialFocusController,
    state: QuickAccessState,
    activeTab: DeckTab,
    device: DeviceState,
    profileName: String?,
    profileLatencyMs: Int?,
    activeDriverName: String?,
    killSwitch: Boolean,
    onKillSwitchChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onExitGame: () -> Unit,
    onOpenNetwork: () -> Unit,
    onNavigate: (DeckTab) -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxSize(),
        enter = fadeIn(tween(190)),
        exit = fadeOut(tween(150)),
    ) {
        CompositionLocalProvider(LocalFocusLayer provides FocusLayers.OVERLAY) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val panelWidth = (maxWidth * 0.52f).coerceIn(360.dp, 460.dp)
                val scrimInteraction = remember { MutableInteractionSource() }
                val panelCorner = LocalDeckStyle.current.panelCorner
                val panelShape = RoundedCornerShape(topStart = panelCorner, bottomStart = panelCorner)

                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.62f))
                        .clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = onClose,
                        ),
                )

                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        Modifier
                            .width(panelWidth)
                            .fillMaxHeight()
                            .clip(panelShape)
                            .background(DeckColors.Raised)
                            .border(1.dp, DeckColors.StrokeMedium, panelShape)
                            .pointerInput(Unit) { detectTapGestures { } }
                            .padding(22.dp),
                    ) {
                        QuickAccessPanel(
                            game = game,
                            controller = controller,
                            state = state,
                            activeTab = activeTab,
                            device = device,
                            profileName = profileName,
                            profileLatencyMs = profileLatencyMs,
                            activeDriverName = activeDriverName,
                            killSwitch = killSwitch,
                            onKillSwitchChange = onKillSwitchChange,
                            onClose = onClose,
                            onExitGame = onExitGame,
                            onOpenNetwork = onOpenNetwork,
                            onNavigate = onNavigate,
                            onAction = onAction,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAccessPanel(
    game: Game?,
    controller: SpatialFocusController,
    state: QuickAccessState,
    activeTab: DeckTab,
    device: DeviceState,
    profileName: String?,
    profileLatencyMs: Int?,
    activeDriverName: String?,
    killSwitch: Boolean,
    onKillSwitchChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onExitGame: () -> Unit,
    onOpenNetwork: () -> Unit,
    onNavigate: (DeckTab) -> Unit,
    onAction: (String) -> Unit,
) {
    InitialFocus(controller, "qa-tab-${state.tab}", FocusLayers.OVERLAY)

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "QUICK ACCESS",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.Accent,
                    letterSpacing = 1.8.sp,
                )
                Text(
                    text = game?.title ?: "No game open",
                    style = DeckTypography.headlineSmall,
                    color = DeckColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        game?.source?.label?.let { append(it) }
                        if (game != null) append(" · ")
                        append(device.displayName)
                    },
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            DeckIconButton(
                icon = DeckIcon.Close,
                contentDescription = "Close quick access",
                onClick = onClose,
                controller = controller,
                focusId = "qa-close",
                group = "qa-header",
                size = 36.dp,
                background = DeckColors.Surface1,
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            overlayTabs.forEachIndexed { index, label ->
                DeckChip(
                    label = label,
                    selected = state.tab == index,
                    onClick = {
                        if (state.tab != index) state.cancelRemap()
                        state.tab = index
                    },
                    controller = controller,
                    focusId = "qa-tab-$index",
                    group = "qa-tabs",
                    modifier = Modifier.weight(1f),
                    onMoveDirection = { direction ->
                        // The content pane sits above the footer; enter it first
                        // instead of skipping past the scroll area.
                        direction == DeckDirection.Down &&
                            controller.focusFirstInGroup("qa-content")
                    },
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        state.remapAction?.let { action ->
            val coreId = state.remapCoreId
            CaptureBanner(
                action = ControllerMappingStore.actionLabel(coreId, action),
                core = EmbeddedCoreCatalog.byId(coreId)?.name ?: "embedded core",
            )
            Spacer(Modifier.height(10.dp))
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            when (state.tab) {
                0 -> StatusTab(
                    game = game,
                    device = device,
                    profileName = profileName,
                    profileLatencyMs = profileLatencyMs,
                    controller = controller,
                    onOpenNetwork = onOpenNetwork,
                    onAction = onAction,
                )
                1 -> DeviceTab(device, activeDriverName, controller, onAction)
                2 -> NetworkTab(
                    profileName = profileName,
                    profileLatencyMs = profileLatencyMs,
                    killSwitch = killSwitch,
                    onKillSwitchChange = onKillSwitchChange,
                    controller = controller,
                    onOpenNetwork = onOpenNetwork,
                    onAction = onAction,
                )
                3 -> InputTab(controller, state, game)
                else -> NavTab(activeTab, controller, onNavigate)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DeckButton(
                label = "Resume",
                onClick = onClose,
                controller = controller,
                focusId = "qa-resume",
                group = "qa-footer",
                modifier = Modifier.weight(1f),
                primary = true,
                icon = DeckIcon.Play,
            )
            DeckButton(
                label = "Exit game",
                onClick = onExitGame,
                controller = controller,
                focusId = "qa-exit",
                group = "qa-footer",
                modifier = Modifier.weight(1f),
                primary = false,
                danger = true,
                icon = DeckIcon.Power,
                enabled = game != null,
            )
        }
    }
}

@Composable
private fun StatusTab(
    game: Game?,
    device: DeviceState,
    profileName: String?,
    profileLatencyMs: Int?,
    controller: SpatialFocusController,
    onOpenNetwork: () -> Unit,
    onAction: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeckColors.Warning.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(DeckIcon.Warning, Modifier.size(17.dp), DeckColors.Warning)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "No live game telemetry",
                        style = DeckTypography.titleSmall,
                        color = DeckColors.Warning,
                    )
                    Text(
                        text = "FPS, frame time, and GPU load need an active runtime. " +
                            "This overlay never invents them.",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = "Battery",
                value = "${device.batteryPercent}%",
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Thermal",
                value = device.thermalStatus,
                modifier = Modifier.weight(1f),
                valueColor = if (device.thermalStatus == "Nominal") {
                    DeckColors.TextPrimary
                } else {
                    DeckColors.Warning
                },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = "RAM",
                value = String.format(
                    Locale.US,
                    "%.1f / %.1f GB",
                    device.availableRamGb,
                    device.totalRamGb,
                ),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "GPU",
                value = device.gpu.gpu,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(
                label = "Network",
                value = device.network.label,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Profile",
                value = profileName ?: "Direct",
                modifier = Modifier.weight(1f),
                valueColor = if (profileName != null) DeckColors.Warning else DeckColors.TextPrimary,
            )
        }

        if (game != null) {
            SettingRow(
                title = game.title,
                summary = "${game.source.label} · ${game.category.label} · ${game.developer}",
                value = when {
                    !game.installed -> "Not installed"
                    profileLatencyMs != null -> "$profileLatencyMs ms probe"
                    else -> "Installed"
                },
            )
        }

        DeckButton(
            label = "Open Network",
            onClick = onOpenNetwork,
            controller = controller,
            focusId = "qa-status-network",
            group = "qa-content",
            modifier = Modifier.fillMaxWidth(),
            primary = false,
            icon = DeckIcon.Network,
        )

        Text(
            text = "The routing engine and Wine execution engine are not installed. " +
                "Quick Access reports device state and stored preferences only.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun DeviceTab(
    device: DeviceState,
    activeDriverName: String?,
    controller: SpatialFocusController,
    onAction: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingRow(
            title = "Processor",
            summary = "${device.soc.ifBlank { "Unknown SoC" }} · ${device.abi}",
            value = "API ${device.sdkInt}",
        )
        SettingRow(
            title = "Graphics",
            summary = "${device.gpu.gpu} · GLES ${device.gpu.glEs}",
            value = "Vulkan ${device.gpu.vulkan}",
        )
        SettingRow(
            title = "Memory",
            summary = "Read from ActivityManager.",
            value = String.format(
                Locale.US,
                "%.1f / %.1f GB",
                device.availableRamGb,
                device.totalRamGb,
            ),
        )
        SettingRow(
            title = "Storage",
            summary = "Data partition.",
            value = String.format(
                Locale.US,
                "%.1f / %.0f GB",
                device.storageUsedGb,
                device.storageTotalGb,
            ),
        )
        SettingRow(
            title = "Driver pack",
            summary = "AdrenoTools packs are downloaded into private staging only. No " +
                "emulator can import them yet; native apps keep the system graphics driver.",
            value = activeDriverName ?: "System graphics",
            controller = controller,
            focusId = "qa-device-driver",
            group = "qa-content",
            onClick = { onAction(device.gpu.statusDetail) },
        )
        SettingRow(
            title = "Battery",
            summary = if (device.charging) "Charging" else "On battery",
            value = "${device.batteryPercent}%",
        )
        SettingRow(
            title = "Graphics support",
            summary = device.gpu.statusDetail,
            value = device.gpu.status,
        )
    }
}

@Composable
private fun NetworkTab(
    profileName: String?,
    profileLatencyMs: Int?,
    killSwitch: Boolean,
    onKillSwitchChange: (Boolean) -> Unit,
    controller: SpatialFocusController,
    onOpenNetwork: () -> Unit,
    onAction: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(
                        color = if (profileName != null) DeckColors.Warning else DeckColors.TextTertiary,
                        size = 7.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = profileName ?: "Direct connection",
                        style = DeckTypography.titleSmall,
                        color = if (profileName != null) DeckColors.Warning else DeckColors.TextSecondary,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = when {
                            profileName == null -> "No profile"
                            profileLatencyMs != null -> "$profileLatencyMs ms probe"
                            else -> "Not tested"
                        },
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (profileName == null) {
                        "Import a WireGuard or SOCKS5 profile in the Network tab. " +
                            "Profile storage does not route traffic."
                    } else {
                        "This profile is stored for the future routing engine. " +
                            "The latency above is an endpoint reachability probe, not a tunnel."
                    },
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextTertiary,
                )
            }
        }

        DeckButton(
            label = "Open Network",
            onClick = onOpenNetwork,
            controller = controller,
            focusId = "qa-net-open",
            group = "qa-content",
            modifier = Modifier.fillMaxWidth(),
            primary = false,
            icon = DeckIcon.Network,
        )

        SettingRow(
            title = "Routing engine",
            summary = "WireGuard and SOCKS5 packet routing is not part of this build.",
            value = "Not installed",
            controller = controller,
            focusId = "qa-net-engine",
            group = "qa-content",
            onClick = { onAction("Profile storage and reachability tests are available in Network") },
        )
        SettingRow(
            title = "Kill switch preference",
            summary = "Saved for the future tunnel engine. It cannot block traffic yet.",
            trailing = {
                DeckToggle(
                    checked = killSwitch,
                    onCheckedChange = onKillSwitchChange,
                    controller = controller,
                    focusId = "qa-net-kill",
                    group = "qa-content",
                )
            },
        )
        SettingRow(
            title = "Per-game assignment",
            summary = "Assignments are stored in Network and shown on each game's detail page.",
            value = if (profileName != null) "Saved" else "None",
        )
    }
}

@Composable
private fun NavTab(
    activeTab: DeckTab,
    controller: SpatialFocusController,
    onNavigate: (DeckTab) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DeckTab.entries.forEach { target ->
            DeckButton(
                label = if (target == activeTab) "${target.label} · current" else target.label,
                onClick = { onNavigate(target) },
                controller = controller,
                focusId = "qa-nav-${target.name.lowercase()}",
                group = "qa-content",
                modifier = Modifier.fillMaxWidth(),
                primary = target == activeTab,
                icon = target.icon,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "LB / RB cycle destinations while Quick Access is closed. " +
                "The bottom bar is gone; this panel and the triggers are the full map.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun InputTab(
    controller: SpatialFocusController,
    state: QuickAccessState,
    game: Game?,
) {
    val context = LocalContext.current
    val cores = (EmbeddedCoreCatalog.downloadedCores() + EmbeddedCoreCatalog.bundledCores())
        .filter { EmbeddedCoreCatalog.isAvailable(context, it) }
        .distinctBy { it.id }
        .sortedBy { it.name.lowercase(Locale.US) }
    val preferredId = game?.embeddedCoreId?.takeIf { id -> cores.any { it.id == id } }
        ?: game?.romPlatformKey?.let { key -> EmbeddedCoreCatalog.forPlatform(key)?.id }
        ?: ControllerMappingStore.lastCore(context)
    val fallback = cores.firstOrNull { it.id == preferredId } ?: cores.firstOrNull()
    val activeCore = cores.firstOrNull { it.id == state.remapCoreId } ?: fallback

    LaunchedEffect(cores, preferredId, activeCore?.id) {
        val core = activeCore ?: return@LaunchedEffect
        if (state.remapCoreId == null || cores.none { it.id == state.remapCoreId }) {
            state.remapCoreId = core.id
        }
    }

    // A fresh visit starts from live events only; a key released while another
    // tab was open never carries over as "held" in the readout.
    LaunchedEffect(Unit) { ControllerInputMonitor.releaseTransient() }

    val input by ControllerInputMonitor.state.collectAsState()
    val connectedPads = remember(input.deviceName) {
        ControllerInputMonitor.connectedPadNames(context)
    }
    val padLabel = input.deviceName ?: connectedPads.firstOrNull()
    var deadzone by remember {
        mutableStateOf(ControllerMappingStore.stickDeadzone(context))
    }
    val mapping = remember(activeCore?.id, state.remapGeneration) {
        activeCore?.let { ControllerMappingStore.load(context, it.id) } ?: emptyMap()
    }
    val consoleActions = ControllerMappingStore.actionsFor(activeCore?.id)
    val stickDirections = input.stickDirections(deadzone)
    val boundKeys = remember(mapping) { mapping.keys }
    val unmappedHeld = input.heldKeys
        .filter { it !in boundKeys }
        .map { ControllerMappingStore.keyLabel(it) }
        .sorted()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingRow(
            title = "Focus navigation",
            summary = "D-pad or left stick moves focus. A activates. B goes back.",
            value = "Active",
        )
        SettingRow(
            title = "Guide button",
            summary = "Opens and closes Quick Access while Astra is in front. " +
                "It stays reserved and cannot be bound.",
            value = "Quick Access",
        )

        Spacer(Modifier.height(6.dp))
        Text(
            text = "CONTROLLER LAB",
            style = DeckTypography.labelSmall,
            color = DeckColors.Accent,
            letterSpacing = 1.6.sp,
        )
        Text(
            text = "Readouts come straight from Android key and joystick events on this " +
                "device. Nothing here is simulated or replayed.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )

        LiveReadoutPanel(
            input = input,
            padLabel = padLabel,
            actions = consoleActions,
            mapping = mapping,
            stickDirections = stickDirections,
            unmappedHeld = unmappedHeld,
        )

        Spacer(Modifier.height(4.dp))
        Text(
            text = "EMBEDDED CONTROLLER",
            style = DeckTypography.labelSmall,
            color = DeckColors.Accent,
            letterSpacing = 1.6.sp,
        )

        if (activeCore == null) {
            SettingRow(
                title = "Button remapping",
                summary = "No embedded core is installed. Download a core pack or " +
                    "use RetroArch, which keeps its own controller profile.",
                value = "Unavailable",
            )
            SettingRow(
                title = "Reported pad",
                summary = "The lab still reports whatever pad Android delivers to Astra.",
                value = padLabel ?: "No pad seen",
            )
        } else {
            val padDescription = when {
                ControllerMappingStore.isPlayStation(activeCore.id) ->
                    "DualShock pad: both sticks, L2/R2 and L3/R3 report analog."
                ControllerMappingStore.isGenesis(activeCore.id) ->
                    "6-button Genesis pad: A/B/C, X/Y/Z, Mode and Start."
                else -> "Standard RetroPad with D-pad, face buttons, shoulders and sticks."
            }
            SettingRow(
                title = "Core profile",
                summary = "A cycles installed cores. Bindings apply to Astra's embedded " +
                    "player only; RetroArch keeps its own.",
                value = activeCore.name,
                controller = controller,
                focusId = "qa-input-core",
                group = "qa-content",
                onClick = {
                    if (cores.size > 1) {
                        val index = cores.indexOfFirst { it.id == activeCore.id }
                        val next = cores[(index + 1) % cores.size]
                        state.remapCoreId = next.id
                        state.cancelRemap()
                        ControllerMappingStore.rememberCore(context, next.id)
                    }
                },
            )
            SettingRow(
                title = "Reported pad",
                summary = padDescription,
                value = padLabel ?: "No pad seen",
            )
        }

        SettingRow(
            title = "Stick deadzone",
            summary = "How far the left stick travels before it counts as a D-pad " +
                "direction in Astra's embedded player. The right stick stays analog.",
            value = "${(deadzone * 100).toInt()}%",
            controller = controller,
            focusId = "qa-lab-deadzone",
            group = "qa-content",
            onClick = {
                val next = ControllerMappingStore.nextStickDeadzone(deadzone)
                ControllerMappingStore.setStickDeadzone(context, next)
                deadzone = next
            },
        )

        if (activeCore != null) {
            Spacer(Modifier.height(2.dp))
            consoleActions.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pair.forEach { action ->
                        val key = ControllerMappingStore.boundKey(mapping, action.id)
                        RemapRow(
                            label = action.label,
                            value = when {
                                state.remapAction == action.id -> "Press a button…"
                                key == null -> "Unbound"
                                else -> ControllerMappingStore.keyLabel(key)
                            },
                            capturing = state.remapAction == action.id,
                            analogActive = action.id in stickDirections,
                            controller = controller,
                            focusId = "qa-input-${action.id}",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                state.remapCoreId = activeCore.id
                                ControllerMappingStore.rememberCore(context, activeCore.id)
                                state.beginRemap(action.id)
                            },
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(6.dp))
            DeckButton(
                label = "Reset ${activeCore.name} defaults",
                onClick = {
                    ControllerMappingStore.reset(context, activeCore.id)
                    ControllerMappingStore.rememberCore(context, activeCore.id)
                    state.cancelRemap()
                    state.remapGeneration++
                    state.remapMessage = "Defaults restored for ${activeCore.name}"
                },
                controller = controller,
                focusId = "qa-input-reset",
                group = "qa-content",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        DeckButton(
            label = "Clear live readout",
            onClick = { ControllerInputMonitor.clearReadout() },
            controller = controller,
            focusId = "qa-lab-clear",
            group = "qa-content",
            modifier = Modifier.fillMaxWidth(),
            primary = false,
        )

        state.remapMessage?.let { message ->
            Text(
                text = message,
                style = DeckTypography.bodySmall,
                color = DeckColors.Accent,
            )
        }

        SettingRow(
            title = "Touch and keyboard",
            summary = "Every focus target is also clickable and reachable with Tab and Enter.",
            value = "Active",
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Bindings save as soon as a button is pressed and persist per core. " +
                "While a row waits for input, Back or the guide button cancels.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

/**
 * Live controller readout for the Controller Lab. Every chip and axis bar is
 * driven by real Android input events; idle state says so instead of inventing
 * a connection, battery level, or FPS figure.
 */
@Composable
private fun LiveReadoutPanel(
    input: ControllerInputState,
    padLabel: String?,
    actions: List<ControllerMappingStore.Action>,
    mapping: Map<Int, Int>,
    stickDirections: Set<Int>,
    unmappedHeld: List<String>,
) {
    val activeAny = input.heldKeys.isNotEmpty() ||
        stickDirections.isNotEmpty() ||
        (input.hasMotion && (
            abs(input.effectiveLeftX) > 0.05f ||
                abs(input.effectiveLeftY) > 0.05f ||
                abs(input.rightX) > 0.05f ||
                abs(input.rightY) > 0.05f ||
                input.leftTrigger > 0.05f ||
                input.rightTrigger > 0.05f
            ))
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "LIVE INPUT",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.Accent,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        text = padLabel?.let { "Listening to $it" }
                            ?: "Listening for a pad or keyboard",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val pillColor = if (activeAny) DeckColors.Accent else DeckColors.TextTertiary
                Text(
                    text = if (activeAny) "ACTIVE" else "WAITING",
                    style = DeckTypography.labelSmall,
                    color = pillColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(pillColor.copy(alpha = 0.12f))
                        .border(1.dp, pillColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            actions.chunked(3).forEach { trio ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    trio.forEach { action ->
                        val key = ControllerMappingStore.boundKey(mapping, action.id)
                        val keyActive = key != null && key in input.heldKeys
                        val active = keyActive || action.id in stickDirections
                        LiveActionChip(
                            label = action.label,
                            keyLabel = key?.let { ControllerMappingStore.keyLabel(it) }
                                ?: "Unbound",
                            active = active,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (trio.size < 3) {
                        repeat(3 - trio.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            if (unmappedHeld.isNotEmpty()) {
                Text(
                    text = "Held but not mapped: ${unmappedHeld.joinToString(", ")}",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.Warning,
                )
            }

            if (input.hasMotion) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LiveAxisBar("L stick X", input.effectiveLeftX)
                    LiveAxisBar("L stick Y", input.effectiveLeftY)
                    LiveAxisBar("R stick X", input.rightX)
                    LiveAxisBar("R stick Y", input.rightY)
                    if (input.hasAnalogTriggers) {
                        LiveAxisBar("L2 trigger", input.leftTrigger)
                        LiveAxisBar("R2 trigger", input.rightTrigger)
                    }
                }
            }

            Text(
                text = when {
                    input.heldKeys.isNotEmpty() ->
                        "Held: " + input.heldKeys.sorted()
                            .joinToString(", ") { ControllerMappingStore.keyLabel(it) }
                    input.lastKeyCode != null ->
                        "Last key event: ${ControllerMappingStore.keyLabel(input.lastKeyCode)}"
                    input.hasMotion -> "Sticks and triggers follow the last joystick event."
                    else -> "Press any button, move a stick, or pull a trigger to see it here."
                },
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
    }
}

@Composable
private fun LiveActionChip(
    label: String,
    keyLabel: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    val borderColor = if (active) DeckColors.Accent else DeckColors.StrokeSubtle
    Column(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(
                if (active) {
                    DeckColors.Accent.copy(alpha = 0.20f)
                } else {
                    DeckColors.Surface2.copy(alpha = 0.55f)
                },
            )
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = DeckTypography.labelMedium,
            color = if (active) DeckColors.Accent else DeckColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = keyLabel,
            style = DeckTypography.labelSmall,
            color = if (active) DeckColors.Accent else DeckColors.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LiveAxisBar(label: String, value: Float) {
    val clamped = value.coerceIn(-1f, 1f)
    val engaged = abs(clamped) > 0.05f
    val trackColor = DeckColors.Surface2
    val tickColor = DeckColors.StrokeMedium
    val barColor = if (engaged) DeckColors.Accent else DeckColors.TextTertiary
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
            maxLines = 1,
            modifier = Modifier.width(64.dp),
        )
        Canvas(
            Modifier
                .weight(1f)
                .height(10.dp),
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = trackColor, cornerRadius = radius)
            drawLine(
                color = tickColor,
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = 1f,
            )
            val extent = abs(clamped) * size.width / 2f
            if (extent > 0.5f) {
                val left = if (clamped >= 0f) size.width / 2f else size.width / 2f - extent
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, 0f),
                    size = Size(extent, size.height),
                    cornerRadius = radius,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = String.format(Locale.US, "%+.2f", clamped),
            style = DeckTypography.labelSmall,
            color = if (engaged) DeckColors.Accent else DeckColors.TextTertiary,
            maxLines = 1,
            modifier = Modifier.width(36.dp),
        )
    }
}

@Composable
private fun CaptureBanner(action: String, core: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DeckColors.Accent.copy(alpha = 0.12f))
            .border(1.dp, DeckColors.Accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(DeckColors.Accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            DeckIcon(DeckIcon.Gamepad, Modifier.size(16.dp), DeckColors.Accent)
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "PRESS A BUTTON",
                style = DeckTypography.labelSmall,
                color = DeckColors.Accent,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = "Binding $action for $core",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Back cancels",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun RemapRow(
    label: String,
    value: String,
    capturing: Boolean,
    controller: SpatialFocusController,
    focusId: String,
    modifier: Modifier = Modifier,
    analogActive: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val background = when {
        capturing -> DeckColors.Accent.copy(alpha = 0.12f)
        analogActive -> DeckColors.Accent.copy(alpha = 0.07f)
        else -> DeckColors.Surface1
    }
    val border = when {
        capturing -> DeckColors.Accent
        analogActive -> DeckColors.Accent.copy(alpha = 0.55f)
        else -> DeckColors.StrokeSubtle
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = "qa-content",
                layer = LocalFocusLayer.current,
                cornerRadius = 12.dp,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = DeckTypography.bodyMedium,
            color = DeckColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = DeckTypography.labelMedium,
            color = if (capturing || analogActive) DeckColors.Accent else DeckColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
