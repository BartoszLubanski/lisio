package pl.lisio.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.Locale

private val system = Locale.getDefault()

@Composable
actual fun PlatformLanguage(tag: String?) {
    remember(tag) { Locale.setDefault(tag?.let(Locale::forLanguageTag) ?: system) }
}
