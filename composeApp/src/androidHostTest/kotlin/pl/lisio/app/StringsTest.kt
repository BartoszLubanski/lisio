package pl.lisio.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Texts of the interface in English and Polish (ADR-0015). */
class StringsTest {
    private fun file(path: String) = listOf("src/$path", "composeApp/src/$path").map(::File).first { it.exists() }
    private val files = mapOf("en" to "values", "pl" to "values-pl").mapValues {
        file("commonMain/composeResources/${it.value}/strings.xml")
            .readText()
    }
    private val code = file("commonMain/kotlin").walk().filter { it.extension == "kt" }.toList()

    private fun texts(xml: String) = Regex("""<string name="(\w+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).associate {
        it.groupValues[1] to it.groupValues[2]
    }
    private fun arrays(xml: String) = Regex("""<string-array name="(\w+)">(.*?)</string-array>""", RegexOption.DOT_MATCHES_ALL)
        .findAll(xml)
        .associate { a ->
            a.groupValues[1] to
                Regex("""<item>(.*?)</item>""", RegexOption.DOT_MATCHES_ALL).findAll(a.groupValues[2]).map { it.groupValues[1] }.toList()
        }
    private fun arguments(text: String) = Regex("""%\d+\$[ds]""").findAll(text).map { it.value }.toSortedSet().toList()

    @Test
    fun bothLanguagesHaveTheSameTexts() {
        val (en, pl) = texts(files.getValue("en")) to texts(files.getValue("pl"))
        assertTrue(en.size > 600, "only ${en.size} texts found")
        assertEquals(pl.keys.toList(), en.keys.toList(), "keys")
        assertEquals(emptyList(), en.keys.filter { arguments(en.getValue(it)) != arguments(pl.getValue(it)) }, "different arguments")
        assertEquals(arrays(files.getValue("pl")).keys.toList(), arrays(files.getValue("en")).keys.toList(), "arrays")
        for ((language, xml) in files) assertEquals(language, texts(xml)["app_language"])
    }

    /** Polish examples for people who learn Polish. */
    private val explainPolish = listOf("sie", "accusative", "genitive", "instrumental", "person", "agreement").flatMap {
        listOf("mistake_$it", "mistake_${it}_tip")
    }

    @Test
    fun englishTextsAreTranslated() {
        val left = (texts(files.getValue("en")).toList() + arrays(files.getValue("en")).map { it.key to it.value.joinToString() })
            .filter { (_, text) -> text.any { it in "ąćęłńśźżĄĆĘŁŃŚŹŻ" } || text.isBlank() }
            .filter { (key, text) -> key !in explainPolish + "speak_pl" || text.isBlank() }
        assertEquals(emptyList(), left)
    }

    /** "Mówię po polsku" and "I speak English": everybody looks for their own language, whatever the app is in now (#286). */
    @Test
    fun theChoiceOfTheLanguageIsTheSameInBothLanguages() {
        for (key in listOf("speak_pl", "speak_en")) {
            assertEquals(texts(files.getValue("en")).getValue(key), texts(files.getValue("pl"))[key])
        }
    }

    /** Texts with a number must not depend on the language of the device (#122). */
    @Test
    fun nothingPicksTheFormByTheDeviceLanguage() {
        for ((language, xml) in files) assertTrue("<plurals" !in xml, "$language: use a string-array and counted() instead of <plurals>")
        val banned = Regex("""\b(pluralStringResource|getPluralString)\b""")
        assertEquals(emptyList(), code.filter { banned.containsMatchIn(it.readText()) }.map { it.name }, "use counted()")
    }

    @Test
    fun everyCountedTextHasTheFormsOfItsLanguage() {
        // other arrays, such as the steps of an instruction, have the same length in both languages
        val counted = Regex("""\b(?:counted|plural)\(\s*Res\.array\.(\w+)""")
            .findAll(code.joinToString("\n") { it.readText() })
            .map { it.groupValues[1] }
            .toSet()
        assertTrue(counted.isNotEmpty())
        val (en, pl) = arrays(files.getValue("en")) to arrays(files.getValue("pl"))
        for ((name, items) in pl) {
            val english = en.getValue(name)
            if (name in counted) {
                assertEquals(3 to 2, items.size to english.size, "$name: Polish needs one, few and many, English one and other")
            } else {
                assertEquals(items.size, english.size, name)
            }
            if (name in counted) {
                assertEquals(1, (items + english).map(::arguments).distinct().size, "$name: every form needs the same arguments")
            }
        }
    }
}
