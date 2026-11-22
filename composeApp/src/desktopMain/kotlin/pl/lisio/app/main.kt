package pl.lisio.app

import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import pl.lisio.app.platform.DesktopBack

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Lisio",
        state = rememberWindowState(width = 480.dp, height = 860.dp),
        onPreviewKeyEvent = { e -> e.type == KeyEventType.KeyDown && e.key == Key.Escape && DesktopBack.dispatch() },
    ) {
        App(remember { DesktopServices() })
    }
}
