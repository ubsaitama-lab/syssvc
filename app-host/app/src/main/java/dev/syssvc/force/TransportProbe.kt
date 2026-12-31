package dev.syssvc.force

import android.util.Log

/**
 * Tier ladder reporter. The daemon does the actual probing (it is the only
 * side that can call process_vm_readv); this class asks it once, keeps the
 * answer, and hands the console a card that names every door and its errno.
 *
 * Nothing here retries on a timer — Bootstrap's watchdog owns re-probing, so a
 * dead tier is reported, not hammered.
 */
class TransportProbe(private val link: ForceLink) {

    data class Result(
        val best: Int,
        val pid: Int,
        val base: Long,
        val errors: List<Int>
    ) {
        val ok: Boolean get() = best >= 0 && pid > 0
        fun line(i: Int): String = CheatCatalog.explain(i, errors.getOrElse(i) { -1 })
    }

    @Volatile
    var last: Result? = null
        private set

    fun probe(): Result {
        val out = link.request("PROBE")
        val r = if (out == null) Result(-1, -1, 0L, List(4) { 5 }) else parse(out)
        last = r
        Log.i(TAG, "probe best=${r.best} pid=${r.pid} base=0x${r.base.toString(16)} errors=${r.errors}")
        return r
    }

    /** Line shape: "0:0:ok 1:13:Permission denied … tier=3 pid=812 base=7a1c000" */
    private fun parse(out: String): Result {
        val errs = MutableList(4) { 5 }
        var best = -1
        var pid = -1
        var base = 0L
        out.lineSequence().forEach { ln ->
            ln.trim().split(" ").forEach { tok ->
                when {
                    tok.startsWith("tier=") -> best = tok.removePrefix("tier=").toIntOrNull() ?: -1
                    tok.startsWith("pid=") -> pid = tok.removePrefix("pid=").toIntOrNull() ?: -1
                    tok.startsWith("base=") ->
                        base = tok.removePrefix("base=").removePrefix("0x").toLongOrNull(16) ?: 0L
                    else -> {
                        val c = tok.split(":")
                        if (c.size >= 2) c[0].toIntOrNull()?.let { t ->
                            if (t in 0..3) errs[t] = c[1].toIntOrNull() ?: 5
                        }
                    }
                }
            }
        }
        return Result(best, pid, base, errs)
    }

    /** Which memory door is live, as the console chip shows it. */
    fun tierLabel(): String {
        val r = last ?: return "UNPROBED"
        if (!r.ok) return "NO TIER"
        return "T${r.best} ${CheatCatalog.tierName(r.best).uppercase()}"
    }

    companion object { const val TAG = "syssvc-probe" }
}
