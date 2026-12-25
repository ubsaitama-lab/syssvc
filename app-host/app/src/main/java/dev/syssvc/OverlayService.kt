package dev.syssvc

import android.app.*
import android.content.pm.ServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import dev.syssvc.gesture.GestureStore
import dev.syssvc.module.CheatBackend
import dev.syssvc.module.ModuleHost
import dev.syssvc.module.ModuleSpec
import dev.syssvc.module.ModuleClient
import dev.syssvc.profile.ProfileStore
import dev.syssvc.ui.*

class OverlayService : Service(), ModuleHost {

    companion object {
        var instance: OverlayService? = null
        const val CH = "overlay"
    }

    private lateinit var wm: WindowManager
    var engine: KeymapEngine? = null
    private val backend: CheatBackend by lazy { ModuleClient(this) }
    private var panel: OverlayComposeHost? = null
    private var ball: OverlayComposeHost? = null
    private var extra: OverlayComposeHost? = null
    private var tapLayer: TapLayer? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastPkg: String? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        runCatching { startForegroundCompat() }
            .onFailure { android.util.Log.e("syssvc", "foreground start", it) }
        Prefs.ensure(this); ProfileStore.init(this); GestureStore.init(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        try {
            val e = KeymapEngine(this, backend)
            engine = e
            e.onVisibility = { on -> if (on) runCatching { showPanel() } else runCatching { hidePanel() } }
            e.onStreamer = { g -> runCatching { if (g) hidePanel(peek = true) else showPanel() } }
            e.onOpen = { what -> runCatching { if (what == "profiles") showProfiles() else showRecorder() } }
            e.onProfile = { p -> runCatching { backend.attach(p.id) } }

            val pkg = GameWatcher.isGameRunning(this)
            e.useProfile(ProfileStore.forPackage(pkg))
            runCatching { backend.attach(pkg) }
            if (Prefs.tapLayer) attachTapLayer()
            watchProfiles()
        } catch (t: Throwable) {
            android.util.Log.e("syssvc", "overlay start failed", t)
        }
    }

    private fun watchProfiles() {
        handler.post(object : Runnable {
            override fun run() {
                val pkg = GameWatcher.isGameRunning(this@OverlayService)
                if (pkg != lastPkg) {
                    lastPkg = pkg
                    val p = ProfileStore.forPackage(pkg)
                    engine?.useProfile(p)
                    backend.attach(pkg)
                    toast("PROFILE · ${p.label}")
                }
                handler.postDelayed(this, 1500)
            }
        })
    }

    private var fgsDone = false

    private fun buildNotification(): Notification? = runCatching {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(
            NotificationChannel(CH, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW))
        Notification.Builder(this, CH)
            .setContentTitle(getString(R.string.notif_title))
            .setSmallIcon(R.drawable.ic_ball).setOngoing(true).build()
    }.onFailure { android.util.Log.e("syssvc", "notification build failed", it) }.getOrNull()

    /**
     * Android 14+ wants the foreground type spelled out. If the typed call is
     * refused we retry untyped, and if that is refused too we stop ourselves —
     * leaving startForegroundService() without an answer is the crash.
     */
    private fun startForegroundCompat() {
        if (fgsDone) return
        val n = buildNotification()
        if (n == null) { runCatching { stopSelf() }; return }
        var ok = false
        if (Build.VERSION.SDK_INT >= 34) {
            ok = runCatching {
                startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            }.onFailure { android.util.Log.e("syssvc", "startForeground(specialUse) refused", it) }.isSuccess
        }
        if (!ok) {
            ok = runCatching { startForeground(1, n) }
                .onFailure { android.util.Log.e("syssvc", "startForeground refused", it) }.isSuccess
        }
        fgsDone = ok
        if (!ok) { runCatching { stopForeground(true) }; runCatching { stopSelf() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        runCatching { startForegroundCompat() }
            .onFailure { android.util.Log.e("syssvc", "onStartCommand foreground", it) }
        return START_STICKY
    }

    private fun accentColor(): Int = runCatching {
        android.graphics.Color.parseColor(engine?.profile?.accent ?: Prefs.accent)
    }.getOrDefault(0xFF9B7BFF.toInt())

    private fun lp(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h,
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE,
        flags, PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    fun showPanel() {
        try {
            hideBall()
            if (panel != null) return
            val e = engine ?: run { toast("Engine not ready"); return }
            if (!runCatching { android.provider.Settings.canDrawOverlays(this) }.getOrDefault(false)) {
                toast("Display over other apps is off"); return
            }
            val d = resources.displayMetrics.density
            val host = OverlayComposeHost(this)
            host.attach {
                try {
                    dev.syssvc.ui.theme.SyssvcTheme(androidx.compose.ui.graphics.Color(accentColor())) {
                        PanelScreen(
                            engine = e, profile = e.profile,
                            link = { (backend as? ModuleClient)?.isBound == true },
                            onGear = { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                            onHide = { e.fire("TOGGLE_OVERLAY") },
                            onStreamer = { e.fire("STREAMER") },
                            onBall = { hidePanel(); showBall() },
                            onDrag = { dx, dy -> movePanel(dx, dy) },
                            onListen = { }
                        )
                    }
                } catch (t: Throwable) {
                    android.util.Log.e("syssvc", "panel compose failed", t)
                    androidx.compose.material3.Text(
                        "Panel error", color = androidx.compose.ui.graphics.Color(0xFFF2F2F7)
                    )
                }
            }
            val p = lp((336 * d).toInt(), (448 * d).toInt(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
            p.x = 24; p.y = 160
            wm.addView(host, p)
            panel = host
            panelParams = p
            handler.postDelayed({ if (panel === host) runCatching { wm.updateViewLayout(host, p) } }, 120)
        } catch (t: Throwable) {
            android.util.Log.e("syssvc", "panel show failed", t)
            toast("Panel: " + (t.message ?: t.javaClass.simpleName).take(60))
        }
    }

    fun hidePanel(peek: Boolean = false) {
        try {
            panel?.let { it.destroy(); runCatching { wm.removeView(it) } }
        } catch (t: Throwable) {
            android.util.Log.e("syssvc", "panel remove failed", t)
        }
        panel = null
        if (peek) runCatching { showBall(0.18f) }
    }

    private fun movePanel(dx: Float, dy: Float) {
        val p = panelParams ?: return
        val v = panel ?: return
        p.x += dx.toInt(); p.y += dy.toInt()
        runCatching { wm.updateViewLayout(v, p) }
    }

    private fun showBall(alpha: Float = 1f) {
        if (ball != null) return
        val d = resources.displayMetrics.density
        val host = OverlayComposeHost(this)
        host.attach { dev.syssvc.ui.theme.SyssvcTheme { BallScreen(alpha) } }
        val p = lp((48 * d).toInt(), (48 * d).toInt(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
        p.x = 16; p.y = 420
        var dx = 0; var dy = 0; var moved = false
        host.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> { dx = p.x - ev.rawX.toInt(); dy = p.y - ev.rawY.toInt(); moved = false }
                MotionEvent.ACTION_MOVE -> {
                    moved = true
                    p.x = ev.rawX.toInt() + dx; p.y = ev.rawY.toInt() + dy
                    runCatching { wm.updateViewLayout(v, p) }
                }
                MotionEvent.ACTION_UP -> if (!moved) { hideBall(); showPanel() }
            }
            true
        }
        try {
            wm.addView(host, p); ball = host
        } catch (t: Throwable) {
            android.util.Log.e("syssvc", "ball add failed", t)
            runCatching { host.destroy() }
        }
    }

    private fun hideBall() { ball?.let { it.destroy(); runCatching { wm.removeView(it) } }; ball = null }

    private fun showProfiles() {
        extra?.let { it.destroy(); runCatching { wm.removeView(it) } }
        val host = OverlayComposeHost(this)
        host.attach { dev.syssvc.ui.theme.SyssvcTheme { ProfileIoSheet { closeExtra() } } }
        val p = lp((resources.displayMetrics.widthPixels * .9f).toInt(), (420 * resources.displayMetrics.density).toInt(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
        p.x = (resources.displayMetrics.widthPixels * .05f).toInt(); p.y = 140
        addExtra(host, p)
    }

    private fun showRecorder() {
        extra?.let { it.destroy(); runCatching { wm.removeView(it) } }
        val host = OverlayComposeHost(this)
        host.attach {
            dev.syssvc.ui.theme.SyssvcTheme {
                GestureRecorderScreen(onClose = { closeExtra() }, onPlay = { g ->
                    KeyAccessibilityService.instance?.play(g); closeExtra()
                })
            }
        }
        addExtra(host, lp(-1, -1,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL))
    }

    private fun addExtra(host: OverlayComposeHost, p: WindowManager.LayoutParams) {
        try {
            wm.addView(host, p); extra = host
        } catch (t: Throwable) {
            android.util.Log.e("syssvc", "sheet add failed", t)
            runCatching { host.destroy() }
        }
    }

    private fun closeExtra() {
        extra?.let { it.destroy(); runCatching { wm.removeView(it) } }
        extra = null
    }

    private fun attachTapLayer() {
        if (tapLayer != null) return
        val t = TapLayer(this).apply {
            passThrough = { Prefs.volumePassthrough }
            onTap = { n -> TapBus.emit(n); engine?.dispatch(Trigger.Kind.TAP, n.toString()) }
            replayTap = { x, y -> KeyAccessibilityService.instance?.tap(x, y) }
        }
        try {
            wm.addView(t, lp(-1, -1,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL))
            tapLayer = t
        } catch (e: Throwable) {
            android.util.Log.e("syssvc", "tap layer add failed", e)
        }
    }

    fun setTapLayer(on: Boolean) {
        if (on) attachTapLayer() else tapLayer?.let { runCatching { wm.removeView(it) } }.also { tapLayer = null }
    }

    override fun toggle(id: String) = engine?.toggle(id) ?: Unit
    override fun setValue(id: String, v: Int) = engine?.setValue(id, v) ?: Unit
    override fun run(spec: ModuleSpec) = engine?.run(spec) ?: Unit
    override fun toast(msg: String) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        hidePanel(); hideBall(); closeExtra()
        tapLayer?.let { runCatching { wm.removeView(it) } }
        backend.release(); instance = null
        super.onDestroy()
    }
}40
        addExtra(host, p)
    }

    private fun showRecorder() {
        extra?.let { it.destroy(); runCatching { wm.removeView(it) } }
        val host = OverlayComposeHost(this)
        host.attach {
            dev.syssvc.ui.theme.SyssvcTheme {
                GestureRecorderScreen(onClose = { closeExtra() }, onPlay = { g ->
                    KeyAccessibilityService.instance?.play(g); closeExtra()
                })
            }
        }
        addExtra(host, lp(-1, -1,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL))
    }

    private fun addExtra(host: OverlayComposeHost, p: WindowManager.LayoutParams) {
        try {
            wm.addView(host, p); extra = host
        } catch (t: Throwable) {
            android.util.Log.e("syssvc", "sheet add failed", t)
            runCatching { host.destroy() }
        }
    }

    private fun closeExtra() {
        extra?.let { it.destroy(); runCatching { wm.removeView(it) } }
        extra = null
    }

    private fun attachTapLayer() {
        if (tapLayer != null) return
        val t = TapLayer(this).apply {
            passThrough = { Prefs.volumePassthrough }
            onTap = { n -> TapBus.emit(n); engine?.dispatch(Trigger.Kind.TAP, n.toString()) }
            replayTap = { x, y -> KeyAccessibilityService.instance?.tap(x, y) }
        }
        try {
            wm.addView(t, lp(-1, -1,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL))
            tapLayer = t
        } catch (e: Throwable) {
            android.util.Log.e("syssvc", "tap layer add failed", e)
        }
    }

    fun setTapLayer(on: Boolean) {
        if (on) attachTapLayer() else tapLayer?.let { runCatching { wm.removeView(it) } }.also { tapLayer = null }
    }

    override fun toggle(id: String) = engine?.toggle(id) ?: Unit
    override fun setValue(id: String, v: Int) = engine?.setValue(id, v) ?: Unit
    override fun run(spec: ModuleSpec) = engine?.run(spec) ?: Unit
    override fun toast(msg: String) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        hidePanel(); hideBall(); closeExtra()
        tapLayer?.let { runCatching { wm.removeView(it) } }
        backend.release(); instance = null
        super.onDestroy()
    }
}
