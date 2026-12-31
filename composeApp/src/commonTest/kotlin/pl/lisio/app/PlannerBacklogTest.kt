package pl.lisio.app

import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.Planner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Coming back after a long break (#183). */
class PlannerBacklogTest {
    private fun plan(
        due: Int,
        reviewed: Int,
        newToday: Int = 0,
        next: Pair<Int, Int>? = 3 to 1,
        exam: Boolean = false,
        postponed: Int = 0,
        check: Int? = null,
    ) = Planner.recommend(
        due,
        newToday,
        newPerDay = 30,
        next = next,
        examPending = exam,
        postponed = postponed,
        check = check,
        reviewedToday = reviewed,
    )

    @Test fun lessonAfterADayOfReviews() {
        for (reviewed in listOf(0, 12, 24, 35)) assertEquals(Plan.Review(300), plan(300, reviewed))
        assertEquals(Plan.Lesson(3, 1, warmUp = 3), plan(264, reviewed = 36))
        assertEquals(Plan.Check(2), plan(264, reviewed = 36, check = 2))
    }

    @Test fun reviewsComeBackAfterTheNewMaterial() {
        assertEquals(Plan.Review(250), plan(250, reviewed = 40, newToday = 30))
        assertEquals(Plan.Rest, plan(0, reviewed = 40, newToday = 30))
    }

    @Test fun ordinaryDayIsAsBefore() {
        assertEquals(Plan.Review(20), plan(20, reviewed = 0))
        assertEquals(Plan.Lesson(3, 1, warmUp = 3), plan(8, reviewed = 12))
    }

    @Test fun nothingBlocksTheEndOfTheLevel() {
        assertEquals(Plan.Review(300), plan(300, reviewed = 0, next = null, exam = true, postponed = 4))
        assertEquals(Plan.CatchUp(4), plan(264, reviewed = 36, next = null, exam = true, postponed = 4))
        assertEquals(Plan.Exam, plan(264, reviewed = 36, next = null, exam = true))
        assertEquals(Plan.Review(264), plan(264, reviewed = 36, next = null), "nothing else is left")
    }

    @Test fun backlogIsMoreThanADay() {
        assertFalse(Planner.backlog(36))
        assertTrue(Planner.backlog(37))
    }
}
