package dev.syssvc.force

import android.util.Log
import dev.syssvc.module.CheatBackend

/**
 * CheatBackend that puts frames on the daemon socket.
 *
 * Sits beside ModuleClient rather than replacing it: the module path still gets
 * its Messenger call, so the injected-side work stays usable, while the
external engine gets the same edit as a socket frame.
 */
class ForceBackend(private val link: ForceLink) : CheatBackend {

    @Volatile var espOn = false

    override fun attach(pkg: String?) {
        link.send("ATTACH" ?: "")
    }

    override fun onToggle(id: String, on: Boolean) {
        if (id == "icmy") espOn = on
        CommandMap.toggle(id, on)?.let { link.send(it ?: "") }
    }

    override fun onValue(id: String, value: Int) {
        if (id == "mupo") { link.send(CommandMap.value("mupo", value) ?: ""); return }
        CommandMap.value(id, value)?.let { link.send(it ?: "") }
    }

    override fun onChoice(id: String, option: String) {
        val base = CommandMap.action(id) ?: return
        link.send("$base $option" ?: "")
    }

    override fun onFire(id: String) {
        when (id) {
            "kszg" -> link.send(CommandMap.action("kszg") ?: "")
            "vnvh" -> link.send(CommandMap.action("vnvh") ?: "")
            else -> CommandMap.action(id)?.let { link.send(it ?: "") }
        }
        Log.d(TAG, "fire $id")
    }

    override fun release() {
        runCatching { link.send("DETACH" ?: "") }
    }

    companion object { const val TAG = "syssvc-force" }
}
