package dev.syssvc

import android.os.Build
import android.util.Log
import android.view.SurfaceControl
import android.view.View
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Streamer mode without the black box and without hiding the menu.
 *
 * FLAG_SECURE redacts by painting black over the window in every capture. The
 * layer flag SKIP_SCREENSHOT instead drops the layer out of the composition for
 * screenshots, screen recorders and mirroring (non-primary displays), so the
 * capture sees whatever is behind the window — the game — while the window keeps
 * full brightness on the phone itself.
 *
 * Reaches SurfaceControl.Transaction#setSkipCapture (Android 13+) or
 * #setSkipScreenshot (Android 12+) through HiddenApiBypass. API 31+ only.
 */
object CaptureSkip {

    /** True once the flag has been applied at least once on this device. */
    @Volatile
    var supported = false
        private set

    fun init() {
        if (Build.VERSION.SDK_INT < 31) return
        runCatching { HiddenApiBypass.addHiddenApiExemptions("L") }
            .onFailure { Log.w("syssvc", "hidden api exemption: " + it.message) }
    }

    /** Put the skip flag on (or take it off) the window this view lives in. */
    fun set(view: View, skip: Boolean) {
        if (Build.VERSION.SDK_INT < 31) return
        view.post {
            val ok = runCatching { apply(view, skip) }.getOrDefault(false)
            if (ok) supported = true else Log.w("syssvc", "skip capture failed")
        }
    }

    private fun apply(view: View, skip: Boolean): Boolean {
        val getVri = View::class.java.getDeclaredMethod("getViewRootImpl")
        getVri.isAccessible = true
        val vri = getVri.invoke(view) ?: return false
        val sc = vri.javaClass.getMethod("getSurfaceControl").invoke(vri) as? SurfaceControl ?: return false
        val txClass = Class.forName("android.view.SurfaceControl\$Transaction")
        val tx = txClass.getDeclaredConstructor().newInstance()
        if (!flag(tx, txClass, sc, skip)) return false
        txClass.getMethod("apply").invoke(tx)
        return true
    }

    /** Call whichever of setSkipCapture / setSkipScreenshot this build actually has. */
    private fun flag(tx: Any, txClass: Class<*>, sc: SurfaceControl, skip: Boolean): Boolean {
        for (m in txClass.declaredMethods) {
            if (m.name != "setSkipCapture" && m.name != "setSkipScreenshot") continue
            val args = ArrayList<Any?>(2)
            var usable = true
            for (t in m.parameterTypes) {
                when {
                    SurfaceControl::class.java.isAssignableFrom(t) -> args.add(sc)
                    t == Boolean::class.javaPrimitiveType -> args.add(skip)
                    else -> usable = false
                }
            }
            if (!usable) continue
            m.isAccessible = true
            if (runCatching { m.invoke(tx, *args.toTypedArray()) }.isSuccess) return true
        }
        return false
    }
}
