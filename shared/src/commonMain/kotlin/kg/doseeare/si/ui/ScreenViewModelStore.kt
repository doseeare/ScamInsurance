package kg.doseeare.si.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import cafe.adriel.voyager.core.lifecycle.ScreenDisposable
import cafe.adriel.voyager.core.lifecycle.ScreenLifecycleStore
import cafe.adriel.voyager.core.screen.Screen

/** Voyager retains this owner while covered and clears it when the route is popped, on every target. */
internal class ScreenViewModelStore : ViewModelStoreOwner, ScreenDisposable {
    override val viewModelStore = ViewModelStore()
    override fun onDispose(screen: Screen) { viewModelStore.clear() }
}

@Composable
internal fun Screen.rememberViewModelStore(): ViewModelStoreOwner = remember(key) {
    ScreenLifecycleStore.get<ScreenViewModelStore>(this) { ScreenViewModelStore() }
}
