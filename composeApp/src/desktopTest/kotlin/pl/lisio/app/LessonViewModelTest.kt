package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.data.LevelProgress
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.PlacementTest
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.needsSpeaking
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.ui.LessonHost
import pl.lisio.app.ui.LessonResult
import pl.lisio.app.ui.LessonStart
import pl.lisio.app.ui.LessonViewModel
import pl.lisio.app.ui.Rewards
import pl.lisio.app.ui.Sounds
import pl.lisio.app.ui.UiText
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A lesson without its screen and without the rest of the app (#321). */
class LessonViewModelTest : ScreenShots() {
    private val services = FakeServices()
    private val store = Store(services).also { s -> s.update { it.copy(hearts = true, unlockAll = false) } }
    private val words = course.units[0].words
    private val sentence = course.units[0].sent.first()

    /** The app around the lesson: only writes down what it was asked for. */
    private inner class App : LessonHost {
        val done = mutableListOf<String>()
        var result: LessonResult? = null

        override fun reward(xp: Int, change: (AppState) -> AppState): Rewards {
            store.update(change)
            done += "reward $xp"
            return Rewards(xp)
        }
        override fun showToast(msg: UiText) {
            done += "toast"
        }
        override fun placementQuestion(test: PlacementTest): Ex = type(test.currentUnit)
        override fun showResult(result: LessonResult) {
            this.result = result
            done += "result"
        }
        override fun repeatLesson(mode: LessonMode) {
            done += "repeat"
        }
        override fun leaveEmptyLesson() {
            done += "leave"
        }
    }

    private val app = App()

    private fun type(word: Int) = words[word].let { Ex.Type(0, it, dictation = false, key = it.id) }

    private fun lesson(vararg steps: Ex, mode: LessonMode = LessonMode.Lesson(0, 1, replay = false)) = LessonViewModel(
        LessonStart(steps.toList(), mode),
        store,
        LevelProgress(store, CourseCatalog.default, course, earlier = emptyList(), now = services::nowMillis),
        Sounds(services, store),
        app,
        services::nowMillis,
        Random(1),
    )

    @Test fun anAnswerIsSavedAndShown() {
        val lesson = lesson(type(0), type(1))
        lesson.submit(true, speakOnOk = words[0].text)
        assertTrue(assertNotNull(lesson.feedback).ok)
        assertTrue(words[0].id in store.state.mem)
        assertEquals(listOf(words[0].text), services.spoken)
        assertEquals(0, lesson.stepId, "the learner reads the feedback first")
        lesson.next()
        assertNull(lesson.feedback)
        assertEquals(1, lesson.stepId)
    }

    @Test fun aSecondTapChangesNothing() {
        val lesson = lesson(type(0), type(1), type(2))
        lesson.submit(true)
        lesson.submit(false)
        assertTrue(assertNotNull(lesson.feedback).ok)
        assertEquals(1, store.state.mem.getValue(words[0].id).n)
        lesson.next()
        lesson.next()
        assertEquals(1, lesson.stepId, "no task is left out")
    }

    @Test fun theLastTaskEndsTheLesson() {
        val lesson = lesson(type(0))
        lesson.submit(true)
        lesson.next()
        assertEquals(listOf("reward 15", "result"), app.done)
        val result = assertNotNull(app.result)
        assertEquals(listOf(15, 100, 1, 1), listOf(result.xp, result.accuracy, result.tasks, result.firstTry))
        assertEquals(1, store.state.lessons)
    }

    @Test fun withoutHeartsTheLessonWaitsForADecision() {
        val lesson = lesson(Ex.Write(0, sentence, sentence.id))
        repeat(5) {
            assertFalse(lesson.outOfHearts)
            lesson.submit(false)
            lesson.next()
        }
        assertTrue(lesson.outOfHearts)
        val step = lesson.stepId
        lesson.continueWithoutHearts()
        assertFalse(lesson.outOfHearts || lesson.heartsOn || store.state.hearts)
        assertEquals(step + 1, lesson.stepId)
        lesson.restart()
        assertEquals(listOf("repeat"), app.done)
    }

    @Test fun aLessonWithNothingLeftIsNotRewarded() {
        val lesson = lesson(Ex.Speak(0, sentence, key = sentence.id))
        lesson.skipSteps { it.needsSpeaking() }
        assertEquals(listOf("toast", "leave"), app.done)
        assertEquals(1, app.done.count { it == "leave" })
        assertEquals(0, store.state.lessons)
        assertEquals(1, store.state.postponed.size, "it waits for another time")
    }

    @Test fun thePlacementTestAsksUntilItKnows() {
        val test = PlacementTest(4)
        val lesson = lesson(app.placementQuestion(test), mode = LessonMode.Placement(test))
        var questions = 0
        while (app.result == null) {
            assertTrue(++questions < 20)
            lesson.dontKnow()
        }
        assertTrue(test.finished)
        assertEquals(0 to course.units.size, app.result?.placement)
        assertEquals(emptyMap(), store.state.mem, "a test of what is known leaves the memory alone")
    }

    @Test fun aReviewTellsWhatItChanged() {
        val lesson = lesson(type(0), mode = LessonMode.Session(SessionKind.REVIEW))
        lesson.submit(true)
        lesson.next()
        assertNotNull(app.result?.memory)
        assertEquals(1, store.state.sessions)
    }
}
