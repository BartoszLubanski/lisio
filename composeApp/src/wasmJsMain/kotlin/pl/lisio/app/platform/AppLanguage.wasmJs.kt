@file:OptIn(ExperimentalWasmJsInterop::class)

package pl.lisio.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.js.ExperimentalWasmJsInterop

@Composable
actual fun PlatformLanguage(tag: String?) {
    remember(tag) { jsSetLanguage(tag) }
}

/** The choice is also kept for the texts of `index.html`, which are shown before the saved state is read. */
private fun jsSetLanguage(tag: String?) {
    js(
        """{
        if (tag) Object.defineProperty(navigator, 'languages', { get: () => [tag], configurable: true });
        else delete navigator.languages;
        window.dispatchEvent(new Event('languagechange'));
        document.documentElement.lang = /^pl/i.test(navigator.languages[0] || '') ? 'pl' : 'en';
        try { if (tag) localStorage.setItem('lisio-language', tag); else localStorage.removeItem('lisio-language') } catch (e) { }
    }""",
    )
}

/** The language chosen in the app, null = the language of the browser. */
internal fun jsSavedLanguage(): String? = js("{ try { return localStorage.getItem('lisio-language') } catch (e) { return null } }")
