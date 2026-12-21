// Kotlin | ConsoleActivity.kt | floating console: family rail + row toggles, bind editor via long-press
package dev.syssvc.host

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch

class ConsoleActivity : Activity() {
    private val families = arrayOf("aim", "recoil", "spread", "fire", "gravity", "camera",
                                   "health", "damage", "speed", "weapon", "vehicle", "bones")
    private val state = BindStore(this)
    private val channel = Channel

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#141020"))
        }
        val rail = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (f in families) {
            rail.addView(Button(this).apply {
                text = f.uppercase()
                textSize = 10f
                setBackgroundColor(Color.parseColor("#1f1830"))
                setTextColor(Color.parseColor("#E8E4F5"))
                setOnClickListener { render(root, f) }
            })
        }
        root.addView(rail)
        setContentView(root)
        render(root, families[0])
    }

    private fun render(root: LinearLayout, fam: String) {
        val rows = state.rowsFor(fam)
        while (root.childCount > 1) root.removeViewAt(1)
        for (row in rows) {
            root.addView(Switch(this).apply {
                text = row.field + "  " + row.offset
                textSize = 12f
                setTextColor(Color.parseColor("#E8E4F5"))
                isChecked = state.isOn(fam, row.field)
                setOnCheckedChangeListener { _, on ->
                    state.setOn(fam, row.field, on)
                    channel.sendToggle(fam, row.field, on)
                }
                setOnLongClickListener {
                    state.openBindSheet(this@ConsoleActivity, fam, row.field)
                    true
                }
            })
        }
    }
}
