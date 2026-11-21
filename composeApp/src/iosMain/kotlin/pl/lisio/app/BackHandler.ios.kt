package pl.lisio.app.platform

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit) {
    // iOS: the back gesture is handled by the ✕ button in the app.
}
