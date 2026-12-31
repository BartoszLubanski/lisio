package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.CoursePath
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Postponed
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.model.Reading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is done, open and next on the path (#321). */
class CoursePathTest {
    /** Three units; the first two have also a text to read, a step added later (#290). */
    private val course = EngineV2Test.testCourse(3).let { c ->
        val text = Reading("r", "T", "", lines = emptyList(), q = emptyList())
        c.copy(units = c.units.mapIndexed { i, u -> if (i < 2) u.copy(read = text) else u })
    }
    private val lessons = 0 until UnitSteps.LESSONS

    private fun path(vararg done: Pair<Int, Int>, change: (AppState) -> AppState = { it }): CoursePath {
        val keys = done.map { (unit, step) -> Memory.lessonKey(course, unit, step) }.toSet()
        return CoursePath(course, change(AppState(done = keys, unlockAll = false)))
    }

    private fun lessonsOf(vararg units: Int) = units.flatMap { unit -> lessons.map { unit to it } }.toTypedArray()

    @Test fun lessonsOpenOneByOne() {
        val new = path()
        assertEquals(0 to 0, new.next())
        assertTrue(new.available(0, 0))
        assertFalse(new.available(0, 1) || new.available(1, 0) || new.available(0, UnitSteps.READING))

        val path = path(0 to 0)
        assertTrue(path.available(0, 0) && path.available(0, 1))
        assertFalse(path.available(0, 2))
        assertEquals(0 to 1, path.next())
        assertEquals(1, path.stepsDone(0))
    }

    @Test fun theSixLessonsOpenTheNextUnit() {
        val path = path(*lessonsOf(0))
        assertTrue(path.lessonsDone(0))
        assertFalse(path.unitDone(0), "the text waits")
        assertTrue(path.available(1, 0) && path.available(0, UnitSteps.READING))
        assertEquals(0 to UnitSteps.READING, path.next(), "the unit is still the last one reached")
    }

    /** What a unit got later does not call back somebody who is further on. */
    @Test fun unitsLeftBehindAskOnlyForLessons() {
        assertEquals(1 to 1, path(*lessonsOf(0), 1 to 0).next())
        val gap = lessonsOf(0).filter { it != 0 to 3 }.toTypedArray()
        assertEquals(0 to 3, path(*gap, 1 to 0).next())
    }

    @Test fun withEverythingUnlockedItGoesOnFromTheChosenLesson() {
        val open: (AppState) -> AppState = { it.copy(unlockAll = true) }
        assertTrue(path(change = open).available(2, 5))
        assertEquals(0 to 0, path(change = open).next())
        assertEquals(1 to 3, path(change = open).next(chosen = 1 to 3), "left, so it still waits")
        assertEquals(1 to 4, path(0 to 0, 1 to 3, change = open).next(), "after the one finished last")
        assertEquals(0 to 0, path(*lessonsOf(2), change = open).next(), "after the end comes what was left out")
        assertNull(path(*lessonsOf(0, 1, 2), change = open).next(chosen = 2 to 5), "texts of earlier units call nobody back")
    }

    @Test fun aLevelWithoutAnExamEndsWithItsLessons() {
        assertFalse(path(*lessonsOf(0, 1)).finished)
        assertTrue(path(*lessonsOf(0, 1, 2)).finished)
        val word = course.units[0].words[0].id
        val later = path(*lessonsOf(0, 1, 2)) { Postponed.add(it, QuietSkill.LISTEN, word) }
        assertEquals(1, later.postponed)
        assertFalse(later.finished, "a task put off has to be done first")
        assertFalse(later.examPending || later.examLocked, "this course has no exam")
    }

    @Test fun aUnitThatDoesNotExistHasNoSteps() {
        assertEquals(emptyList(), path().steps(7))
    }
}
