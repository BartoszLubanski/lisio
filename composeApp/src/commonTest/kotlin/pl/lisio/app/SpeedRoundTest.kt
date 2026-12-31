package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.data.AppState
import pl.lisio.app.data.CourseProgress
import pl.lisio.app.data.Mem
import pl.lisio.app.data.StateStorage
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Skill
import pl.lisio.app.logic.SpeedRound
import pl.lisio.app.logic.Stats
import pl.lisio.app.ui.SpeedSession
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Speed round (#90): only known words, a clock that waits while an answer is shown, and memory that is touched lightly. */
class SpeedRoundTest {
    private val course = EngineV2Test.testCourse(3)
    private val words = course.units.flatMap { it.words }
    private val now = 100 * Memory.DAY

    private fun session() = SpeedSession(course, words.map { it.id }, Random(1)).also { it.started = true }

    /** Lets the shown answer pass. */
    private fun SpeedSession.waitForNext() {
        repeat(20) { if (chosen != null) tick(100) }
    }

    @Test fun onlyKnownWords() {
        var st = AppState()
        val (known, wrong, new, sentence) = listOf(words[0].id, words[1].id, words[2].id, course.units[0].sent[0].id)
        st = st.copy(mem = st.mem + (known to Mem(b = 1, lastOk = true)))
        st = st.copy(mem = st.mem + (wrong to Mem(b = 3, lastOk = false)))
        st = st.copy(mem = st.mem + (new to Mem(b = 0)))
        st = st.copy(mem = st.mem + (sentence to Mem(b = 4, lastOk = true)))
        st = st.copy(mem = st.mem + ("es.w.casa" to Mem(b = 4, lastOk = true)))
        assertEquals(listOf(known), SpeedRound.known(st, course))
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

    /** Recognising a word quickly must not put off a review that would ask to write it. */
    @Test fun rightAnswerKeepsTheReviewDate() {
        var st = AppState()
        val key = words[0].id
        val before = Mem(b = 4, due = now + Memory.DAY, last = now - 6 * Memory.DAY, lastOk = true, n = 5)
        st = st.copy(mem = st.mem + (key to before.copy(s = mutableMapOf())))
        st = SpeedRound.answer(st, key, true, now, 100)
        val m = st.mem.getValue(key)
        assertEquals(listOf<Any?>(before.b, before.due, before.last, true), listOf(m.b, m.due, m.last, m.lastOk))
        assertEquals(1, m.s.getValue(Skill.RECOGNISE.code).b)
        assertNull(m.s[Skill.WRITE.code])
        assertEquals("speed" to 2, st.log.last().let { it.x to it.g })
    }

    @Test fun wrongAnswerBringsTheWordBackButKeepsItsBox() {
        var st = AppState()
        val key = words[0].id
        st = st.copy(mem = st.mem + (key to Mem(b = 4, due = now + 5 * Memory.DAY, last = now - Memory.DAY, lastOk = true)))
        st = SpeedRound.answer(st, key, false, now, 100)
        assertEquals(4, st.mem.getValue(key).b)
        assertTrue(key in Memory.dueKeys(st, course, now))
        assertTrue(key in Memory.mistakeKeys(st, course))
        assertFalse(key in SpeedRound.known(st, course), "it has to be reviewed before it comes back here")
        assertEquals(0, Stats.accuracyByCategory(st, 0).getValue(Stats.Category.CHOICE).ok)
    }

    @Test fun pointsNeedAnswersAndHaveALimit() {
        assertEquals(listOf(0, 0, 1, 7, 10, 10), listOf(0, 1, 2, 15, 20, 45).map(SpeedRound::xp))
    }

    @Test fun recordIsSavedPerCourse() {
        var st = AppState()
        st = st.withProgress { copy(speedBest = 17) }
        val loaded = Json.decodeFromString(AppState.serializer(), StateStorage.encode(st))
        assertEquals(17, loaded.progress.speedBest)
        assertEquals(
            0,
            Json.decodeFromString(CourseProgress.serializer(), """{"level":"A1"}""").speedBest,
            "progress saved by an older version",
        )
        val spanish = loaded.copy(course = "es")
        assertEquals(0, spanish.progress.speedBest)
    }
}
