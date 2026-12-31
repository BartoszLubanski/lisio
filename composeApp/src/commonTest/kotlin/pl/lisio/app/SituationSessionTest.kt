package pl.lisio.app

import kotlinx.coroutines.runBlocking
import pl.lisio.app.logic.Assessment
import pl.lisio.app.logic.ScriptedPartner
import pl.lisio.app.model.Situation
import pl.lisio.app.model.Turn
import pl.lisio.app.ui.SituationSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The flow of a real-life conversation (#121). How answers are graded is tested in `:core:domain`. */
class SituationSessionTest {
    private val name = Turn(
        "What is your name?",
        "Przedstaw się.",
        "My name is Ola.",
        "My name is…",
        listOf("(my name is|I am) *"),
        listOf(listOf("my name is", "i am")),
    )
    private val yes = Turn(
        "Are you a student?",
        "Potwierdź.",
        "Yes, I am.",
        "Yes…",
        listOf("Yes (I am a student|)"),
        listOf(listOf("yes")),
    )
    private val order = Turn(
        "What would you like?",
        "Zamów kawę.",
        "A coffee, please.",
        "A…",
        listOf("(a|) coffee (please|)"),
        listOf(listOf("coffee")),
    )
    private val situation = Situation("en.t.s01", "Test", "Scena", "Emma", "woman", turns = listOf(name, yes, order), end = "Goodbye!")
    private val partner = ScriptedPartner(wordCourse(1), situation)

    @Test fun conversationRunsToTheEnd() = runBlocking {
        val s = SituationSession(situation, partner)
        s.start()
        s.start()
        assertEquals(1, s.lines.size)
        s.advance()
        assertEquals(0, s.turn, "no way past an unanswered turn")
        s.answer("something else")
        assertEquals(Assessment.Unknown, s.result)
        s.retry()
        assertEquals(1, s.lines.size)
        listOf("I'm Ola", "Yes", "Good morning").forEach {
            s.answer(it)
            s.advance()
        }
        assertTrue(s.finished)
        assertEquals("Goodbye!", s.lines.last().text)
        assertEquals(7, s.lines.size)
        s.answer("more")
        s.advance()
        assertEquals(7, s.lines.size)
    }
}
