package pl.lisio.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import pl.lisio.app.data.Mem
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.logic.quietSkill
import pl.lisio.app.platform.*
import pl.lisio.app.ui.*
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Draws real screens with the real course off-screen and walks through a whole final exam.
 * Pictures of the screens land in `composeApp/build/screens`, so a change can be looked at without starting the app.
 */
class ScreensTest : ScreenShots() {
    @Test fun pathShowsSectionTestsAndTheFinalExam() {
        val a = app()
        shot("path-start") { HomeScreen(a) }
        course.units.indices.forEach { ui ->
            repeat(LESSONS_PER_UNIT) {
                a.store.update { st ->
                    st.copy(done = st.done + Memory.lessonKey(course, ui, it))
                }
            }
        }
        shot("path-exam-pending") { HomeScreen(a) }
        a.pathFocus = course.sections[0].last
        shot("path-section-test", height = 1500) { HomeScreen(a) }
    }

    @Test fun finalExamFromIntroToResult() {
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            val a = app(theme)
            a.startExam(null)
            val s = assertNotNull(a.exam)
            shot("exam-intro-$theme", theme) { ExamScreen(a, s) }
            s.started = true
            val seen = mutableSetOf<String>()
            while (s.score == null) {
                val q = s.questions[s.idx]
                if (seen.add("${q.skill}-${q.typed}")) {
                    shot("exam-${q.skill}-${if (q.typed) "typed" else "choice"}-$theme".lowercase(), theme) { ExamScreen(a, s) }
                }
                s.answer(if (theme == ThemeMode.DARK && s.idx % 2 == 0) "" else q.answer)
            }
            assertEquals(theme == ThemeMode.LIGHT, s.score!!.passed)
            assertEquals(if (theme == ThemeMode.LIGHT) 1 else 0, a.st.levelsDone)
            shot("exam-done-$theme", theme) { ExamScreen(a, s) }
            shot("exam-result-$theme", theme, height = 1300) {
                ExamScreen(
                    a,
                    ExamSession(a, 0, s.questions).also { r -> s.answers.forEach { r.answer(it.given) } },
                )
            }
        }
        assertTrue(File(out, "exam-result-light.png").length() > 0)
    }

    /** A learner who does every lesson in order reaches the exam, and passing it completes the level. */
    @Test fun wholeCourseCanBeFinished() {
        val a = app()
        var guard = 0
        while (true) {
            val (ui, l) = a.firstOpen() ?: break
            assertTrue(a.available(ui, l), "lesson $ui/$l is locked")
            a.startLesson(ui, l)
            assertTrue(guard++ < 1000)
            if (l == UnitSteps.TEST) {
                val test = assertNotNull(a.exam)
                while (test.score == null) test.answer(test.questions[test.idx].answer)
                assertTrue(a.isDone(ui, l), "test $ui is not saved as done")
                continue
            }
            val lc = assertNotNull(a.lesson)
            var steps = 0
            while (a.screen == Screen.Lesson) {
                assertTrue(steps++ < 200, "lesson $ui/$l does not end")
                answer(lc, ok = steps % 9 != 0)
                if (lc.outOfHearts) lc.continueWithoutHearts()
            }
            assertTrue(a.isDone(ui, l), "lesson $ui/$l is not saved as done")
        }
        assertTrue(a.examPending() && a.st.levelsDone == 0)
        course.units.forEach { u -> u.words.forEach { assertTrue(it.id in a.st.mem, "${it.text} was never practised") } }
        a.startExam(null)
        val s = assertNotNull(a.exam)
        while (s.score == null) s.answer(s.questions[s.idx].answer)
        assertTrue(!a.examPending() && a.st.levelsDone == 1)
    }

    /** Skipping sound and voice in lessons locks the exam until every put-off task is done; nobody gets stuck. */
    @Test fun postponedTasksLockTheExam() {
        val a = app()
        val b = app(ThemeMode.DARK)
        for (l in 0 until LESSONS_PER_UNIT) {
            a.startLesson(3, l)
            val lc = assertNotNull(a.lesson)
            while (a.screen == Screen.Lesson) {
                if (lc.current.quietSkill != null) {
                    lc.skipSteps { it.quietSkill == lc.current.quietSkill }
                } else {
                    answer(lc, true)
                }
            }
            assertTrue(a.isDone(3, l), "a lesson with skipped tasks counts as done")
        }
        val left = a.postponedCount()
        assertTrue(a.postponed(QuietSkill.LISTEN) > 0 && a.postponed(QuietSkill.SPEAK) > 0)
        course.units.indices.forEach { ui ->
            repeat(LESSONS_PER_UNIT) {
                a.store.update { st ->
                    st.copy(done = st.done + Memory.lessonKey(course, ui, it))
                }
            }
        }
        a.startExam(null)
        assertTrue(a.exam == null && a.finalExamLocked())
        b.store.update { st -> st.copy(done = st.done + a.st.done) }
        b.store.update { st -> st.copy(postponed = st.postponed + a.st.postponed) }
        for (x in listOf(a, b)) {
            x.nav.home(Tab.Learn)
            x.pathFocus = course.units.lastIndex
            shot("postponed-path-${x.st.theme}", x.st.theme, height = 1500) { HomeScreen(x) }
            x.nav.home(Tab.Train)
            shot("postponed-practice-${x.st.theme}", x.st.theme) { HomeScreen(x) }
        }
        var sessions = 0
        while (a.postponedCount() > 0) {
            assertTrue(sessions++ < left, "catching up does not end")
            a.startCatchUp()
            val lc = assertNotNull(a.lesson)
            while (a.screen == Screen.Lesson) answer(lc, true)
        }
        a.startExam(null)
        assertNotNull(a.exam)
    }

    /** A story is heard before it is read; asking for the text puts its listening off, and catching up brings it back. */
    @Test fun storyIsHeardBeforeItIsRead() {
        val a = app()
        a.startLesson(3, 5)
        val lc = assertNotNull(a.lesson)
        shot("story-line-hidden", height = 720, width = 360) { LessonScreen(a, lc) }
        while (lc.current !is Ex.Sq) lc.cardNext()
        shot("story-question-hidden", height = 720, width = 360) { LessonScreen(a, lc) }
        lc.submit(true, soft = true)
        shot("story-question-answered", height = 720, width = 360) { LessonScreen(a, lc) }
        assertEquals(0, a.postponedCount())
        lc.next()
        while (lc.current !is Ex.Sq) lc.cardNext()
        lc.showStoryText()
        val put = a.postponedCount()
        assertTrue(put > 0)
        shot("story-question-text", ThemeMode.DARK, height = 720, width = 360) { LessonScreen(a, lc) }
        while (a.screen == Screen.Lesson) answer(lc, true)
        assertEquals(put, a.postponedCount(), "reading the text does not count as listening")
        a.startCatchUp()
        val again = assertNotNull(a.lesson)
        assertTrue((again.current as Ex.Sq).byEar)
        shot("story-question-catch-up", ThemeMode.DARK, height = 720, width = 360) { LessonScreen(a, again) }
        while (a.screen == Screen.Lesson) answer(again, true)
        assertEquals(0, a.postponedCount())
    }

    /** One picture of every kind of step on a small phone, before and after a wrong answer. */
    @Test fun lessonSteps() {
        val seen = mutableSetOf<String>()
        for (ui in listOf(3, 35, 13)) {
            for (l in 0 until LESSONS_PER_UNIT) {
                val a = app(if (ui == 13) ThemeMode.DARK else ThemeMode.LIGHT)
                // known sentences are typed
                course.units[ui].sent.forEach { a.store.update { st -> st.copy(mem = st.mem + (it.id to Mem(b = 1))) } }
                a.startLesson(ui, l)
                val lc = assertNotNull(a.lesson)
                while (a.screen == Screen.Lesson) {
                    val ex = lc.current
                    val name = "step-$ui-${ex.kind.code}"
                    val fresh = seen.add(name)
                    if (fresh) shot(name, a.st.theme, 360, 720) { LessonScreen(a, lc) }
                    val word = (ex as? Ex.Pick)?.w ?: (ex as? Ex.Mc)?.w ?: (ex as? Ex.Type)?.w
                    if (fresh && ex is Ex.Write) shot("$name-dark", ThemeMode.DARK, 360, 720) { LessonScreen(a, lc) }
                    if (fresh && word != null) {
                        lc.submit(false, answer = "${word.text} – ${word.translation}", mnemonicWord = word)
                        shot("$name-wrong", a.st.theme, 360, 720) { LessonScreen(a, lc) }
                        lc.next()
                    } else {
                        answer(lc, true)
                    }
                    if (lc.outOfHearts) lc.continueWithoutHearts()
                }
            }
        }
    }

    /** Grammar known from choosing is written: one picture of every kind, before and after a wrong try. */
    @Test fun typedGrammarScreens() {
        val seen = mutableSetOf<String>()
        for (ui in listOf(1, 13)) {
            val a = app(if (ui == 13) ThemeMode.DARK else ThemeMode.LIGHT)
            course.units[ui].gram.quiz.forEach { a.store.update { st -> st.copy(mem = st.mem + (it.id to Mem(b = 1))) } }
            a.startLesson(ui, 0)
            val lc = assertNotNull(a.lesson)
            while (a.screen == Screen.Lesson) {
                val ex = lc.current
                if (ex is Ex.Gw && seen.add(ex.g.kind)) {
                    shot("grammar-${ex.g.kind}", a.st.theme, 360, 720) { LessonScreen(a, lc) }
                    lc.submit(false, answer = ex.g.full, yours = "x", why = raw(ex.why), soft = true)
                    shot("grammar-${ex.g.kind}-wrong", a.st.theme, 360, 720) { LessonScreen(a, lc) }
                    lc.next()
                } else {
                    answer(lc, true)
                }
            }
        }
        assertEquals(setOf("gap", "fix", "ask", "neg"), seen)
        val a = app()
        val q = pl.lisio.app.logic.ExamQuestion(
            pl.lisio.app.logic.ExamSkill.GRAMMAR,
            "I must to clean my room.",
            "I must clean my room.",
            grammar = course.units[24].gram.quiz[0].typed,
        )
        shot("exam-grammar-written", width = 360, height = 720) { ExamScreen(a, ExamSession(a, 0, listOf(q)).also { it.started = true }) }
    }

    /** The common mistake is picked first and explained after; a mistake that keeps coming back gets its own practice. */
    @Test fun mistakeScreens() {
        val a = app()
        a.startLesson(37, 0)
        val lc = assertNotNull(a.lesson)
        while (lc.current !is Ex.GMist) answer(lc, true)
        shot("mistake-pick", width = 360, height = 720) { LessonScreen(a, lc) }
        lc.submit(true, soft = true)
        shot("mistake-explained", width = 360, height = 720) { LessonScreen(a, lc) }
        a.goHome()
        val key = course.units[21].sent[1].id
        repeat(3) { a.store.update { st -> st.copy(log = st.log + pl.lisio.app.data.Ans(key, "write", 0, false, 1, 0, "3rd")) } }
        a.nav.home(Tab.Train)
        shot("mistake-practice", height = 1200) { HomeScreen(a) }
        a.startSession(pl.lisio.app.logic.SessionKind.FREQUENT_MISTAKE)
        assertEquals(key, assertNotNull(a.lesson).current.key)
    }

    /** Repeating after the speaker: hidden text, the words the recognition missed, and self-assessment without a microphone. */
    @Test fun shadowingScreens() {
        fun open(a: AppController): pl.lisio.app.ui.LessonController {
            a.startLesson(6, 3)
            val lc = assertNotNull(a.lesson)
            while (lc.current !is Ex.Speak) answer(lc, true)
            assertTrue((lc.current as Ex.Speak).shadow)
            return lc
        }
        val a = app(heard = "I something")
        val lc = open(a)
        shot("shadow", width = 360, height = 720) { LessonScreen(a, lc) }
        shot("shadow-missed", width = 360, height = 720, click = Offset(180f, 455f)) { LessonScreen(a, lc) }
        val b = app()
        val self = open(b)
        shot("shadow-self", width = 360, height = 720) { LessonScreen(b, self) }
    }

    /** After a recognised sentence nothing asks to try again: that was shown next to "Doskonale!" (#199). */
    @Test fun recognisedSentenceIsNotAskedForAgain() {
        val sentence = course.units[0].sent.first()
        val a = app(heard = sentence.text)
        val lc = pl.lisio.app.ui.LessonController(
            a,
            listOf(Ex.Speak(0, sentence, key = sentence.id), Ex.Speak(0, sentence, key = sentence.id)),
            LessonMode.Lesson(0, 3, replay = false),
        )
        TestScene(Device.S24.w, Device.S24.h) { LessonScreen(a, lc) }.use { scene ->
            fun settle() = repeat(8) {
                scene.render(it * 100_000_000L)
                Thread.sleep(20)
            }
            fun texts() = scene.spoken().mapNotNull { n -> n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } }
            settle()
            val mic = scene.spoken().first { n ->
                n.config.getOrNull(SemanticsProperties.ContentDescription)?.any {
                    "ikrofon" in it || "Mów" in it
                } == true
            }
            scene.click(mic.boundsInRoot.center)
            settle()
            assertNotNull(lc.feedback)
            assertTrue(texts().none { "jeszcze raz" in it || "Słucham" in it }, "${texts()}")
        }
    }

    @Test fun situationScreens() {
        val a = app()
        a.startSituation(1)
        val s = assertNotNull(a.situation)
        val go = { answer: String ->
            kotlinx.coroutines.runBlocking {
                s.start()
                s.answer(answer)
            }
        }
        kotlinx.coroutines.runBlocking { s.start() }
        s.hintShown = true
        shot("situation-turn", width = 360, height = 720) { pl.lisio.app.ui.SituationScreen(a, s) }
        go("One big coffee and a small cake")
        shot("situation-understood", width = 360, height = 720) { pl.lisio.app.ui.SituationScreen(a, s) }
        s.retry()
        course.tasks[1].turns.forEach {
            go(it.model)
            assertEquals(pl.lisio.app.logic.Assessment.Good, s.result)
            kotlinx.coroutines
                .runBlocking { s.advance() }
        }
        assertTrue(s.finished)
        shot("situation-done", width = 360, height = 720) { pl.lisio.app.ui.SituationScreen(a, s) }
        a.finishSituation(s)
        assertEquals(15, s.rewards?.xp)
        assertTrue(s.situation.id in a.st.situations)
        a.startSituation(1)
        val again = assertNotNull(a.situation).also(a::finishSituation)
        assertEquals(5, again.rewards?.xp, "a repeated conversation gives less")
    }

    @Test fun wordInANewSentence() {
        val a = app()
        val key = course.units[14].words.first { it.text == "dress" }.id
        a.store.update { st -> st.copy(done = st.done + Memory.lessonKey(course, 14, 0)) }
        val now = a.now()
        a.store.update { st ->
            st.copy(
                mem = st.mem + (
                    key to Mem(
                        b = 3,
                        last = now - 9 * 86_400_000L,
                        s = mutableMapOf(
                            "r" to pl.lisio.app.data.SkillMem(4, 1),
                            "h" to pl.lisio.app.data.SkillMem(4, 1),
                            "w" to pl.lisio.app.data.SkillMem(2, 1),
                        ),
                    )
                    ),
            )
        }
        a.startSession(pl.lisio.app.logic.SessionKind.REVIEW)
        val lc = assertNotNull(a.lesson)
        val id = assertNotNull(lc.current.extraSentence)
        shot("context", width = 360, height = 720) { LessonScreen(a, lc) }
        lc.submit(true)
        assertTrue(id in a.st.met)
    }

    /** Some days after a unit: the offer, a failed check with items back in reviews, then a passed one. */
    @Test fun unitCheckScreens() {
        val a = app()
        val unit = course.units[0]
        a.store.update { st -> st.copy(done = st.done + (0 until LESSONS_PER_UNIT).map { Memory.lessonKey(course, 0, it) }) }
        a.store.update { pl.lisio.app.logic.Mastery.schedule(it, unit.id, a.now() - 4 * 86_400_000L) }
        shot("check-offer") { HomeScreen(a) }
        for (pass in listOf(false, true)) {
            a.startUnitCheck(0)
            val lc = assertNotNull(a.lesson)
            assertFalse(lc.heartsOn)
            repeat(8) { i ->
                lc.submit(pass || i > 3)
                lc.next()
            }
            assertEquals(pass, pl.lisio.app.logic.Mastery.passed(a.st, unit.id))
            if (!pass) assertEquals(4, a.mistakeCount())
            val result = (a.screen as pl.lisio.app.ui.Screen.Done).result
            shot("check-${if (pass) "passed" else "failed"}") { DoneScreen(a, result.copy(goalHit = false, achievements = emptyList())) }
        }
    }

    @Test fun wordScreens() {
        val a = app()
        shot("word-detail") { WordDetailScreen(a, 3, 0) }
        val key = course.units[3].words[0].id
        repeat(3) {
            a.store.update { st ->
                pl.lisio.app.logic.Memory
                    .answer(
                        st,
                        key,
                        pl.lisio.app.logic.Grade.GOOD,
                        pl.lisio.app.logic.Effort.RECALL,
                        a.now() - (3 - it) * 86_400_000L * 3,
                    ).state
            }
        }
        a.store.update { st ->
            pl.lisio.app.logic.Memory
                .answer(
                    st,
                    key,
                    pl.lisio.app.logic.Grade.AGAIN,
                    pl.lisio.app.logic.Effort.RECALL,
                    a.now(),
                    pl.lisio.app.logic.Skill.HEAR,
                ).state
        }
        shot("word-detail-skills") { WordDetailScreen(a, 3, 0) }
        shot("word-detail-example") { WordDetailScreen(a, course.units.indexOfFirst { u -> u.words.any { it.text == "because" } }, 2) }
        a.nav.home(Tab.Words)
        shot("word-list") { HomeScreen(a) }
    }
}
