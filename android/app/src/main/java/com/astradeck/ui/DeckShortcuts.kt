package com.astradeck.ui

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Activity-level shortcuts that must work even when no Compose node holds
 * focus. MainActivity forwards gamepad shoulder keys here, and the app shell
 * collects them to change destinations.
 */
object DeckShortcuts {
    private val _tabCycles = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    val tabCycles: SharedFlow<Int> = _tabCycles.asSharedFlow()

    fun cycleTabs(delta: Int) {
        _tabCycles.tryEmit(delta)
    }
}
