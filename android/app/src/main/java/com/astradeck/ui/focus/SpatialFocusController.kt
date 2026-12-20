package com.astradeck.ui.focus

import androidx.compose.runtime.Stable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

enum class DeckDirection {
    Up,
    Down,
    Left,
    Right,
}

object FocusLayers {
    const val MAIN = "main"
    const val OVERLAY = "overlay"
    const val ONBOARDING = "onboarding"
}

class FocusNode(
    val id: String,
    val layer: String,
    val group: String,
    val requester: FocusRequester,
    val onActivate: () -> Unit,
    /** Optional component-level handler that can consume a direction first. */
    val onMove: ((DeckDirection) -> Boolean)? = null,
) {
    var bounds: Rect = Rect.Zero
}

/**
 * A small, deterministic spatial focus engine for controller-first navigation.
 *
 * Nodes register in window coordinates. Movement scores candidates by primary
 * distance, secondary offset, edge alignment, and group affinity. Horizontal
 * movement prefers the current shelf/row; vertical movement prefers the current
 * group when it can continue a grid.
 */
@Stable
class SpatialFocusController {

    private val nodes = LinkedHashMap<String, FocusNode>()
    private val savedFocus = mutableMapOf<String, String?>()

    var activeLayer: String = FocusLayers.MAIN
        private set

    var focusedId: String? = null
        private set

    fun register(node: FocusNode) {
        nodes[node.id] = node
    }

    fun unregister(id: String) {
        nodes.remove(id)
        if (focusedId == id) focusedId = null
    }

    fun updateBounds(id: String, bounds: Rect) {
        nodes[id]?.bounds = bounds
    }

    fun onFocused(id: String) {
        if (nodes[id]?.layer == activeLayer) focusedId = id
    }

    fun move(direction: DeckDirection): Boolean {
        val current = focusedId
            ?.let { nodes[it] }
            ?.takeIf { it.layer == activeLayer && it.bounds != Rect.Zero }
            ?: return focusFirst()

        if (current.onMove?.invoke(direction) == true) return true

        val candidates = nodes.values.filter { candidate ->
            candidate.layer == activeLayer &&
                candidate.id != current.id &&
                candidate.bounds != Rect.Zero &&
                isInDirection(current.bounds, candidate.bounds, direction)
        }
        if (candidates.isEmpty()) return false

        val pool = if (direction == DeckDirection.Left || direction == DeckDirection.Right) {
            candidates.filter { it.group == current.group }.ifEmpty { candidates }
        } else {
            candidates.filter { it.group == current.group }.ifEmpty { candidates }
        }

        val target = pool.minByOrNull {
            score(current.bounds, it.bounds, direction, it.group == current.group)
        } ?: return false

        return requestFocus(target)
    }

    fun activate(): Boolean {
        val node = focusedId?.let { nodes[it] } ?: return false
        node.onActivate()
        return true
    }

    fun focus(id: String, layer: String = activeLayer): Boolean {
        val node = nodes[id] ?: return false
        if (node.layer != layer || node.bounds == Rect.Zero) return false
        return requestFocus(node)
    }

    fun focusFirst(layer: String = activeLayer): Boolean {
        val node = nodes.values
            .filter { it.layer == layer && it.bounds != Rect.Zero }
            .minWithOrNull(compareBy<FocusNode>({ it.bounds.top }, { it.bounds.left }))
            ?: return false
        return requestFocus(node)
    }

    /**
     * Focuses the top-most node in [group]. Used when a vertical move should
     * enter a scrollable content pane instead of the footer that happens to sit
     * closer on screen.
     */
    fun focusFirstInGroup(group: String, layer: String = activeLayer): Boolean {
        val node = nodes.values
            .filter { it.layer == layer && it.group == group && it.bounds != Rect.Zero }
            .minWithOrNull(compareBy<FocusNode>({ it.bounds.top }, { it.bounds.left }))
            ?: return false
        return requestFocus(node)
    }

    fun setActiveLayer(layer: String) {
        if (layer == activeLayer) return
        savedFocus[activeLayer] = focusedId
        activeLayer = layer
        focusedId = savedFocus[layer]
    }

    fun restoreFocus(layer: String = activeLayer): Boolean {
        val id = savedFocus[layer]
        if (id != null && focus(id, layer)) return true
        return focusFirst(layer)
    }

    fun hasNodes(layer: String = activeLayer): Boolean =
        nodes.values.any { it.layer == layer && it.bounds != Rect.Zero }

    private fun requestFocus(node: FocusNode): Boolean = try {
        node.requester.requestFocus()
        focusedId = node.id
        true
    } catch (_: IllegalStateException) {
        false
    }

    private fun isInDirection(from: Rect, to: Rect, direction: DeckDirection): Boolean {
        val epsilon = 1f
        return when (direction) {
            DeckDirection.Up -> to.center.y < from.center.y - epsilon
            DeckDirection.Down -> to.center.y > from.center.y + epsilon
            DeckDirection.Left -> to.center.x < from.center.x - epsilon
            DeckDirection.Right -> to.center.x > from.center.x + epsilon
        }
    }

    private fun score(
        from: Rect,
        to: Rect,
        direction: DeckDirection,
        sameGroup: Boolean,
    ): Float {
        val dx = to.center.x - from.center.x
        val dy = to.center.y - from.center.y
        val primary: Float
        val secondary: Float
        val overlap: Float

        when (direction) {
            DeckDirection.Left, DeckDirection.Right -> {
                primary = abs(dx)
                secondary = abs(dy)
                overlap = overlapLength(from.top, from.bottom, to.top, to.bottom)
            }
            DeckDirection.Up, DeckDirection.Down -> {
                primary = abs(dy)
                secondary = abs(dx)
                overlap = overlapLength(from.left, from.right, to.left, to.right)
            }
        }

        val alignmentPenalty = if (overlap > 0f) 0f else secondary * 1.4f
        val groupBonus = if (sameGroup) -2400f else 0f
        return primary + secondary * 2.2f + alignmentPenalty + groupBonus
    }

    private fun overlapLength(aStart: Float, aEnd: Float, bStart: Float, bEnd: Float): Float =
        (minOf(aEnd, bEnd) - maxOf(aStart, bStart)).coerceAtLeast(0f)
}
