package dev.syssvc

import android.view.KeyEvent

/** KeyEvent keyCode -> the short name stored in a Trigger. */
object KeyCodes {

    private val ALIAS = mapOf(
        KeyEvent.KEYCODE_VOLUME_UP to "VOL+",
        KeyEvent.KEYCODE_VOLUME_DOWN to "VOL-",
        KeyEvent.KEYCODE_VOLUME_MUTE to "VOL_MUTE",
        KeyEvent.KEYCODE_POWER to "PWR",
        KeyEvent.KEYCODE_CAMERA to "CAM",
        KeyEvent.KEYCODE_HEADSETHOOK to "HOOK",
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "MEDIA_PP",
        KeyEvent.KEYCODE_MEDIA_NEXT to "MEDIA_NEXT",
        KeyEvent.KEYCODE_MEDIA_PREVIOUS to "MEDIA_PREV",
        KeyEvent.KEYCODE_APP_SWITCH to "RECENTS",
        KeyEvent.KEYCODE_BACK to "BACK",
        KeyEvent.KEYCODE_HOME to "HOME",
        KeyEvent.KEYCODE_MENU to "MENU",
        KeyEvent.KEYCODE_ENTER to "ENTER",
        KeyEvent.KEYCODE_DEL to "DEL",
        KeyEvent.KEYCODE_ESCAPE to "ESC",
        KeyEvent.KEYCODE_SPACE to "SPACE",
        KeyEvent.KEYCODE_TAB to "TAB",
        KeyEvent.KEYCODE_DPAD_UP to "UP",
        KeyEvent.KEYCODE_DPAD_DOWN to "DOWN",
        KeyEvent.KEYCODE_DPAD_LEFT to "LEFT",
        KeyEvent.KEYCODE_DPAD_RIGHT to "RIGHT",
        KeyEvent.KEYCODE_DPAD_CENTER to "OK"
    )

    fun name(code: Int): String {
        ALIAS[code]?.let { return it }
        val raw = runCatching { KeyEvent.keyCodeToString(code) }.getOrDefault("KEYCODE_$code")
        val s = if (raw.startsWith("KEYCODE_")) raw.substring(8) else raw
        return if (s.isEmpty()) "K$code" else s.take(18)
    }
}
