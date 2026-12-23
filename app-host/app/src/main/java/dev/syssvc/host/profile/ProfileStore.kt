package dev.syssvc.host.profile

import android.content.Context

object ProfileStore {
    private fun f(ctx: Context) = java.io.File(ctx.filesDir, "profiles.txt")

    fun list(ctx: Context): List<Profile> =
        runCatching { f(ctx).readLines().mapNotNull { Profile.fromLine(it) } }.getOrDefault(emptyList())

    fun save(ctx: Context, p: Profile) {
        val all = list(ctx).filterNot { it.name == p.name } + p
        f(ctx).writeText(all.joinToString("\n") { it.toLine() })
    }

    fun delete(ctx: Context, name: String) {
        val all = list(ctx).filterNot { it.name == name }
        f(ctx).writeText(all.joinToString("\n") { it.toLine() })
    }

    fun export(ctx: Context): String = list(ctx).joinToString("\n") { it.toLine() }

    fun import(ctx: Context, text: String): Int {
        val add = text.lineSequence().mapNotNull { Profile.fromLine(it.trim()) }.toList()
        add.forEach { save(ctx, it) }
        return add.size
    }
}
