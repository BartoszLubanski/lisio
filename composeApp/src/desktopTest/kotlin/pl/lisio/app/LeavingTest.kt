package pl.lisio.app

import kotlinx.coroutines.runBlocking
import pl.lisio.app.platform.DesktopBack
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.ExamScreen
import pl.lisio.app.ui.LeaveSheet
import pl.lisio.app.ui.LessonScreen
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.SituationScreen
import pl.lisio.app.ui.Tab
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Back, the back gesture and Esc must not lose answers without a question (#152). They all call [AppController.back]. */
class LeavingTest : ScreenShots() {
    private fun lesson(a: AppController) = a.startLesson(0, 0).let { assertNotNull(a.lesson) }

    private fun exam(a: AppController) = a.startExam(0).let { assertNotNull(a.exam) }

    private fun conversation(a: AppController) = a.startSituation(1).let { assertNotNull(a.situation) }

    /** Back asks, back again goes on with the same task, and only the answer "leave" ends it. */
    private fun asks(a: AppController, task: Any) {
        val screen = a.screen
        a.back()
        assertSame(task, a.leaveQuestion)
        assertEquals(screen, a.screen, "nothing is lost while the question is open")
        a.back()
        assertNull(a.leaveQuestion, "the second back closes the question")
        assertEquals(screen, a.screen)
        a.back()
        a.goHome()
        assertEquals(Screen.Home, a.screen)
        assertNull(a.leaveQuestion)
    }

    private fun goesHome(a: AppController) {
        a.back()
        assertNull(a.leaveQuestion)
        assertEquals(Screen.Home, a.screen)
    }

    @Test fun unfinishedLessonAsks() {
        val a = app()
        val lc = lesson(a)
        answer(lc, true)
        asks(a, lc)
        // without hearts the lesson can still be continued, so its answers count as well
        val noHearts = lesson(a)
        var steps = 0
        while (!noHearts.outOfHearts && steps++ < 200) answer(noHearts, false)
        assertTrue(noHearts.outOfHearts)
        asks(a, noHearts)
    }

    @Test fun finishedLessonGoesHome() {
        val a = app()
        val lc = lesson(a)
        a.back()
        var steps = 0
        while (a.screen == Screen.Lesson && steps++ < 200) answer(lc, true)
        assertTrue(a.screen is Screen.Done)
        assertNull(a.leaveQuestion, "a question left open goes away with the lesson")
        goesHome(a)
    }

    @Test fun runningExamAsks() {
        val a = app()
        val intro = exam(a)
        assertFalse(intro.started)
        goesHome(a)
        val s = exam(a)
        s.started = true
        asks(a, s)
        val done = exam(a)
        done.started = true
        repeat(done.questions.size) { done.answer("") }
        assertNotNull(done.score)
        goesHome(a)
    }

    @Test fun startedConversationAsks() {
        val a = app()
        val s = conversation(a)
        runBlocking { s.start() }
        goesHome(a) // nothing was said yet
        val said = conversation(a)
        runBlocking {
            said.start()
            said.answer("One coffee, please.")
        }
        asks(a, said)
        val done = conversation(a)
        runBlocking {
            done.start()
            done.situation.turns.forEach {
                done.answer(it.model)
                done.advance()
            }
        }
        assertTrue(done.finished)
        goesHome(a)
    }

    @Test fun runningSpeedRoundAsks() {
        val a = busy(ThemeMode.LIGHT)
        a.startSpeedRound()
        goesHome(a) // the page with the rules
        a.startSpeedRound()
        val s = assertNotNull(a.speed)
        s.started = true
        asks(a, s)
    }

    @Test fun otherScreensGoBackAtOnce() {
        val a = app()
        assertFalse(a.canGoBack, "on the learning path back closes the app")
        a.nav.home(Tab.Words)
        assertTrue(a.canGoBack)
        a.back()
        assertEquals(Tab.Learn, a.tab)
        for (screen in listOf(Screen.Stats, Screen.Achievements, Screen.CourseMap)) {
            a.nav.start(screen)
            goesHome(a)
        }
    }

    /** The sheet about a missing voice lies on top of everything, so back closes it first. */
    @Test fun voiceSheetClosesFirst() {
        val a = app()
        val lc = lesson(a)
        a.voiceHelp = true
        a.back()
        assertFalse(a.voiceHelp)
        assertNull(a.leaveQuestion)
        assertSame(lc, a.lesson)
    }

    /** Esc reaches [AppController.back] through the handler of the running app. */
    @Test fun escAsksOnDesktop() {
        val a = app()
        val lc = lesson(a)
        shot("leave-esc", width = Device.S24.w, height = Device.S24.h, midway = { assertTrue(DesktopBack.dispatch()) }) { Root(a) }
        assertSame(lc, a.leaveQuestion)
        shot("leave-esc-twice", width = Device.S24.w, height = Device.S24.h, midway = { assertTrue(DesktopBack.dispatch()) }) { Root(a) }
        assertNull(a.leaveQuestion)
        assertSame(lc, a.lesson)
    }

    @Test fun leaveSheets() {
        everywhere("leave-lesson") { a ->
            val lc = a.lesson ?: lesson(a).also { a.back() }
            LessonScreen(a, lc)
            LeaveSheet(a)
        }
        everywhere("leave-exam") { a ->
            val s = a.exam ?: exam(a).also {
                it.started = true
                a.back()
            }
            ExamScreen(a, s)
            LeaveSheet(a)
        }
        everywhere("leave-conversation") { a ->
            val s = a.situation ?: conversation(a).also {
                runBlocking {
                    it.start()
                    it.answer("One coffee, please.")
                }
                a.back()
            }
            SituationScreen(a, s)
            LeaveSheet(a)
        }
    }
}
