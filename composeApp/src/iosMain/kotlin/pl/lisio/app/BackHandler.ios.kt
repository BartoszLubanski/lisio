package pl.lisio.app.platform

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit) {
    // iOS: gest „wstecz” obsługujemy przyciskiem ✕ w aplikacji.
}
