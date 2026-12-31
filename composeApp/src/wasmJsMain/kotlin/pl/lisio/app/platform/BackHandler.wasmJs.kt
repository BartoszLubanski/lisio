@file:OptIn(ExperimentalWasmJsInterop::class)

package pl.lisio.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlin.js.ExperimentalWasmJsInterop

/** Connects the back button of the browser, the back gesture of a phone and Esc with the visible screen, see [PageHistory]. */
internal object WebBack {
    /** After a reload the page stands on the same entry as before. */
    val history = PageHistory(jsDepth(), push = ::jsPush, go = ::jsGo)

    fun start() = jsListenToBack(
        onMoved = { history.onMoved(jsDepth()) },
        onTouch = { history.onTouch() },
        onEscape = { history.dispatch() },
    )
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit) {
    val current by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val handler = { current() }
        WebBack.history.register(handler)
        onDispose { WebBack.history.unregister(handler) }
    }
}

private fun jsDepth(): Int = js("(history.state && history.state.lisio) || 0")

private fun jsPush(depth: Int) {
    js("history.pushState({ lisio: depth }, '')")
}

private fun jsGo(steps: Int) {
    js("history.go(steps)")
}

/** Esc is not a "touch" for browsers, all other keys are. */
private fun jsListenToBack(onMoved: () -> kotlin.Unit, onTouch: () -> kotlin.Unit, onEscape: () -> kotlin.Unit) {
    js(
        """{
        window.addEventListener('popstate', () => onMoved());
        window.addEventListener('pointerup', () => onTouch(), true);
        window.addEventListener('keydown', e => {
            if (e.key !== 'Escape') onTouch(); else if (!e.isComposing) onEscape();
        }, true);
    }""",
    )
}
