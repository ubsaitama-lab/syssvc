package dev.syssvc.force

import android.content.Context

/** Thin alias so older call sites and PrefsBridge keep working. */
object Bootstrap {

    val TAG: String get() = ForceLink.TAG
    val PORT: Int get() = ForceLink.PORT
    val status: String get() = ForceLink.status
    val bound: Boolean get() = ForceLink.bound

    fun attach(context: Context?) = ForceLink.attach(context)
    fun start() = ForceLink.start()
    fun start(pkg: String) = ForceLink.start(pkg)
    fun start(context: Context?) = ForceLink.start(context)
    fun start(context: Context?, replay: Boolean) = ForceLink.start(context, replay)

    fun ensure() = ForceLink.ensure()
    fun ensure(context: Context?) = ForceLink.ensure(context)
    fun ensure(gamePid: Int) = ForceLink.ensure(gamePid)
    fun ensure(gamePid: Int, replay: Boolean) = ForceLink.ensure(gamePid, replay)

    fun stop() = ForceLink.stop()
    fun send(line: String): Boolean = ForceLink.send(line)
    fun alive(): Boolean = ForceLink.alive()
    fun pidOf(target: String): Int = ForceLink.pidOf(target)
}
