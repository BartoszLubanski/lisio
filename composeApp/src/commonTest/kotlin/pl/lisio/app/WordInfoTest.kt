package pl.lisio.app

import pl.lisio.app.logic.WordInfo
import kotlin.test.*

class WordInfoTest {
    private val course = EngineV2Test.testCourse(3)

    @Test
    fun findsWholeWordsOnly() {
        assertNotNull(WordInfo.findWord("My aunt is here.", "aunt"))
        assertNull(WordInfo.findWord("My aunty is here.", "aunt"))
        assertNull(WordInfo.findWord("I see word01 today.", "word0"))
        assertEquals(2..13, WordInfo.findWord("A good morning!", "good morning"))
        assertNotNull(WordInfo.findWord("¿Dónde está la estación?", "estación"))
    }

    @Test
    fun examplesPreferTheWordsUnit() {
        val ex = WordInfo.examples(course, unitIndex = 1, word = "word12")
        assertEquals(listOf("I see word12 today."), ex.map { it.text })
        assertTrue(WordInfo.examples(course, 0, "nothing").isEmpty())
    }

    @Test
    fun daysUntilRoundsUp() {
        val day = 86_400_000L
        assertEquals(0, WordInfo.daysUntil(due = 100, now = 200))
        assertEquals(1, WordInfo.daysUntil(due = 200 + day / 2, now = 200))
        assertEquals(3, WordInfo.daysUntil(due = 200 + 3 * day, now = 200))
    }
}
