package com.example.data.util

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class ConnectedGamepadInfo(
    val deviceId: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val isExternal: Boolean
)

object GamepadDetector {

    fun listConnectedGamepads(context: Context): List<ConnectedGamepadInfo> {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
            ?: return emptyList()
        return inputManager.inputDeviceIds.toList().mapNotNull { id ->
            val device = inputManager.getInputDevice(id) ?: return@mapNotNull null
            val sources = device.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (!isGamepad) return@mapNotNull null
            val isExternal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                device.isExternal
            } else {
                true
            }
            ConnectedGamepadInfo(
                deviceId = device.id,
                name = device.name ?: "Arcade Controller #$id",
                vendorId = device.vendorId,
                productId = device.productId,
                isExternal = isExternal
            )
        }
    }

    fun observeGamepads(context: Context): Flow<List<ConnectedGamepadInfo>> = callbackFlow {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        trySend(listConnectedGamepads(context))

        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                trySend(listConnectedGamepads(context))
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                trySend(listConnectedGamepads(context))
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                trySend(listConnectedGamepads(context))
            }
        }

        inputManager?.registerInputDeviceListener(listener, null)
        awaitClose { inputManager?.unregisterInputDeviceListener(listener) }
    }
}
