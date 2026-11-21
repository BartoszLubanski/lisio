package pl.lisio.app.platform

import androidx.compose.runtime.Composable

/** Handles the system back button (Android). Does nothing on iOS. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> kotlin.Unit)
