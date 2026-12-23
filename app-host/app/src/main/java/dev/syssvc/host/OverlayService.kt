package dev.syssvc.host

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import dev.syssvc.host.module.NativeBackend
import dev.syssvc.host.theme.SyssvcTheme
import dev.syssvc.host.ui.BallScreen
import dev.syssvc.host.ui.GestureRecorderScreen
import dev.syssvc.host.ui.KeymapScreen
import dev.syssvc.host.ui.PanelScreen
import dev.syssvc.host.ui.ProfileIoSheet
import dev.syssvc.host.profile.Profile
import dev.syssvc.host.profile.ProfileStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private val backend = NativeBackend()
    private var host: OverlayComposeHost? = null
    private var ball: View? = null
    private var panel: View? = null
    private var tap: View? = null
    private var recorderFor: String? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var streamer = false
    private var exposed = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(1, notification())
        host = OverlayComposeHost(this)
        addBall()
        scope.launch { TapBus.events.collectLatest { } }
        scope.launch { while (isActive) { backend.connect(); delay(4000) } }
    }

    private fun params(big: Boolean) = WindowManager.LayoutParams(
        if (big) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
        if (big) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            (if (streamer) WindowManager.LayoutParams.FLAG_SECURE else 0),
        PixelFormat.TRANSLUCENT
    )

    private fun addBall() {
        val v = host!!.make(this) { SyssvcTheme { BallScreen(backend.attached) } }
        val p = params(false).apply { gravity = Gravity.TOP or Gravity.START; x = 40; y = 260 }
        var dx = 0; var dy = 0
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dx = p.x - e.rawX.toInt(); dy = p.y - e.rawY.toInt() }
                MotionEvent.ACTION_MOVE -> { p.x = e.rawX.toInt() + dx; p.y = e.rawY.toInt() + dy; wm.updateViewLayout(v, p) }
                MotionEvent.ACTION_UP -> { Prefs.ballX(p.x); Prefs.ballY(p.y) }
            }
            true
        }
        wm.addView(v, p)
        ball = v
    }

    private fun openPanel() {
        if (panel != null) { closePanel(); return }
        val v = host!!.make(this) {
            SyssvcTheme {
                var screen by remember { mutableStateOf(0) }
                val profiles by remember { mutableStateOf(ProfileStore.list(this@OverlayService)) }
                when (screen) {
                    0 -> Column {
                        dev.syssvc.host.ui.ProfileBar(profiles, { p ->
                            p.entries.forEach { (id, _) -> Prefs.setOn(id, true) }
                        }, { screen = 3 })
                        PanelScreen(
                            backend = backend, onBound = { m -> recorderFor = m.id; screen = 2 },
                            onKeymap = { screen = 1 }, onOpenConsole = { }, streamer = streamer,
                            onStreamer = { onOff(it) }
                        )
                    }
                    1 -> KeymapScreen({ screen = 2 }, { screen = 0 })
                    2 -> ComposableBody(recorderFor ?: "", { screen = 0 })
                    else -> ProfileIoSheet(
                        { name -> ProfileStore.save(this@OverlayService, Profile(name, Prefs.active().associateWith { 1 })) },
                        { text -> ProfileStore.import(this@OverlayService, text) },
                        { screen = 0 }
                    )
                }
            }
        }
        v.setBackgroundColor(android.graphics.Color.parseColor("#E6120F1B"))
        val p = params(true).apply { gravity = Gravity.CENTER }
        wm.addView(v, p)
        panel = v
        if (!exposed) { addTapLayer(); exposed = true }
    }

    @Composable
    private fun ComposableBody(id: String, done: () -> Unit) = GestureRecorderScreen(id, done)

    private fun closePanel() { panel?.let { wm.removeView(it) }; panel = null }

    /** Pass-through counter sheet: counts only, changes no density. */
    private fun addTapLayer() {
        val v = TapLayer(this)
        val p = params(true).apply {
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                (if (streamer) WindowManager.LayoutParams.FLAG_SECURE else 0)
        }
        wm.addView(v, p)
        tap = v
        // NOT_TOUCHABLE would block counting, so the sheet is only "not focusable":
        p.flags = p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        wm.updateViewLayout(v, p)
    }

    private fun onOff(on: Boolean) {
        streamer = on
        listOfNotNull(panel, tap, ball).forEach {
            val p = it.layoutParams as WindowManager.LayoutParams
            p.flags = if (on) p.flags or WindowManager.LayoutParams.FLAG_SECURE
                      else p.flags and WindowManager.LayoutParams.FLAG_SECURE.inv()
            wm.updateViewLayout(it, p)
        }
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            ACT_ON -> onOff(true)
            ACT_OFF -> onOff(false)
            ACT_PANEL -> openPanel()
        }
        return START_STICKY
    }

    private fun notification(): Notification {
        val ch = "syssvc"
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel(ch, "syssvc", NotificationManager.IMPORTANCE_LOW))
        return Notification.Builder(this, ch)
            .setContentTitle("syssvc")
            .setContentText("panel running")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        listOfNotNull(ball, panel, tap).forEach { runCatching { wm.removeView(it) } }
        host?.destroy()
        scope.cancel()
    }

    companion object {
        const val ACT_ON = "dev.syssvc.host.streamer.on"
        const val ACT_OFF = "dev.syssvc.host.streamer.off"
        const val ACT_PANEL = "dev.syssvc.host.panel"
    }
}
