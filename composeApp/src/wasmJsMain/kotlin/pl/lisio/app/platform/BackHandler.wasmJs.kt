@file:OptIn(ExperimentalWasmJsInterop::class)

package pl.lisio.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Connects the back button of the browser, the back gesture of a phone and Esc with the visible screen.
 *
 * A page learns about "back" only after the browser has left the current entry of its history. So while there is
 * something to go back to in the app, one more entry of the same page is kept on top, and leaving it means "back".
 */
internal object WebBack {
    private val handlers = mutableListOf<() -> kotlin.Unit>()
    private var extraEntry = false

    fun start() = jsOnBack(
        onLeft = {
            extraEntry = false
            if (dispatch()) keepEntry() else jsGoBack() // nothing to go back to in the app: really leave the page
        },
        onEscape = { dispatch() },
    )

    fun register(handler: () -> kotlin.Unit) { handlers += handler; keepEntry() }
    fun unregister(handler: () -> kotlin.Unit) { handlers -= handler }

    private fun keepEntry() { if (!extraEntry) { extraEntry = true; jsAddEntry() } }

    private fun dispatch(): Boolean = handlers.lastOrNull()?.let { it(); true } ?: false
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit) {
    val current by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val handler = { current() }
        WebBack.register(handler)
        onDispose { WebBack.unregister(handler) }
    }
}

private fun jsAddEntry() { js("history.pushState({ lisio: true }, '')") }

private fun jsGoBack() { js("history.back()") }

/** After a reload the page may stand on its own extra entry; it then starts one step lower. */
private fun jsOnBack(onLeft: () -> kotlin.Unit, onEscape: () -> kotlin.Unit) {
    js("""{
        window.addEventListener('popstate', e => { if (!(e.state && e.state.lisio)) onLeft() });
        window.addEventListener('keydown', e => { if (e.key === 'Escape' && !e.isComposing) onEscape() });
        if (history.state && history.state.lisio) history.replaceState(null, '');
    }""")
}
