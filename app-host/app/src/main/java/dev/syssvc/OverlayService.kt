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
import dev.syssvc.force.Bootstrap
import dev.syssvc.force.CompositeBackend
import dev.syssvc.force.ForceBackend
import dev.syssvc.force.ForceLink
import dev.syssvc.force.PrefsBridge
import dev.syssvc.force.TransportProbe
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

    private lateinit var wm: WindowManager
    var engine: KeymapEngine? = null
    /* One edit fans out to both transports: the module Messenger (unchanged) and
       the external engine socket. Neither can block the other. */
    private val link = ForceLink()
    private val probe: TransportProbe by lazy { TransportProbe(link) }
    private val forceBackend: ForceBackend by lazy { ForceBackend(link) }
    private val backend: CheatBackend by lazy { CompositeBackend(ModuleClient(this), forceBackend) }

    private var espWin: dev.syssvc.force.EspOverlay? = null
    private val espBuf = mutableListOf<dev.syssvc.force.EspOverlay.Box>()
    private var espThread: Thread? = null
    private var panel: OverlayComposeHost? = null
    private var ball: OverlayComposeHost? = null
    private var extra: OverlayComposeHost? = null
    private var tapLayer: TapLayer? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastPkg: String? = null

    /* streamer mode — layers are skipped in captures; on a ROM where the hidden call
       fails the windows are hidden for the duration instead (fallback path) */
    private var streamerOn = false
    private var recState = false
    private var audioCast = false
    private var capturing = false
    private var captureHidden = false
    private var shotHold = false
    private var peek = false
    private var calmTicks = 0
    private var recHooked = false
    private val shotShow = Runnable { shotHold = false; runCatching { refreshHidden() } }
    private val captureTick = object : Runnable {
        override fun run() {
            if (!streamerOn) return
            audioCast = runCatching { submixRecording() }.getOrDefault(false)
            capturing = recState || audioCast
            runCatching { syncCapture() }
            handler.postDelayed(this, 700)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        runCatching { startForegroundCompat() }
            .onFailure { android.util.Log.e("syssvc", "foreground start", it) }
        Prefs.ensure(this); ProfileStore.init(this); GestureStore.init(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        // One bootstrap per boot, then everything rides the socket.
        runCatching { Bootstrap.ensure(this, link) }
        runCatching { PrefsBridge.start(this, link); PrefsBridge.replay(this) }
        Bootstrap.watch(this, link, probe)
        startEspReader()

        try {
            val e = KeymapEngine(this, backend)
            engine = e
            e.onVisibility = { on -> if (on) runCatching { showPanel() } else runCatching { hidePanel() } }
            e.onStreamer = { g -> runCatching { applyStreamer(g) } }
            e.onOpen = { what -> runCatching { if (what == "profiles") showProfiles() else showRecorder() } }
            e.onProfile = { p -> runCatching { backend.attach(p.id) } }

            val pkg = GameWatcher.isGameRunning(this)
            e.useProfile(ProfileStore.forPackage(pkg))
            runCatching { backend.attach(pkg) }
            if (Prefs.tapLayer) attachTapLayer()
            runCatching { applyStreamer(e.isOn("misc.streamer")) }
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

    /**
     * Streamer mode keeps the windows ordinary (FLAG_SECURE painted a black box) and
     * marks each layer SKIP_SCREENSHOT instead, which drops it out of every capture.
     */
    private fun sec(p: WindowManager.LayoutParams): WindowManager.LayoutParams = p

    fun showPanel() {
        try {
            hideBall()
            val open = panel
            if (open != null) {
                if (streamerOn && capturing) peek = true
                if (open.visibility != View.VISIBLE) runCatching { open.visibility = View.VISIBLE }
                return
            }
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
            if (streamerOn) CaptureSkip.set(host, true)
            panel = host
            panelParams = p
            lastPanelError = ""
            runCatching { java.io.File(filesDir, "panel.txt").delete() }
            if (streamerOn && capturing) peek = true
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
            if (streamerOn) CaptureSkip.set(host, true)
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
            if (streamerOn) CaptureSkip.set(host, true)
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

    /* --------------------------------------------------------- streamer */

    fun applyStreamer(on: Boolean) {
        streamerOn = on
        skipAll(on)
        if (on) {
            hookRecording()
            handler.removeCallbacks(captureTick)
            handler.post(captureTick)
        } else {
            handler.removeCallbacks(captureTick)
            handler.removeCallbacks(shotShow)
            shotHold = false; captureHidden = false; peek = false
            runCatching { vanish(false) }
        }
    }

    /** Put the skip flag on every live overlay window, or take it off again. */
    private fun skipAll(on: Boolean) {
        listOfNotNull(panel, ball, extra).forEach { v -> runCatching { CaptureSkip.set(v, on) } }
    }

    /**
     * When the system honours SKIP_SCREENSHOT the windows stay up and are simply
     * absent from the capture, so hiding is only the fallback path.
     */
    private fun refreshHidden() {
        if (CaptureSkip.supported) { runCatching { vanish(false) }; return }
        vanish(shotHold || captureHidden)
    }

    /** Hide every overlay window without tearing it down (fast, reversible). */
    private fun vanish(on: Boolean) {
        val vis = if (on) View.GONE else View.VISIBLE
        listOfNotNull(panel, ball, extra).forEach { if (it.visibility != vis) it.visibility = vis }
    }

    /** Hide while a capture runs, bring the menu back once it has really stopped. */
    private fun syncCapture() {
        if (!streamerOn) return
        if (capturing) {
            calmTicks = 0
            if (!captureHidden && !peek) {
                captureHidden = true
                runCatching { refreshHidden() }
            }
        } else if (captureHidden || peek) {
            if (++calmTicks >= 2) {
                captureHidden = false; peek = false; calmTicks = 0
                runCatching { refreshHidden() }
            }
        }
    }

    /** Any other app pulling the playback mix = a recorder or a screen share with sound. */
    private fun submixRecording(): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val am = getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager ?: return false
        val cfgs = am.activeRecordingConfigurations ?: return false
        // getClientUid() is hidden on some SDKs; this app never records audio itself,
        // so any active REMOTE_SUBMIX capture belongs to another app.
        return cfgs.any { c -> c.clientAudioSource == 8 /* REMOTE_SUBMIX */ }
    }

    /**
     * Android 15+: WindowManager reports when this app is visible in a screen
     * recording (recorder apps, Discord/WhatsApp/Messenger screen share).
     * Needs DETECT_SCREEN_RECORDING in the manifest. Reflection: API 35+.
     */
    private fun hookRecording() {
        if (recHooked || Build.VERSION.SDK_INT < 35) return
        runCatching {
            val consumerCls = Class.forName("java.util.function.Consumer")
            val m = WindowManager::class.java.getMethod(
                "addScreenRecordingCallback", java.util.concurrent.Executor::class.java, consumerCls)
            val c = java.util.function.Consumer<Int> { n -> handler.post { onRecording((n ?: 0) > 0) } }
            val first = m.invoke(wm, java.util.concurrent.Executor { r -> handler.post(r) }, c)
            recHooked = true
            onRecording(((first as? Int) ?: 0) > 0)
        }.onFailure { android.util.Log.w("syssvc", "rec hook: " + it.message) }
    }

    private fun onRecording(on: Boolean) {
        recState = on
        capturing = recState || audioCast
        if (!streamerOn) return
        runCatching { syncCapture() }
    }

    /** Screenshot combo (power + vol-down): hide the overlay for a beat so the shot is clean. */
    fun hideForShot() {
        if (!streamerOn || CaptureSkip.supported) return
        handler.post {
            handler.removeCallbacks(shotShow)
            shotHold = true
            runCatching { refreshHidden() }
            handler.postDelayed(shotShow, 1100)
        }
    }

    /* ---- external engine: ESP reader + layer ---------------------------- */
    private fun startEspReader() {
        espThread = Thread {
            while (true) {
                val line = link.readLine()
                if (line == null) { Thread.sleep(120); continue }
                if (line.startsWith("E ") || line.startsWith("B ")) {
                    val view = espWin ?: continue
                    handler.post {
                        runCatching { view.consume(line, espBuf, 30) }
                        if (forceBackend.espOn) showEsp() else hideEsp()
                    }
                }
            }
        }.apply { isDaemon = true; start() }
    }

    private fun showEsp() {
        if (espWin != null) return
        if (!runCatching { android.provider.Settings.canDrawOverlays(this) }.getOrDefault(false)) return
        val v = dev.syssvc.force.EspOverlay(this)
        val p = sec(lp(-1, -1, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS))
        p.gravity = android.view.Gravity.TOP or android.view.Gravity.START
        p.x = 0; p.y = 0
        runCatching { wm.addView(v, p) }
        espWin = v
        val dm = resources.displayMetrics
        link.send("SCR ${dm.widthPixels} ${dm.heightPixels}")
        if (streamerOn) CaptureSkip.set(v, true)
    }

    private fun hideEsp() {
        val v = espWin ?: return
        runCatching { wm.removeView(v) }
        espWin = null; espBuf.clear()
    }

    override fun toggle(id: String) = engine?.toggle(id) ?: Unit
    override fun setValue(id: String, v: Int) = engine?.setValue(id, v) ?: Unit
    override fun run(spec: ModuleSpec) = engine?.run(spec) ?: Unit
    override fun toast(msg: String) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        hidePanel(); hideBall(); closeExtra(); hideEsp()
        runCatching { PrefsBridge.stop(this); Bootstrap.stop(link) }
        tapLayer?.let { runCatching { wm.removeView(it) } }
        backend.release(); instance = null
        super.onDestroy()
    }
}
