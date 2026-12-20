package com.astradeck.ui.focus

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.astradeck.ui.theme.DeckColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Layer used by shared controls that do not take an explicit layer parameter.
 * Screens keep the default; the in-game Quick Access sheet provides OVERLAY so
 * its controls join the overlay focus graph instead of the screen behind it.
 */
val LocalFocusLayer = staticCompositionLocalOf { FocusLayers.MAIN }

/**
 * Makes any composable a spatial focus target with a console-style focus ring,
 * press feedback, and automatic bring-into-view for scroll containers.
 */
@Composable
fun Modifier.deckFocusable(
    controller: SpatialFocusController,
    id: String,
    group: String,
    layer: String = FocusLayers.MAIN,
    cornerRadius: Dp = 16.dp,
    enabled: Boolean = true,
    autoBringIntoView: Boolean = true,
    onFocusedChange: (Boolean) -> Unit = {},
    onMoveDirection: ((DeckDirection) -> Boolean)? = null,
    onClick: () -> Unit,
): Modifier {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnMove by rememberUpdatedState(onMoveDirection)
    val requester = remember { FocusRequester() }
    val bringIntoView = remember { BringIntoViewRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val focusColor = DeckColors.Accent
    var focused by remember { mutableStateOf(false) }

    DisposableEffect(id, layer) {
        controller.register(
            FocusNode(
                id = id,
                layer = layer,
                group = group,
                requester = requester,
                onActivate = { currentOnClick() },
                onMove = { direction -> currentOnMove?.invoke(direction) == true },
            ),
        )
        onDispose { controller.unregister(id) }
    }

    val pressed by interactionSource.collectIsPressedAsState()
    val focusScale by animateFloatAsState(
        targetValue = if (focused) 1.028f else 1f,
        animationSpec = tween(120),
        label = "focusScale",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(80),
        label = "pressScale",
    )
    val glow by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(120),
        label = "focusGlow",
    )

    return this
        .graphicsLayer {
            scaleX = focusScale * pressScale
            scaleY = focusScale * pressScale
        }
        .onGloballyPositioned { coordinates ->
            // Map both corners instead of using clipped bounds: children that
            // are scrolled out of a scroll container still report their real
            // position, so the D-pad can reach them. Focusing one triggers
            // bringIntoView, which scrolls the container to reveal it. Mapping
            // both corners keeps layer scale/transform centers accurate.
            val size = coordinates.size
            val topLeft = coordinates.localToWindow(Offset.Zero)
            val bottomRight = coordinates.localToWindow(
                Offset(size.width.toFloat(), size.height.toFloat()),
            )
            controller.updateBounds(id, Rect(topLeft, bottomRight))
        }
        .then(
            if (autoBringIntoView) {
                Modifier.bringIntoViewRequester(bringIntoView)
            } else {
                Modifier
            },
        )
        .onFocusChanged { state ->
            focused = state.isFocused
            onFocusedChange(state.isFocused)
            if (state.isFocused) {
                controller.onFocused(id)
                if (autoBringIntoView) {
                    scope.launch { bringIntoView.bringIntoView() }
                }
            }
        }
        .focusRequester(requester)
        // Compose's clickable focus target is SystemDefined and refuses focus
        // while Android is in touch mode, which made InitialFocus silently fail
        // on cold start until the first hardware key press. Give the control a
        // dedicated always-focusable target and leave clickable responsible
        // only for pointer input, press feedback, and semantics.
        .focusTarget()
        .focusProperties { canFocus = false }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = {
                runCatching { requester.requestFocus() }
                controller.onFocused(id)
                currentOnClick()
            },
        )
        .drawWithContent {
            drawContent()
            if (glow > 0.01f) {
                val radius = cornerRadius.toPx()
                val ringSize = Size(size.width, size.height)
                val corner = CornerRadius(radius, radius)
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.62f * glow),
                    size = ringSize,
                    cornerRadius = corner,
                    style = Stroke(width = 6.dp.toPx()),
                )
                drawRoundRect(
                    color = focusColor.copy(alpha = 0.10f * glow),
                    size = ringSize,
                    cornerRadius = corner,
                    style = Stroke(width = 14.dp.toPx()),
                )
                drawRoundRect(
                    color = focusColor.copy(alpha = 0.22f * glow),
                    size = ringSize,
                    cornerRadius = corner,
                    style = Stroke(width = 8.dp.toPx()),
                )
                drawRoundRect(
                    color = focusColor.copy(alpha = 0.98f * glow),
                    size = ringSize,
                    cornerRadius = corner,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
}

/**
 * Requests initial focus after layout has produced real node bounds. Retries for
 * a few frames because scroll containers and lazy layouts settle asynchronously.
 */
@Composable
fun InitialFocus(
    controller: SpatialFocusController,
    focusId: String?,
    layer: String = FocusLayers.MAIN,
    key: Any? = focusId,
) {
    LaunchedEffect(key, layer) {
        repeat(24) {
            withFrameNanos { }
            val focused = if (focusId != null) {
                controller.focus(focusId, layer)
            } else {
                controller.focusFirst(layer)
            }
            if (focused) return@LaunchedEffect
            delay(16)
        }
    }
}
