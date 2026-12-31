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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Speed round (#90): only known words, and memory that is touched lightly. */
class SpeedRoundTest {
    private val course = EngineV2Test.testCourse(3)
    private val words = course.units.flatMap { it.words }
    private val now = 100 * Memory.DAY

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
