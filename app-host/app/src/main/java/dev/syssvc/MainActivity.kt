package dev.syssvc

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import dev.syssvc.gesture.GestureStore
import dev.syssvc.profile.ProfileStore

class MainActivity : AppCompatActivity() {

    private var status: TextView? = null
    private var gate: LinearLayout? = null

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        runCatching {
            Prefs.ensure(this); ProfileStore.init(this); GestureStore.init(this)
        }.onFailure { Log.e("syssvc", "activity prefs", it) }
        try {
            setContentView(build())
        } catch (t: Throwable) {
            Log.e("syssvc", "activity build failed", t)
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            PermBroker.pulse(this)
            status?.text = PermBroker.summary(this)
        } catch (t: Throwable) {
            Log.e("syssvc", "resume failed", t)
        }
    }

    private fun build(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF08070C.toInt())
            setPadding(48, 96, 48, 48)
        }
        root.addView(MatrixRainView(this), LinearLayout.LayoutParams(-1, 160))

        root.addView(EditText(this).apply {
            hint = getString(R.string.search_hint)
            setTextColor(0xFFF2EEFF.toInt()); setHintTextColor(0xFF585070.toInt())
            setBackgroundColor(0xFF14111E.toInt()); setSingleLine()
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) {
                    try {
                        if (e.toString().trim() == "849206") {
                            gate?.visibility = View.VISIBLE
                            status?.let { if (it.text.isNullOrBlank()) it.text = "Unlocked" }
                        }
                    } catch (t: Throwable) {
                        Log.e("syssvc", "gate reveal", t)
                    }
                }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            })
        }, LinearLayout.LayoutParams(-1, -2))

        val g = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, 32, 0, 0)
            addView(Button(this@MainActivity).apply {
                text = getString(R.string.inject)
                setOnClickListener { act { activate() } }
            })
            addView(Button(this@MainActivity).apply {
                text = getString(R.string.overlay_perm)
                setOnClickListener { act { launch(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")) } }
            })
            addView(Button(this@MainActivity).apply {
                text = getString(R.string.a11y_perm)
                setOnClickListener { act { launch(Settings.ACTION_ACCESSIBILITY_SETTINGS, null) } }
            })
        }
        gate = g
        root.addView(g, LinearLayout.LayoutParams(-1, -2))

        val st = TextView(this).apply { setTextColor(0xFF8F88A3.toInt()); textSize = 12f; setPadding(0, 24, 0, 0) }
        status = st
        root.addView(st)
        return root
    }

    private fun act(block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            Log.e("syssvc", "action failed", t)
            status?.text = t.message ?: t.javaClass.simpleName
        }
    }

    private fun launch(action: String, data: Uri?) {
        val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (data != null) i.data = data
        startActivity(i)
    }

    private fun activate() {
        if (!Settings.canDrawOverlays(this)) {
            status?.text = "Grant 'Display over other apps' first."
            return
        }
        val pkg = GameWatcher.isGameRunning(this)
        if (pkg != null) GameWatcher.launch(this, pkg)
        startForegroundService(Intent(this, OverlayService::class.java))
        status?.text = if (pkg != null) "Started over $pkg" else "Game not running — panel ready"
        moveTaskToBack(true)
    }
}
