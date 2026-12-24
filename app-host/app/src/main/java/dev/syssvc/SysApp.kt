package dev.syssvc

import android.app.Application
import android.util.Log
import dev.syssvc.gesture.GestureStore
import dev.syssvc.profile.ProfileStore

/**
 * Runs before the first activity, service or receiver in this process, so the
 * prefs store exists no matter which entry point Android picks (cold start from
 * the launcher, a boot broadcast, or the accessibility service being bound from
 * Settings while the UI is not open).
 */
class SysApp : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            Prefs.ensure(this)
            ProfileStore.init(this)
            GestureStore.init(this)
        } catch (t: Throwable) {
            Log.e("syssvc", "bootstrap failed", t)
        }
    }
}
