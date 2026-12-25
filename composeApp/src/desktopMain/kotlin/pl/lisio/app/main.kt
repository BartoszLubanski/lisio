package pl.lisio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.platform.DesktopBack
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.already_open_close
import pl.lisio.app.resources.already_open_text
import pl.lisio.app.ui.AlreadyOpenScreen
import pl.lisio.app.ui.LisFox
import androidx.compose.ui.graphics.vector.rememberVectorPainter

/** Kept for the whole run: the lock would be gone together with this object. */
private var lock: InstanceLock? = null

fun main() {
    lock = InstanceLock.acquire(DesktopServices.defaultDataDir())
    application { if (lock == null) SecondWindow(::exitApplication) else LisioWindow(::exitApplication) }
}

@Composable
private fun SecondWindow(onClose: () -> kotlin.Unit) = Window(
    onCloseRequest = onClose,
    title = "Lisio",
    icon = rememberVectorPainter(LisFox.Normal),
    state = rememberWindowState(width = 440.dp, height = 340.dp, position = WindowPosition(Alignment.Center)),
) { AlreadyOpenScreen(stringResource(Res.string.already_open_text), stringResource(Res.string.already_open_close), onClose) }

@Composable
private fun LisioWindow(onClose: () -> kotlin.Unit) {
    Window(
        onCloseRequest = onClose,
        title = "Lisio",
        icon = rememberVectorPainter(LisFox.Normal),
        state = rememberWindowState(width = 480.dp, height = 860.dp),
        onPreviewKeyEvent = { e -> e.type == KeyEventType.KeyDown && e.key == Key.Escape && DesktopBack.dispatch() },
    ) {
        App(remember { DesktopServices() })
    }
}
