// Kotlin | BindStore.kt | single-owner toggle state + first-run manifest seeding + bind sheet
// rows come from assets/seed.txt exactly once; after that the prefs copy is the truth
package dev.syssvc.host

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast

class BindStore(ctx: Context) {
    private val prefs: SharedPreferences =
        ctx.getSharedPreferences("syssvc_state", Context.MODE_PRIVATE)

    data class Row(val field: String, val offset: String, val server: String)

    init {
        seed(ctx)
    }

    private fun seed(c: Context) {
        if (prefs.getBoolean("seeded_v1", false)) return
        val buckets = LinkedHashMap<String, StringBuilder>()
        try {
            c.assets.open("seed.txt").bufferedReader().useLines { lines ->
                for (raw in lines) {
                    val p = raw.split("|")
                    if (p.size < 4) continue
                    buckets.getOrPut(p[0]) { StringBuilder() }
                        .append(p[1]).append('|').append(p[2]).append('|').append(p[3]).append('\n')
                }
            }
        } catch (_: Throwable) {
        }
        if (buckets.isNotEmpty()) {
            val ed = prefs.edit()
            for ((fam, sb) in buckets) ed.putString("rows_$fam", sb.toString())
            ed.putBoolean("seeded_v1", true)
            ed.commit()
        }
    }

    fun rowsFor(family: String): List<Row> {
        return prefs.getString("rows_$family", null)
            ?.split("\n")?.filter { it.isNotBlank() }
            ?.map {
                val p = it.split("|")
                Row(p.getOrElse(0) { "" }, p.getOrElse(1) { "0x0" }, p.getOrElse(2) { "local" })
            } ?: emptyList()
    }

    fun isOn(fam: String, field: String) = prefs.getBoolean("$fam/$field", false)

    fun setOn(fam: String, field: String, on: Boolean) {
        // synchronous on purpose: the process may be killed between frames
        prefs.edit().putBoolean("$fam/$field", on).commit()
    }

    fun openBindSheet(activity: Activity, fam: String, field: String) {
        Toast.makeText(activity, "bind editor: $fam/$field", Toast.LENGTH_SHORT).show()
    }
}
