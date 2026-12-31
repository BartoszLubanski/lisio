package pl.lisio.app

import pl.lisio.app.logic.PluralForm.FEW
import pl.lisio.app.logic.PluralForm.MANY
import pl.lisio.app.logic.PluralForm.ONE
import pl.lisio.app.logic.pluralIndex
import pl.lisio.app.logic.polishPluralForm
import kotlin.test.Test
import kotlin.test.assertEquals

/** 1 zadanie, 2 zadania, 5 zadań (#122). */
class PluralsTest {
    @Test
    fun numbersTakeTheirPolishForm() {
        val expected = mapOf(
            ONE to listOf(1),
            FEW to listOf(2, 3, 4, 22, 23, 24, 32, 94, 102, 104, 122, 1003),
            MANY to listOf(0, 5, 9, 10, 11, 12, 13, 14, 15, 19, 20, 21, 25, 31, 100, 101, 111, 112, 114, 121, 212, 1000, 1012),
        )
        for ((form, numbers) in expected) for (n in numbers) assertEquals(form, polishPluralForm(n), "form for $n")
    }

    @Test
    fun everyLanguageHasItsOwnNumberOfForms() {
        assertEquals(listOf(1, 0, 1, 2, 1), listOf(3, 1, 2, 5, 22).map { pluralIndex("pl", it) })
        assertEquals(listOf(1, 0, 1, 1, 1), listOf(0, 1, 2, 5, 21).map { pluralIndex("en", it) })
    }
}
