package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.data.Ans
import pl.lisio.app.data.AppState
import pl.lisio.app.data.Mem
import pl.lisio.app.data.SkillMem
import pl.lisio.app.logic.AnswerOutcome
import pl.lisio.app.logic.EarlierMistake
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExerciseFactory
import pl.lisio.app.logic.Flashcards
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.MistakeType
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Skill
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Flashcards in the review and the earlier wrong answer in the mistakes session (#96). */
class FlashcardTest {
    private val course = EngineV2Test.testCourse(3)
    private val words = course.units.flatMap { it.words }.map { it.id }
    private val sent = course.units[0].sent[0].id
    private val day = Memory.DAY
    private val now = 100 * day

    private fun known(box: Int = 3, ok: Boolean = true) =
        Mem(b = box, due = now, last = now - Memory.interval(box), lastOk = ok, s = mutableMapOf(Skill.RECOGNISE.code to SkillMem(box, 1)))
    private fun review(st: AppState, seed: Int) = ExerciseFactory(course, st, audioOn = true, now = now, rnd = Random(seed)).session(SessionKind.REVIEW)

    @Test fun atMostEveryFourthTaskIsACard() {
        val st = AppState().apply { words.take(12).forEach { mem[it] = known() } }
        repeat(20) { seed ->
            val steps = review(st, seed)
            assertEquals(12, steps.size)
            assertEquals(3, steps.count { it is Ex.Flash })
            assertEquals(12, steps.map { it.key }.toSet().size)
        }
        st.mem.keys.drop(3).forEach { st.mem.remove(it) }
        assertTrue(review(st, 1).none { it is Ex.Flash }, "a short review is checked by the app")
    }

    @Test fun onlyWordsTheLearnerKnowsWellEnough() {
        val st = AppState().apply { words.take(12).forEach { mem[it] = known(box = 1) } }
        fun cards() = Flashcards.choose(st, st.mem.keys.toList(), now, Random(1))
        assertTrue(cards().isEmpty(), "weak words")
        words.take(12).forEach { st.mem[it] = known(ok = false) }
        assertTrue(cards().isEmpty(), "words answered wrong the last time")
        words.take(12).forEach { st.mem[it] = known().copy(due = now + day) }
        assertTrue(cards().isEmpty(), "words that are not due")
        st.mem.clear()
        repeat(10) { i -> st.mem[course.units[0].sent[i].id] = known() }
        assertTrue(cards().isEmpty(), "sentences")
    }

    /** The learner's own rating is never the only proof: after a card the app asks itself. */
    @Test fun neverTwoCardsInARow() {
        val st = AppState().apply { words.take(12).forEach { mem[it] = known(); log.add(Ans(it, Flashcards.CODE, 2, true, 2, 0)) } }
        assertTrue(Flashcards.choose(st, words.take(12), now, Random(1)).isEmpty())
        words.take(6).forEach { st.log.add(Ans(it, "type", 2, true, 3, 1)) }
        val cards = Flashcards.choose(st, words.take(12), now, Random(1))
        assertEquals(3, cards.size)
        assertTrue(cards.all { it in words.take(6) })
    }

    @Test fun buttonsShowWhatTheAnswerWillDo() {
        for (box in 2..Memory.MAX_BOX) {
            val st = AppState().apply { mem[words[0]] = known(box) }
            for (r in Flashcards.ratings(st, words[0], now)) {
                val copy = AppState().apply { mem[words[0]] = known(box) }
                Memory.answer(copy, words[0], r.grade, Effort.RECALL, now, Skill.ofExercise(Flashcards.CODE))
                assertEquals(r.delay, copy.mem.getValue(words[0]).due - now, "box $box, ${r.grade}")
            }
        }
        val st = AppState().apply { mem[words[0]] = known(3) }
        assertEquals(listOf(0L, 4L, 7L, 15L), Flashcards.ratings(st, words[0], now).map { it.delay / day })
    }

    @Test fun onlyRatingsThatDiffer() {
        val st = AppState().apply { mem[words[0]] = known(Memory.MAX_BOX) }
        assertEquals(listOf(Grade.AGAIN, Grade.GOOD), Flashcards.ratings(st, words[0], now).map { it.grade }, "nothing is longer than two months")
        // the card comes back in the same session after "no": the box cannot rise yet
        st.mem[words[0]] = known(4)
        Memory.answer(st, words[0], Grade.AGAIN, Effort.RECALL, now, Skill.RECOGNISE)
        assertEquals(listOf(0L, 2L), Flashcards.ratings(st, words[0], now + 60_000).map { it.delay / day })
    }

    @Test fun ratingDoesNotProveWriting() {
        val st = AppState().apply { mem[words[0]] = known(3) }
        Memory.answer(st, words[0], Grade.EASY, Effort.RECALL, now, Skill.ofExercise(Flashcards.CODE))
        val m = st.mem.getValue(words[0])
        assertEquals(5, m.b)
        assertEquals(4, m.s.getValue(Skill.RECOGNISE.code).b)
        assertNull(m.s[Skill.WRITE.code])
    }

    // ---------- earlier mistakes ----------
    private val outcome = AnswerOutcome(wasNew = false, wasReview = false, boxBefore = 2, boxAfter = 1)
    private fun wrong(key: String, code: String, given: String?, type: MistakeType? = null) = AppState().apply {
        mem[key] = Mem(b = 1, last = 1, lastOk = false)
        Journal.record(this, key, code, Grade.AGAIN, outcome, 1, 0, type, given)
    }
    private fun mistakes(st: AppState, seed: Int = 1) = ExerciseFactory(course, st, audioOn = true, now = now, rnd = Random(seed)).session(SessionKind.MISTAKES).single()

    @Test fun onlyWrongAnswersAreKept() {
        val st = AppState()
        Journal.record(st, "a", "type", Grade.GOOD, outcome, 0, 0, given = "right")
        Journal.record(st, "a", "type", Grade.AGAIN, outcome, 0, 0, given = "  ")
        Journal.record(st, "a", "type", Grade.AGAIN, outcome, 0, 0, given = " x".repeat(100))
        assertEquals(listOf(null, null), st.log.take(2).map { it.a })
        assertEquals(Journal.ANSWER_MAX, assertNotNull(st.log[2].a).length)
    }

    /** The same thing is asked again, so the earlier answer makes sense next to the task. */
    @Test fun theTaskThatWentWrongComesBack() {
        repeat(10) { seed ->
            assertEquals("mc", mistakes(wrong(words[0], "pick", "słowo01"), seed).code)
            assertEquals("type", mistakes(wrong(words[0], "dict", "wrod"), seed).code)
            assertEquals("mcs", mistakes(wrong(sent, "mcs", "Widzę kota."), seed).code)
            assertEquals("build", mistakes(wrong(sent, "write", "I see"), seed).code)
        }
    }

    @Test fun earlierAnswerFitsTheTask() {
        fun earlier(st: AppState, ex: Ex = mistakes(st)) = EarlierMistake.of(st, ex, course)
        assertEquals("wrod", earlier(wrong(words[0], "type", "wrod"))?.answer)
        val order = assertNotNull(earlier(wrong(sent, "build", "I word00 see today", MistakeType.ORDER)))
        assertEquals("I word00 see today" to MistakeType.ORDER, order.answer to order.type)
        // a sentence with a rule: the type is shown even when the answer belongs to another kind of task
        val st = wrong(sent, "speak", null, MistakeType.ARTICLE_MISSING)
        assertEquals(null to MistakeType.ARTICLE_MISSING, earlier(st)?.let { it.answer to it.type })
        val meaning = wrong(words[0], "mc", "słowo01")
        assertNull(earlier(meaning, Ex.Type(0, course.units[0].words[0], false, words[0])), "a Polish meaning next to a word to write")
        assertNull(earlier(wrong(words[0], Flashcards.CODE, null)))
        assertNull(earlier(wrong(words[0], "type", "wrod").apply { log.add(Ans(words[0], "type", 2, false, 1, 2)) }, Ex.Type(0, course.units[0].words[0], false, words[0])), "corrected since")
    }

    /** A sentence added to the course as another correct version is no longer a mistake. */
    @Test fun acceptedAnswerIsNotShownAsAMistake() {
        assertNull(EarlierMistake.of(wrong(sent, "write", "I see word00 today"), mistakes(wrong(sent, "write", "x")), course))
        assertNull(EarlierMistake.of(wrong(words[0], "type", "Word00"), Ex.Type(0, course.units[0].words[0], false, words[0]), course))
    }

    @Test fun answersSavedByAnOlderVersion() {
        val old = Json.decodeFromString(Ans.serializer(), """{"k":"en.w.mother","x":"type","g":0,"r":true,"b":2,"t":5}""")
        assertNull(old.a)
        assertEquals("mohter", Json.decodeFromString(Ans.serializer(), Json.encodeToString(Ans.serializer(), old.copy(a = "mohter"))).a)
    }
}
