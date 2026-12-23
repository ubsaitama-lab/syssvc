package dev.syssvc.host

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Compose inside a WindowManager window needs owners the window has not got.
 * This fakes the three of them so composition survives outside an Activity.
 */
class OverlayComposeHost(ctx: Context) : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val life = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val saved = SavedStateRegistryController.create(this)

    init {
        saved.performRestore(null)
        life.currentState = Lifecycle.State.RESUMED
    }

    override val lifecycle: Lifecycle get() = life
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    fun make(ctx: Context, content: @Composable () -> Unit): ComposeView =
        ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(this@OverlayComposeHost)
            setViewTreeViewModelStoreOwner(this@OverlayComposeHost)
            setViewTreeSavedStateRegistryOwner(this@OverlayComposeHost)
            setContent(content)
        }

    fun destroy() {
        life.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }
}
