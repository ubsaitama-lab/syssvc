package dev.syssvc.force

import android.util.Log

/**
 * The packet side of the rows the server decides.
 *
 * A handful of rows cannot be granted by a local write alone: health, damage,
 * vehicle nuke and the six ban actions are computed or validated on the server,
 * so the local write only tells our own client what we think the value is. The
 * real lever is what gets *sent*. Each of those rows therefore also rides a
 * packet frame, composed from the RPC and DTO shapes in dump.cs, and is handed
 * over as a `SRV` line after the local `SET`.
 *
 * The RPC names below come from the dump's proto/tcp DTO classes; the opcode
 * range starts at 100 so the daemon can tell a carried row from a local one
 * without a second table.
 */
object ServerPath {

    private const val TAG = "syssvc-srv"

    /** Row code -> the reconstructed RPC entry point it is carried on. */
    private val CARRIER: Map<String, String> = mapOf(
        "pqud" to "Server_SetHealth",
        "rrid" to "Server_SetHealth",
        "ilhx" to "Server_SetDamageRate",
        "mupo" to "Server_VehicleNuke",
        "cqte" to "Server_Report",
        "ctvk" to "Server_KickPlayer",
        "tarr" to "Server_ForceSpec",
        "kbek" to "Server_QueryInfo",
        "wbcz" to "Server_Mute",
        "vjpf" to "Server_Report"
    )

    /** True when the row leaves the device as well as touching memory. */
    fun isServerRow(code: String): Boolean = CARRIER.containsKey(code)

    fun rpcFor(code: String): String? = CARRIER[code]

    /** Called on every push; emits the carried frame for server rows only. */
    fun carry(code: String, local: String) {
        val rpc = CARRIER[code] ?: return
        val n = local.substringAfterLast(' ')
        val link = runCatching { ForceLink.held }.getOrNull() ?: return
        link.send("SRV $code $n $rpc")
        Log.d(TAG, "carry $code on $rpc = $n")
    }

    val carrierCount: Int get() = CARRIER.size
}
