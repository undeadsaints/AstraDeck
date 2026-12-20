package com.astradeck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.emulation.SaveStateStore
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography

/**
 * Small accent pill that marks a game as having an automatic resume point.
 * Shows the relative save age unless [compact] or [showTime] is false.
 */
@Composable
fun ResumeBadge(
    savedAtMs: Long,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showTime: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    val relative = remember(savedAtMs) { SaveStateStore.relativeTime(savedAtMs) }
    val text = if (compact || !showTime) "RESUME" else "RESUME · $relative"
    Row(
        modifier = modifier
            .clip(shape)
            .background(DeckColors.Accent)
            .border(1.dp, DeckColors.AccentBright.copy(alpha = 0.55f), shape)
            .padding(
                horizontal = if (compact) 6.dp else 9.dp,
                vertical = if (compact) 3.dp else 4.dp,
            )
            .semantics {
                contentDescription = "Resume available, automatic resume point saved $relative"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeckIcon(
            icon = DeckIcon.Play,
            modifier = Modifier.size(if (compact) 9.dp else 11.dp),
            tint = DeckColors.OnAccent,
        )
        Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
        Text(
            text = text,
            style = DeckTypography.labelSmall,
            color = DeckColors.OnAccent,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (compact) 0.4.sp else 0.7.sp,
            maxLines = 1,
        )
    }
}
