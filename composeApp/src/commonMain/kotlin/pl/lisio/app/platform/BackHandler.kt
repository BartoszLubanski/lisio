package pl.lisio.app.platform

import androidx.compose.runtime.Composable

/** Obsługa systemowego przycisku „wstecz” (Android). Na iOS nic nie robi. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit)
