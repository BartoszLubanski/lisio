package pl.lisio.app

import kotlinx.coroutines.runBlocking
import pl.lisio.app.logic.Achievements
import pl.lisio.app.logic.Memory
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.ExamScreen
import pl.lisio.app.ui.ExamSession
import pl.lisio.app.ui.LESSONS_PER_UNIT
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.SituationScreen
import pl.lisio.app.ui.SituationSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Exams and conversations show what the learner earned, like lessons do (#174). */
class RewardsTest : ScreenShots() {
    private fun exam(a: AppController, section: Int?, right: Boolean): ExamSession {
        a.startExam(section)
        val e = assertNotNull(a.exam)
        e.started = true
        while (e.score == null) e.answer(if (right) e.questions[e.idx].answer else "")
        return e
    }

    private fun conversation(a: AppController): SituationSession {
        a.startSituation(1)
        val s = assertNotNull(a.situation)
        runBlocking {
            s.start()
            s.situation.turns.forEach {
                s.answer(it.model)
                s.advance()
            }
        }
        assertTrue(s.finished)
        a.finishSituation(s)
        return s
    }

    @Test fun finalExamUnlocksTheLevelOnce() {
        val a = app()
        course.units.indices.forEach { ui ->
            repeat(LESSONS_PER_UNIT) {
                a.store.update { st ->
                    st.copy(done = st.done + Memory.lessonKey(course, ui, it))
                }
            }
        }
        a.store.change { Achievements.check(it, a.now()) }
        val first = exam(a, null, right = true)
        assertTrue("level_done" in first.rewards!!.achievements)
        shot("rewards-exam-first", width = Device.S24.w, height = Device.S24.h) { ExamScreen(a, first) }
        assertFalse(exam(a, null, right = true).rewards!!.special, "the goal and the badge were shown the first time")
    }

    @Test fun sectionTestReachesTheGoal() {
        val a = app()
        a.store.update { it.copy(goal = 10) }
        val e = exam(a, 0, right = true)
        assertTrue(e.rewards!!.goalHit)
        shot("rewards-goal-after-test", width = Device.S24.w, height = Device.S24.h) { ExamScreen(a, e) }
    }

    @Test fun failedTestShowsOnlyItsResult() {
        val a = app()
        val e = exam(a, 0, right = false)
        assertFalse(e.rewards!!.special)
        assertEquals(0, a.st.streak, "nothing was right, so the day does not count")
        shot("rewards-failed-test", width = Device.S24.w, height = Device.S24.h) { ExamScreen(a, e) }
    }

    @Test fun conversationReachesTheGoalAndIsRewardedOnce() {
        val a = app()
        a.store.update { it.copy(goal = 10) }
        val s = conversation(a)
        a.finishSituation(s) // a double tap
        assertEquals(15, a.st.xp)
        assertEquals(1, a.st.sessions)
        a.back()
        assertEquals(Screen.RealLife, a.screen, "the goal is shown first")
        assertTrue(s.celebrating)
        shot("rewards-goal-after-conversation", width = Device.S24.w, height = Device.S24.h) { SituationScreen(a, s) }
        a.back()
        assertEquals(Screen.Home, a.screen)
    }

    @Test fun conversationWithoutAnythingNewGoesHome() {
        val a = app()
        a.store.update { it.copy(goal = 50) }
        conversation(a)
        a.leaveSituation()
        assertEquals(Screen.Home, a.screen)
    }
}
