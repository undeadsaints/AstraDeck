package com.astradeck.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.astradeck.data.AchievementStatus
import com.astradeck.data.RaConsoles
import com.astradeck.data.RaCredentials
import com.astradeck.ui.components.DeckButton
import com.astradeck.ui.components.DeckIcon
import com.astradeck.ui.components.GlassPanel
import com.astradeck.ui.components.SettingRow
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import java.text.DateFormat
import java.util.Date

/**
 * Account and privacy surface for the built-in RetroAchievements client.
 * The API key is a revocable web key, stored only in app-private preferences;
 * sign-in never opens a browser and never posts to Astra's own servers.
 */
@Composable
fun AchievementsSettings(
    controller: SpatialFocusController,
    status: AchievementStatus,
    credentials: RaCredentials?,
    onSignIn: (String, String) -> Unit,
    onSignOut: () -> Unit,
    onRefresh: () -> Unit,
    onAction: (String) -> Unit,
) {
    var username by remember(credentials?.username) {
        mutableStateOf(credentials?.username.orEmpty())
    }
    var apiKey by remember(credentials?.apiKey) {
        mutableStateOf(credentials?.apiKey.orEmpty())
    }

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DeckIcon(
                    icon = DeckIcon.Trophy,
                    modifier = Modifier.width(22.dp).height(22.dp),
                    tint = if (status.signedIn) DeckColors.Success else DeckColors.Accent,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (status.signedIn) {
                            "Connected as ${status.username ?: "RetroAchievements user"}"
                        } else {
                            "RetroAchievements is not connected"
                        },
                        style = DeckTypography.titleMedium,
                        color = DeckColors.TextPrimary,
                    )
                    Text(
                        text = status.message ?: "Progress appears on game cards after a sync.",
                        style = DeckTypography.bodySmall,
                        color = if (status.error) DeckColors.Warning else DeckColors.TextSecondary,
                    )
                }
                if (status.syncing) {
                    Text(
                        text = "SYNCING",
                        style = DeckTypography.labelSmall,
                        color = DeckColors.Accent,
                    )
                }
            }
            if (status.signedIn) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusCell("Games", status.matchedGames.toString(), Modifier.weight(1f))
                    StatusCell(
                        "Achievements",
                        "${status.achievementsEarned}/${status.achievementsTotal}",
                        Modifier.weight(1.3f),
                    )
                    StatusCell(
                        "Last sync",
                        if (status.lastSyncedMs > 0L) {
                            DateFormat.getTimeInstance(DateFormat.SHORT)
                                .format(Date(status.lastSyncedMs))
                        } else {
                            "Never"
                        },
                        Modifier.weight(1f),
                    )
                }
            }
        }
    }

    SettingRow(
        title = "RetroAchievements username",
        summary = "The same username shown on retroachievements.org. Used only for the " +
            "public web API.",
        value = if (status.signedIn) status.username else null,
    )
    LabeledField(
        value = username,
        onValueChange = { username = it },
        placeholder = "Username",
        controllerFocus = false,
    )
    LabeledField(
        value = apiKey,
        onValueChange = { apiKey = it },
        placeholder = "Web API key",
        controllerFocus = false,
        helper = "Find it under Settings > Keys on retroachievements.org. Astra stores it " +
            "in app-private preferences; it is never logged.",
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DeckButton(
            label = if (status.signedIn) "Reconnect" else "Connect",
            onClick = { onSignIn(username, apiKey) },
            controller = controller,
            focusId = "set-achievements-connect",
            group = "set-content",
            primary = true,
            icon = DeckIcon.Check,
            enabled = !status.syncing,
        )
        DeckButton(
            label = "Refresh progress",
            onClick = onRefresh,
            controller = controller,
            focusId = "set-achievements-refresh",
            group = "set-content",
            primary = false,
            icon = DeckIcon.Refresh,
            enabled = status.signedIn && !status.syncing,
        )
        if (status.signedIn) {
            DeckButton(
                label = "Disconnect",
                onClick = onSignOut,
                controller = controller,
                focusId = "set-achievements-disconnect",
                group = "set-content",
                primary = false,
                icon = DeckIcon.Close,
            )
        }
    }

    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = "How matching works",
                style = DeckTypography.titleSmall,
                color = DeckColors.TextPrimary,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Astra hashes cartridge ROMs locally (${RaConsoles.supportedLabels}) " +
                    "and sends only the short hash to RetroAchievements to find the game. " +
                    "Achievements, mastery, and progress are cached on this device so cards " +
                    "still work offline. Disc images and arcade sets use different hashing " +
                    "rules and are skipped for now; they never produce a false match.",
                style = DeckTypography.bodySmall,
                color = DeckColors.TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Cards show earned/total achievements and a gold MASTERED badge when " +
                    "every achievement is earned. Disconnecting clears the local progress cache.",
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
            )
        }
    }

    SettingRow(
        title = "Sync now",
        summary = "Re-read progress for every matched game. Game lists are cached for a day " +
            "to keep the number of API requests small.",
        value = if (status.syncing) "Working…" else "Idle",
        controller = controller,
        focusId = "set-achievements-sync-row",
        group = "set-content",
        onClick = {
            if (!status.signedIn) {
                onAction("Connect a RetroAchievements account first")
            } else if (status.syncing) {
                onAction("A sync is already running")
            } else {
                onRefresh()
            }
        },
    )
}

@Composable
private fun StatusCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(
                DeckColors.Background.copy(alpha = 0.36f),
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = DeckTypography.titleSmall,
            color = DeckColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun LabeledField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    controllerFocus: Boolean,
    helper: String? = null,
) {
    Column {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = DeckColors.TextPrimary,
                fontSize = DeckTypography.bodyMedium.fontSize,
            ),
            cursorBrush = SolidColor(DeckColors.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    DeckColors.Background.copy(alpha = 0.42f),
                    RoundedCornerShape(12.dp),
                )
                .border(1.dp, DeckColors.StrokeMedium, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 14.dp),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = DeckTypography.bodyMedium,
                        color = DeckColors.TextTertiary,
                    )
                }
                inner()
            },
        )
        if (helper != null) {
            Text(
                text = helper,
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
                modifier = Modifier.padding(start = 3.dp, top = 5.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}
