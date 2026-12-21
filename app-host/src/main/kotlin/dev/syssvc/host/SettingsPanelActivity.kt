// Kotlin | SettingsPanelActivity.kt | host panel face: fake HyperOS settings + 849206 gate
package dev.syssvc.host

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class SettingsPanelActivity : Activity() {

    companion object { const val GATE = "849206" }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#141020"))
        }
        val search = EditText(this).apply {
            hint = "Search settings"
            setTextColor(Color.parseColor("#E8E4F5"))
            setHintTextColor(Color.parseColor("#6f6885"))
        }
        root.addView(search)
        val rows = arrayOf("Network & internet", "Display", "Battery", "Storage",
                           "Accounts", "Apps", "About phone")
        for (r in rows) {
            root.addView(TextView(this).apply {
                text = r
                textSize = 16f
                setTextColor(Color.parseColor("#E8E4F5"))
                gravity = Gravity.CENTER_VERTICAL
                setPadding(48, 40, 48, 40)
            })
        }
        setContentView(root)
        search.setOnEditorActionListener { _, _, _ ->
            if (search.text.toString() == GATE)
                startActivity(android.content.Intent(this, ConsoleActivity::class.java))
            true
        }
    }
}
