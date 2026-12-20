package com.astradeck.emulation

import java.nio.ByteBuffer

/**
 * Thin JNI surface over the in-process libretro host in
 * app/src/main/cpp/libretro_host.cpp.
 */
internal object NativeCore {
    init {
        System.loadLibrary("astradeck_core")
    }

    external fun create(systemDir: String, saveDir: String): Long
    external fun loadCore(handle: Long, corePath: String): String?
    external fun loadGame(handle: Long, romPath: String, savePath: String): String?
    external fun renderFrame(handle: Long, destination: ByteBuffer): Int
    external fun setInput(
        handle: Long,
        buttons: Int,
        axisX: Int,
        axisY: Int,
        axisRX: Int,
        axisRY: Int,
    )
    external fun setControllerPortDevice(handle: Long, device: Int)
    external fun setCoreVariable(handle: Long, key: String, value: String): Boolean
    external fun setPaused(handle: Long, paused: Boolean)
    external fun fps(handle: Long): Float
    external fun saveRam(handle: Long): Boolean
    external fun saveState(handle: Long, path: String): Boolean
    external fun loadState(handle: Long, path: String): Boolean
    external fun reset(handle: Long)
    external fun shutdownRequested(handle: Long): Boolean
    external fun destroy(handle: Long)
}
