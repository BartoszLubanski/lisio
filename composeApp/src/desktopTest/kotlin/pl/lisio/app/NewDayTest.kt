package pl.lisio.app

import pl.lisio.app.data.Store
import pl.lisio.app.logic.Streak
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.Screen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Android keeps the app in memory for days: a new day must be noticed without a new start (#163). */
class NewDayTest : ScreenShots() {
    private val services = FakeServices()

    private fun learner(): AppController = app(services = services).also { a ->
        a.store.update { it.copy(streak = 30, freezes = 2, lastDay = a.store.today(), dayXp = 18, dayIdx = a.store.today()) }
    }

    private fun later(a: AppController, days: Int) {
        services.clockShift += days * Store.DAY_MS
        a.onResume()
    }

    @Test fun nextMorningStartsWithNoPoints() {
        val a = learner()
        later(a, 1)
        assertEquals(0, a.st.dayXp)
        assertEquals(30, a.st.streak)
        assertFalse(a.streakSaved)
    }

    @Test fun missedDayUsesAFreezeWithoutARestart() {
        val a = learner()
        later(a, 2)
        assertTrue(a.streakSaved)
        assertEquals(1, a.st.freezes)
        a.store.update { Streak.addXp(it, a.store.today(), 10).state }
        assertEquals(31, a.st.streak)
    }

    @Test fun noticeWaitsForTheEndOfAnOpenLesson() {
        val a = learner()
        a.startLesson(0, 0)
        val lesson = assertNotNull(a.lesson)
        later(a, 2)
        assertFalse(a.streakSaved, "nothing covers the open lesson")
        assertSame(lesson, a.lesson)
        assertEquals(Screen.Lesson, a.screen)
        a.goHome()
        assertTrue(a.streakSaved, "the lesson was left, today's is still to do")
    }

    @Test fun noticeWaitsForTheEndOfAPage() {
        val a = learner()
        a.nav.open(Screen.Stats)
        later(a, 2)
        assertFalse(a.streakSaved)
        a.back()
        assertTrue(a.streakSaved)
    }

    @Test fun noticeDoesNotAskForALessonThatIsDone() {
        val a = learner()
        a.startLesson(0, 0)
        later(a, 2)
        var steps = 0
        while (a.screen == Screen.Lesson && steps++ < 200) answer(a.lesson!!, true)
        a.goHome()
        assertFalse(a.streakSaved)
        assertEquals(31, a.st.streak)
        later(a, 1)
        assertTrue(a.streakSaved, "told on the next day")
    }
}
