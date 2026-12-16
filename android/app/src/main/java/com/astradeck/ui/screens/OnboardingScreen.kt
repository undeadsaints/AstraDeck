package com.astradeck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.data.DeviceState
import com.astradeck.model.Game
import com.astradeck.model.GameSource
import com.astradeck.ui.components.AppIcon
import com.astradeck.ui.components.ArtVariant
import com.astradeck.ui.components.CompatibilityBadge
import com.astradeck.ui.components.DeckBackdrop
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckDivider
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.DeckProgressBar
import com.astradeck.ui.components.GameArt
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.SettingRow
import com.astradeck.ui.components.StatTile
import com.astradeck.ui.components.StatusDot
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.InitialFocus
import com.astradeck.ui.focus.LocalFocusLayer
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import java.util.Locale

enum class OnboardingStep(
    val kicker: String,
    val title: String,
    val summary: String,
    val primaryLabel: String,
) {
    WELCOME(
        kicker = "Welcome",
        title = "Your games. Your hardware. Your call.",
        summary = "Astra brings Android games, apps, and standalone emulators into one " +
            "controller-first shell, and keeps the road to an owned Wine runtime honest.",
        primaryLabel = "Get started",
    ),
    DEVICE(
        kicker = "Device check",
        title = "Reading actual hardware.",
        summary = "Astra reads the SoC, GPU, Vulkan level, memory, and storage from this " +
            "device before offering Turnip packs. Adreno 6xx/7xx/8xx are supported; other GPUs " +
            "keep the system driver.",
        primaryLabel = "Continue",
    ),
    RUNTIME(
        kicker = "Runtime",
        title = "Payloads are staged, not executed.",
        summary = "This build downloads and SHA-256 verifies Hangover ARM64 payloads. The " +
            "PRoot/Wine execution engine is not installed yet, so no Windows game can launch.",
        primaryLabel = "Continue",
    ),
    PERMISSIONS(
        kicker = "Permissions",
        title = "Only what the feature needs.",
        summary = "Astra declares network, notification, and install permissions. Android " +
            "prompts only when a feature is first used. No account or telemetry is required.",
        primaryLabel = "Continue",
    ),
    RESTRICTIONS(
        kicker = "Process limits",
        title = "Keep long sessions alive later.",
        summary = "Android 14 and newer may stop Wine child processes in the background. " +
            "Astra cannot change that setting for you; the runtime milestone will document it.",
        primaryLabel = "Continue",
    ),
    CONTROLLER(
        kicker = "Controller",
        title = "Pick up and play.",
        summary = "Every screen works with a gamepad, keyboard, or touch. D-pad moves focus, A " +
            "activates, B goes back, and the Guide button opens Quick Access.",
        primaryLabel = "Continue",
    ),
    IMPORT(
        kicker = "Library",
        title = "The scan already ran.",
        summary = "Astra lists every launchable package it could see. Emulators are matched " +
            "by package name; Windows titles wait for the runtime engine.",
        primaryLabel = "Continue",
    ),
    READY(
        kicker = "Ready",
        title = "The shell is ready.",
        summary = "The library scan is complete. Downloads, driver staging, network profiles, " +
            "and emulator installs are live; packet routing and Wine execution are future work.",
        primaryLabel = "Enter Astra",
    ),
}

/**
 * First-run setup. The host app provides [FocusLayers.ONBOARDING] through
 * [LocalFocusLayer] so the sheet never shares a focus graph with the shell.
 */
@Composable
fun OnboardingScreen(
    step: Int,
    controller: SpatialFocusController,
    device: DeviceState,
    games: List<Game>,
    emulatorCount: Int,
    onStepChange: (Int) -> Unit,
    onFinish: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onTestVibration: () -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val steps = OnboardingStep.entries
    val safeStep = step.coerceIn(0, steps.lastIndex)
    val current = steps[safeStep]
    val isLast = safeStep == steps.lastIndex
    val scrimInteraction = remember { MutableInteractionSource() }

    InitialFocus(
        controller = controller,
        focusId = "onb-next-$safeStep",
        layer = FocusLayers.ONBOARDING,
        key = safeStep,
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(DeckColors.Background)
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                onClick = {},
            ),
    ) {
        DeckBackdrop()

        val wideLayout = maxWidth >= 760.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 18.dp),
        ) {
            OnboardingHeader(
                stepIndex = safeStep,
                total = steps.size,
                compact = !wideLayout,
                controller = controller,
                onSkip = onSkip,
            )

            Spacer(Modifier.height(18.dp))

            Row(Modifier.weight(1f)) {
                if (wideLayout) {
                    StepRail(
                        steps = steps,
                        currentIndex = safeStep,
                        modifier = Modifier
                            .width(224.dp)
                            .fillMaxHeight(),
                    )
                    Spacer(Modifier.width(28.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    StepHeader(current)
                    Spacer(Modifier.height(18.dp))

                    when (current) {
                        OnboardingStep.WELCOME -> WelcomeStep()
                        OnboardingStep.DEVICE -> DeviceStep(device)
                        OnboardingStep.RUNTIME -> RuntimeStep(
                            controller = controller,
                            onOpenDrivers = { onAction("Open Drivers to download a runtime payload") },
                        )
                        OnboardingStep.PERMISSIONS -> PermissionsStep()
                        OnboardingStep.RESTRICTIONS -> RestrictionsStep(
                            controller = controller,
                            onOpenDeveloperOptions = onOpenDeveloperOptions,
                            onCheckAgain = {
                                onAction(
                                    "Astra cannot read the phantom-process setting without ADB. " +
                                        "Verify it manually on this Android build.",
                                )
                            },
                        )
                        OnboardingStep.CONTROLLER -> ControllerStep(
                            controller = controller,
                            onTestVibration = onTestVibration,
                        )
                        OnboardingStep.IMPORT -> ImportStep(
                            games = games,
                            emulatorCount = emulatorCount,
                        )
                        OnboardingStep.READY -> ReadyStep(
                            featured = games.firstOrNull(),
                            device = device,
                            gamesCount = games.size,
                            emulatorCount = emulatorCount,
                            controller = controller,
                            onGoHome = { onFinish(true) },
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }

            Spacer(Modifier.height(14.dp))

            OnboardingFooter(
                stepIndex = safeStep,
                total = steps.size,
                primaryLabel = current.primaryLabel,
                controller = controller,
                onBack = { onStepChange((safeStep - 1).coerceAtLeast(0)) },
                onPrimary = {
                    if (isLast) onFinish(true) else onStepChange(safeStep + 1)
                },
            )
        }
    }
}

@Composable
private fun OnboardingHeader(
    stepIndex: Int,
    total: Int,
    compact: Boolean,
    controller: SpatialFocusController,
    onSkip: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(DeckColors.Accent.copy(alpha = 0.16f))
                .border(1.dp, DeckColors.Accent.copy(alpha = 0.30f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            DeckIcon(
                icon = DeckIcon.Spark,
                modifier = Modifier.size(20.dp),
                tint = DeckColors.AccentBright,
            )
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text(
                text = "ASTRA",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextPrimary,
                letterSpacing = 1.6.sp,
            )
            Text(
                text = "First-run setup",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
        Spacer(Modifier.weight(1f))
        if (!compact) {
            Text(
                text = "STEP ${stepIndex + 1} OF $total",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
                letterSpacing = 1.0.sp,
            )
            Spacer(Modifier.width(14.dp))
        }
        OnboardingTextAction(
            label = "Skip setup",
            onClick = onSkip,
            controller = controller,
            focusId = "onb-skip",
            group = "onb-header",
            color = DeckColors.TextSecondary,
        )
    }
}

@Composable
private fun StepRail(
    steps: List<OnboardingStep>,
    currentIndex: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        steps.forEachIndexed { index, step ->
            val active = index == currentIndex
            val done = index < currentIndex
            val shape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(shape)
                    .background(
                        if (active) {
                            DeckColors.Surface1.copy(alpha = 0.82f)
                        } else {
                            Color.Transparent
                        },
                    )
                    .border(
                        1.dp,
                        if (active) DeckColors.StrokeSubtle else Color.Transparent,
                        shape,
                    )
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                done -> DeckColors.Success.copy(alpha = 0.12f)
                                active -> DeckColors.Accent.copy(alpha = 0.16f)
                                else -> DeckColors.Surface1
                            },
                        )
                        .border(
                            1.dp,
                            when {
                                done -> DeckColors.Success.copy(alpha = 0.30f)
                                active -> DeckColors.Accent.copy(alpha = 0.34f)
                                else -> DeckColors.StrokeSubtle
                            },
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        DeckIcon(
                            icon = DeckIcon.Check,
                            modifier = Modifier.size(13.dp),
                            tint = DeckColors.Success,
                        )
                    } else {
                        Text(
                            text = "${index + 1}",
                            style = DeckTypography.labelSmall,
                            color = if (active) DeckColors.Accent else DeckColors.TextTertiary,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = step.kicker,
                    style = DeckTypography.labelMedium,
                    color = if (active) DeckColors.TextPrimary else DeckColors.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StepHeader(step: OnboardingStep) {
    Column {
        Text(
            text = step.kicker.uppercase(),
            style = DeckTypography.labelSmall,
            color = DeckColors.Accent,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = step.title,
            style = DeckTypography.displaySmall,
            color = DeckColors.TextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = step.summary,
            style = DeckTypography.bodyMedium,
            color = DeckColors.TextSecondary,
        )
    }
}

@Composable
private fun WelcomeStep() {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        OnboardingFeature(
            icon = DeckIcon.Library,
            title = "One library",
            summary = "Windows, Android, and emulator titles in the same shelves.",
        )
        OnboardingFeature(
            icon = DeckIcon.Chip,
            title = "Owned runtime",
            summary = "Wine 11.2 + Box64 with DXVK and VKD3D, built and signed by Astra.",
        )
        OnboardingFeature(
            icon = DeckIcon.Shield,
            title = "Per-game tunnels",
            summary = "Route one game through WireGuard or SOCKS5 with a kill switch.",
        )
        OnboardingFeature(
            icon = DeckIcon.Gamepad,
            title = "Controller first",
            summary = "Every screen works with a gamepad, touch, or keyboard.",
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "No account. No telemetry. GPL-3.0.",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
            letterSpacing = 0.4.sp,
        )
    }
}

@Composable
private fun OnboardingFeature(
    icon: DeckIcon,
    title: String,
    summary: String,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DeckColors.Surface1.copy(alpha = 0.55f))
            .border(1.dp, DeckColors.StrokeSubtle, shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(DeckColors.Accent.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            DeckIcon(
                icon = icon,
                modifier = Modifier.size(18.dp),
                tint = DeckColors.Accent,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = DeckTypography.titleSmall,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
            )
        }
    }
}

@Composable
private fun DeviceStep(device: DeviceState) {
    val supported = device.gpu.status == "Supported"
    val statusColor = if (supported) DeckColors.Success else DeckColors.Warning

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "SoC",
                value = device.soc.ifBlank {
                    device.socManufacturer.ifBlank { "Unknown" }
                },
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "GPU",
                value = device.gpu.gpu,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Vulkan",
                value = device.gpu.vulkan,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Android",
                value = device.androidRelease.ifBlank { "Unknown" },
                modifier = Modifier.weight(1f),
            )
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(
                            icon = if (supported) DeckIcon.Check else DeckIcon.Warning,
                            modifier = Modifier.size(18.dp),
                            tint = statusColor,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${device.gpu.status} · ${device.gpu.gpu}",
                            style = DeckTypography.titleMedium,
                            color = statusColor,
                        )
                        Text(
                            text = device.gpu.statusDetail,
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                DeckDivider()
                Spacer(Modifier.height(6.dp))
                OnboardingInfoRow(
                    "Android",
                    "${device.androidRelease} · API ${device.sdkInt}",
                )
                OnboardingInfoRow(
                    "Memory",
                    String.format(
                        Locale.US,
                        "%.1f GB · %.1f GB available",
                        device.totalRamGb,
                        device.availableRamGb,
                    ),
                )
                OnboardingInfoRow(
                    "Storage",
                    String.format(
                        Locale.US,
                        "%.0f GB · %.1f GB free",
                        device.storageTotalGb,
                        device.storageFreeGb,
                    ),
                )
                OnboardingInfoRow(
                    "Architecture",
                    device.abi.ifBlank { "Unknown" },
                )
                OnboardingInfoRow(
                    "Graphics",
                    "${device.gpu.gpu} · Vulkan ${device.gpu.vulkan} · GLES ${device.gpu.glEs}",
                )
            }
        }

        Text(
            text = if (supported) {
                "Adreno detected: Astra can download AdrenoTools-format Turnip packs " +
                    "into private staging. No emulator can import them yet, and native " +
                    "Android launches keep the system driver."
            } else {
                "This GPU is outside the current Turnip catalog. Astra keeps the system " +
                    "graphics driver and will not offer a pack that cannot run here."
            },
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun RuntimeStep(
    controller: SpatialFocusController,
    onOpenDrivers: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(DeckColors.Warning.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(
                            icon = DeckIcon.Warning,
                            modifier = Modifier.size(20.dp),
                            tint = DeckColors.Warning,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Execution engine not installed",
                            style = DeckTypography.titleMedium,
                            color = DeckColors.Warning,
                        )
                        Text(
                            text = "Windows games cannot launch in this build.",
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Astra downloads Hangover ARM64 payloads from the Hangover " +
                        "GitHub project, checks their SHA-256 hash, and keeps them in staging. " +
                        "The PRoot/Wine execution engine that would run Windows binaries is not " +
                        "part of this release.",
                    style = DeckTypography.bodySmall,
                    color = DeckColors.TextSecondary,
                )
                Spacer(Modifier.height(14.dp))
                DeckButton(
                    label = "Open runtime downloads",
                    onClick = onOpenDrivers,
                    controller = controller,
                    focusId = "onb-runtime-open",
                    group = "onb-runtime",
                    primary = false,
                    icon = DeckIcon.Download,
                )
            }
        }

        OnboardingInfoRow("Payload", "Hangover ARM64 tarball")
        OnboardingInfoRow("Verification", "SHA-256 on download")
        OnboardingInfoRow("Storage", "App-private staging")
        OnboardingInfoRow("Execution", "PRoot/Wine engine not installed")

        Text(
            text = "Turnip driver packs and runtime payloads are separate open-source " +
                "components. Neither one is injected into other apps: packs stay in private " +
                "staging until an export handoff exists, and the runtime stays inert until " +
                "the execution milestone ships.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun PermissionsStep() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingRow(
            title = "Notifications",
            summary = "Download progress and install results. Android asks the first time a " +
                "download starts.",
            value = "On demand",
        )
        SettingRow(
            title = "Install unknown apps",
            summary = "Required before Astra can hand an emulator APK to Android's package " +
                "installer. Every install still shows the system confirmation sheet.",
            value = "On demand",
        )
        SettingRow(
            title = "Network access",
            summary = "Release metadata, APK downloads, and profile reachability tests. No " +
                "account and no telemetry.",
            value = "Required",
        )
        SettingRow(
            title = "VPN service",
            summary = "Astra does not declare a VPN service in this build. The permission " +
                "belongs to the future routing engine, not to profile storage.",
            value = "Not requested",
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Nothing is granted silently. Permissions are requested at the moment the " +
                "matching feature is used, and every one can be revoked in Android settings.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun RestrictionsStep(
    controller: SpatialFocusController,
    onOpenDeveloperOptions: () -> Unit,
    onCheckAgain: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(DeckColors.Warning.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(
                            icon = DeckIcon.Warning,
                            modifier = Modifier.size(20.dp),
                            tint = DeckColors.Warning,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Manual check, not enforceable yet",
                            style = DeckTypography.titleMedium,
                            color = DeckColors.Warning,
                        )
                        Text(
                            text = "Astra cannot read or change the child-process limit itself.",
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                RestrictionStepRow("1", "Open Developer options and enable USB debugging.")
                RestrictionStepRow("2", "Find \"Disable child process restrictions\" and turn it off.")
                RestrictionStepRow("3", "Return here. This step is only needed once the runtime engine exists.")
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeckButton(
                        label = "Open developer options",
                        onClick = onOpenDeveloperOptions,
                        controller = controller,
                        focusId = "onb-restrictions-open",
                        group = "onb-restrictions",
                        primary = false,
                        icon = DeckIcon.Tune,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DeckButton(
                        label = "Check again",
                        onClick = onCheckAgain,
                        controller = controller,
                        focusId = "onb-restrictions-check",
                        group = "onb-restrictions",
                        icon = DeckIcon.Refresh,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Text(
            text = "Android 14 and newer may stop Wine child processes in the background. " +
                "This build has no Wine engine, so the setting changes nothing today; it is " +
                "documented here so long sessions are ready when the runtime milestone lands.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun RestrictionStepRow(number: String, text: String) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(DeckColors.Surface2),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = DeckTypography.labelSmall,
                color = DeckColors.TextSecondary,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = DeckTypography.bodySmall,
            color = DeckColors.TextSecondary,
        )
    }
}

@Composable
private fun ControllerStep(
    controller: SpatialFocusController,
    onTestVibration: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DeckColors.Secondary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(
                            icon = DeckIcon.Gamepad,
                            modifier = Modifier.size(21.dp),
                            tint = DeckColors.Secondary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Input is live on this screen",
                            style = DeckTypography.titleMedium,
                            color = DeckColors.TextPrimary,
                        )
                        Text(
                            text = "Move focus now with a controller, keyboard, or touch.",
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }
                    StatusDot(color = DeckColors.Secondary, size = 7.dp)
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ControllerGlyph("Y", DeckColors.Warning)
                    ControllerGlyph("X", DeckColors.Accent)
                    ControllerGlyph("B", DeckColors.Danger)
                    ControllerGlyph("A", DeckColors.Success)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "D-pad / left stick · A activates · B goes back · Guide opens Quick Access",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextTertiary,
                )
                Spacer(Modifier.height(16.dp))
                DeckButton(
                    label = "Test vibration",
                    onClick = onTestVibration,
                    controller = controller,
                    focusId = "onb-controller-vibrate",
                    group = "onb-controller",
                    primary = false,
                    icon = DeckIcon.Spark,
                )
            }
        }

        Text(
            text = "No controller connected? Touch and keyboard work everywhere. Astra " +
                "does not claim a pad is paired until Android reports one; the same focus " +
                "engine runs on all three input methods.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun ControllerGlyph(label: String, color: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.32f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = DeckTypography.titleSmall,
            color = color,
        )
    }
}

@Composable
private fun ImportStep(
    games: List<Game>,
    emulatorCount: Int,
) {
    val androidItems = games.count { it.source == GameSource.ANDROID }
    val emulatorItems = games.count { it.source == GameSource.EMULATOR }
    val windowsItems = games.count { it.source == GameSource.WINDOWS }
    val preview = games.take(6)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(DeckColors.Success.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(
                            icon = DeckIcon.Library,
                            modifier = Modifier.size(20.dp),
                            tint = DeckColors.Success,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Library scan complete",
                            style = DeckTypography.titleMedium,
                            color = DeckColors.TextPrimary,
                        )
                        Text(
                            text = "${games.size} launchable ${if (games.size == 1) "item" else "items"} found",
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                if (preview.isEmpty()) {
                    Text(
                        text = "No launchable packages were returned by Android. Install a game " +
                            "or emulator, then use the rescan button in Library.",
                        style = DeckTypography.bodySmall,
                        color = DeckColors.TextTertiary,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        preview.forEach { game ->
                            Column(
                                modifier = Modifier.width(58.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AppIcon(
                                    packageName = game.packageName.orEmpty(),
                                    size = 42.dp,
                                    cornerRadius = 11.dp,
                                    background = DeckColors.Surface2,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = game.title,
                                    style = DeckTypography.labelSmall,
                                    color = DeckColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                DeckDivider()
                Spacer(Modifier.height(6.dp))
                OnboardingInfoRow("Android", "$androidItems apps and games")
                OnboardingInfoRow("Emulators", "$emulatorCount matched packages")
                OnboardingInfoRow(
                    "Windows",
                    if (windowsItems == 0) {
                        "Waiting for the runtime engine"
                    } else {
                        "$windowsItems staged titles"
                    },
                )
                OnboardingInfoRow("Scan source", "PackageManager, launchable apps only")
            }
        }

        Text(
            text = "The scan lists apps Android reports as launchable. Emulators are matched by " +
                "package name, and their library entry only opens the installed app until you " +
                "pick a ROM. Windows entries remain placeholders until the execution engine " +
                "and PRoot stack exist.",
            style = DeckTypography.bodySmall,
            color = DeckColors.TextTertiary,
        )
    }
}

@Composable
private fun ReadyStep(
    featured: Game?,
    device: DeviceState,
    gamesCount: Int,
    emulatorCount: Int,
    controller: SpatialFocusController,
    onGoHome: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            if (featured == null) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(DeckColors.Surface2),
                        contentAlignment = Alignment.Center,
                    ) {
                        DeckIcon(
                            icon = DeckIcon.Library,
                            modifier = Modifier.size(22.dp),
                            tint = DeckColors.TextTertiary,
                        )
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "No launchable apps yet",
                            style = DeckTypography.titleMedium,
                            color = DeckColors.TextPrimary,
                        )
                        Text(
                            text = "Install a game or emulator, then rescan from the Library tab.",
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 128.dp, height = 78.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        GameArt(
                            game = featured,
                            variant = ArtVariant.Landscape,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = featured.title,
                            style = DeckTypography.headlineSmall,
                            color = DeckColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = buildString {
                                append(featured.source.label)
                                append(" · ")
                                append(featured.category.label)
                                featured.versionName?.let {
                                    append(" · v")
                                    append(it)
                                }
                            },
                            style = DeckTypography.bodySmall,
                            color = DeckColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(7.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (featured.source == GameSource.WINDOWS) {
                                CompatibilityBadge(compatibility = featured.compatibility)
                            } else {
                                Text(
                                    text = if (featured.installed) "Installed on this device" else "Discovered",
                                    style = DeckTypography.labelSmall,
                                    color = if (featured.installed) DeckColors.Success else DeckColors.TextTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                label = "Library",
                value = "$gamesCount items",
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Emulators",
                value = "$emulatorCount matched",
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Device",
                value = device.displayName,
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "The shell is ready: the library scan, downloads, driver staging, network " +
                "profiles, and emulator installs are live. The routing engine and the Wine " +
                "execution engine are not installed, so Windows games cannot launch yet.",
            style = DeckTypography.bodyMedium,
            color = DeckColors.TextSecondary,
        )

        OnboardingTextAction(
            label = "Go to Home instead",
            onClick = onGoHome,
            controller = controller,
            focusId = "onb-ready-home",
            group = "onb-ready",
            color = DeckColors.TextSecondary,
        )
    }
}

@Composable
private fun OnboardingInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.width(96.dp),
            style = DeckTypography.labelMedium,
            color = DeckColors.TextTertiary,
        )
        Text(
            text = value,
            style = DeckTypography.bodySmall,
            color = DeckColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OnboardingFooter(
    stepIndex: Int,
    total: Int,
    primaryLabel: String,
    controller: SpatialFocusController,
    onBack: () -> Unit,
    onPrimary: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "SETUP PROGRESS",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
                letterSpacing = 0.8.sp,
            )
            Spacer(Modifier.width(14.dp))
            DeckProgressBar(
                progress = (stepIndex + 1f) / total,
                modifier = Modifier.weight(1f),
                height = 4.dp,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "${stepIndex + 1} / $total",
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (stepIndex > 0) {
                DeckButton(
                    label = "Back",
                    onClick = onBack,
                    controller = controller,
                    focusId = "onb-back-$stepIndex",
                    group = "onb-footer",
                    primary = false,
                )
            }
            Spacer(Modifier.weight(1f))
            DeckButton(
                label = primaryLabel,
                onClick = onPrimary,
                controller = controller,
                focusId = "onb-next-$stepIndex",
                group = "onb-footer",
                primary = true,
            )
        }
    }
}

@Composable
private fun OnboardingTextAction(
    label: String,
    onClick: () -> Unit,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    color: Color,
) {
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
            .clip(RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp),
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
