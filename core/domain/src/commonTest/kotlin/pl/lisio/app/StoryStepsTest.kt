package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.*
import pl.lisio.app.model.*
import kotlin.random.Random
import kotlin.test.*

class StoryStepsTest {
    private val base = EngineV2Test.testCourse(1)
    private val course = base.copy(
        units = base.units.map { u ->
            u.copy(
                story = Story(
                    "S",
                    listOf(Speaker("A", "Tom", "boy")),
                    List(6) { StoryLine("A", "Line $it here.", "Linia $it.") },
                    listOf(
                        StoryQuestion(2, "q1", listOf("a", "b"), "en.q.u01.01"),
                        StoryQuestion(5, "q2", listOf("a", "b"), "en.q.u01.02"),
                        StoryQuestion(5, "q3", listOf("a", "b"), "en.q.u01.03"),
                    ),
                ),
            )
        },
    )
    private fun factory(audio: Boolean) = ExerciseFactory(course, AppState(), audioOn = audio, now = 0, rnd = Random(1))

    @Test fun linesStayHiddenUntilTheirQuestionIsAnswered() {
        val steps = factory(true).lesson(0, 5)
        // the last line has no question ahead of it, so its text is shown
        assertEquals(listOf(1 to 0, 2 to 0, 3 to 2, 4 to 2, 5 to 2, 6 to 6), steps.filterIsInstance<Ex.SLine>().map { it.n to it.shown })
        val questions = steps.filterIsInstance<Ex.Sq>()
        assertEquals(listOf(0, 2, 2), questions.map { it.shown })
        assertEquals(listOf(true, false, true), questions.map { it.reveal }) // two questions about the same lines
        assertTrue(questions.all(Ex::needsListening))
        assertEquals(listOf("SLine", "SLine", "Sq"), steps.take(3).map { it::class.simpleName })
    }

    @Test fun withoutSoundTheTextIsShownAndListeningIsPostponed() {
        val f = factory(false)
        val steps = f.lesson(0, 5)
        assertTrue(steps.filterIsInstance<Ex.SLine>().all { it.shown == it.n })
        assertTrue(steps.none(Ex::needsListening))
        assertEquals(course.units[0].story.q.map { it.id }, f.replaced.map { it.second })
    }

    @Test fun postponedStoryQuestionComesBackByEar() {
        var st = AppState()
        st = Postponed.add(st, QuietSkill.LISTEN, "en.q.u01.02")
        val factory = ExerciseFactory(course, st, audioOn = true, now = 0, rnd = Random(1))
        val ex = factory.session(SessionKind.CATCH_UP_LISTEN).single() as Ex.Sq
        assertTrue(ex.byEar && ex.reveal && ex.n == 5)
        st = Postponed.settle(st, ex)
        assertEquals(0, Postponed.count(st, course))
    }
}
