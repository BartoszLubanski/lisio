package pl.lisio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.platform.WebBack
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.already_open_here
import pl.lisio.app.resources.already_open_tab_text
import pl.lisio.app.ui.AlreadyOpenScreen

private val services by lazy { WebServices() }

/** Draws the app into the page `index.html`. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    WebBack.start()
    OneTab.start()
    ComposeViewport {
        when (OneTab.state) {
            OneTab.State.CHECKING -> {}
            OneTab.State.MINE -> App(services)
            OneTab.State.ELSEWHERE -> AlreadyOpenScreen(stringResource(Res.string.already_open_tab_text), stringResource(Res.string.already_open_here)) { OneTab.takeOver() }
        }
    }
}
