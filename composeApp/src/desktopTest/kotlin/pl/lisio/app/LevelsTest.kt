package pl.lisio.app

import pl.lisio.app.data.Mem
import pl.lisio.app.data.Store
import pl.lisio.app.data.UnitCheck
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.LevelFile
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.PathTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Two levels of one course (#222). The last three units of A1 play the second level, the others the first one. */
class LevelsTest : ScreenShots() {
    private val first = course.copy(units = course.units.dropLast(3))
    private val second = course.copy(level = "A2", units = course.units.takeLast(3), exam = null)
    private val info = CourseInfo("en", listOf(LevelFile("A1", ""), LevelFile("A2", ""), LevelFile("B1", "", visible = false)))

    private fun onSecondLevel(): AppController {
        val services = FakeServices(null)
        val store = Store(services).apply { update { it.copy(onboarded = true).withLevel("A2") } }
        return AppController(services, store, info, second, earlier = listOf(first))
    }

    /** Remembers the first [n] words of the first level a month ago, so all of them are due. */
    private fun AppController.learnBefore(n: Int): List<String> {
        val words = first.units.flatMap { it.words }.take(n).map { it.id }
        store.update { st -> st.copy(mem = st.mem + words.associateWith { Mem(b = 3, due = 1, last = 1, f = 1) }) }
        return words
    }

    @Test fun wordsOfTheLevelBeforeKeepComingBack() {
        val a = onSecondLevel()
        val before = a.learnBefore(20)
        assertEquals(20, a.dueCount())
        assertEquals(20, a.learnedCount())
        assertTrue(a.speedReady)
        a.startSession(SessionKind.REVIEW)
        val asked = a.lesson!!.queue.mapNotNull { it.key }
        assertTrue(asked.size >= 8 && before.containsAll(asked), "$asked")
        a.goHome()
        a.startLesson(0, 1, warmUp = true) // the warm-up of a new lesson as well
        assertTrue(a.lesson!!.queue.take(3).all { it.key in before })
        assertEquals("A2", a.course!!.level)
    }

    @Test fun lessonsAreFromTheChosenLevel() {
        val a = onSecondLevel()
        assertEquals(0 to 0, a.firstOpen())
        a.startLesson(0, 1)
        assertTrue(
            a.lesson!!.queue.mapNotNull { it.key }.filter { Memory.kindOf(it) == 'w' }.all { key ->
                second.units[0].words.any { it.id == key }
            },
        )
        assertEquals(second.units, a.known.units.take(3)) // the same index in both
    }

    @Test fun theMasteryCheckOfTheLevelBeforeIsNotLost() {
        val a = onSecondLevel()
        val last = first.units.last()
        a.store.update { st -> st.copy(checks = st.checks + (last.id to UnitCheck(due = 1))) }
        val unit = assertNotNull(a.waitingCheck())
        assertEquals(last.id, a.known.units[unit].id)
        a.startUnitCheck(unit)
        assertEquals(LessonMode.Check(unit), a.lesson!!.mode)
        shot("levels-check") { Root(a) }
    }

    @Test fun onlyFinishedLevelsCanBeChosen() {
        val a = onSecondLevel()
        assertEquals(listOf("A1", "A2"), a.levels)
        assertNull(a.nextLevel)
        a.store.update { it.withLevel("A1") }
        assertEquals("A2", a.nextLevel)
        assertNull(a.course) // until the content of that level is loaded
        assertEquals(listOf("A1", "A2", "B1"), info.ready(hidden = true).map { it.level })
    }

    @Test fun pathOfTheSecondLevel() = shot("levels-path") { PathTab(onSecondLevel()) }
}
