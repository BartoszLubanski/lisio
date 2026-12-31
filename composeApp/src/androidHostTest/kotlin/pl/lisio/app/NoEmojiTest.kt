package pl.lisio.app

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * No emoji in the app (#101, #102): Polish strings, Kotlin UI code and course content. The check mark in grammar cards
 * is a text symbol and allowed. Emoji in the AI prompts are part of the protocol with the model and allowed.
 */
class NoEmojiTest {
    private val emoji = Regex("""[\x{1F300}-\x{1FAFF}\x{2600}-\x{27BF}\x{2B50}\x{1F000}-\x{1F2FF}]""")

    private val root = File(if (File("composeApp").isDirectory) "." else "..")

    private fun file(path: String) = File(root, "composeApp/src/$path")

    @Test
    fun stringsHaveNoEmoji() {
        val bad = listOf("values", "values-pl").flatMap { file("commonMain/composeResources/$it/strings.xml").readLines() }.filter {
            emoji
                .containsMatchIn(it)
        }
        assertTrue(bad.isEmpty(), "emoji in strings.xml:\n${bad.joinToString("\n")}")
    }

    @Test
    fun uiCodeHasNoEmoji() {
        val dirs = listOf(file("commonMain/kotlin/pl/lisio/app/ui"), File(root, "core/domain/src/commonMain"))
        val bad = dirs.flatMap { d ->
            assertTrue(d.isDirectory, "$d")
            d
                .walk()
                .filter { it.extension == "kt" }
                .flatMap { f ->
                    f.readLines().mapIndexedNotNull { i, l -> if (emoji.containsMatchIn(l)) "${f.name}:${i + 1}: ${l.trim()}" else null }
                }.toList()
        }
        assertTrue(bad.isEmpty(), "emoji in UI code:\n${bad.joinToString("\n")}")
    }

    @Test
    fun courseContentHasNoEmoji() {
        val bad = file("commonMain/composeResources/files")
            .listFiles()!!
            .filter { it.extension == "json" }
            .flatMap { f -> emoji.findAll(f.readText().replace("✓", "")).map { "${f.name}: ${it.value}" } }
        assertTrue(bad.isEmpty(), "emoji in course content: $bad")
    }
}
