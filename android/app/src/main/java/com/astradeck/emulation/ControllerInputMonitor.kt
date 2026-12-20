package com.astradeck.emulation

import android.content.Context
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Latest hardware input Android reported to Astra while the shell is in front.
 *
 * The Controller Lab reads this state to show which physical keys and analog
 * axes are live. Nothing here is simulated: every value comes from a real
 * [KeyEvent] or joystick [MotionEvent] forwarded by [com.astradeck.MainActivity].
 */
data class ControllerInputState(
    val deviceName: String? = null,
    /** Physical key codes currently held down. */
    val heldKeys: Set<Int> = emptySet(),
    /** Most recent physical key code seen, kept after release for readback. */
    val lastKeyCode: Int? = null,
    val leftX: Float = 0f,
    val leftY: Float = 0f,
    val rightX: Float = 0f,
    val rightY: Float = 0f,
    val hatX: Float = 0f,
    val hatY: Float = 0f,
    val leftTrigger: Float = 0f,
    val rightTrigger: Float = 0f,
    /** True once at least one joystick motion event has arrived. */
    val hasMotion: Boolean = false,
    /** True when the pad exposes analog trigger axes. */
    val hasAnalogTriggers: Boolean = false,
    /** Bumped on key and motion events; makes activity observable. */
    val eventCount: Int = 0,
) {
    val hasActivity: Boolean
        get() = eventCount > 0

    /**
     * Left stick plus D-pad hat, merged the same way the embedded player merges
     * them before deciding whether a stick counts as a D-pad direction.
     */
    val effectiveLeftX: Float
        get() = if (abs(hatX) > abs(leftX)) hatX.coerceIn(-1f, 1f) else leftX.coerceIn(-1f, 1f)

    val effectiveLeftY: Float
        get() = if (abs(hatY) > abs(leftY)) hatY.coerceIn(-1f, 1f) else leftY.coerceIn(-1f, 1f)

    /** RetroPad direction actions the left stick or hat currently triggers. */
    fun stickDirections(deadzone: Float): Set<Int> = buildSet {
        if (effectiveLeftX < -deadzone) add(RetroPad.LEFT)
        if (effectiveLeftX > deadzone) add(RetroPad.RIGHT)
        if (effectiveLeftY < -deadzone) add(RetroPad.UP)
        if (effectiveLeftY > deadzone) add(RetroPad.DOWN)
    }
}

object ControllerInputMonitor {
    private val _state = MutableStateFlow(ControllerInputState())
    val state: StateFlow<ControllerInputState> = _state.asStateFlow()

    /** Physical keys that are keyboard modifiers or system keys the lab ignores. */
    private val ignoredKeys = setOf(
        KeyEvent.KEYCODE_SHIFT_LEFT,
        KeyEvent.KEYCODE_SHIFT_RIGHT,
        KeyEvent.KEYCODE_ALT_LEFT,
        KeyEvent.KEYCODE_ALT_RIGHT,
        KeyEvent.KEYCODE_CTRL_LEFT,
        KeyEvent.KEYCODE_CTRL_RIGHT,
        KeyEvent.KEYCODE_META_LEFT,
        KeyEvent.KEYCODE_META_RIGHT,
        KeyEvent.KEYCODE_CAPS_LOCK,
        KeyEvent.KEYCODE_NUM_LOCK,
        KeyEvent.KEYCODE_SCROLL_LOCK,
    )

    fun onKeyEvent(event: KeyEvent) {
        val keyCode = event.keyCode
        val deviceName = event.device?.name?.takeIf { it.isNotBlank() }
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (keyCode in ignoredKeys) return
                _state.update { current ->
                    current.copy(
                        deviceName = deviceName ?: current.deviceName,
                        heldKeys = current.heldKeys + keyCode,
                        lastKeyCode = keyCode,
                        eventCount = current.eventCount + 1,
                    )
                }
            }
            KeyEvent.ACTION_UP -> {
                if (keyCode in ignoredKeys) return
                _state.update { current ->
                    current.copy(heldKeys = current.heldKeys - keyCode)
                }
            }
        }
    }

    fun onMotionEvent(event: MotionEvent) {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) &&
            !event.isFromSource(InputDevice.SOURCE_GAMEPAD)
        ) {
            return
        }
        val device = event.device
        val deviceName = device?.name?.takeIf { it.isNotBlank() }
        val analogTriggers = _state.value.hasAnalogTriggers ||
            device?.getMotionRange(MotionEvent.AXIS_LTRIGGER) != null ||
            device?.getMotionRange(MotionEvent.AXIS_RTRIGGER) != null ||
            device?.getMotionRange(MotionEvent.AXIS_GAS) != null ||
            device?.getMotionRange(MotionEvent.AXIS_BRAKE) != null
        val leftTrigger = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE),
        ).coerceIn(0f, 1f)
        val rightTrigger = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS),
        ).coerceIn(0f, 1f)
        _state.update { current ->
            current.copy(
                deviceName = deviceName ?: current.deviceName,
                leftX = event.getAxisValue(MotionEvent.AXIS_X).coerceIn(-1f, 1f),
                leftY = event.getAxisValue(MotionEvent.AXIS_Y).coerceIn(-1f, 1f),
                rightX = event.getAxisValue(MotionEvent.AXIS_RX).coerceIn(-1f, 1f),
                rightY = event.getAxisValue(MotionEvent.AXIS_RY).coerceIn(-1f, 1f),
                hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X).coerceIn(-1f, 1f),
                hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y).coerceIn(-1f, 1f),
                leftTrigger = leftTrigger,
                rightTrigger = rightTrigger,
                hasMotion = true,
                hasAnalogTriggers = analogTriggers,
                eventCount = current.eventCount + 1,
            )
        }
    }

    /**
     * Drops held buttons and stick positions, e.g. when the shell leaves the
     * foreground or the lab opens, so a key released elsewhere never sticks.
     * Keeps the pad name and last-key readback.
     */
    fun releaseTransient() {
        _state.update { current ->
            current.copy(
                heldKeys = emptySet(),
                leftX = 0f,
                leftY = 0f,
                rightX = 0f,
                rightY = 0f,
                hatX = 0f,
                hatY = 0f,
                leftTrigger = 0f,
                rightTrigger = 0f,
                hasMotion = false,
            )
        }
    }

    /** Clears the readout completely, keeping only the pad name for context. */
    fun clearReadout() {
        _state.update { current ->
            ControllerInputState(deviceName = current.deviceName)
        }
    }

    /**
     * Pads Android currently reports with gamepad or joystick capability.
     * Built-in handheld controls and Bluetooth pads both appear here once the
     * system has them, so the lab never has to guess a controller model.
     */
    fun connectedPadNames(context: Context): List<String> {
        val ids = InputDevice.getDeviceIds()
        val names = ArrayList<String>()
        ids.forEach { id ->
            val device = InputDevice.getDevice(id) ?: return@forEach
            val sources = device.sources
            val pad = sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
                sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
            if (!pad) return@forEach
            val name = device.name?.takeIf { it.isNotBlank() } ?: return@forEach
            if (name !in names) names += name
        }
        return names
    }
}
