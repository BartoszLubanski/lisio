package pl.lisio.app.data

import pl.lisio.app.logic.CoursePath
import pl.lisio.app.logic.LessonEnd
import pl.lisio.app.logic.Memory
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseInfo

/**
 * The chosen course at its level and what the learner did in it: the questions that more than one screen asks. [loaded] is the content of
 * the loaded level, [earlier] that of the levels below.
 */
class LevelProgress(
    private val store: Store,
    private val info: CourseInfo,
    private val loaded: Course,
    earlier: List<Course>,
    private val now: () -> Long,
) {
    /** Course for the current level (null = level not available yet). */
    val course: Course? get() = if (store.state.level == loaded.level) loaded else null

    /**
     * Everything taught up to this level, for reviews and practice. The units of this level come first, so a unit of [course] has the
     * same index here; the units of the levels below follow.
     */
    val known: Course = if (earlier.isEmpty()) {
        loaded
    } else {
        loaded.copy(units = loaded.units + earlier.flatMap { it.units }, pairs = loaded.pairs + earlier.flatMap { it.pairs })
    }

    /** [st] is the state in the middle of a change. */
    fun path(st: AppState = store.state): CoursePath? = course?.let { CoursePath(it, st) }

    /** Never true in a course whose level is still being written. */
    val finished: Boolean get() = info.complete && path()?.finished == true

    /** Listening / speaking tasks put off in this level. */
    val postponed: Int get() = path()?.postponed ?: 0

    fun dueCount(): Int = Memory.dueKeys(store.state, known, now()).size

    /** Known words of the course counted by strength: index 0 = new … 4 = strong, see [Memory.strength]. */
    fun wordStrengths(): List<Int> {
        val all = Memory.levelKeys(store.state, known).filter { Memory.kindOf(it) == 'w' }.map { Memory.strength(store.state, it, now()) }
        return List(5) { s -> all.count { it == s } }
    }

    fun lessonEnd() = LessonEnd(course ?: loaded, known, info.complete, store.today(), now())
}
