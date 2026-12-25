package pl.lisio.app.platform

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit) {
    // Browser: the back button is still to be connected (#199); the ✕ button works.
}
