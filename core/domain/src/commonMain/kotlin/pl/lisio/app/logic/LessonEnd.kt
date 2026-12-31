package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changed
import pl.lisio.app.model.Course

/** What kind of tasks the learner is doing. */
sealed class LessonMode {
    data class Lesson(val unit: Int, val lesson: Int, val replay: Boolean) : LessonMode()
    data class Session(val kind: SessionKind) : LessonMode()

    /** Mastery check of a unit (#119): no hearts, every task once. */
    data class Check(val unit: Int) : LessonMode()
    data class Placement(val test: PlacementTest) : LessonMode()
}

/** A lesson whose last task is over. */
data class FinishedLesson(
    val mode: LessonMode,
    val state: LessonState,
    val seconds: Int,
    /** Listening and speaking tasks that were replaced by quiet ones and wait for another time (#113). */
    val putOff: List<Pair<QuietSkill, String>> = emptyList(),
    /** Something was put off in this level before the lesson. */
    val hadPostponed: Boolean = false,
) {
    /** Without a mistake. A text in own words has no mistakes to avoid. */
    val perfect: Boolean get() = state.mistakes == 0 && state.queue.any { !it.isCard }

    val xp: Int get() = when {
        mode is LessonMode.Placement -> XP
        mode is LessonMode.Lesson && mode.replay -> XP_REPLAY
        else -> XP
    } + if (perfect && mode !is LessonMode.Placement) XP_PERFECT else 0

    companion object {
        const val XP = 10
        const val XP_REPLAY = 5
        const val XP_PERFECT = 5
    }
}

/** What the learner reached with a lesson. */
data class LessonOutcome(
    /** This lesson was the last missing step of its unit. */
    val unitDone: Boolean = false,
    /** The level ends here only without a final exam; otherwise passing the exam completes it. */
    val levelDone: Boolean = false,
    /** The mastery check confirmed the unit. */
    val confirmed: Boolean = false,
)

/**
 * What the end of a lesson changes in the progress, without points and achievements.
 * [level] is the course of the level, [known] everything taught up to it; [written] = the level has all its units.
 */
class LessonEnd(
    private val level: Course,
    private val known: Course,
    private val written: Boolean,
    private val today: Long,
    private val now: Long,
) {
    fun save(st: AppState, lesson: FinishedLesson): Changed<LessonOutcome> {
        val (next, outcome) = when (val mode = lesson.mode) {
            is LessonMode.Lesson -> lessonDone(st, mode, lesson)
            is LessonMode.Session -> {
                val done = st.copy(sessions = st.sessions + 1)
                Changed(done, LessonOutcome(levelDone = lesson.hadPostponed && levelDone(done)))
            }
            is LessonMode.Check -> {
                val (checked, passed) = Mastery.finish(st, known.units[mode.unit].id, lesson.state.firstTry, lesson.state.total, now)
                Changed(checked.copy(sessions = st.sessions + 1), LessonOutcome(confirmed = passed))
            }
            is LessonMode.Placement -> Changed(placementDone(st, mode.test.result), LessonOutcome())
        }
        val timed = next.withDay(today) { copy(seconds = seconds + lesson.seconds) }
        return Changed(if (outcome.levelDone) timed.copy(levelsDone = st.levelsDone + 1) else timed, outcome)
    }

    private fun levelDone(st: AppState) = written && level.exam == null && CoursePath(level, st).finished

    private fun lessonDone(st: AppState, mode: LessonMode.Lesson, lesson: FinishedLesson): Changed<LessonOutcome> {
        val done = st.copy(
            done = st.done + Memory.lessonKey(level, mode.unit, mode.lesson),
            lessons = st.lessons + 1,
            perfectLessons = st.perfectLessons + if (lesson.perfect) 1 else 0,
        )
        val before = CoursePath(level, st)
        val after = CoursePath(level, done)
        val waiting = lesson.putOff.fold(done) { s, (skill, key) -> Postponed.add(s, skill, key) }
        val opensNext = after.lessonsDone(mode.unit) && !before.lessonsDone(mode.unit)
        val next = if (opensNext) Mastery.schedule(waiting, level.units[mode.unit].id, now) else waiting
        val unitDone = after.unitDone(mode.unit) && !before.unitDone(mode.unit)
        return Changed(next, LessonOutcome(unitDone = unitDone, levelDone = unitDone && levelDone(next)))
    }

    /** Everything before the [unit] the learner starts from counts as known and done. */
    private fun placementDone(st: AppState, unit: Int): AppState {
        val path = CoursePath(level, st)
        val steps = (0 until unit).flatMap { ui -> path.steps(ui).map { Memory.lessonKey(level, ui, it) } }
        return PlacementTest
            .seedKnown(st, level, unit, now)
            .copy(done = st.done + steps)
            .withProgress { copy(placementDone = true) }
    }
}
