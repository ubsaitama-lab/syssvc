// Kotlin | SettingsPanelActivity.kt | host panel face: fake HyperOS settings + 849206 gate
// gate fires on the TextWatcher, not on the Enter key: a plain EditText return only inserts a newline
package dev.syssvc.host

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class SettingsPanelActivity : Activity() {

    companion object { const val GATE = "849206" }

    private var fired = false
    private lateinit var search: EditText

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val bg = Color.parseColor("#141020")
        val fg = Color.parseColor("#E8E4F5")
        val dim = Color.parseColor("#6f6885")
        val line = Color.parseColor("#2a2340")
        val card = Color.parseColor("#1f1830")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        // header — reads like the top of the system Settings app
        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(48, 48, 48, 28)
            addView(ImageView(this@SettingsPanelActivity).apply {
                setImageResource(R.drawable.ic_gear)
            }, LinearLayout.LayoutParams(60, 60).apply { rightMargin = 26 })
            addView(TextView(this@SettingsPanelActivity).apply {
                text = "Settings"
                textSize = 22f
                setTextColor(fg)
            })
        })

        // search box
        search = EditText(this).apply {
            hint = "Search settings"
            setTextColor(fg)
            setHintTextColor(dim)
            textSize = 15f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_DONE
            setPadding(48, 30, 48, 30)
            background = GradientDrawable().apply {
                cornerRadius = 60f
                setColor(card)
                setStroke(2, line)
            }
        }
        root.addView(search, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(40, 0, 40, 28) })

        // decorative rows: the panel is a disguise, they only need to look right
        val rows = arrayOf("Network & internet", "Display", "Battery", "Storage",
                           "Accounts", "Apps", "About phone")
        for (r in rows) {
            root.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(48, 0, 48, 0)
                addView(TextView(this@SettingsPanelActivity).apply {
                    text = r
                    textSize = 16f
                    setTextColor(fg)
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 46, 0, 46)
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                addView(TextView(this@SettingsPanelActivity).apply {
                    text = "\u203A"
                    textSize = 22f
                    setTextColor(dim)
                })
            })
            root.addView(View(this).apply { setBackgroundColor(line) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 2))
        }

        setContentView(root)

        // THE GATE — as soon as the buffer equals the code, open, whether typed or pasted
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (s?.toString()?.trim() == GATE) open()
            }
        })

        // belt and braces for the IME done key
        search.setOnEditorActionListener { _, _, _ ->
            if (search.text.toString().trim() == GATE) { open(); true } else false
        }
    }

    override fun onResume() {
        super.onResume()
        fired = false
        search.setText("")
    }

    private fun open() {
        if (fired) return
        fired = true
        startActivity(Intent(this, ConsoleActivity::class.java))
    }
}
