package pl.lisio.app

import androidx.compose.ui.geometry.Offset
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.ReadQuestion
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.ExamScreen
import pl.lisio.app.ui.ExamSession
import pl.lisio.app.ui.HomeScreen
import pl.lisio.app.ui.LESSONS_PER_UNIT
import pl.lisio.app.ui.LessonScreen
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.Tab
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Units in their complete form (#290): what opens what, and how the new steps look. */
class CompleteUnitsScreensTest : ScreenShots() {
    private val unit = course.units.indexOfFirst { it.id == "en.u15.moj-dzien" }

    private fun AppController.finish(ui: Int, steps: Iterable<Int> = 0 until LESSONS_PER_UNIT) = store.update { st ->
        st.copy(done = st.done + steps.map { Memory.lessonKey(course!!, ui, it) })
    }

    /** Everything before the unit is done, also the texts and tests: only then is the unit next (#301). */
    private fun before(theme: String = ThemeMode.LIGHT) = app(theme).also { a -> repeat(unit) { a.finish(it, a.steps(it)) } }

    @Test fun newStepsStandInTheWayOfNobody() {
        val a = before()
        assertEquals(unit to 0, a.firstOpen())
        assertFalse(a.available(unit, UnitSteps.READING))
        a.finish(unit, 0..3)
        assertEquals(unit to UnitSteps.PRACTICE, a.firstOpen())
        assertTrue(a.available(unit, UnitSteps.PRACTICE))
        assertTrue(a.available(unit, UnitSteps.REVIEW), "the practice can be left for later")
        a.finish(unit, 4..5)
        for (step in 6..9) assertTrue(a.available(unit, step), "step $step after the lessons")
        assertTrue(a.available(unit + 1, 0), "the next unit is open without them")
        assertTrue(a.lessonsDone(unit) && !a.unitDone(unit))
        assertEquals(6 to 10, a.stepsDone(unit) to a.steps(unit).size)
    }

    @Test fun whoFinishedTheUnitEarlierIsNotCalledBack() {
        val a = before()
        a.finish(unit)
        a.finish(unit + 1, 0..1)
        assertEquals(unit + 1 to 2, a.firstOpen())
        course.units.indices.forEach { a.finish(it) }
        assertTrue(a.levelFinished() || a.examPending(), "the end of the course does not wait for texts and tests")
    }

    @Test fun theTestIsDoneWhateverTheResult() {
        val a = before()
        a.finish(unit)
        a.startLesson(unit, UnitSteps.TEST)
        val s = assertNotNull(a.exam)
        assertEquals(12, s.questions.size)
        while (s.score == null) s.answer("")
        assertFalse(s.score!!.passed)
        assertTrue(a.isDone(unit, UnitSteps.TEST))
        assertEquals(0, a.st.levelsDone)
        a.startLesson(unit, UnitSteps.TEST)
        val again = assertNotNull(a.exam)
        while (again.score == null) again.answer(again.questions[again.idx].answer)
        assertTrue(again.score!!.passed)
        assertEquals(100, a.st.progress.exams.getValue(course.units[unit].id).best)
        assertEquals(0, a.st.levelsDone, "a topic is not a level")
    }

    /** The list next to the learner's text: what the app found, what is missing, what is wrong and what only the learner can tell. */
    @Test fun ownTextIsComparedWithTheModel() {
        val text = "I get up at seven. I drink tea and I eat breakfast. My brother don't eat breakfast. He don't work. " +
            "In the evening we watch TV and read books together. I sleep eight hours."
        for ((theme, height) in listOf(ThemeMode.LIGHT to 1500, ThemeMode.DARK to 780)) {
            val a = before(theme)
            a.store.update { it.copy(writes = it.writes + (course.units[unit].id to text)) }
            a.startLesson(unit, UnitSteps.WRITING)
            shot("complete-write-compare-$theme", theme, 360, height, click = Offset(180f, height - 45f)) { LessonScreen(a, a.lesson!!) }
        }
    }

    /** The longest text of each level, with questions in English at A2: the question has to be in view when it comes. */
    @Test fun theLongestTexts() {
        for (level in listOf("A1", "A2")) {
            val c = course(level)
            val ui = c.units.indices.filter { c.units[it].read != null }.maxBy { i -> c.units[i].read!!.lines.sumOf { it.text.length } }
            val services = FakeServices()
            val a = AppController(
                services,
                Store(services).apply { update { it.copy(onboarded = true).withLevel(level) } },
                CourseCatalog.default,
                c,
            )
            a.startLesson(ui, UnitSteps.READING)
            val lc = assertNotNull(a.lesson)
            while (a.screen == Screen.Lesson) {
                val ex = lc.current
                shot("complete-longest-$level-${(ex as? Ex.TextQuestion)?.q?.kind ?: ex::class.simpleName}", width = 360, height = 780) {
                    LessonScreen(a, lc)
                }
                answer(lc, true)
            }
        }
    }

    @Test fun aTappedSentenceIsReadAndTranslated() {
        val services = FakeServices("Hello")
        val a = app(services = services)
        a.finish(unit)
        a.startLesson(unit, UnitSteps.READING)
        shot("complete-text-tapped", width = 360, height = 780, click = Offset(110f, 235f)) { LessonScreen(a, a.lesson!!) }
    }

    @Test fun ownTextStaysOnTheDevice() {
        val a = before()
        a.startLesson(unit, UnitSteps.WRITING)
        val lc = assertNotNull(a.lesson)
        a.store.update { it.copy(writes = it.writes + (course.units[unit].id to "I get up at six.")) }
        shot("complete-write-draft", width = Device.S24.w, height = Device.S24.h) { LessonScreen(a, lc) }
        lc.cardNext()
        assertTrue(a.isDone(unit, UnitSteps.WRITING))
        assertNull(a.lesson?.takeIf { a.screen == Screen.Lesson })
    }

    @Test fun screens() {
        for ((d, theme, font) in listOf(
            Triple(Device.SMALL, ThemeMode.LIGHT, 1f),
            Triple(Device.S24, ThemeMode.LIGHT, 1f),
            Triple(Device.S24, ThemeMode.DARK, 1f),
            Triple(Device.WIDE, ThemeMode.LIGHT, 1f),
            Triple(Device.SMALL, ThemeMode.LIGHT, 1.5f),
        )) {
            val a = before(theme)
            a.finish(unit, listOf(0, 1, 2, 3))
            a.pathFocus = unit
            device("complete-path", d, theme, font) { HomeScreen(a) }
            a.startLesson(unit, UnitSteps.READING)
            val lc = assertNotNull(a.lesson)
            while (a.screen == Screen.Lesson) {
                val ex = lc.current
                val name = when (ex) {
                    is Ex.TextQuestion -> ex.q.kind
                    is Ex.Tip -> "culture"
                    else -> "text"
                }
                device("complete-$name", d, theme, font) { LessonScreen(a, lc) }
                if (ex is Ex.TextQuestion && ex.q.kind == ReadQuestion.TRUE_FALSE) {
                    lc.submit(true, soft = true)
                    device("complete-$name-after", d, theme, font) { LessonScreen(a, lc) }
                    lc.next()
                } else {
                    answer(lc, true)
                }
            }
            a.startLesson(unit, UnitSteps.WRITING)
            device("complete-write", d, theme, font) { LessonScreen(a, a.lesson!!) }
            a.startLesson(unit, UnitSteps.TEST)
            val s = a.exam!!
            device("complete-test", d, theme, font) { ExamScreen(a, s) }
            s.started = true
            while (s.score == null) {
                if (s.idx == 4) device("complete-test-gap", d, theme, font) { ExamScreen(a, s) }
                s.answer(if (s.idx % 3 == 0) "x" else s.questions[s.idx].answer)
            }
            // the same answers again: the first time the goal of the day covers the result
            val again = ExamSession(a, null, s.questions, topic = unit).also { r ->
                r.started = true
                s.answers.forEach {
                    r
                        .answer(it.given)
                }
            }
            device("complete-test-result", d, theme, font) { ExamScreen(a, again) }
        }
    }
}
