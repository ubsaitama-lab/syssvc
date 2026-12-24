package dev.syssvc

import kotlinx.coroutines.flow.MutableSharedFlow

/** TapLayer -> Compose bridge for the live counter. */
object TapBus {
    val events = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    fun emit(n: Int) { events.tryEmit(n) }
}