package pl.lisio.app

import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.needsListening
import pl.lisio.app.logic.needsSpeaking
import pl.lisio.app.model.Sentence
import pl.lisio.app.model.Word
import pl.lisio.app.ui.dropRemaining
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
        val queue = mutableListOf<Ex>(typed, dictation, speak, listenBuild, typed, dictation)
        val dropped = dropRemaining(queue, from = 1) { it.needsListening() }
        assertEquals(2, dropped) // the current dictation (counted once) and the listening build
        assertEquals(listOf<Ex>(typed, dictation, speak, typed), queue) // current step stays until the lesson moves on
    }

    @Test
    fun skippingSpeakingKeepsOtherSteps() {
        val queue = mutableListOf<Ex>(speak, typed, speak.copy(key = "e"))
        assertEquals(2, dropRemaining(queue, from = 0) { it.needsSpeaking() })
        assertEquals(listOf<Ex>(speak, typed), queue)
    }
}
