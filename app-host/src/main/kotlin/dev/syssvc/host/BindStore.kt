// Kotlin | BindStore.kt | single-owner toggle state (synchronous commits) + bind sheet
package dev.syssvc.host

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast

class BindStore(ctx: Context) {
    private val prefs: SharedPreferences =
        ctx.getSharedPreferences("syssvc_state", Context.MODE_PRIVATE)

    data class Row(val field: String, val offset: String, val server: String)

    fun rowsFor(family: String): List<Row> {
        return prefs.getString("rows_$family", null)
            ?.split("\n")?.filter { it.isNotBlank() }
            ?.map {
                val p = it.split("|")
                Row(p.getOrElse(1) { "" }, p.getOrElse(2) { "0x0" }, p.getOrElse(3) { "local" })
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
