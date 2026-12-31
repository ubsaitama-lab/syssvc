package dev.syssvc.force

import dev.syssvc.module.CheatBackend

/** Fans one cheat call out to both transports: module Messenger and force socket. */
class CompositeBackend(private val a: CheatBackend, private val b: CheatBackend) : CheatBackend {
    override fun attach(pkg: String?) { a.attach(pkg); b.attach(pkg) }
    override fun onToggle(id: String, on: Boolean) { a.onToggle(id, on); b.onToggle(id, on) }
    override fun onValue(id: String, value: Int) { a.onValue(id, value); b.onValue(id, value) }
    override fun onChoice(id: String, option: String) { a.onChoice(id, option); b.onChoice(id, option) }
    override fun onFire(id: String) { a.onFire(id); b.onFire(id) }
    override fun release() { a.release(); b.release() }
}
