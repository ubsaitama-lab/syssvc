// Kotlin | ConsoleActivity.kt | console: scrollable family rail + row toggles, bind editor via long-press
package dev.syssvc.host

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class ConsoleActivity : Activity() {
    private val families = arrayOf("aim", "recoil", "spread", "fire", "gravity", "camera",
                                   "health", "damage", "speed", "weapon", "vehicle", "bones")
    private val state by lazy { BindStore(this) }
    private val channel = Channel

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val bg = Color.parseColor("#141020")
        val rail = Color.parseColor("#1f1830")
        val fg = Color.parseColor("#E8E4F5")
        val accent = Color.parseColor("#8b6cff")
        val dim = Color.parseColor("#6f6885")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        // family rail — 12 entries, so it has to scroll sideways
        val bar = HorizontalScrollView(this)
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (f in families) {
            strip.addView(Button(this).apply {
                text = f.uppercase()
                textSize = 10f
                setBackgroundColor(rail)
                setTextColor(fg)
                setPadding(28, 8, 28, 8)
                setOnClickListener { render(root, f) }
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(2, 6, 2, 6) })
        }
        bar.addView(strip)
        root.addView(bar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        setContentView(root)
        render(root, families[0])
    }

    private fun render(root: LinearLayout, fam: String) {
        while (root.childCount > 1) root.removeViewAt(1)
        val bg = Color.parseColor("#141020")
        val fg = Color.parseColor("#E8E4F5")
        val dim = Color.parseColor("#6f6885")

        val rows = state.rowsFor(fam)
        if (rows.isEmpty()) {
            root.addView(TextView(this).apply {
                text = "no rows loaded for $fam"
                textSize = 13f
                setTextColor(dim)
                setPadding(48, 56, 48, 48)
            })
            return
        }

        root.addView(TextView(this).apply {
            text = "$fam  \u00B7  ${rows.size} rows"
            textSize = 11f
            setTextColor(dim)
            setPadding(40, 10, 40, 6)
        })

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        scroll.addView(col)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        for (row in rows) {
            col.addView(Switch(this).apply {
                text = row.field + "   " + row.offset
                textSize = 11f
                setTextColor(fg)
                setPadding(32, 6, 32, 6)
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
