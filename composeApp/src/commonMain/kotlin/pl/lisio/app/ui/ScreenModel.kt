package pl.lisio.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted

/**
 * The ViewModel of the screen on top. [make] runs once: the model stays while the screen is on the stack, also under another one, and is
 * cleared when the screen leaves it. [key] tells apart screens of the same kind, e.g. two words.
 */
@Composable
inline fun <reified VM : ViewModel> Navigator.model(key: String = "", noinline make: () -> VM): VM = remember(models, key) {
    modelNow(key, make)
}

/** Like [model], outside of a screen: for a task that begins before it is drawn. */
inline fun <reified VM : ViewModel> Navigator.modelNow(key: String = "", noinline make: () -> VM): VM =
    ViewModelProvider.create(models, viewModelFactory { initializer { make() } })["${VM::class.simpleName}/$key", VM::class]

/** The state is computed only while somebody looks at it; the few seconds cover a window that is built anew. */
internal val WhileShown = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000)
