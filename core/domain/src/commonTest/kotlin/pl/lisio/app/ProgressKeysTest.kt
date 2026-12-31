package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Memory
import kotlin.test.*

/** Progress is keyed by stable content IDs (ADR-0004), so editing the content order keeps it attached. */
class ProgressKeysTest {
    @Test
    fun reorderingContentKeepsProgressOnTheSameItems() {
        val course = EngineV2Test.testCourse(2)
        var st = AppState()
        val key = Memory.keyWord(course, 0, 3)
        st = Memory.answer(st, key, Grade.GOOD, Effort.RECALL, now = 0).state
        st = st.copy(done = st.done + Memory.lessonKey(course, 1, 2))

        // new content version: words of unit 0 reversed, units swapped
        val u0 = course.units[0].let { it.copy(words = it.words.reversed()) }
        val edited = course.copy(units = listOf(course.units[1], u0))

        val ref = Memory.parse(key, edited)!!
        assertEquals(1, ref.unit)
        assertEquals("word03", edited.units[ref.unit].words[ref.index].text)
        assertEquals(listOf(key), Memory.levelKeys(st, edited))
        assertTrue(Memory.lessonKey(edited, 0, 2) in st.done) // the old unit 1 is now first
    }

    @Test
    fun itemKindComesFromTheId() {
        assertEquals('w', Memory.kindOf("en.w.mother"))
        assertEquals('s', Memory.kindOf("en.s.u04.01"))
        assertEquals('g', Memory.kindOf("en.g.u04.01"))
        assertNull(Memory.kindOf("en.u04.family"))
        assertNull(Memory.kindOf("w|A1|0|0"))
    }
}
