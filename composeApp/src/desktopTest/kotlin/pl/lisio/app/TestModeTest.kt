package pl.lisio.app

import pl.lisio.app.data.Store
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.LESSONS_PER_UNIT
import pl.lisio.app.ui.Screen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** "Everything unlocked" is for people who work on the app; learners go through the lessons in order (#236). */
class TestModeTest : ScreenShots() {
    private fun open(services: FakeServices) = AppController(services, Store(services), CourseCatalog.default, course, null, null)

    @Test fun aNewLearnerGoesInOrder() {
        val a = open(FakeServices())
        assertFalse(a.st.unlockAll)
        assertTrue(a.available(0, 0))
        assertFalse(a.available(0, 1) || a.available(1, 0))
        a.startLesson(0, 0)
        val lc = a.lesson!!
        var n = 0
        while (a.lesson === lc && a.screen is Screen.Lesson && n++ < 80) answer(lc, true)
        assertTrue(a.isDone(0, 0) && a.available(0, 1), "the next lesson opens")
        assertFalse(a.available(0, 2))
    }

    @Test fun aDebugBuildStartsUnlocked() {
        val a = open(FakeServices().also { it.debugBuild = true })
        assertTrue(a.st.unlockAll && a.available(course.units.lastIndex, LESSONS_PER_UNIT - 1))
    }

    /** Progress saved before has everything open, and nobody loses that. */
    @Test fun savedProgressKeepsItsSetting() {
        for (saved in listOf(true, false)) {
            val services = FakeServices()
            Store(services).update { it.copy(onboarded = true, unlockAll = saved) }
            assertEquals(saved, Store(services).state.unlockAll)
        }
    }

    /** A fresh start is not a choice: it must not win with the setting from another device. */
    @Test fun theStartIsNotAChange() {
        val services = FakeServices()
        Store(services).update { it.copy(onboarded = true) }
        assertTrue("settings" !in Store(services).state.changed)
    }

    @Test fun thePlacementTestOpensItsUnit() {
        val a = open(FakeServices())
        a.startSession(SessionKind.PLACEMENT)
        val lc = a.lesson!!
        val test = (lc.mode as LessonMode.Placement).test
        var n = 0
        while (a.screen is Screen.Lesson && n++ < 80) answer(lc, test.currentUnit < 10)
        assertEquals(10 to 0, a.firstOpen())
        assertTrue(a.available(10, 0))
        assertFalse(a.available(10, 1))
    }
}
