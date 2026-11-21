package pl.lisio.app.platform

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}
