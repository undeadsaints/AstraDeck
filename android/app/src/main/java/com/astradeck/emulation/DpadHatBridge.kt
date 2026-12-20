package com.astradeck.emulation

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/**
 * Translates controllers that report their D-pad only as the analog hat axes
 * ([MotionEvent.AXIS_HAT_X]/[MotionEvent.AXIS_HAT_Y]) into the
 * [KeyEvent.KEYCODE_DPAD_*] key events the rest of Astra already listens for.
 *
 * Some pads, such as the Xbox Wireless Controller, send no `BTN_DPAD_*`
 * key events at all: a D-pad press is only an `AXIS_HAT_*` value changing
 * from 0 to ±1 on a generic motion event. Without this bridge those presses
 * never reach the Controller Lab readout, shell focus navigation, remap
 * capture, or the in-game pause menu.
 *
 * The bridge is stateful and lives on the UI thread, one instance per window.
 * Call [reset] whenever input moves to another window or overlay so a
 * direction held across the switch can never stay stuck. Pads that emit real
 * D-pad key events never change a hat axis, so they pass through untouched.
 */
class DpadHatBridge {
    /** One D-pad transition synthesized from a hat-axis change. */
    data class Press(val keyCode: Int, val down: Boolean)

    private var held: Set<Int> = emptySet()
    private val downTimes = HashMap<Int, Long>()

    /**
     * D-pad keys whose hat direction is currently past [HAT_THRESHOLD].
     * Hat X is −1 left / +1 right, hat Y is −1 up / +1 down.
     */
    fun presses(hatX: Float, hatY: Float): Set<Int> = buildSet {
        if (hatY <= -HAT_THRESHOLD) add(KeyEvent.KEYCODE_DPAD_UP)
        if (hatY >= HAT_THRESHOLD) add(KeyEvent.KEYCODE_DPAD_DOWN)
        if (hatX <= -HAT_THRESHOLD) add(KeyEvent.KEYCODE_DPAD_LEFT)
        if (hatX >= HAT_THRESHOLD) add(KeyEvent.KEYCODE_DPAD_RIGHT)
    }

    /** Dispatches synthetic D-pad keys for every direction change in [event]. */
    fun onMotionEvent(event: MotionEvent, dispatch: (KeyEvent) -> Unit) {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) &&
            !event.isFromSource(InputDevice.SOURCE_GAMEPAD)
        ) {
            return
        }
        val pressed = presses(
            event.getAxisValue(MotionEvent.AXIS_HAT_X),
            event.getAxisValue(MotionEvent.AXIS_HAT_Y),
        )
        if (pressed == held) return

        val time = event.eventTime
        val deviceId = event.deviceId
        val transitions = buildList {
            // Release directions that left the hat before pressing new ones.
            (held - pressed).forEach { add(Press(it, down = false)) }
            (pressed - held).forEach { add(Press(it, down = true)) }
        }
        held = pressed
        transitions.forEach { press ->
            val downTime = if (press.down) {
                downTimes[press.keyCode] = time
                time
            } else {
                downTimes.remove(press.keyCode) ?: time
            }
            dispatch(
                KeyEvent(
                    downTime,
                    time,
                    if (press.down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP,
                    press.keyCode,
                    0,
                    0,
                    deviceId,
                    0,
                    0,
                    InputDevice.SOURCE_DPAD,
                ),
            )
        }
    }

    /**
     * Drops held-direction state without dispatching key-ups. Used when the
     * window pauses or an overlay closes, where the session has already
     * released its own inputs and a release from the old window must not leak
     * into the new one.
     */
    fun reset() {
        held = emptySet()
        downTimes.clear()
    }

    private companion object {
        const val HAT_THRESHOLD = 0.5f
    }
}
