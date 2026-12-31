package dev.syssvc.module

/** Where real patching goes. NativeBackend is the JNI implementation. */
interface CheatBackend {
    fun attach(pkg: String?)
    fun onToggle(id: String, on: Boolean)
    fun onValue(id: String, value: Int)
    fun onChoice(id: String, option: String)
    fun onFire(id: String)
    fun release()
}

class NoopBackend : CheatBackend {
    override fun attach(pkg: String?) = Unit
    override fun onToggle(id: String, on: Boolean) = Unit
    override fun onValue(id: String, value: Int) = Unit
    override fun onChoice(id: String, option: String) = Unit
    override fun onFire(id: String) = Unit
    override fun release() = Unit
}