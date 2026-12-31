package pl.lisio.app

import pl.lisio.app.logic.SpeedRound
import pl.lisio.app.ui.SpeedSession
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A speed round as it is played (#90): the clock waits while an answer is shown. The rules are tested in `:core:domain`. */
class SpeedSessionTest {
    private val course = wordCourse(3)
    private val words = course.units.flatMap { it.words }

    private fun session() = SpeedSession(course, words.map { it.id }, Random(1)).also { it.started = true }

    /** Lets the shown answer pass. */
    private fun SpeedSession.waitForNext() {
        repeat(20) { if (chosen != null) tick(100) }
    }

    @Test fun rightAnswersCountAndAMistakeEndsTheStreak() {
        val s = session()
        repeat(3) {
            assertEquals(true, s.pick(s.question.right))
            s.waitForNext()
        }
        assertEquals(3 to 3, s.right to s.streak)
        val word = s.question.word
        assertEquals(false, s.pick((s.question.right + 1) % s.question.options.size))
        assertNull(s.pick(s.question.right), "one answer per question")
        s.waitForNext()
        assertEquals(3 to 0, s.right to s.streak)
        assertEquals(3, s.bestStreak)
        assertEquals(4, s.answered)
        assertEquals(setOf(word), s.missed)
    }

    @Test fun clockWaitsWhileAnAnswerIsShown() {
        val s = session()
        s.tick(1000)
        assertEquals(590, s.tenths)
        s.pick(s.question.right)
        val word = s.question.word
        s.tick(200)
        assertEquals(word, s.question.word, "the answer is still on the screen")
        s.tick(200)
        assertNotEquals(word, s.question.word)
        assertEquals(590, s.tenths)
        s.tick(58_950)
        assertEquals(1, s.tenths, "the last moment still counts")
        assertFalse(s.finished)
        s.tick(50)
        assertTrue(s.finished)
        assertNull(s.pick(s.question.right), "too late")
        assertEquals(1, s.right)
    }

    @Test fun nothingHappensBeforeTheStart() {
        val s = SpeedSession(course, words.map { it.id }, Random(1))
        s.tick(5000)
        assertNull(s.pick(0))
        assertEquals(SpeedRound.SECONDS * 10, s.tenths)
    }

    @Test fun everyWordOnceBeforeAnyRepeats() {
        val s = session()
        val asked = List(words.size * 3) {
            s.question.word.id.also {
                s.pick(s.question.right)
                s.waitForNext()
            }
        }
        asked.chunked(words.size).forEach { assertEquals(words.size, it.toSet().size) }
        asked.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b, "the same word twice in a row") }
    }
}
