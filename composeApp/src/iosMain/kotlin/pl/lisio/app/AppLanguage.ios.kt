package pl.lisio.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

private const val LANGUAGES = "AppleLanguages"

@Composable
actual fun PlatformLanguage(tag: String?) {
    remember(tag) {
        val defaults = NSUserDefaults.standardUserDefaults
        if (tag == null) defaults.removeObjectForKey(LANGUAGES) else defaults.setObject(listOf(tag), LANGUAGES)
    }
}
