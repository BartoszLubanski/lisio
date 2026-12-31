package pl.lisio.app.ui

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.pluralIndex
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.app_language

/**
 * Text produced outside composables (controllers, click handlers) and resolved in the UI.
 * Keeps UI strings in resources while non-composable code stays free of Compose resource loading.
 * Arguments may themselves be [UiText]; they are resolved before formatting.
 */
sealed interface UiText {
    data class Res(val res: StringResource, val args: List<Any> = emptyList()) : UiText
    data class Plural(val res: StringArrayResource, val quantity: Int, val args: List<Any> = listOf(quantity)) : UiText

    /** Content that is not a UI string (course content, AI replies, error messages). */
    data class Raw(val text: String) : UiText
}

fun text(res: StringResource, vararg args: Any): UiText = UiText.Res(res, args.toList())
fun plural(res: StringArrayResource, quantity: Int): UiText = UiText.Plural(res, quantity)
fun raw(text: String): UiText = UiText.Raw(text)

@Composable
fun UiText.resolve(): String = when (this) {
    is UiText.Raw -> text
    is UiText.Res -> stringResource(res, *resolveArgs(args))
    is UiText.Plural -> counted(res, quantity, *resolveArgs(args))
}

@Composable
private fun resolveArgs(args: List<Any>): Array<Any> = args.map { if (it is UiText) it.resolve() else it }.toTypedArray()

private val ARGUMENT = Regex("""%(\d+)\$[ds]""")

/**
 * A text with a number in the right form. [forms] is a `string-array`: one, few and many in Polish, one and other in English.
 * The `plurals` of Compose resources pick the form by the language of the device, which gave "9 zadania"
 * instead of "9 zadań" on a phone set to English (#122). Here it follows the language of the texts themselves.
 */
@Composable
fun counted(forms: StringArrayResource, quantity: Int, vararg args: Any): String {
    // still loading
    val text = stringArrayResource(forms).getOrNull(pluralIndex(stringResource(Res.string.app_language), quantity)) ?: return ""
    return ARGUMENT.replace(text) { args[it.groupValues[1].toInt() - 1].toString() }
}
