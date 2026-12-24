package dev.syssvc.module

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import android.util.Log

/**
 * Host-side link to the force module. Binds the module's exported service
 * (dev.syssvc.ForceSvc — module pass 2 exposes it) and forwards every cheat
 * call over a Messenger. While unbound, calls fall back to NativeBackend so
 * nothing the host already did is lost.
 *
 * Wire protocol (module pass 2 must mirror these codes):
 *   MSG_ATTACH=1 (pkg), MSG_TOGGLE=2 (id,on), MSG_VALUE=3 (id,val),
 *   MSG_CHOICE=4 (id,opt), MSG_FIRE=5 (id), MSG_RELEASE=6
 */
class ModuleClient(ctx: Context) : CheatBackend {

    companion object {
        private const val TAG = "syssvc-modlink"
        const val MODULE_PKG = "dev.syssvc"
        const val MODULE_SVC = "dev.syssvc.ForceSvc"

        const val MSG_ATTACH = 1
        const val MSG_TOGGLE = 2
        const val MSG_VALUE = 3
        const val MSG_CHOICE = 4
        const val MSG_FIRE = 5
        const val MSG_RELEASE = 6
    }

    /* A service builds its fields inside its constructor, before attachBaseContext
       runs, so applicationContext is still null there. Keep the raw context and
       resolve the app context on demand instead. */
    private val ctxRef = ctx
    private val app: Context get() = ctxRef.applicationContext ?: ctxRef
    private val fallback: CheatBackend = NativeBackend()

    @Volatile
    var isBound = false
        private set

    private var remote: Messenger? = null

    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, b: IBinder?) {
            remote = Messenger(b); isBound = true
            Log.i(TAG, "module bound: $name")
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remote = null; isBound = false
            Log.w(TAG, "module disconnected — rebinding in 3s")
            rebindLater()
        }

        override fun onBindingDied(name: ComponentName?) {
            runCatching { app.unbindService(this) }
            onServiceDisconnected(name)
        }

        override fun onNullBinding(name: ComponentName?) = onServiceDisconnected(name)
    }

    private fun rebindLater() {
        Handler(app.mainLooper).postDelayed({ bind() }, 3_000)
    }

    private fun bind() {
        if (isBound) return
        val i = Intent().setComponent(ComponentName(MODULE_PKG, MODULE_SVC))
        runCatching { app.bindService(i, conn, Context.BIND_AUTO_CREATE) }
            .onSuccess { Log.i(TAG, "binding $MODULE_PKG/$MODULE_SVC") }
            .onFailure { e -> Log.w(TAG, "bind failed (module not installed?): ${e.message}") }
    }

    private fun send(what: Int, data: (Bundle) -> Unit = {}) {
        val r = remote ?: return
        runCatching {
            val m = Message.obtain(null, what)
            m.data = Bundle().also(data)
            r.send(m)
        }
    }

    override fun attach(pkg: String?) {
        bind()
        fallback.attach(pkg)
        send(MSG_ATTACH) { it.putString("pkg", pkg ?: "") }
    }

    override fun onToggle(id: String, on: Boolean) {
        fallback.onToggle(id, on)
        send(MSG_TOGGLE) { it.putString("id", id); it.putBoolean("on", on) }
    }

    override fun onValue(id: String, value: Int) {
        fallback.onValue(id, value)
        send(MSG_VALUE) { it.putString("id", id); it.putInt("val", value) }
    }

    override fun onChoice(id: String, option: String) {
        fallback.onChoice(id, option)
        send(MSG_CHOICE) { it.putString("id", id); it.putString("opt", option) }
    }

    override fun onFire(id: String) {
        fallback.onFire(id)
        send(MSG_FIRE) { it.putString("id", id) }
    }

    override fun release() {
        fallback.release()
        send(MSG_RELEASE)
        runCatching { app.unbindService(conn) }
        remote = null; isBound = false
    }
}