package pl.lisio.app.ui

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Text produced outside composables (controllers, click handlers) and resolved in the UI.
 * Keeps UI strings in resources while non-composable code stays free of Compose resource loading.
 * Arguments may themselves be [UiText]; they are resolved before formatting.
 */
sealed interface UiText {
    data class Res(val res: StringResource, val args: List<Any> = emptyList()) : UiText
    data class Plural(val res: PluralStringResource, val quantity: Int, val args: List<Any> = listOf(quantity)) : UiText
    /** Content that is not a UI string (course content, AI replies, error messages). */
    data class Raw(val text: String) : UiText
}

fun text(res: StringResource, vararg args: Any): UiText = UiText.Res(res, args.toList())
fun plural(res: PluralStringResource, quantity: Int): UiText = UiText.Plural(res, quantity)
fun raw(text: String): UiText = UiText.Raw(text)

@Composable
fun UiText.resolve(): String = when (this) {
    is UiText.Raw -> text
    is UiText.Res -> stringResource(res, *resolveArgs(args))
    is UiText.Plural -> pluralStringResource(res, quantity, *resolveArgs(args))
}

@Composable
private fun resolveArgs(args: List<Any>): Array<Any> = args.map { if (it is UiText) it.resolve() else it }.toTypedArray()
