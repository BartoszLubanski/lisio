package pl.lisio.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Texts with a number must not depend on the language of the device (#122). */
class PluralTextsTest {
    private fun file(path: String) = listOf("src/$path", "composeApp/src/$path").map(::File).first { it.exists() }
    private val strings = file("commonMain/composeResources/values/strings.xml").readText()

    @Test
    fun nothingPicksTheFormByTheDeviceLanguage() {
        assertTrue("<plurals" !in strings, "use a string-array with three items and polishPlural() instead of <plurals>")
        val banned = Regex("""\b(pluralStringResource|getPluralString)\b""")
        val bad = file("commonMain/kotlin").walk().filter { it.extension == "kt" && banned.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertTrue(bad.isEmpty(), "use polishPlural() in $bad")
    }

    @Test
    fun everyCountedTextHasThreeFormsWithTheSameArguments() {
        val arrays = Regex("""<string-array name="(\w+)">(.*?)</string-array>""", RegexOption.DOT_MATCHES_ALL).findAll(strings)
            .associate { it.groupValues[1] to it.groupValues[2] }
        // other arrays, such as the steps of an instruction, may have any length
        val counted = Regex("""\b(?:polishPlural|plural)\(\s*Res\.array\.(\w+)""")
            .findAll(file("commonMain/kotlin").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() })
            .map { it.groupValues[1] }.toSortedSet()
        assertTrue(counted.isNotEmpty())
        for (name in counted) {
            val items = Regex("""<item>(.*?)</item>""", RegexOption.DOT_MATCHES_ALL).findAll(arrays.getValue(name)).map { it.groupValues[1] }.toList()
            assertEquals(3, items.size, "$name needs the forms one, few and many")
            val arguments = items.map { text -> Regex("""%\d+\$[ds]""").findAll(text).map { it.value }.toSortedSet() }
            assertEquals(1, arguments.distinct().size, "$name: every form needs the same arguments")
        }
    }
}
