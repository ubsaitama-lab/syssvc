package dev.syssvc.host

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Where tap sequences and key codes land before Trigger decides anything. */
object TapBus {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events
    fun post(key: String) { _events.tryEmit(key) }
}
