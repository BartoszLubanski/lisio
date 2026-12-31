package pl.lisio.app

import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.LessonState
import pl.lisio.app.logic.needsListening
import pl.lisio.app.logic.needsSpeaking
import pl.lisio.app.model.Sentence
import pl.lisio.app.model.Word
import kotlin.test.*

class SkipStepsTest {
    private val cat = Word("cat", "kot")
    private val s = Sentence("I see a cat.", "Widzę kota.")
    private val typed = Ex.Type(0, cat, dictation = false, key = "a")
    private val dictation = Ex.Type(0, cat, dictation = true, key = "b")
    private val listenBuild = Ex.Build(0, s, listOf("I"), listOf("I"), listen = true, key = "c")
    private val speak = Ex.Speak(0, s, key = "d")

    @Test
    fun stepsAreClassifiedByWhatTheyNeed() {
        assertTrue(dictation.needsListening())
        assertTrue(listenBuild.needsListening())
        assertFalse(typed.needsListening())
        assertTrue(speak.needsSpeaking())
        assertFalse(dictation.needsSpeaking())
    }

    @Test
    fun skippingDropsLaterListeningStepsAndCountsDistinctOnes() {
        // the dictation failed earlier and came back at the end of the queue
        val lesson = LessonState(listOf(typed, dictation, speak, listenBuild)).right().next().wrong()
        val s = lesson.skip { it.needsListening() }
        assertEquals(lesson.total - 2, s.total) // the current dictation (counted once) and the listening build
        assertEquals(listOf(typed, dictation, speak), s.queue) // the current step stays until the lesson moves on
    }

    @Test
    fun skippingSpeakingKeepsOtherSteps() {
        val s = LessonState(listOf(speak, typed, speak.copy(key = "e"))).skip { it.needsSpeaking() }
        assertEquals(1, s.total)
        assertEquals(listOf(speak, typed), s.queue)
    }
}
