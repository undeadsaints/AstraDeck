package com.astradeck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.ui.focus.FocusLayers
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckBrand
import com.astradeck.ui.theme.ClockFormat
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckBrand
import com.astradeck.ui.theme.LocalDeckStyle
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun TopStatusBar(
    batteryPercent: Int,
    charging: Boolean,
    networkLabel: String,
    clockFormat: ClockFormat = ClockFormat.H24,
    profileName: String?,
    latencyMs: Int?,
    currentTab: DeckTab,
    onQuickAccess: () -> Unit,
    onTunnelClick: () -> Unit,
    onProfileClick: () -> Unit,
    controller: SpatialFocusController,
    modifier: Modifier = Modifier,
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    val timeFormatter = remember(clockFormat) {
        DateTimeFormatter.ofPattern(
            if (clockFormat == ClockFormat.H12) "h:mm a" else "HH:mm",
        )
    }
    val brand = LocalDeckBrand.current

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(15_000)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = 32.dp),
    ) {
        val compact = maxWidth < 760.dp
        Row(
            modifier = Modifier.fillMaxWidth().height(54.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(DeckColors.Surface1)
                    .border(1.dp, DeckColors.Accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (brand == DeckBrand.NONE) {
                    AstraMark(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(8.dp),
                    )
                } else {
                    BrandEmblem(brand, Modifier.size(21.dp))
                }
            }
            if (!compact) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "ASTRA",
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextSecondary,
                    letterSpacing = 2.4.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.width(18.dp))
            Text(
                text = now.format(timeFormatter),
                style = DeckTypography.labelLarge,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.width(14.dp))
            DeckIcon(
                icon = DeckIcon.Wifi,
                modifier = Modifier.size(17.dp),
                tint = if (networkLabel == "Offline") {
                    DeckColors.TextTertiary
                } else {
                    DeckColors.TextSecondary
                },
            )
            if (!compact) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = networkLabel,
                    style = DeckTypography.labelSmall,
                    color = DeckColors.TextSecondary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            DeckIcon(
                icon = DeckIcon.Battery,
                modifier = Modifier.size(18.dp),
                tint = when {
                    charging -> DeckColors.Success
                    batteryPercent <= 15 -> DeckColors.Danger
                    batteryPercent <= 30 -> DeckColors.Warning
                    else -> DeckColors.Success
                },
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (charging) "$batteryPercent%+" else "$batteryPercent%",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextSecondary,
            )

            Spacer(Modifier.width(16.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(DeckColors.Accent.copy(alpha = 0.08f))
                    .border(1.dp, DeckColors.Accent.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeckIcon(currentTab.icon, Modifier.size(12.dp), DeckColors.AccentBright)
                if (!compact) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = currentTab.label,
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextSecondary,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .height(34.dp)
                    .deckFocusable(
                        controller = controller,
                        id = "top-quick-access",
                        group = "topbar",
                        layer = FocusLayers.MAIN,
                        cornerRadius = 10.dp,
                        onClick = onQuickAccess,
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .background(DeckColors.Surface1.copy(alpha = 0.55f))
                    .border(1.dp, DeckColors.StrokeSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeckIcon(DeckIcon.Gamepad, Modifier.size(15.dp), DeckColors.Accent)
                if (!compact) {
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "Quick Access",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.TextSecondary,
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Row(
                modifier = Modifier
                    .height(34.dp)
                    .deckFocusable(
                        controller = controller,
                        id = "top-tunnel",
                        group = "topbar",
                        layer = FocusLayers.MAIN,
                        cornerRadius = 10.dp,
                        onClick = onTunnelClick,
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (profileName != null) {
                            DeckColors.Warning.copy(alpha = 0.10f)
                        } else {
                            DeckColors.Surface1.copy(alpha = 0.55f)
                        },
                    )
                    .border(
                        1.dp,
                        if (profileName != null) {
                            DeckColors.Warning.copy(alpha = 0.28f)
                        } else {
                            DeckColors.StrokeSubtle
                        },
                        RoundedCornerShape(10.dp),
                    )
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(
                    color = if (profileName != null) DeckColors.Warning else DeckColors.TextTertiary,
                    size = 6.dp,
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (profileName != null) "Profile" else "Direct",
                    style = DeckTypography.labelSmall,
                    color = if (profileName != null) DeckColors.Warning else DeckColors.TextSecondary,
                )
                if (profileName != null && latencyMs != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "$latencyMs ms",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.Warning.copy(alpha = 0.72f),
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(DeckColors.Accent, DeckColors.Secondary),
                        ),
                    )
                    .border(2.dp, DeckColors.Background, CircleShape)
                    .deckFocusable(
                        controller = controller,
                        id = "top-profile",
                        group = "topbar",
                        layer = FocusLayers.MAIN,
                        cornerRadius = 17.dp,
                        onClick = onProfileClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "A",
                    style = DeckTypography.titleSmall,
                    color = DeckColors.OnAccent,
                )
            }
        }
    }
}

enum class DeckTab(val label: String, val icon: DeckIcon) {
    HOME("Home", DeckIcon.Home),
    DOWNLOADS("Downloads", DeckIcon.Download),
    THEMES("Theme Store", DeckIcon.Spark),
    SETTINGS("Settings", DeckIcon.Settings),
    LIBRARY("Library", DeckIcon.Library),
    EMULATORS("Emulation", DeckIcon.Gamepad),
    APPS("App Drawer", DeckIcon.Grid),
    NETWORK("Network", DeckIcon.Network),
}

