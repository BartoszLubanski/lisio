package pl.lisio.app.logic

import kotlin.math.abs

/**
 * Form of a Polish noun after a whole number: 1 element, 2 elementy, 5 elementów.
 * The order is the order of the items of a counted text in `strings.xml`.
 */
enum class PluralForm { ONE, FEW, MANY }

/** The form for [n]. It never depends on the language of the device (#122), because the UI is always Polish. */
fun polishPluralForm(n: Int): PluralForm {
    val lastTwo = abs(n % 100)
    return when {
        n == 1 -> PluralForm.ONE
        lastTwo % 10 in 2..4 && lastTwo !in 12..14 -> PluralForm.FEW
        else -> PluralForm.MANY
    }
}
