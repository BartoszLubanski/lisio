package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.model.Course

/**
 * The path of one level seen with the progress [st]: what is done, what is open and what comes next. The steps of a unit are numbered
 * by [UnitSteps]. It only reads the progress, so after a change make a new one.
 */
class CoursePath(private val course: Course, private val st: AppState) {
    private val units = course.units.indices

    fun isDone(unit: Int, step: Int): Boolean = Memory.lessonKey(course, unit, step) in st.done

    /** Numbers of the steps of a unit, in the order of the path. */
    fun steps(unit: Int): List<Int> = course.units.getOrNull(unit)?.let(UnitSteps::of).orEmpty()

    fun stepsDone(unit: Int): Int = steps(unit).count { isDone(unit, it) }

    /** Everything the unit has is done. */
    fun unitDone(unit: Int): Boolean = steps(unit).all { isDone(unit, it) }

    /** The six lessons are done: the next unit opens, and the mastery check of this one is planned. */
    fun lessonsDone(unit: Int): Boolean = LESSONS.all { isDone(unit, it) }

    /** A lesson waits for the lesson before it. The other steps wait for what stands before them, or for all the lessons. */
    fun available(unit: Int, step: Int): Boolean = when {
        st.unlockAll || isDone(unit, step) -> true
        step !in LESSONS -> lessonsDone(unit) || steps(unit).takeWhile { it != step }.all { isDone(unit, it) }
        step > 0 -> isDone(unit, step - 1)
        else -> unit == 0 || isDone(unit - 1, LESSONS.last)
    }

    /**
     * The next thing on the path. Units left behind are asked only for their lessons: what they got later (a text, a test) waits there
     * and does not call anybody back. With everything unlocked it goes on from the lesson [chosen] last, wherever it is (#293).
     */
    fun next(chosen: Pair<Int, Int>? = null): Pair<Int, Int>? {
        val path = units.flatMap { unit -> steps(unit).map { unit to it } }
        if (st.unlockAll) {
            val from = path.indexOf(chosen ?: lastDone()).coerceAtLeast(0)
            return path.drop(from).firstOrNull { (unit, step) -> !isDone(unit, step) }
                ?: path.take(from).firstOrNull { (unit, step) -> step in LESSONS && !isDone(unit, step) }
        }
        val reached = units.lastOrNull { unit -> LESSONS.any { isDone(unit, it) } } ?: 0
        return path.firstOrNull { (unit, step) -> !isDone(unit, step) && (step in LESSONS || unit >= reached) }
    }

    /** The lesson finished last in this level: a set keeps the order in which its items came. */
    private fun lastDone(): Pair<Int, Int>? {
        val numbers = course.units.withIndex().associate { (number, unit) -> unit.id to number }
        return st.done.reversed().firstNotNullOfOrNull { key ->
            val unit = numbers[key.substringBeforeLast('#')]
            val step = key.substringAfterLast('#').toIntOrNull()
            if (unit != null && step != null) unit to step else null
        }
    }

    /** Listening and speaking tasks put off in this level. */
    val postponed: Int get() = Postponed.count(st, course)

    /** The level has a final exam and the learner has not passed it. */
    val examPending: Boolean get() = course.exam != null && !Exam.passed(st, Exam.key(course, null))

    /** The final exam opens only when nothing is put off; an exam passed before stays open for another try. */
    val examLocked: Boolean get() = examPending && postponed > 0

    /** The exam is passed, or (without an exam) every lesson is done and nothing is put off. */
    val finished: Boolean get() = if (course.exam != null) !examPending else units.all(::lessonsDone) && postponed == 0

    private companion object {
        val LESSONS = 0 until UnitSteps.LESSONS
    }
}
