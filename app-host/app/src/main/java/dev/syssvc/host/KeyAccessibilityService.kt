package dev.syssvc.host

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent

class KeyAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onKeyEvent(e: KeyEvent): Boolean = KeymapEngine.handle(e)
    override fun onAccessibilityEvent(e: android.view.accessibility.AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        var instance: KeyAccessibilityService? = null
        fun alive() = instance != null
    }
}
