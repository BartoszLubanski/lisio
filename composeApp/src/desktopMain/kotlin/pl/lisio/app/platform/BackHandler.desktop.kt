package pl.lisio.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/** Back handlers of the visible screens; the window sends Esc to the most recent one. */
internal object DesktopBack {
    private val handlers = mutableListOf<() -> Unit>()

    fun register(handler: () -> Unit) {
        handlers += handler
    }
    fun unregister(handler: () -> Unit) {
        handlers -= handler
    }

    /** Returns true when a handler consumed the key. */
    fun dispatch(): Boolean = handlers.lastOrNull()?.let {
        it()
        true
    } ?: false
}

/** Desktop: Esc acts as the back button (see `main.kt`). */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit) {
    val current by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val handler = { current() }
        DesktopBack.register(handler)
        onDispose { DesktopBack.unregister(handler) }
    }
}
