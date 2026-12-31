package pl.lisio.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import pl.lisio.app.platform.PlatformLanguage

/**
 * Values of `AppState.language` and `AppState.appLanguage`: the language the learner learns in, which is also
 * that of the interface (ADR-0016).
 */
object AppLanguage {
    const val SYSTEM = "system"
    const val POLISH = "pl"
    const val ENGLISH = "en"
    val all = listOf(SYSTEM, POLISH, ENGLISH)
}

// static: a new value composes everything below again, and the resources ask for the language again
private val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.SYSTEM }

/** Shows [content] in the language of [setting]. A change needs no restart and keeps the open screen. */
@Composable
fun WithLanguage(setting: String, content: @Composable () -> kotlin.Unit) {
    PlatformLanguage(setting.takeIf { it != AppLanguage.SYSTEM })
    CompositionLocalProvider(LocalAppLanguage provides setting, content = content)
}
