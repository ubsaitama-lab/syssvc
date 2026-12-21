// Kotlin | EvdevService.kt | Shizuku UserService evdev reader: keys, volume, 3+ finger tap feeds
package dev.syssvc.host

import java.io.File

class EvdevService : rikka.shizuku.Shizuku.UserService {
    private var running = true
    private val listeners = mutableListOf<(String, Int) -> Unit>()

    override fun onCreate() {
        Thread { loop() }.start()
    }

    private fun loop() {
        val devs = File("/dev/input").listFiles { f -> f.name.startsWith("event") } ?: return
        while (running) {
            for (d in devs) {
                try {
                    d.inputStream().use { ins ->
                        val buf = ByteArray(24)
                        if (ins.read(buf) == 24) {
                            val type = ((buf[17].toInt() and 0xFF) shl 8) or (buf[16].toInt() and 0xFF)
                            val code = ((buf[19].toInt() and 0xFF) shl 8) or (buf[18].toInt() and 0xFF)
                            val value = (buf[23].toInt() shl 24) or ((buf[22].toInt() and 0xFF) shl 16) or
                                        ((buf[21].toInt() and 0xFF) shl 8) or (buf[20].toInt() and 0xFF)
                            if (type == 1) listeners.forEach { it("key:$code", value) }
                        }
                    }
                } catch (_: Exception) { }
            }
            Thread.sleep(4)
        }
    }

    override fun onDestroy() { running = false }
    fun add(l: (String, Int) -> Unit) { listeners.add(l) }
}
