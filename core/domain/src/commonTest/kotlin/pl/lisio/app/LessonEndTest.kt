package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.CoursePath
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.FinishedLesson
import pl.lisio.app.logic.LessonEnd
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.LessonOutcome
import pl.lisio.app.logic.LessonState
import pl.lisio.app.logic.Mastery
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.PlacementTest
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.UnitSteps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a finished lesson changes in the progress (#321). */
class LessonEndTest {
    private val course = EngineV2Test.testCourse(2)
    private val today = 20_000L
    private val now = today * Memory.DAY
    private val end = LessonEnd(course, course, written = true, today, now)
    private val last = UnitSteps.LESSONS - 1

    private val tasks = course.units[0].words.take(4).map { Ex.Type(0, it, dictation = false, key = it.id) }
    private fun right(count: Int = tasks.size) = tasks.indices.fold(LessonState(tasks, repeats = false)) { s, i ->
        (if (i < count) s.right() else s.wrong()).next()
    }

    private fun lesson(unit: Int, step: Int, state: LessonState = right(), replay: Boolean = false) =
        FinishedLesson(LessonMode.Lesson(unit, step, replay), state, seconds = 90)

    /** Every lesson is done except the ones in [missing]. */
    private fun doneBut(vararg missing: Pair<Int, Int>) = AppState(
        unlockAll = false,
        done = course.units.indices
            .flatMap { unit -> (0..last).map { unit to it } }
            .filter { it !in missing }
            .map { (unit, step) -> Memory.lessonKey(course, unit, step) }
            .toSet(),
    )

    @Test fun pointsDependOnTheKindAndOnMistakes() {
        assertEquals(15, lesson(0, 0).xp)
        assertEquals(10, lesson(0, 0, right(3)).xp)
        assertEquals(10, lesson(0, 0, replay = true).xp)
        assertEquals(5, lesson(0, 0, right(3), replay = true).xp)
        assertEquals(15, FinishedLesson(LessonMode.Session(SessionKind.REVIEW), right(), 60).xp)
        assertEquals(10, FinishedLesson(LessonMode.Placement(PlacementTest(2)), right(), 60).xp, "a test of what is known already")
    }

    @Test fun aLessonIsSavedWithItsTime() {
        val (st, outcome) = end.save(AppState(unlockAll = false), lesson(0, 0))
        assertTrue(CoursePath(course, st).isDone(0, 0))
        assertEquals(listOf(1, 1, 90), listOf(st.lessons, st.perfectLessons, st.days.getValue(today).seconds))
        assertEquals(LessonOutcome(), outcome)
        assertTrue(st.checks.isEmpty(), "the unit is not over")
        assertEquals(0, end.save(AppState(), lesson(0, 0, right(3))).state.perfectLessons)
    }

    @Test fun theLastLessonOfAUnitPlansItsCheck() {
        val (st, outcome) = end.save(doneBut(0 to last, 1 to 0), lesson(0, last))
        assertTrue(outcome.unitDone)
        assertFalse(outcome.levelDone)
        assertEquals(setOf(course.units[0].id), st.checks.keys)

        val again = end.save(st, lesson(0, last, replay = true))
        assertFalse(again.result.unitDone, "it was done before")
        assertEquals(st.checks, again.state.checks)
    }

    @Test fun theLastLessonEndsTheLevel() {
        val before = doneBut(1 to last)
        val (st, outcome) = end.save(before, lesson(1, last))
        assertTrue(outcome.levelDone)
        assertEquals(1, st.levelsDone)

        val unfinished = LessonEnd(course, course, written = false, today, now)
        assertFalse(unfinished.save(before, lesson(1, last)).result.levelDone, "more units will come")
    }

    @Test fun whatWasPutOffHoldsTheLevelUp() {
        val word = course.units[1].words[0].id
        val quiet = lesson(1, last).copy(putOff = listOf(QuietSkill.LISTEN to word))
        val (st, outcome) = end.save(doneBut(1 to last), quiet)
        assertTrue(outcome.unitDone)
        assertFalse(outcome.levelDone)
        assertEquals(1, st.postponed.size)

        // the session that catches up ends the level
        val session = FinishedLesson(LessonMode.Session(SessionKind.CATCH_UP_LISTEN), right(), 60, hadPostponed = true)
        assertFalse(end.save(st, session).result.levelDone, "it still waits")
        val caughtUp = end.save(st.copy(postponed = emptySet()), session)
        assertTrue(caughtUp.result.levelDone)
        assertEquals(1, caughtUp.state.sessions)
        assertFalse(end.save(caughtUp.state, session.copy(hadPostponed = false)).result.levelDone, "a level ends once")
    }

    @Test fun aCheckConfirmsTheUnit() {
        val check = FinishedLesson(LessonMode.Check(0), right(), 60)
        val (st, outcome) = end.save(AppState(), check)
        assertTrue(outcome.confirmed && Mastery.passed(st, course.units[0].id))
        assertFalse(end.save(AppState(), check.copy(state = right(2))).result.confirmed)
    }

    @Test fun thePlacementTestSkipsWhatIsKnown() {
        val test = PlacementTest(2)
        while (!test.finished) test.answer(test.currentUnit == 0)
        assertEquals(1, test.result)
        val (st, _) = end.save(AppState(unlockAll = false), FinishedLesson(LessonMode.Placement(test), right(), 60))
        assertEquals(1 to 0, CoursePath(course, st).next())
        assertTrue(st.progress.placementDone)
        assertTrue(course.units[0].words.all { it.id in st.mem })
    }
}
