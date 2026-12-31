@file:OptIn(ExperimentalWasmJsInterop::class)

package pl.lisio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Lets one tab at a time use the progress: two would overwrite each other's (like `InstanceLock` on desktop, #172).
 * Phones keep forgotten tabs for weeks, so a new tab may take the progress over; the old one then stops using it.
 */
internal object OneTab {
    enum class State { CHECKING, MINE, ELSEWHERE }

    var state by mutableStateOf(State.CHECKING)
        private set

    /**
     * False in a tab that gave the progress away. It must not save any more, and it may learn about that late: a phone stops
     * the tabs in the background, and a tab coming back first starts a new day and only then draws [State.ELSEWHERE].
     */
    fun maySave(): Boolean = jsOwnsProgress()

    fun start() = ask(take = false)
    fun takeOver() = ask(take = true)

    private fun ask(take: Boolean) = jsLock(take) { mine -> state = if (mine) State.MINE else State.ELSEWHERE }
}

/**
 * Asks for the lock of the browser and keeps it until the page is closed. [onChange] gets false when another tab has it or takes it.
 * A page that is just being reloaded may still hold it, so a refusal counts after the second try.
 * The owner also leaves its number in the storage, where every tab sees it at once, see [OneTab.maySave].
 * Browsers without locks, and pages without https, work without the protection.
 */
private fun jsLock(take: Boolean, onChange: (mine: Boolean) -> kotlin.Unit) {
    js(
        """{
        if (!navigator.locks) { onChange(true); return }
        const ask = triesLeft => navigator.locks.request('lisio-progress', take ? { steal: true } : { ifAvailable: true }, lock => {
            if (lock) {
                window.lisioTab = crypto.randomUUID();
                try { localStorage.setItem('lisio-tab', window.lisioTab) } catch (e) { }
                onChange(true);
                return new Promise(() => {});
            }
            if (triesLeft > 0) setTimeout(() => ask(triesLeft - 1), 400); else onChange(false);
        }).catch(() => onChange(false));
        ask(1);
    }""",
    )
}

private fun jsOwnsProgress(): Boolean = js(
    """{
    if (!window.lisioTab) return true;
    try { return [null, window.lisioTab].includes(localStorage.getItem('lisio-tab')) } catch (e) { return true }
}""",
)
