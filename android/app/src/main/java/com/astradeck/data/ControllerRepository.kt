package com.astradeck.data

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Connected gamepads as Android reports them. The Odin 2 Portal's built-in
 * pad enumerates through the AYN USB vendor ID as an Xbox-layout gamepad, so
 * it can be identified even though its device name is generic.
 */
data class GamepadInfo(
    val id: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
) {
    val isOdinBuiltIn: Boolean
        get() = vendorId == ControllerRepository.AYN_VENDOR_ID ||
            name.contains("odin", ignoreCase = true)

    val displayName: String
        get() = if (isOdinBuiltIn) "Odin 2 Portal gamepad" else name.ifBlank { "Gamepad" }

    val hardwareId: String
        get() = String.format(Locale.US, "VID %04X · PID %04X", vendorId, productId)
}

class ControllerRepository(context: Context) {
    private val inputManager = context.getSystemService(InputManager::class.java)

    private val _gamepads = MutableStateFlow(scan())
    val gamepads: StateFlow<List<GamepadInfo>> = _gamepads.asStateFlow()

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) = refresh()
        override fun onInputDeviceChanged(deviceId: Int) = refresh()
    }

    init {
        inputManager?.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
    }

    fun refresh() {
        _gamepads.value = scan()
    }

    private fun scan(): List<GamepadInfo> {
        val manager = inputManager ?: return emptyList()
        return manager.inputDeviceIds
            .toList()
            .mapNotNull { id -> manager.getInputDevice(id) }
            .filter { device ->
                val sources = device.sources
                (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            }
            .map { device ->
                GamepadInfo(
                    id = device.id,
                    name = device.name.orEmpty(),
                    vendorId = device.vendorId,
                    productId = device.productId,
                )
            }
            .sortedBy { it.displayName.lowercase(Locale.US) }
    }

    companion object {
        /** AYN USB vendor ID used by the Odin 2 Portal built-in pad. */
        const val AYN_VENDOR_ID = 0x2020
    }
}
