package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Mem
import pl.lisio.app.data.SkillMem
import pl.lisio.app.logic.*
import pl.lisio.app.model.Sentence
import kotlin.random.Random
import kotlin.test.*

/** Reviews ask for a word inside a sentence that was not in the lessons (#117). */
class ContextTest {
    private val base = EngineV2Test.testCourse(2)
    private val key = base.units[0].words[0].id
    private val extra = listOf("Two foos sleep.", "The foos eat.").mapIndexed { i, en ->
        Sentence(en, "pl$i", "en.x.u01.0${i + 1}", words = mapOf(key to "foos"))
    }
    private val course = base.copy(units = base.units.mapIndexed { i, u -> if (i == 0) u.copy(more = extra) else u })
    private fun state(weakest: Skill, box: Int = 3): AppState {
        val skills = listOf(Skill.WRITE, Skill.HEAR, Skill.RECOGNISE).associate {
            it.code to SkillMem(if (it == weakest || (it == Skill.RECOGNISE && box < 2)) 1 else 3)
        }
        return AppState(mem = mapOf(key to Mem(b = box, s = skills)))
    }
    private fun review(st: AppState, seed: Int = 1) = assertNotNull(
        ExerciseFactory(course, st, audioOn = true, now = 0, rnd = Random(seed)).adaptive(key),
    )

    @Test fun strongWordIsWrittenInANewSentence() {
        val ex = review(state(Skill.WRITE)) as Ex.Type
        assertEquals("foos", ex.w.text)
        assertEquals(key, ex.key)
        assertTrue(ex.w.alts.isEmpty(), "variants of the base form do not fit an inflected gap")
        assertTrue(ex.extraSentence in extra.map { it.id })
    }

    @Test fun recognitionFillsTheRightGap() {
        val ex = review(state(Skill.RECOGNISE)) as Ex.Fill
        assertEquals("foos", ex.ans)
        assertEquals(key, ex.key)
        assertEquals(ex.toks[ex.blank], ex.ans)
        assertEquals(ex.s.id, ex.extraSentence)
    }

    @Test fun unseenSentenceComesFirst() {
        var st = state(Skill.WRITE).copy(met = setOf(extra[0].id))
        repeat(10) { assertEquals(extra[1].id, review(st, it).extraSentence) }
        st = st.copy(met = st.met + extra[1].id)
        assertEquals(2, (0..30).map { review(st, it).extraSentence == null }.toSet().size, "later both forms are used")
    }

    @Test fun weakWordAndHearingStayWithoutContext() {
        repeat(10) { assertNull(review(state(Skill.WRITE, box = 1), it).extraSentence) }
        assertNull(review(state(Skill.HEAR)).extraSentence)
    }
}
