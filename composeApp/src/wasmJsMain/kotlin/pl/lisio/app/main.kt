package pl.lisio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

private val services by lazy { WebServices() }

/** Draws the app into the page `index.html`. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport { App(services) }
}
