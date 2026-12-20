package com.astradeck.emulation

import android.content.Context
import android.view.KeyEvent

/**
 * Per-core button mapping for Astra's embedded libretro player.
 *
 * Every bundled or downloaded core gets its own profile, stored on-device in
 * [PREFS]. The defaults match the positional RetroPad layout used by the
 * player: the bottom face button maps to RetroPad B, the right face button to
 * RetroPad A, and so on. External emulators (RetroArch, PPSSPP, …) keep their
 * own mappings; Astra cannot change them.
 *
 * The RetroPad is a SNES-shaped abstraction, so the same physical button means
 * different things on a Genesis or PlayStation pad. [actionsFor] presents the
 * console's own names while [defaultsFor] keeps the physical layout stable.
 */
object ControllerMappingStore {

    private const val PREFS = "astradeck_controls"

    /** Stored when the user deliberately leaves an action without a key. */
    private const val UNBOUND = -2

    private const val LAST_CORE = "last_core"

    private const val STICK_DEADZONE = "stick_deadzone"

    /** Matches the historical fixed threshold so existing players feel the same. */
    const val DEFAULT_STICK_DEADZONE = 0.45f

    /** Selectable deadzone stops, in the order the Controller Lab cycles them. */
    val STICK_DEADZONE_STEPS = listOf(0.25f, 0.35f, 0.45f, 0.55f, 0.65f)

    data class Action(val id: Int, val label: String)

    /**
     * Every RetroPad action Astra can persist. Profiles may show a subset, but
     * saving and resetting always walk this full list so a profile never keeps
     * a stale binding from an earlier console-specific layout.
     */
    val actions: List<Action> = listOf(
        Action(RetroPad.A, "A"),
        Action(RetroPad.B, "B"),
        Action(RetroPad.X, "X"),
        Action(RetroPad.Y, "Y"),
        Action(RetroPad.UP, "D-pad Up"),
        Action(RetroPad.DOWN, "D-pad Down"),
        Action(RetroPad.LEFT, "D-pad Left"),
        Action(RetroPad.RIGHT, "D-pad Right"),
        Action(RetroPad.L, "L"),
        Action(RetroPad.R, "R"),
        Action(RetroPad.L2, "L2"),
        Action(RetroPad.R2, "R2"),
        Action(RetroPad.L3, "L3"),
        Action(RetroPad.R3, "R3"),
        Action(RetroPad.START, "Start"),
        Action(RetroPad.SELECT, "Select"),
    )

    private val genesisActions: List<Action> = listOf(
        Action(RetroPad.B, "A"),
        Action(RetroPad.A, "B"),
        Action(RetroPad.R, "C"),
        Action(RetroPad.Y, "X"),
        Action(RetroPad.X, "Y"),
        Action(RetroPad.L, "Z"),
        Action(RetroPad.UP, "D-pad Up"),
        Action(RetroPad.DOWN, "D-pad Down"),
        Action(RetroPad.LEFT, "D-pad Left"),
        Action(RetroPad.RIGHT, "D-pad Right"),
        Action(RetroPad.START, "Start"),
        Action(RetroPad.SELECT, "Mode"),
    )

    private val playstationActions: List<Action> = listOf(
        Action(RetroPad.B, "Cross"),
        Action(RetroPad.A, "Circle"),
        Action(RetroPad.Y, "Square"),
        Action(RetroPad.X, "Triangle"),
        Action(RetroPad.L, "L1"),
        Action(RetroPad.R, "R1"),
        Action(RetroPad.L2, "L2"),
        Action(RetroPad.R2, "R2"),
        Action(RetroPad.L3, "L3"),
        Action(RetroPad.R3, "R3"),
        Action(RetroPad.UP, "D-pad Up"),
        Action(RetroPad.DOWN, "D-pad Down"),
        Action(RetroPad.LEFT, "D-pad Left"),
        Action(RetroPad.RIGHT, "D-pad Right"),
        Action(RetroPad.SELECT, "Select"),
        Action(RetroPad.START, "Start"),
    )

    private val baseDefaults: Map<Int, Int> = mapOf(
        RetroPad.A to KeyEvent.KEYCODE_BUTTON_B,
        RetroPad.B to KeyEvent.KEYCODE_BUTTON_A,
        RetroPad.X to KeyEvent.KEYCODE_BUTTON_Y,
        RetroPad.Y to KeyEvent.KEYCODE_BUTTON_X,
        RetroPad.UP to KeyEvent.KEYCODE_DPAD_UP,
        RetroPad.DOWN to KeyEvent.KEYCODE_DPAD_DOWN,
        RetroPad.LEFT to KeyEvent.KEYCODE_DPAD_LEFT,
        RetroPad.RIGHT to KeyEvent.KEYCODE_DPAD_RIGHT,
        RetroPad.L to KeyEvent.KEYCODE_BUTTON_L1,
        RetroPad.R to KeyEvent.KEYCODE_BUTTON_R1,
        RetroPad.L2 to KeyEvent.KEYCODE_BUTTON_L2,
        RetroPad.R2 to KeyEvent.KEYCODE_BUTTON_R2,
        RetroPad.L3 to KeyEvent.KEYCODE_BUTTON_THUMBL,
        RetroPad.R3 to KeyEvent.KEYCODE_BUTTON_THUMBR,
        RetroPad.START to KeyEvent.KEYCODE_BUTTON_START,
        RetroPad.SELECT to KeyEvent.KEYCODE_BUTTON_SELECT,
    )

    /**
     * BlastEm only reads a 3/6-button pad: it has no L2, R2 or stick clicks.
     * Leaving those actions unbound by default keeps the profile honest, while
     * the shoulder buttons still carry Genesis Z and C.
     */
    private val genesisDefaults: Map<Int, Int> = baseDefaults.filterKeys {
        it != RetroPad.L2 && it != RetroPad.R2 &&
            it != RetroPad.L3 && it != RetroPad.R3
    }

    fun isGenesis(coreId: String?): Boolean =
        coreId != null && coreId in setOf("blastem", "genesis_plus_gx", "picodrive")

    fun isPlayStation(coreId: String?): Boolean =
        coreId != null && coreId in setOf("pcsx_rearmed", "swanstation")

    /** Actions to show in a remap editor, using the console's own button names. */
    fun actionsFor(coreId: String?): List<Action> = when {
        isGenesis(coreId) -> genesisActions
        isPlayStation(coreId) -> playstationActions
        else -> actions
    }

    fun label(action: Int): String =
        actions.firstOrNull { it.id == action }?.label ?: "Action $action"

    fun actionLabel(coreId: String?, action: Int): String =
        actionsFor(coreId).firstOrNull { it.id == action }?.label ?: label(action)

    private fun defaultsFor(coreId: String?): Map<Int, Int> =
        if (isGenesis(coreId)) genesisDefaults else baseDefaults

    /**
     * Physical key code -> RetroPad action for one core. Saved overrides win
     * over defaults, and a physical key only ever drives one action.
     */
    fun load(context: Context, coreId: String): MutableMap<Int, Int> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val overrides = mutableMapOf<Int, Int>()
        val unbound = mutableSetOf<Int>()
        actions.forEach { action ->
            val saved = prefs.getInt(key(coreId, action.id), -1)
            when {
                saved == UNBOUND -> unbound += action.id
                saved > 0 -> overrides[action.id] = saved
            }
        }
        val map = mutableMapOf<Int, Int>()
        overrides.forEach { (action, physical) ->
            map[physical] = action
        }
        val defaults = defaultsFor(coreId)
        actions.forEach { action ->
            if (unbound.contains(action.id) || overrides.containsKey(action.id)) return@forEach
            val physical = defaults[action.id] ?: return@forEach
            if (map.containsKey(physical)) return@forEach
            map[physical] = action.id
        }
        return map
    }

    fun save(context: Context, coreId: String, mapping: Map<Int, Int>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        actions.forEach { action ->
            val physical = mapping.entries.firstOrNull { it.value == action.id }?.key
            if (physical != null) {
                editor.putInt(key(coreId, action.id), physical)
            } else {
                editor.putInt(key(coreId, action.id), UNBOUND)
            }
        }
        editor.apply()
    }

    fun reset(context: Context, coreId: String): MutableMap<Int, Int> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        actions.forEach { action -> editor.remove(key(coreId, action.id)) }
        editor.apply()
        return load(context, coreId)
    }

    fun boundKey(mapping: Map<Int, Int>, action: Int): Int? =
        mapping.entries.firstOrNull { it.value == action }?.key

    /** Last core the Quick Access editor showed, so it reopens in the same place. */
    fun lastCore(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(LAST_CORE, null)

    fun rememberCore(context: Context, coreId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(LAST_CORE, coreId)
            .apply()
    }

    /**
     * Left-stick threshold before it acts as a D-pad direction in Astra's
     * embedded player. The right stick stays fully analog.
     */
    fun stickDeadzone(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(STICK_DEADZONE, DEFAULT_STICK_DEADZONE)
            .coerceIn(0.2f, 0.7f)

    fun setStickDeadzone(context: Context, value: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(STICK_DEADZONE, value.coerceIn(0.2f, 0.7f))
            .apply()
    }

    /** Next stop after [current], wrapping to the lowest once past the highest. */
    fun nextStickDeadzone(current: Float): Float =
        STICK_DEADZONE_STEPS.firstOrNull { it > current + 0.001f }
            ?: STICK_DEADZONE_STEPS.first()

    /**
     * Keys a remap editor may capture. The guide button is reserved for Quick
     * Access, Back cancels capture, and ordinary keyboard keys are allowed so
     * the same editor works on a handheld or with a keyboard attached.
     */
    fun isBindableKey(keyCode: Int): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BUTTON_MODE) return false
        if (KeyEvent.isGamepadButton(keyCode)) return true
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_TAB,
            -> true
            else -> false
        }
    }

    fun keyLabel(keyCode: Int): String = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> "Button A"
        KeyEvent.KEYCODE_BUTTON_B -> "Button B"
        KeyEvent.KEYCODE_BUTTON_C -> "Button C"
        KeyEvent.KEYCODE_BUTTON_X -> "Button X"
        KeyEvent.KEYCODE_BUTTON_Y -> "Button Y"
        KeyEvent.KEYCODE_BUTTON_Z -> "Button Z"
        KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
        KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
        KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
        KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
        KeyEvent.KEYCODE_BUTTON_THUMBL -> "Left stick click"
        KeyEvent.KEYCODE_BUTTON_THUMBR -> "Right stick click"
        KeyEvent.KEYCODE_BUTTON_START -> "Start"
        KeyEvent.KEYCODE_BUTTON_SELECT -> "Select"
        KeyEvent.KEYCODE_DPAD_UP -> "D-pad Up"
        KeyEvent.KEYCODE_DPAD_DOWN -> "D-pad Down"
        KeyEvent.KEYCODE_DPAD_LEFT -> "D-pad Left"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "D-pad Right"
        KeyEvent.KEYCODE_DPAD_CENTER -> "D-pad Center"
        KeyEvent.KEYCODE_ENTER -> "Enter"
        KeyEvent.KEYCODE_NUMPAD_ENTER -> "Numpad Enter"
        KeyEvent.KEYCODE_SPACE -> "Space"
        KeyEvent.KEYCODE_TAB -> "Tab"
        else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
    }

    private fun key(coreId: String, action: Int): String {
        val safe = coreId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return "core_${safe}_$action"
    }
}
