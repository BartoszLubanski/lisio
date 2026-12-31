package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.*
import kotlin.random.Random
import kotlin.test.*

class MasteryTest {
    private val course = EngineV2Test.testCourse(3)
    private val day = Memory.DAY
    private val id = course.units[1].id

    @Test fun checkWaitsSomeDays() {
        var st = AppState()
        assertNull(Mastery.waiting(st, course, 0))
        st = Mastery.schedule(st, id, 0)
        assertNull(Mastery.waiting(st, course, 2 * day))
        assertEquals(1, Mastery.waiting(st, course, 3 * day))
        st = Mastery.schedule(st, id, 3 * day)
        assertEquals(1, Mastery.waiting(st, course, 3 * day), "repeating a lesson does not move the check")
    }

    @Test fun unfinishedCheckComesBackTheNextDay() {
        var st = AppState()
        st = Mastery.schedule(st, id, 0)
        st = Mastery.open(st, id, 3 * day)
        assertNull(Mastery.waiting(st, course, 3 * day))
        assertEquals(1, Mastery.waiting(st, course, 4 * day))
    }

    @Test fun threeQuartersConfirmTheUnit() {
        val l = Learner()
        assertFalse(l.change { Mastery.finish(it, id, ok = 5, total = 8, now = 0) })
        assertFalse(Mastery.passed(l.st, id))
        assertEquals(1, Mastery.waiting(l.st, course, 2 * day))
        assertTrue(l.change { Mastery.finish(it, id, ok = 6, total = 8, now = 2 * day) })
        assertNull(Mastery.waiting(l.st, course, 90 * day))
        assertFalse(l.change { Mastery.finish(it, id, ok = 0, total = 8, now = 3 * day) })
        assertTrue(Mastery.passed(l.st, id), "a confirmation stays")
        assertFalse(l.change { Mastery.finish(it, "x", ok = 0, total = 0, now = 0) })
    }

    @Test fun checkIsWrittenFromMemory() {
        val steps = ExerciseFactory(course, AppState(), audioOn = false, now = 0, rnd = Random(2)).unitCheck(1)
        assertEquals(Mastery.TASKS, steps.size)
        assertEquals(steps.size, steps.mapNotNull { it.key }.toSet().size)
        assertTrue(steps.filter { it !is Ex.Gq }.all { it.effort == Effort.RECALL })
        assertTrue(steps.none { it.needsListening() || it.needsSpeaking() })
    }

    @Test fun plannerOffersTheCheckBeforeNewMaterial() {
        fun plan(due: Int = 0, check: Int? = 1) = Planner.recommend(due, newToday = 0, newPerDay = 30, next = 2 to 1, check = check)
        assertEquals(Plan.Check(1), plan())
        assertEquals(Plan.Review(20), plan(due = 20))
        assertEquals(Plan.Lesson(2, 1, warmUp = 0), plan(check = null))
    }
}
