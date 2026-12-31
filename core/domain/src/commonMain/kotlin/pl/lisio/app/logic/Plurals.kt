package pl.lisio.app.logic

import kotlin.math.abs

/**
 * Form of a Polish noun after a whole number: 1 element, 2 elementy, 5 elementów.
 * The order is the order of the items of a counted text in `values-pl/strings.xml`.
 */
enum class PluralForm { ONE, FEW, MANY }

/** The Polish form for [n]. */
fun polishPluralForm(n: Int): PluralForm {
    val lastTwo = abs(n % 100)
    return when {
        n == 1 -> PluralForm.ONE
        lastTwo % 10 in 2..4 && lastTwo !in 12..14 -> PluralForm.FEW
        else -> PluralForm.MANY
    }
}

/** Position of the form for [n] in a counted text written in [language]: one, few, many in Polish, one and other in English. */
fun pluralIndex(language: String, n: Int): Int = when {
    language == "pl" -> polishPluralForm(n).ordinal
    abs(n) == 1 -> 0
    else -> 1
}
