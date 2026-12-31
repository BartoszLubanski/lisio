package pl.lisio.app

import pl.lisio.app.data.StateStorage
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.Screen
import kotlin.test.*

/** Whatever the learner does is saved at once: the system may close the app at any moment (#256). */
class SavedAtOnceTest : ScreenShots() {
    private val services = FakeServices()
    private val a = app(services = services).also { it.store.update { it.copy(unlockAll = true, hearts = false) } }

    private fun assertSaved(what: String, a: AppController = this.a) =
        assertEquals(StateStorage.encode(a.st), services.saved[StateStorage.KEY], "$what waits unsaved")

    @Test fun answerToAPostponedStoryQuestion() {
        a.startLesson(3, 5)
        val first = assertNotNull(a.lesson)
        while (first.current !is Ex.Sq) first.cardNext()
        first.showStoryText()
        val put = a.postponed(QuietSkill.LISTEN)
        assertTrue(put > 0)
        a.startCatchUp()
        val again = assertNotNull(a.lesson)
        assertTrue((again.current as Ex.Sq).byEar)
        again.submit(true)
        assertEquals(put - 1, a.postponed(QuietSkill.LISTEN))
        assertSaved("the settled question")
    }

    @Test fun everyStepOfALesson() {
        for (lesson in 0..5) {
            a.startLesson(0, lesson)
            val lc = assertNotNull(a.lesson)
            var step = 0
            while (a.screen == Screen.Lesson) {
                answer(lc, step % 4 != 0)
                assertSaved("lesson $lesson, step ${step++}")
            }
        }
        assertEquals(6, a.st.lessons)
    }

    @Test fun endOfAnExam() {
        a.startExam(0)
        val exam = assertNotNull(a.exam)
        exam.started = true
        while (exam.score == null) exam.answer(exam.questions[exam.idx].answer)
        assertTrue(exam.firstPass)
        assertSaved("the exam")
    }

    @Test fun endOfASpeedRound() {
        val words = course.units.take(4).flatMap { it.words }
        a.store.update { words.fold(it) { st, w -> Memory.mark(st, w.id, true, 0) } }
        a.startSpeedRound()
        val s = assertNotNull(a.speed)
        s.started = true
        repeat(5) {
            a.answerSpeedRound(s, it % s.question.options.size)
            assertEquals(it + 1, s.answered)
            assertSaved("answer $it")
            while (s.chosen != null) s.tick(100)
        }
        a.finishSpeedRound(s)
        assertEquals(1, a.st.sessions)
        assertSaved("the speed round")
    }

    @Test fun endOfAConversation() {
        a.startSituation(0)
        a.finishSituation(assertNotNull(a.situation))
        assertEquals(1, a.st.situations.size)
        assertSaved("the conversation")
    }
}
