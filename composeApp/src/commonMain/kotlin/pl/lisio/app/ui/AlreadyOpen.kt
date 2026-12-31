package pl.lisio.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.already_open_title

/**
 * Everything a second Lisio shows, because two at once would overwrite each other's progress: a second window on
 * desktop, a second tab in a browser.
 */
@Composable
fun AlreadyOpenScreen(text: String, button: String, onClick: () -> kotlin.Unit) = LisTheme {
    WindowFrame {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            PageHeading(stringResource(Res.string.already_open_title), text)
            Btn3D(button, Modifier.widthIn(max = 400.dp).fillMaxWidth(), onClick = onClick)
        }
    }
}
