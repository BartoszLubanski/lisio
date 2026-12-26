package pl.lisio.app.platform

import androidx.compose.runtime.Composable

/**
 * Makes the texts of the app use the language [tag], null = the language of the system (ADR-0015).
 * Compose has no common API for it yet (CMP-4197): its resources ask the platform for the language, so that is what changes here.
 * Works at once, so everything composed after this call has the new language.
 */
@Composable
expect fun PlatformLanguage(tag: String?)
