package dev.syssvc.host

import android.app.ActivityManager
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Foreground check for the game only — the panel hides itself outside it. */
class GameWatcher(private val ctx: Context) {

    private val _inGame = MutableStateFlow(false)
    val inGame: StateFlow<Boolean> = _inGame

    fun poll() {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val top = am.runningAppProcesses?.firstOrNull { it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND }
        _inGame.value = top?.processName?.contains(TARGET) == true
    }

    companion object { const val TARGET = "com.dts.freefireth" }
}
