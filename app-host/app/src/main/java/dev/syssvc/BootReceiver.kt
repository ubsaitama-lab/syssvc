package dev.syssvc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/** Keeps the overlay service warm across reboots and app updates. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent) {
        Prefs.init(ctx)
        if (!Prefs.autoAttach) return
        val i = Intent(ctx, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
    }
}