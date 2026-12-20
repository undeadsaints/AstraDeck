package com.astradeck.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astradeck.model.Compatibility
import com.astradeck.model.GameSource
import com.astradeck.ui.focus.DeckDirection
import com.astradeck.ui.focus.LocalFocusLayer
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography
import com.astradeck.ui.theme.LocalDeckStyle

@Composable
fun SourceBadge(
    source: GameSource,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val color = DeckColors.sourceColor(source)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.42f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
            .padding(
                horizontal = if (compact) 8.dp else 11.dp,
                vertical = if (compact) 4.dp else 5.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(if (compact) 5.dp else 6.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = source.label.uppercase(),
            style = if (compact) DeckTypography.labelSmall else DeckTypography.labelSmall,
            color = DeckColors.TextPrimary,
            letterSpacing = 0.8.sp,
        )
    }
}

@Composable
fun CompatibilityBadge(
    compatibility: Compatibility,
    modifier: Modifier = Modifier,
) {
    val color = DeckColors.compatibilityColor(compatibility)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(color, size = 6.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = compatibility.label,
            style = DeckTypography.labelSmall,
            color = color,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
) {
    Box(
        modifier
            .size(size)
            .background(color.copy(alpha = 0.22f), CircleShape)
            .padding(size * 0.22f)
            .background(color, CircleShape),
    )
}

@Composable
fun DeckChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    modifier: Modifier = Modifier,
    icon: DeckIcon? = null,
    consoleKey: String? = null,
    onMoveDirection: ((DeckDirection) -> Boolean)? = null,
) {
    val shape = RoundedCornerShape(50)
    val background = if (selected) DeckColors.Accent else DeckColors.Surface1
    val foreground = if (selected) DeckColors.OnAccent else DeckColors.TextSecondary
    val borderColor = if (selected) DeckColors.Accent else DeckColors.StrokeMedium

    Row(
        modifier = modifier
            .height(38.dp)
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = LocalFocusLayer.current,
                cornerRadius = 19.dp,
                onMoveDirection = onMoveDirection,
                onClick = onClick,
            )
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (consoleKey != null) {
            ConsoleBadge(consoleKey, size = 23.dp)
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            DeckIcon(icon, Modifier.size(15.dp), foreground)
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = label,
            style = DeckTypography.labelMedium,
            color = foreground,
            maxLines = 1,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    controller: SpatialFocusController? = null,
    actionFocusId: String = "section-action",
    actionGroup: String = "section-header",
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = DeckTypography.headlineSmall,
            color = DeckColors.TextPrimary,
        )
        if (count != null) {
            Spacer(Modifier.width(9.dp))
            Text(
                text = count.toString().padStart(2, '0'),
                style = DeckTypography.labelMedium,
                color = DeckColors.TextTertiary,
            )
        }
        Spacer(Modifier.weight(1f))
        if (actionLabel != null && onAction != null && controller != null) {
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .deckFocusable(
                        controller = controller,
                        id = actionFocusId,
                        group = actionGroup,
                        layer = LocalFocusLayer.current,
                        cornerRadius = 10.dp,
                        onClick = onAction,
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = actionLabel,
                    style = DeckTypography.labelMedium,
                    color = DeckColors.TextSecondary,
                )
                Spacer(Modifier.width(4.dp))
                DeckIcon(
                    icon = DeckIcon.ChevronRight,
                    modifier = Modifier.size(14.dp),
                    tint = DeckColors.TextTertiary,
                )
            }
        }
    }
}

@Composable
fun DeckButton(
    label: String,
    onClick: () -> Unit,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    danger: Boolean = false,
    icon: DeckIcon? = null,
    enabled: Boolean = true,
    onMoveDirection: ((DeckDirection) -> Boolean)? = null,
) {
    val buttonCorner = LocalDeckStyle.current.buttonCorner
    val shape = RoundedCornerShape(buttonCorner)
    val brush = when {
        danger -> Brush.horizontalGradient(
            listOf(DeckColors.Danger.copy(alpha = 0.18f), DeckColors.Danger.copy(alpha = 0.12f)),
        )
        primary -> Brush.horizontalGradient(
            listOf(DeckColors.Accent, DeckColors.AccentBright),
        )
        else -> Brush.horizontalGradient(
            listOf(DeckColors.Surface1, DeckColors.Surface2.copy(alpha = 0.9f)),
        )
    }
    val foreground = when {
        danger -> DeckColors.Danger
        primary -> DeckColors.OnAccent
        else -> DeckColors.TextPrimary
    }
    val border = when {
        danger -> DeckColors.Danger.copy(alpha = 0.34f)
        primary -> Color.Transparent
        else -> DeckColors.StrokeMedium
    }

    Row(
        modifier = modifier
            .height(50.dp)
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = LocalFocusLayer.current,
                cornerRadius = buttonCorner,
                enabled = enabled,
                onMoveDirection = onMoveDirection,
                onClick = onClick,
            )
            .clip(shape)
            .background(brush)
            .border(1.dp, border, shape)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            DeckIcon(icon, Modifier.size(18.dp), foreground)
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text = label,
            style = DeckTypography.labelLarge,
            color = foreground.copy(alpha = if (enabled) 1f else 0.5f),
            maxLines = 1,
        )
    }
}

@Composable
fun DeckIconButton(
    icon: DeckIcon,
    contentDescription: String,
    onClick: () -> Unit,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    tint: Color = DeckColors.TextPrimary,
    background: Color = DeckColors.Surface1.copy(alpha = 0.72f),
) {
    Box(
        modifier = modifier
            .size(size)
            .semantics { this.contentDescription = contentDescription }
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = LocalFocusLayer.current,
                cornerRadius = size / 2,
                onClick = onClick,
            )
            .clip(CircleShape)
            .background(background)
            .border(1.dp, DeckColors.StrokeMedium, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        DeckIcon(icon, Modifier.size(size * 0.44f), tint)
    }
}

@Composable
fun DeckProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 5.dp,
    color: Color = DeckColors.Accent,
    trackColor: Color = Color.White.copy(alpha = 0.10f),
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(trackColor),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(color.copy(alpha = 0.75f), color),
                    ),
                ),
        )
    }
}

@Composable
fun DeckToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    modifier: Modifier = Modifier,
) {
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = tween(140),
        label = "toggleKnob",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) DeckColors.Accent else DeckColors.Surface2,
        animationSpec = tween(140),
        label = "toggleTrack",
    )
    val knobColor by animateColorAsState(
        targetValue = if (checked) DeckColors.OnAccent else DeckColors.TextSecondary,
        animationSpec = tween(140),
        label = "toggleKnobColor",
    )

    Box(
        modifier = modifier
            .size(52.dp, 30.dp)
            .semantics { stateDescription = if (checked) "On" else "Off" }
            .deckFocusable(
                controller = controller,
                id = focusId,
                group = group,
                layer = LocalFocusLayer.current,
                cornerRadius = 15.dp,
                onClick = { onCheckedChange(!checked) },
            )
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .border(1.dp, if (checked) Color.Transparent else DeckColors.StrokeMedium, RoundedCornerShape(50))
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(knobOffset.roundToPx(), 0) }
                .size(24.dp)
                .background(knobColor, CircleShape),
        )
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = DeckColors.TextPrimary,
    accent: Color = DeckColors.Accent,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(DeckColors.Surface1.copy(alpha = 0.66f))
            .border(1.dp, DeckColors.StrokeSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp).background(accent, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label.uppercase(),
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
                letterSpacing = 0.7.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = value,
            style = DeckTypography.headlineSmall,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DetailInfoRow(
    icon: DeckIcon,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = DeckColors.TextPrimary,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(DeckColors.Surface1)
                .border(1.dp, DeckColors.StrokeSubtle, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            DeckIcon(icon, Modifier.size(16.dp), DeckColors.TextSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                style = DeckTypography.labelSmall,
                color = DeckColors.TextTertiary,
                letterSpacing = 0.7.sp,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = DeckTypography.bodyMedium,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DeckDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(DeckColors.StrokeSubtle),
    )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(LocalDeckStyle.current.panelCorner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(DeckColors.Surface1.copy(alpha = 0.72f))
            .border(1.dp, DeckColors.StrokeSubtle, shape),
    ) {
        content()
    }
}

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = DeckTypography.labelSmall,
        color = DeckColors.TextTertiary,
        letterSpacing = 1.1.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

/**
 * One settings line: title, explanation, current value or trailing control.
 * Interactive rows join the spatial focus graph; toggle rows keep the toggle
 * as the single focus target.
 */
@Composable
fun SettingRow(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    controller: SpatialFocusController? = null,
    focusId: String = "",
    group: String = "",
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val focusController = controller
    val click = onClick
    val interactive = focusController != null && click != null

    val base = if (focusController != null && click != null) {
        modifier
            .fillMaxWidth()
            .deckFocusable(
                controller = focusController,
                id = focusId,
                group = group,
                layer = LocalFocusLayer.current,
                cornerRadius = 12.dp,
                onClick = click,
            )
    } else {
        modifier.fillMaxWidth()
    }

    Row(
        modifier = base
            .clip(RoundedCornerShape(12.dp))
            .background(DeckColors.Surface1.copy(alpha = 0.46f))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = DeckTypography.titleSmall,
                color = DeckColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = DeckTypography.bodySmall,
                color = DeckColors.TextTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = DeckTypography.labelMedium,
                color = DeckColors.TextSecondary,
                maxLines = 1,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
        if (interactive && trailing == null) {
            Spacer(Modifier.width(6.dp))
            DeckIcon(
                icon = DeckIcon.ChevronRight,
                modifier = Modifier.size(16.dp),
                tint = DeckColors.TextTertiary,
            )
        }
    }
}
