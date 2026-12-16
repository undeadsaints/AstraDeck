package com.astradeck.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.astradeck.model.Game
import com.astradeck.ui.focus.LocalFocusLayer
import com.astradeck.ui.focus.SpatialFocusController
import com.astradeck.ui.focus.deckFocusable
import com.astradeck.ui.theme.DeckColors
import com.astradeck.ui.theme.DeckTypography

enum class CarouselArrowDirection {
    Previous,
    Next,
}

@Composable
fun CarouselArrow(
    direction: CarouselArrowDirection,
    onClick: () -> Unit,
    controller: SpatialFocusController,
    focusId: String,
    group: String,
    modifier: Modifier = Modifier,
) {
    val previous = direction == CarouselArrowDirection.Previous
    DeckIconButton(
        icon = if (previous) DeckIcon.ChevronLeft else DeckIcon.ChevronRight,
        contentDescription = if (previous) "Previous item" else "Next item",
        onClick = onClick,
        controller = controller,
        focusId = focusId,
        group = group,
        modifier = modifier,
        size = 46.dp,
        tint = DeckColors.TextPrimary,
        background = DeckColors.Background.copy(alpha = 0.56f),
    )
}

@Composable
fun CarouselDots(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    controller: SpatialFocusController,
    group: String,
    focusPrefix: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val active = index == selected
            val width by animateDpAsState(
                targetValue = if (active) 26.dp else 12.dp,
                animationSpec = tween(160),
                label = "carouselDotWidth",
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(18.dp)
                    .semantics { contentDescription = "Item ${index + 1} of $count" }
                    .deckFocusable(
                        controller = controller,
                        id = "$focusPrefix-dot-$index",
                        group = group,
                        layer = LocalFocusLayer.current,
                        cornerRadius = 9.dp,
                        onClick = { onSelect(index) },
                    )
                    .clip(RoundedCornerShape(50))
                    .background(if (active) DeckColors.Accent else DeckColors.StrokeStrong)
                    .border(
                        1.dp,
                        if (active) DeckColors.Accent else DeckColors.StrokeMedium,
                        RoundedCornerShape(50),
                    ),
            )
        }
    }
}

/**
 * A physical-looking cartridge rail for the spotlight. Each item is a real
 * focus target, so a controller can browse the carousel without hunting for
 * small dots. This is the signature Astra carousel control.
 */
@Composable
fun CarouselRail(
    games: List<Game>,
    selected: Int,
    onSelect: (Int) -> Unit,
    controller: SpatialFocusController,
    group: String,
    focusPrefix: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        games.forEachIndexed { index, game ->
            val active = index == selected
            val cartridgeHeight by animateDpAsState(
                targetValue = if (active) 48.dp else 40.dp,
                animationSpec = tween(160),
                label = "railCartridgeHeight",
            )
            val cartridgeWidth by animateDpAsState(
                targetValue = ((if (active) 48.dp else 40.dp) * cartridgeAspectFor(game))
                    .coerceIn(30.dp, 86.dp),
                animationSpec = tween(160),
                label = "railCartridgeWidth",
            )
            Column(
                modifier = Modifier
                    .semantics {
                        contentDescription = "Spotlight ${index + 1}: ${game.title}"
                    }
                    .deckFocusable(
                        controller = controller,
                        id = "$focusPrefix-${game.id}",
                        group = group,
                        layer = LocalFocusLayer.current,
                        cornerRadius = 8.dp,
                        onClick = { onSelect(index) },
                    )
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MiniCartridge(
                    game = game,
                    selected = active,
                    modifier = Modifier.width(cartridgeWidth).height(cartridgeHeight),
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .width(if (active) 18.dp else 8.dp)
                        .height(2.dp)
                        .background(
                            if (active) DeckColors.Accent else DeckColors.StrokeMedium,
                            RoundedCornerShape(50),
                        ),
                )
            }
        }
    }
}

@Composable
fun CarouselCounter(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(DeckColors.Surface1.copy(alpha = 0.72f))
            .border(1.dp, DeckColors.StrokeSubtle, RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = (index + 1).coerceIn(1, count).toString().padStart(2, '0'),
            style = DeckTypography.labelSmall,
            color = DeckColors.Accent,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "/ ${count.toString().padStart(2, '0')}",
            style = DeckTypography.labelSmall,
            color = DeckColors.TextTertiary,
        )
    }
}
