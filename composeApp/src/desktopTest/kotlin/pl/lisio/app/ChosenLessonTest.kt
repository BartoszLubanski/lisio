package pl.lisio.app

import pl.lisio.app.data.Mem
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExTag
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A lesson chosen on the path is that lesson, and with everything unlocked the next step goes on from it (#293). */
class ChosenLessonTest : ScreenShots() {
    private val a1 = course("A1")
    private val a2 = course("A2")
    private val airport = a2.units.indexOfFirst { it.title == "Na lotnisku" }

    private fun open(services: FakeServices = FakeServices(), unlocked: Boolean = true): AppController {
        val store = Store(services).apply { update { it.copy(onboarded = true, unlockAll = unlocked, hearts = false).withLevel("A2") } }
        return AppController(services, store, CourseCatalog.default, a2, earlier = listOf(a1))
    }

    /** The first units of A1 were learned long ago. */
    private fun AppController.due(n: Int) = store.update { st ->
        st.copy(
            mem = st.mem + a1.units.flatMap { u -> u.words.map { it.id } + u.sent.map { it.id } }.take(n).associateWith {
                Mem(b = 1, due = 1, last = 1, n = 2)
            },
        )
    }

    private fun AppController.finish() {
        val lc = lesson!!
        var n = 0
        while (lesson === lc && screen is Screen.Lesson && n++ < 80) answer(lc, true)
    }

    private fun keys(ui: Int) = a2.units[ui]
        .let { u ->
            u.words.map { it.id } + u.sent.map { it.id } + u.gram.quiz.map { it.id } + u.story.q.map { it.id }
        }.toSet()

    @Test fun aChosenLessonHasOnlyItsOwnTasks() {
        val a = open()
        a.due(40)
        for (ui in listOf(airport, 5, 30)) {
            for (l in a.steps(ui).filter { it != 9 }) {
                a.startLesson(ui, l) // left at once, like by someone who looks around
                val other = a.lesson!!.queue.filter { e -> e.key != null && e.key !in keys(ui) }
                assertEquals(emptyList(), other, "${a2.units[ui].title}, lesson $l")
                a.goHome()
            }
        }
    }

    @Test fun thePlannerWarmsUpAndSaysWithWhat() {
        val a = open(unlocked = false)
        a.due(5)
        a.store.update { it.copy(done = it.done + Memory.lessonKey(a2, 0, 0)) }
        val plan = assertIs<Plan.Lesson>(a.plan())
        assertEquals(3, plan.warmUp)
        a.startPlan(plan)
        val queue = a.lesson!!.queue
        assertTrue(queue.take(3).all { it.tag == ExTag.WarmUp(a1.units[0].title) }, "${queue.map { it.tag }}")
        assertTrue(queue.drop(3).none { it.tag is ExTag.WarmUp })
        device("chosen-warm-up", Device.SMALL, ThemeMode.LIGHT) { Root(a) }
    }

    @Test fun theNextStepGoesOnFromTheChosenLesson() {
        val services = FakeServices()
        val a = open(services)
        val next = a.steps(airport).let { it[it.indexOf(3) + 1] }
        assertEquals(0 to 0, a.firstOpen())
        a.startLesson(airport, 3)
        a.goHome()
        assertEquals(airport to 3, a.firstOpen(), "left, so it still waits")
        a.startLesson(airport, 3)
        a.finish()
        assertEquals(airport to next, a.firstOpen())
        a.startPlan()
        assertEquals(LessonMode.Lesson(airport, next, replay = false), a.lesson!!.mode)
        a.goHome()
        assertEquals(airport to next, open(services).firstOpen(), "the app was closed in between")
        val last = a2.units.lastIndex
        a.store.update { st ->
            st.copy(done = st.done + a.steps(last).filter { it != UnitSteps.STORY }.map { Memory.lessonKey(a2, last, it) })
        }
        a.startLesson(last, UnitSteps.STORY)
        a.finish()
        assertEquals(0 to 0, a.firstOpen(), "after the end of the level comes what was left out")
    }

    @Test fun noReviewInsteadOfTheNextLesson() {
        val a = open()
        a.due(40)
        a.startLesson(airport, 1)
        a.finish()
        assertEquals(Plan.Lesson(airport, 2, warmUp = 0), a.plan())
        a.goHome()
        for (d in listOf(Device.S24, Device.WIDE)) device("chosen-next", d, ThemeMode.LIGHT) { Root(a) }
        a.store.update { it.copy(unlockAll = false) }
        assertIs<Plan.Review>(a.plan(), "whoever goes in order reviews first")
    }

    @Test fun earlierUnitsAreOnlyTheStartedOnes() {
        val a = open()
        fun titles() = (1..15)
            .flatMap {
                a.startLesson(airport, 4)
                a.lesson!!.queue
            }.mapNotNull { e ->
                (e.tag as? ExTag.FromUnit)?.unitTitle
                    ?: (e.tag as? ExTag.GrammarFromUnit)?.unitTitle
            }.toSet()
        assertEquals(emptySet(), titles())
        a.store.update { it.copy(done = it.done + Memory.lessonKey(a2, 2, 1)) }
        assertEquals(setOf(a2.units[2].title), titles())
    }

    @Test fun aLessonOfNewWordsIntroducesThem() {
        val a = open()
        val words = a2.units[airport].words.map { it.id }
        a.store.update { st ->
            st.copy(
                mem = st.mem + words.associateWith {
                    Mem(b = 1, due = 1, last = 1, n = 1)
                },
            )
        } // met in the lesson "Sentences"
        fun new() = a.lesson!!.queue.count { it.tag == ExTag.NewWord }
        for (l in 1..2) {
            a.startLesson(airport, l)
            assertTrue(new() >= 2, "lesson $l")
            assertTrue(a.lesson!!.queue.filterIsInstance<Ex.Match>().single().pairs.size == 6)
        }
        a.startLesson(airport, 1)
        a.finish()
        a.startLesson(airport, 1)
        assertEquals(0, new(), "a repeated lesson")
    }
}
