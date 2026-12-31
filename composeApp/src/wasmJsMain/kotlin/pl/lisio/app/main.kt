@file:OptIn(ExperimentalWasmJsInterop::class, ExperimentalResourceApi::class)

package pl.lisio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.ComposeViewport
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.platform.WebBack
import pl.lisio.app.platform.jsSavedLanguage
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.already_open_here
import pl.lisio.app.resources.already_open_tab_text
import pl.lisio.app.resources.lisio_symbols
import pl.lisio.app.resources.nunito
import pl.lisio.app.ui.AlreadyOpenScreen
import pl.lisio.app.ui.AppLanguage
import pl.lisio.app.ui.WithLanguage
import pl.lisio.app.ui.windowScale
import kotlin.js.ExperimentalWasmJsInterop

private val services by lazy { WebServices() }

/** Draws the app into the page `index.html`. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    jsRepairTextFields()
    WebBack.start()
    OneTab.start()
    ComposeViewport("app") {
        SymbolsFont()
        ScreenReaderScale()
        // the messages outside the app follow the language chosen in it
        WithLanguage(remember { jsSavedLanguage() } ?: AppLanguage.SYSTEM) {
            val textFont by preloadFont(Res.font.nunito)
            val text = stringResource(Res.string.already_open_here) // empty until the texts are loaded
            if (OneTab.state != OneTab.State.CHECKING && textFont != null && text.isNotEmpty()) {
                LaunchedEffect(Unit) {
                    delay(250) // the texts of the first screen arrive one by one, the message covers it until then
                    jsRemoveStart()
                }
            }
            when (OneTab.state) {
                OneTab.State.CHECKING -> {}
                OneTab.State.MINE -> App(services)
                OneTab.State.ELSEWHERE -> AlreadyOpenScreen(
                    stringResource(Res.string.already_open_tab_text),
                    stringResource(Res.string.already_open_here),
                ) { OneTab.takeOver() }
            }
        }
    }
}

/** The characters missing in Nunito. Compose looks here before it downloads a font from Google, which would tell Google who is learning. */
@Composable
private fun SymbolsFont() {
    val fonts = LocalFontFamilyResolver.current
    val symbols by preloadFont(Res.font.lisio_symbols)
    LaunchedEffect(symbols) { symbols?.let { fonts.preload(FontFamily(it)) } }
}

/**
 * Compose keeps an invisible copy of the screen for screen readers. It does not know that a big monitor shows the app enlarged
 * ([windowScale]), so without this the frame around the element being read would stand next to it.
 */
@Composable
private fun ScreenReaderScale() {
    val window = LocalWindowInfo.current.containerDpSize
    val scale = windowScale(window.width, window.height)
    LaunchedEffect(scale) { jsScaleScreenReaderCopy(scale.toDouble()) }
}

/** `cmp_a11y_root` is an internal name of Compose 1.13; when it changes, only the frames of screen readers are off. */
private fun jsScaleScreenReaderCopy(scale: Double) {
    js(
        """{
        const page = Array.from(document.querySelectorAll('#app *')).find(e => e.shadowRoot);
        const copy = page && page.shadowRoot.getElementById('cmp_a11y_root');
        if (copy) { copy.style.transformOrigin = '0 0'; copy.style.transform = scale === 1 ? '' : 'scale(' + scale + ')' }
    }""",
    )
}

/** The message "Loading Lisio…" from `index.html`. */
private fun jsRemoveStart() {
    js("{ const start = document.getElementById('start'); if (start) start.remove() }")
}

/**
 * Two repairs of the text fields of Compose 1.13; check after an upgrade whether they are still needed.
 * - Keyboards of phones must not correct a misspelled answer: "freind" would count as right. The app asks for that with
 *   `autoCorrectEnabled = false`, but Compose writes `autocorrect="on"` for every field.
 * - When letters are typed and deleted faster than frames are drawn, Compose puts the cursor behind the end of the text.
 *   The browser answers with an exception that stops the whole app.
 */
private fun jsRepairTextFields() {
    js(
        """{
        const set = Element.prototype.setAttribute;
        Element.prototype.setAttribute = function (name, value) { set.call(this, name, name === 'autocorrect' ? 'off' : value) };
        const select = Selection.prototype.setBaseAndExtent;
        const inside = (node, offset) => Math.min(offset, node.nodeType === Node.TEXT_NODE ? node.length : node.childNodes.length);
        Selection.prototype.setBaseAndExtent = function (from, start, to, end) { select.call(this, from, inside(from, start), to, inside(to, end)) };
    }""",
    )
}
