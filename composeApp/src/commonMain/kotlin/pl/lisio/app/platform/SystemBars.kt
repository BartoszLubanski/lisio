package pl.lisio.app.platform

import androidx.compose.runtime.Composable

/** Light or dark status / navigation bar icons to match the app theme (#86). No-op where there are no system bars. */
@Composable
expect fun PlatformSystemBars(dark: Boolean)
