package pl.lisio.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import pl.lisio.app.data.AppState
import pl.lisio.app.data.DayStat
import pl.lisio.app.data.Mem
import pl.lisio.app.logic.Achievements
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Skill
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.ui.AchievementsViewModel
import pl.lisio.app.ui.CourseMapViewModel
import pl.lisio.app.ui.Navigator
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.StatsViewModel
import pl.lisio.app.ui.WordUiState
import pl.lisio.app.ui.WordViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** ViewModels without their screens (#321). They work on the main thread, which on the desktop is that of Swing. */
class ViewModelsTest : ScreenShots() {
    private val day = 86_400_000L
    private val today = 20_000L
    private val progress = MutableStateFlow(AppState())

    /** Waits for the state that a change leads to; a wrong one ends the test after some seconds. */
    private fun <T> StateFlow<T>.after(change: () -> Unit, expected: (T) -> Boolean): T = runBlocking {
        change()
        withTimeout(5_000) { first(expected) }
    }

    private fun stats() = StatsViewModel(progress, today = { today }, now = { today * day })

    @Test fun statisticsShowTheChosenTime() {
        val days = mapOf(today to DayStat(answers = 4, good = 3, xp = 30), today - 20 to DayStat(answers = 1, xp = 12))
        progress.value = AppState(days = days)
        val model = stats()
        val week = model.state.value
        assertEquals(30, week.xp)
        assertEquals(7, week.xpByDay.size)
        assertEquals(75, week.accuracy)
        assertNull(week.change, "there is nothing to compare with")

        val month = model.state.after({ model.showMonth(true) }) { it.month }
        assertEquals(42, month.xp)
        assertEquals(30, month.xpByDay.size)
        assertEquals(week.activeDays, month.activeDays, "the calendar does not depend on the choice")
    }

    @Test fun statisticsFollowTheProgress() {
        val model = stats()
        assertEquals(0, model.state.value.streak)
        val state = model.state.after({ progress.value = AppState(streak = 3) }) { it.streak == 3 }
        assertEquals(3, state.streak)
    }

    @Test fun achievementsKnowTheNewestOne() {
        val model = AchievementsViewModel(progress)
        assertEquals(0, model.state.value.unlocked)
        assertNull(model.state.value.newest)

        val (first, second) = Achievements.all.map { it.id }
        val state = model.state.after({ progress.value = AppState(achievements = mapOf(second to 20L, first to 10L)) }) { it.unlocked == 2 }
        assertEquals(second, state.newest)
        assertEquals(Achievements.all.size, state.badges.size)
        assertEquals(1f, state.badges.first { it.id == first }.progress)
    }

    @Test fun aWordTellsWhatIsRemembered() {
        val course = wordCourse(2)
        val tts = FakeServices().tts
        val model = WordViewModel(progress, course, unit = 1, word = 2, tts = tts, now = { today * day })
        val new = model.state.value
        assertEquals("word12", new.word.text)
        assertEquals("Unit 1", new.unit)
        assertNull(new.memory)
        assertEquals(0, new.strength)
        assertEquals(listOf(0, 1, 3, 4, 5, 6, 7, 8, 9), new.others.map { it.index })

        val met = Mem(b = 3, due = today * day + 2 * day, last = today * day, n = 5, bad = 1, f = 1)
        val state = model.state.after({ progress.value = AppState(mem = mapOf(new.word.id to met)) }) { it.memory != null }
        val memory: WordUiState.WordMemory? = state.memory
        assertEquals(Triple(2, 4, 5), memory?.let { Triple(it.days, it.right, it.answers) })
        assertEquals(Skill.entries.toSet(), memory?.skills?.keys)
        assertTrue(state.strength > 0)
    }

    @Test fun theCourseMapFollowsThePath() {
        val course = wordCourse(3)
        progress.value = AppState(unlockAll = false)
        val model = CourseMapViewModel(progress, course, chosen = { null })
        val new = model.state.value
        assertEquals(listOf(1, null, null), new.units.map { it.now })
        assertEquals(listOf(false, true, true), new.units.map { it.locked })

        val lessons = (0 until UnitSteps.LESSONS).map { Memory.lessonKey(course, 0, it) }.toSet()
        val state = model.state.after({ progress.value = AppState(unlockAll = false, done = lessons) }) { it.unitsDone == 1 }
        assertEquals(listOf(null, 1, null), state.units.map { it.now })
        assertEquals(listOf(false, false, true), state.units.map { it.locked })
    }

    /** A ViewModel lives as long as its screen is on the stack. */
    @Test fun modelsBelongToTheirScreen() {
        val nav = Navigator()
        nav.open(Screen.WordDetail(0, 1))
        val first = nav.models
        nav.open(Screen.WordDetail(0, 2))
        assertNotSame(first, nav.models)
        nav.back()
        assertSame(first, nav.models)
        nav.home()
        nav.open(Screen.WordDetail(0, 1))
        assertNotSame(first, nav.models)
    }
}
