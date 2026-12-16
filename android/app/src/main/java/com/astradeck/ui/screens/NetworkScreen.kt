package com.astradeck.ui.screens

import android.content.Intent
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.NetworkState
import com.astradeck.model.Game
import com.astradeck.model.TunnelProfile
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckIconButton
import com.astradeck.ui.components.DeckToggle
import com.astradeck.ui.components.DetailInfoRow
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.SettingRow
import com.astradeck.ui.components.StatusDot
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography

private enum class ImportMode { NONE, WIREGUARD, PROXY }

@Composable
fun NetworkScreen(
    controller: SpatialFocusController,
    profiles: List<TunnelProfile>,
    activeId: String?,
    killSwitch: Boolean,
    testingId: String?,
    assignments: Map<String, String>,
    games: List<Game>,
    network: NetworkState,
    onSelectTunnel: (String?) -> Unit,
    onTest: (String) -> Unit,
    onKillSwitchChange: (Boolean) -> Unit,
    onImportWireGuard: (String, String) -> String?,
    onAddProxy: (String, String) -> String?,
    onRemoveProfile: (String) -> Unit,
    onAssignGame: (String, String?) -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = profiles.firstOrNull { it.id == activeId }
    var importMode by remember { mutableStateOf(ImportMode.NONE) }
    var importName by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val configPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text.isNullOrBlank()) {
            importError = "That file could not be read."
        } else {
            importText = text
            importMode = ImportMode.WIREGUARD
            importError = null
            val display = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
            if (display != null && importName.isBlank()) importName = display
        }
    }

    InitialFocus(controller, if (activeId == null) "net-direct" else "net-profile-$activeId", key = Unit)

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
                    text = "Network",
                    style = DeckTypography.displaySmall,
                    color = DeckColors.TextPrimary,
                )
                Text(
                    text = "Endpoint profiles · reachability checks · per-game assignment",
                    style = DeckTypography.labelMedium,
                    color = DeckColors.TextTertiary,
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (active != null) DeckColors.Success.copy(alpha = 0.10f)
                        else DeckColors.Surface1,
                    )
                    .border(
                        1.dp,
                        if (active != null) DeckColors.Success.copy(alpha = 0.28f)
                        else DeckColors.StrokeMedium,
                        RoundedCornerShape(50),
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(
                    color = if (active != null) DeckColors.Success else DeckColors.TextTertiary,
                    size = 6.dp,
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (active != null) "Profile selected" else "Direct connection",
                    style = DeckTypography.labelSmall,
                    color = if (active != null) DeckColors.Success else DeckColors.TextSecondary,
                )
            }
        }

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
                    DeckIcon(DeckIcon.Warning, Modifier.size(18.dp), DeckColors.Warning)
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Routing engine not installed",
                        style = DeckTypography.titleSmall,
                        color = DeckColors.TextPrimary,
                    )
                    Text(
                        text = "Profiles, kill-switch preference, and per-game assignments are stored " +
                            "on this device. Reachability checks are real. No packets are tunneled " +
                            "until the WireGuard/SOCKS5 engine lands.",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                }
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (active != null) DeckColors.Success.copy(alpha = 0.12f)
                                else DeckColors.Surface2,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(
                            icon = DeckIcon.Shield,
                            modifier = Modifier.size(21.dp),
                            tint = if (active != null) DeckColors.Success else DeckColors.TextSecondary,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = active?.name ?: "Direct connection",
                            style = DeckTypography.headlineSmall,
                            color = DeckColors.TextPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (active != null) {
                                "${active.protocol} · ${active.detail} · ${active.statusText}"
                            } else {
                                "Games use the device network with no tunnel."
                            },
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (active?.latencyMs != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${active.latencyMs} ms",
                                style = DeckTypography.titleMedium,
                                color = DeckColors.Success,
                            )
                            Text(
                                text = "LAST CHECK",
                                style = DeckTypography.labelSmall,
                                color = DeckColors.TextTertiary,
                                letterSpacing = 0.8.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DeckButton(
                        label = "Device network",
                        onClick = {
                            onSelectTunnel(null)
                            onAction("Games now use the direct connection")
                        },
                        controller = controller,
                        focusId = "net-direct-use",
                        group = "net-active",
                        modifier = Modifier.weight(1f),
                        primary = active == null,
                        icon = DeckIcon.Globe,
                    )
                    if (active != null) {
                        DeckButton(
                            label = if (testingId == active.id) "Testing…" else "Test reachability",
                            onClick = { onTest(active.id) },
                            controller = controller,
                            focusId = "net-test",
                            group = "net-active",
                            modifier = Modifier.weight(1f),
                            primary = true,
                            icon = DeckIcon.Gauge,
                            enabled = testingId == null,
                        )
                        DeckButton(
                            label = "Remove",
                            onClick = {
                                onRemoveProfile(active.id)
                                onAction("Removed ${active.name}")
                            },
                            controller = controller,
                            focusId = "net-remove",
                            group = "net-active",
                            modifier = Modifier.weight(1f),
                            primary = false,
                            danger = true,
                            icon = DeckIcon.Trash,
                        )
                    }
                }
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                DetailInfoRow(DeckIcon.Wifi, "Transport", network.label)
                DetailInfoRow(
                    DeckIcon.Globe,
                    "Device address",
                    network.privateAddress ?: "Not reported",
                )
                DetailInfoRow(
                    DeckIcon.Network,
                    "DNS",
                    network.dnsServers.joinToString(" · ").ifBlank { "System resolver" },
                )
                DetailInfoRow(
                    DeckIcon.Lock,
                    "Android VPN slot",
                    if (network.connected) "VPN transport not in use" else "Offline",
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Profiles",
                style = DeckTypography.headlineSmall,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = profiles.size.toString().padStart(2, '0'),
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )
            Spacer(Modifier.weight(1f))
            DeckButton(
                label = "Import WireGuard",
                onClick = {
                    importMode = if (importMode == ImportMode.WIREGUARD) ImportMode.NONE else ImportMode.WIREGUARD
                    importError = null
                },
                controller = controller,
                focusId = "net-import-wg",
                group = "net-import",
                primary = false,
                icon = DeckIcon.Plus,
            )
            Spacer(Modifier.width(8.dp))
            DeckButton(
                label = "Add proxy",
                onClick = {
                    importMode = if (importMode == ImportMode.PROXY) ImportMode.NONE else ImportMode.PROXY
                    importError = null
                },
                controller = controller,
                focusId = "net-import-proxy",
                group = "net-import",
                primary = false,
                icon = DeckIcon.Network,
            )
        }

        if (importMode != ImportMode.NONE) {
            ImportPanel(
                mode = importMode,
                name = importName,
                text = importText,
                error = importError,
                controller = controller,
                onNameChange = { importName = it },
                onTextChange = { importText = it },
                onPickFile = { configPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                onSubmit = {
                    val error = if (importMode == ImportMode.WIREGUARD) {
                        onImportWireGuard(importName, importText)
                    } else {
                        onAddProxy(importName, importText)
                    }
                    if (error == null) {
                        importMode = ImportMode.NONE
                        importName = ""
                        importText = ""
                        importError = null
                        onAction("Profile saved · reachability can be tested now")
                    } else {
                        importError = error
                    }
                },
            )
        }

        if (profiles.isEmpty()) {
            Text(
                text = "No profiles yet. Import a WireGuard configuration or add a SOCKS5/HTTP endpoint.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }

        profiles.forEach { profile ->
            ProfileCard(
                profile = profile,
                active = profile.id == activeId,
                testing = testingId == profile.id,
                controller = controller,
                onUse = {
                    onSelectTunnel(profile.id)
                    onAction("${profile.name} selected · routing engine not installed")
                },
                onTest = { onTest(profile.id) },
                onRemove = {
                    onRemoveProfile(profile.id)
                    onAction("Removed ${profile.name}")
                },
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Per-game assignment",
                style = DeckTypography.headlineSmall,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${assignments.size} assigned",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
        val assignable = games.filter { it.packageName != null }.take(8)
        if (assignable.isEmpty()) {
            Text(
                text = "Install a game or emulator to assign a profile.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                assignable.forEach { game ->
                    val packageName = game.packageName ?: return@forEach
                    val assignedId = assignments[packageName]
                    val assignedName = profiles.firstOrNull { it.id == assignedId }?.name ?: "Direct"
                    val choices = listOf<TunnelProfile?>(null) + profiles
                    val index = choices.indexOfFirst { it?.id == assignedId }.coerceAtLeast(0)
                    val next = choices[(index + 1) % choices.size]
                    SettingRow(
                        title = game.title,
                        summary = "Stored for the future routing engine; no packets are redirected yet.",
                        value = assignedName,
                        controller = controller,
                        focusId = "net-assign-${game.id}",
                        group = "net-assign",
                        onClick = {
                            onAssignGame(packageName, next?.id)
                            onAction("${game.title} → ${next?.name ?: "Direct"}")
                        },
                    )
                }
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(8.dp)) {
                SettingRow(
                    title = "Kill-switch preference",
                    summary = "Saved for the future tunnel engine. It cannot block traffic yet because no tunnel is running.",
                    trailing = {
                        DeckToggle(
                            checked = killSwitch,
                            onCheckedChange = onKillSwitchChange,
                            controller = controller,
                            focusId = "net-kill-switch",
                            group = "net-protection",
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun ImportPanel(
    mode: ImportMode,
    name: String,
    text: String,
    error: String?,
    controller: SpatialFocusController,
    onNameChange: (String) -> Unit,
    onTextChange: (String) -> Unit,
    onPickFile: () -> Unit,
    onSubmit: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (mode == ImportMode.WIREGUARD) "Import WireGuard" else "Add SOCKS5 / HTTP proxy",
                style = DeckTypography.titleMedium,
                color = DeckColors.TextPrimary,
            )
            Text(
                text = if (mode == ImportMode.WIREGUARD) {
                    "Paste a configuration or choose a .conf file. Only the endpoint is kept; " +
                        "PrivateKey and PresharedKey lines are discarded before storage."
                } else {
                    "Paste an address such as socks5://host:1080 or http://host:8080. " +
                        "Credentials are not stored in this build."
                },
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
            InputField(
                value = name,
                placeholder = "Profile name",
                singleLine = true,
                onValueChange = onNameChange,
            )
            InputField(
                value = text,
                placeholder = if (mode == ImportMode.WIREGUARD) {
                    "[Interface]\nAddress = 10.0.0.2/32\n\n[Peer]\nEndpoint = vpn.example.com:51820"
                } else {
                    "socks5://host:1080"
                },
                singleLine = mode == ImportMode.PROXY,
                minHeight = if (mode == ImportMode.WIREGUARD) 132.dp else 44.dp,
                onValueChange = onTextChange,
            )
            if (error != null) {
                Text(
                    text = error,
                    style = DeckTypography.bodySmall,
                    color = DeckColors.Danger,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mode == ImportMode.WIREGUARD) {
                    DeckButton(
                        label = "Choose .conf",
                        onClick = onPickFile,
                        controller = controller,
                        focusId = "net-import-file",
                        group = "net-import-panel",
                        primary = false,
                        icon = DeckIcon.Folder,
                    )
                }
                DeckButton(
                    label = "Save profile",
                    onClick = onSubmit,
                    controller = controller,
                    focusId = "net-import-save",
                    group = "net-import-panel",
                    primary = true,
                    icon = DeckIcon.Check,
                )
            }
        }
    }
}

@Composable
private fun InputField(
    value: String,
    placeholder: String,
    singleLine: Boolean,
    minHeight: androidx.compose.ui.unit.Dp = 44.dp,
    onValueChange: (String) -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(minHeight)
            .clip(shape)
            .background(DeckColors.Background.copy(alpha = 0.55f))
            .border(1.dp, DeckColors.StrokeMedium, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = DeckTypography.bodySmall.copy(color = DeckColors.TextPrimary),
            cursorBrush = SolidColor(DeckColors.Accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ProfileCard(
    profile: TunnelProfile,
    active: Boolean,
    testing: Boolean,
    controller: SpatialFocusController,
    onUse: () -> Unit,
    onTest: () -> Unit,
    onRemove: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (active) DeckColors.Success.copy(alpha = 0.12f)
                            else DeckColors.Surface2.copy(alpha = 0.8f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    DeckIcon(
                        icon = DeckIcon.Shield,
                        modifier = Modifier.size(17.dp),
                        tint = if (active) DeckColors.Success else DeckColors.TextSecondary,
                    )
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = profile.name,
                            style = DeckTypography.titleSmall,
                            color = DeckColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (active) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "SELECTED",
                                style = DeckTypography.labelSmall,
                                color = DeckColors.Success,
                                letterSpacing = 0.9.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${profile.protocol} · ${profile.detail}",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                    Text(
                        text = if (testing) "Testing reachability…" else profile.statusText,
                        style = DeckTypography.labelSmall,
                        color = if (testing) DeckColors.Accent else DeckColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = profile.latencyMs?.let { "$it ms" } ?: "—",
                        style = DeckTypography.labelMedium,
                        color = if (active) DeckColors.Success else DeckColors.TextSecondary,
                    )
                    Text(
                        text = "REACHABILITY",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextTertiary,
                        letterSpacing = 0.6.sp,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                if (!active) {
                    SmallAction(
                        label = "Select",
                        controller = controller,
                        focusId = "net-profile-${profile.id}",
                        group = "net-profiles",
                        primary = true,
                        onClick = onUse,
                    )
                }
                SmallAction(
                    label = if (testing) "Testing…" else "Test",
                    controller = controller,
                    focusId = "net-test-${profile.id}",
                    group = "net-profiles",
                    onClick = onTest,
                )
                SmallAction(
                    label = "Remove",
                    controller = controller,
                    focusId = "net-remove-${profile.id}",
                    group = "net-profiles",
                    danger = true,
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun SmallAction(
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
        Text(text = label, style = DeckTypography.labelMedium, color = color, maxLines = 1)
    }
}
