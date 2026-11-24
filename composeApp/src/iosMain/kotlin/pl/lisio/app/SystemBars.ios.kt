package pl.lisio.app.platform

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformSystemBars(dark: Boolean) {
    // iOS: the status bar follows the system appearance; an app-level override is not wired yet.
}
