package dev.syssvc.module

/** A single cheat. Adding one = one entry in ModuleRegistry.modules. */
data class ModuleSpec(
    val id: String,
    val section: Section,
    val label: String,
    val kind: Kind,
    val default: Boolean = false,
    val min: Int = 0,
    val max: Int = 100,
    val def: Int = 0,
    val unit: String = "",
    val options: List<String> = emptyList(),
    val bindable: Boolean = true,
    val onFire: ((ModuleHost) -> Unit)? = null
) {
    enum class Kind { TOGGLE, SLIDER, CHOICE, ACTION }
}

enum class Section(val title: String) {
    AIM("AIM"), ESP("ESP"), FIGHT("FIGHT"), MOVE("MOVE"), WEAPON("WEAPON"),
    BAN("BAN"), LOOT("LOOT"), KEYMAPPING("KEYMAPPING"), MISC("MISC"),
    NET("NET"), VEHICLE("VEHICLE"), EXTRA("EXTRA")
}

/** Implemented by OverlayService so modules can talk back to the UI. */
interface ModuleHost {
    fun toggle(id: String)
    fun setValue(id: String, v: Int)
    fun run(spec: ModuleSpec)
    fun toast(msg: String)
}