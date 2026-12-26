package dev.syssvc

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import dev.syssvc.gesture.GestureStore
import dev.syssvc.module.CheatBackend
import dev.syssvc.module.ModuleClient
import dev.syssvc.module.ModuleHost
import dev.syssvc.module.ModuleSpec
import dev.syssvc.profile.ProfileStore
import dev.syssvc.ui.*

class OverlayService : Service(), ModuleHost {

    companion object {
        var instance: OverlayService? = null
        const val CH = "overlay"
        const val ACTION_SHOW_PANEL = "dev.syssvc.action.SHOW_PANEL"
        const val ACTION_HIDE_PANEL = "dev.syssvc.action.HIDE_PANEL"
        @Volatile var lastPanelError: String = ""
    }

    private class ZoneWin(val view: TouchZoneView, val params: WindowManager.LayoutParams)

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
    private val zoneWin = ArrayList<ZoneWin>()

    /* streamer mode */
    private var streamerOn = false
    private var recording = false
    private var recHooked = false
    private val shotShow = Runnable { if (!recording) runCatching { vanish(false) } }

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
            e.onStreamer = { g -> runCatching { applyStreamer(g) } }
            e.onOpen = { what -> runCatching { if (what == "profiles") showProfiles() else showRecorder() } }
            e.onProfile = { p -> runCatching { backend.attach(p.id) } }
            e.onZones = { runCatching { rebuildZones() } }

            val pkg = GameWatcher.isGameRunning(this)
            e.useProfile(ProfileStore.forPackage(pkg))
            runCatching { backend.attach(pkg) }
            if (Prefs.tapLayer) attachTapLayer()
            runCatching { applyStreamer(e.isOn("misc.streamer")) }
            runCatching { rebuildZones() }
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
                    runCatching { rebuildZones() }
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
        if (intent?.action == ACTION_HIDE_PANEL) {
            handler.post { runCatching { hidePanel() } }
        } else {
            // Every start (INJECT MODULE, LAUNCH FREE FIRE, sticky restart) puts the menu up.
            handler.post { runCatching { showPanel() } }
        }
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

    /** Streamer mode: every overlay window is marked secure so captures cannot see it. */
    private fun sec(p: WindowManager.LayoutParams): WindowManager.LayoutParams {
        if (streamerOn) p.flags = p.flags or WindowManager.LayoutParams.FLAG_SECURE
        return p
    }

    fun showPanel() {
        try {
            hideBall()
            if (panel != null) return
            val e = engine ?: run {
                lastPanelError = "Engine not ready"
                toast("Engine not ready"); return
            }
            if (!runCatching { android.provider.Settings.canDrawOverlays(this) }.getOrDefault(false)) {
                lastPanelError = "Display over other apps is off"
                toast("Display over other apps is off"); return
            }
            val d = resources.displayMetrics.density
            val host = OverlayComposeHost(this)
            val accent = androidx.compose.ui.graphics.Color(accentColor())
            host.attach {
                dev.syssvc.ui.theme.SyssvcTheme(accent) {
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
            }
            val p = sec(lp((336 * d).toInt(), (448 * d).toInt(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL))
            p.x = 24; p.y = 160
            wm.addView(host, p)
            panel = host
            panelParams = p
            lastPanelError = ""
            runCatching { java.io.File(filesDir, "panel.txt").delete() }
            if (recording && streamerOn) host.visibility = View.GONE
            handler.postDelayed({ if (panel === host) runCatching { wm.updateViewLayout(host, p) } }, 120)
        } catch (t: Throwable) {
            android.util.Log.e("syssvc", "panel show failed", t)
            val m = (t.message ?: t.javaClass.simpleName)
            lastPanelError = t.javaClass.simpleName + ": " + m
            runCatching {
                java.io.File(filesDir, "panel.txt").writeText(t.javaClass.name + ": " + m)
            }
            toast("Panel: " + m.take(60))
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
        val p = sec(lp((48 * d).toInt(), (48 * d).toInt(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL))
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
        val p = sec(lp((resources.displayMetrics.widthPixels * .9f).toInt(), (420 * resources.displayMetrics.density).toInt(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL))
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
        addExtra(host, sec(lp(-1, -1,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)))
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
            wm.addView(t, sec(lp(-1, -1,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)))
            tapLayer = t
        } catch (e: Throwable) {
            android.util.Log.e("syssvc", "tap layer add failed", e)
        }
    }

    fun setTapLayer(on: Boolean) {
        if (on) attachTapLayer() else tapLayer?.let { runCatching { wm.removeView(it) } }.also { tapLayer = null }
    }

    /* ------------------------------------------------------ touch hotspots */

    /** Rebuild every hotspot window from the active profile. */
    fun rebuildZones() {
        clearZones()
        val e = engine ?: return
        val dm = resources.displayMetrics
        e.zones().forEachIndexed { i, z ->
            if (!z.enabled) return@forEachIndexed
            val v = TouchZoneView(this)
            v.fingers = z.fingers.coerceIn(1, 5)
            v.taps = z.taps.coerceIn(1, 5)
            v.caption = e.actionLabel(z.action)
            v.onFire = { runCatching { e.fireZone(i) } }

            val size = (z.size.coerceIn(56, 220) * dm.density).toInt()
            val p = sec(lp(size, size,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL))
            p.x = (z.x * dm.widthPixels).toInt().coerceIn(0, (dm.widthPixels - size).coerceAtLeast(0))
            p.y = (z.y * dm.heightPixels).toInt().coerceIn(0, (dm.heightPixels - size).coerceAtLeast(0))

            v.onDrag = { dx, dy ->
                p.x += dx.toInt(); p.y += dy.toInt()
                runCatching { wm.updateViewLayout(v, p) }
            }
            v.onDragEnd = {
                e.moveZone(i, p.x.toFloat() / dm.widthPixels, p.y.toFloat() / dm.heightPixels)
            }
            try {
                wm.addView(v, p)
                zoneWin.add(ZoneWin(v, p))
            } catch (t: Throwable) {
                android.util.Log.e("syssvc", "zone add failed", t)
            }
        }
    }

    private fun clearZones() {
        zoneWin.forEach { runCatching { wm.removeView(it.view) } }
        zoneWin.clear()
    }

    /* --------------------------------------------------------- streamer */

    fun applyStreamer(on: Boolean) {
        streamerOn = on
        if (on) hookRecording()
        else { recording = false; handler.removeCallbacks(shotShow) }
        refreshSecure()
        runCatching { vanish(on && recording) }
    }

    private fun refreshSecure() {
        listOfNotNull(panel, ball, extra).forEach { setSecure(it, streamerOn) }
        zoneWin.forEach { setSecure(it.view, streamerOn) }
    }

    private fun setSecure(v: View, on: Boolean) {
        val p = v.layoutParams as? WindowManager.LayoutParams ?: return
        val f = if (on) p.flags or WindowManager.LayoutParams.FLAG_SECURE
        else p.flags and WindowManager.LayoutParams.FLAG_SECURE.inv()
        if (p.flags != f) {
            p.flags = f
            runCatching { wm.updateViewLayout(v, p) }
        }
    }

    /** Hide every overlay window without tearing it down (fast, reversible). */
    private fun vanish(on: Boolean) {
        val vis = if (on) View.GONE else View.VISIBLE
        listOfNotNull(panel, ball, extra).forEach { if (it.visibility != vis) it.visibility = vis }
        zoneWin.forEach { if (it.view.visibility != vis) it.view.visibility = vis }
    }

    /**
     * Android 14+: WindowManager tells us when a screen recorder is running.
     * While one is, the overlay is fully hidden, so a recording shows pure game
     * instead of a black FLAG_SECURE box. Reflection: API 34 only.
     */
    private fun hookRecording() {
        if (recHooked || Build.VERSION.SDK_INT < 34) return
        runCatching {
            val consumerCls = Class.forName("java.util.function.Consumer")
            val m = WindowManager::class.java.getMethod(
                "addScreenRecordingCallback", java.util.concurrent.Executor::class.java, consumerCls)
            val c = java.util.function.Consumer<Int> { n -> handler.post { onRecording((n ?: 0) > 0) } }
            m.invoke(wm, java.util.concurrent.Executor { r -> handler.post(r) }, c)
            recHooked = true
        }.onFailure { android.util.Log.w("syssvc", "rec hook: " + it.message) }
    }

    private fun onRecording(on: Boolean) {
        recording = on
        if (!streamerOn) return
        runCatching { vanish(on) }
    }

    /** Screenshot combo (power + vol-down) seen: blank the overlay for a beat, then bring it back. */
    fun hideForShot() {
        if (!streamerOn) return
        handler.post {
            handler.removeCallbacks(shotShow)
            runCatching { vanish(true) }
            handler.postDelayed(shotShow, 1100)
        }
    }

    override fun toggle(id: String) = engine?.toggle(id) ?: Unit
    override fun setValue(id: String, v: Int) = engine?.setValue(id, v) ?: Unit
    override fun run(spec: ModuleSpec) = engine?.run(spec) ?: Unit
    override fun toast(msg: String) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        hidePanel(); hideBall(); closeExtra()
        clearZones()
        tapLayer?.let { runCatching { wm.removeView(it) } }
        backend.release(); instance = null
        super.onDestroy()
    }
}
