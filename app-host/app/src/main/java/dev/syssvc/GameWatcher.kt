package dev.syssvc

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent

object GameWatcher {
    val PACKAGES = listOf("com.dts.freefireth", "com.dts.freefiremax")

    fun isGameRunning(ctx: Context): String? {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        am.runningAppProcesses?.firstOrNull { it.processName in PACKAGES }?.let { return it.processName }

        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        return usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 60_000, end)
            ?.filter { it.packageName in PACKAGES }
            ?.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        ctx.startActivity(i)
        return true
    }
}