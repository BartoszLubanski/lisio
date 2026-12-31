package pl.lisio.app

import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.ExamSkill
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Skill
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.ExamScreen
import pl.lisio.app.ui.ExamSession
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Sound settings, exam skills and learning time (#165). */
class QuietAndTimeTest : ScreenShots() {
    private val services = FakeServices()

    private fun lesson(a: AppController): Int {
        var steps = 0
        while (a.screen == Screen.Lesson && steps++ < 200) answer(a.lesson!!, true)
        return (a.screen as Screen.Done).result.seconds
    }

    /** An exam of the first section with every answer right; words of the section are already known. */
    private fun exam(a: AppController): ExamSession {
        val known = a.course!!.units.take(6).flatMap { u -> u.words.map { it.id } + u.sent.map { it.id } }
        a.store.update {
            known.fold(it) { st, key ->
                Memory
                    .answer(st, key, Grade.GOOD, Effort.RECOGNITION, a.now() - 9 * Memory.DAY, Skill.RECOGNISE)
                    .state
            }
        }
        a.startExam(0)
        return assertNotNull(a.exam).also { it.started = true }
    }

    private fun ExamSession.finish() {
        while (score == null) {
            questions[idx].let { q -> answer(if (q.typed) q.accepted.first() else q.answer) }
        }
    }

    @Test fun onlyListeningCountsAsHearing() {
        val a = app(services = services)
        val e = exam(a)
        e.finish()
        val heard = e.answers.filter { it.question.byEar }
        assertTrue(heard.isNotEmpty() && heard.all { it.question.skill == ExamSkill.LISTENING })
        for (x in e.answers) {
            val memory = a.st.mem[x.question.key ?: continue] ?: continue
            val sameItemHeard = heard.any { it.question.key == x.question.key }
            assertEquals(sameItemHeard, Skill.HEAR.code in memory.s, "${x.question.skill} ${x.question.key}")
        }
    }

    @Test fun switchedOffSoundsStayQuiet() {
        val a = app(services = services)
        a.store.update { it.copy(sound = false, audio = false) }
        a.startLesson(0, 0)
        lesson(a)
        val e = exam(a)
        while (e.score == null) {
            val q = e.questions[e.idx]
            val scene = TestScene(420, 900) { LisTheme(ThemeMode.LIGHT) { ExamScreen(a, e) } }
            try {
                repeat(3) {
                    scene.render(it * 16_000_000L)
                    Thread.sleep(if (it == 1) 330 else 5)
                }
            } finally {
                scene.close()
            }
            e.answer(q.answer)
        }
        assertEquals(emptyList(), services.spoken)
        assertEquals(0, services.beeps)
    }

    @Test fun lessonLeftOpenOverNight() {
        val a = app(services = services)
        a.startLesson(0, 0)
        answer(a.lesson!!, true)
        a.onPause()
        services.clockShift += 8 * 3_600_000L
        a.onResume()
        assertTrue(lesson(a) < 60)
        a.startLesson(0, 1)
        services.clockShift += 8 * 3_600_000L // the screen stayed on
        val seconds = lesson(a)
        assertTrue(seconds in 120..180, "$seconds")
        assertTrue(a.st.days.values.sumOf { it.seconds } < 240)
    }
}
