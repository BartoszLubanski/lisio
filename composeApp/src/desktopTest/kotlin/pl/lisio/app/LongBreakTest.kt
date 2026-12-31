package pl.lisio.app

import pl.lisio.app.data.Mem
import pl.lisio.app.logic.Achievements
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Plan
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.DoneScreen
import pl.lisio.app.ui.HomeScreen
import pl.lisio.app.ui.LESSONS_PER_UNIT
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.Tab
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A learner who comes back after a month finds hundreds of due words, but is not stuck in reviews (#183). */
class LongBreakTest : ScreenShots() {
    private fun back(theme: String = ThemeMode.LIGHT): AppController {
        val a = app(theme)
        course.units.take(25).forEachIndexed { ui, u ->
            repeat(LESSONS_PER_UNIT) { a.store.update { st -> st.copy(done = st.done + Memory.lessonKey(course, ui, it)) } }
            u.words.forEach {
                a.store.update { st ->
                    st.copy(
                        mem =
                        st.mem + (
                            it.id to Mem(b = 3, due = a.now() - 20 * Memory.DAY, last = a.now() - 28 * Memory.DAY, n = 4, lastOk = true)
                            ),
                    )
                }
            }
        }
        a.store.change { Achievements.check(it, a.now()) } // the badges were earned before the break
        return a
    }

    private fun AppController.review() {
        startPlan()
        val lc = lesson!!
        var steps = 0
        while (screen == Screen.Lesson) {
            assertTrue(steps++ < 100)
            answer(lc, true)
        }
    }

    @Test fun threeReviewsThenANewLesson() {
        val a = back()
        val before = a.dueCount()
        assertTrue(before > 200)
        var sessions = 0
        while (a.plan() is Plan.Review) {
            assertTrue(++sessions < 10, "reviews do not end")
            a.review()
        }
        assertEquals(3, sessions)
        assertIs<Plan.Lesson>(a.plan())
        assertEquals(before - 36, a.dueCount(), "the rest still waits, nothing is dropped")
    }

    @Test fun screens() {
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            val a = back(theme)
            shot("break-home-$theme", theme, width = Device.S24.w, height = Device.S24.h) { HomeScreen(a) }
            shot("break-home-small-$theme", theme, width = Device.SMALL.w, height = Device.SMALL.h) { HomeScreen(a) }
            device("break-home", Device.WIDE, theme) { HomeScreen(a) }
            a.nav.home(Tab.Train)
            shot("break-train-$theme", theme, width = Device.S24.w, height = Device.S24.h) { HomeScreen(a) }
            a.review()
            val done = assertIs<Screen.Done>(a.screen)
            shot("break-done-$theme", theme, width = Device.S24.w, height = Device.S24.h) { DoneScreen(a, done.result) }
        }
    }
}
