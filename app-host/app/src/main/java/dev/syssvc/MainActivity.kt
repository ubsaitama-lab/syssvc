package dev.syssvc

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import dev.syssvc.gesture.GestureStore
import dev.syssvc.profile.ProfileStore

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Prefs.init(this); ProfileStore.init(this); GestureStore.init(this)
        setContentView(build())
    }

    override fun onResume() {
        super.onResume()
        PermBroker.pulse(this)
        if (::status.isInitialized) status.text = PermBroker.summary(this)
    }

    private fun build(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF04060A.toInt())
            setPadding(48, 96, 48, 48)
        }
        root.addView(MatrixRainView(this), LinearLayout.LayoutParams(-1, 180))
        root.addView(TextView(this).apply {
            text = "syssvc"; setTextColor(0xFFEAF7FF.toInt()); textSize = 26f
            setPadding(0, 32, 0, 24)
        })

        val search = EditText(this).apply {
            hint = getString(R.string.search_hint)
            setTextColor(0xFFDFF2FF.toInt()); setHintTextColor(0xFF54718C.toInt())
            setBackgroundColor(0xFF0A0F18.toInt()); setSingleLine()
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) {
                    if (e.toString().trim() == "849206") findViewById<LinearLayout>(9001).visibility = View.VISIBLE
                }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            })
        }
        root.addView(search, LinearLayout.LayoutParams(-1, -2))

        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            id = 9001
            visibility = View.GONE
            setPadding(0, 32, 0, 0)
            addView(Button(this@MainActivity).apply {
                text = getString(R.string.inject)
                setOnClickListener { activate() }
            })
            addView(Button(this@MainActivity).apply {
                text = getString(R.string.overlay_perm)
                setOnClickListener {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
            })
            addView(Button(this@MainActivity).apply {
                text = getString(R.string.a11y_perm)
                setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            })
        })

        status = TextView(this).apply { setTextColor(0xFF7FA8C8.toInt()); textSize = 12f; setPadding(0, 24, 0, 0) }
        root.addView(status)
        return root
    }

    private fun activate() {
        if (!Settings.canDrawOverlays(this)) { status.text = "Grant 'Draw over other apps' first."; return }
        val pkg = GameWatcher.isGameRunning(this)
        if (pkg != null) GameWatcher.launch(this, pkg)
        startForegroundService(Intent(this, OverlayService::class.java))
        status.text = if (pkg != null) "Hooked $pkg — overlay attached" else "Game not running — overlay attached"
        moveTaskToBack(true)
    }
}