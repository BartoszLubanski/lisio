@file:MustUseReturnValues

package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changed

/**
 * A small fixed set of achievements (#85), computed from the saved state.
 * An unlocked achievement is stored in [AppState.achievements] (id -> time) and never taken back.
 */
object Achievements {
    enum class Kind { LESSONS, WORDS, STREAK, PERFECT, UNITS, LEVELS, COURSES, XP }

    /** [target] is the value of [kind] needed to unlock it. Ids are saved: never change them. */
    data class Def(val id: String, val kind: Kind, val target: Int)

    val all = listOf(
        Def("first_lesson", Kind.LESSONS, 1),
        Def("words_25", Kind.WORDS, 25),
        Def("streak_7", Kind.STREAK, 7),
        Def("perfect_lesson", Kind.PERFECT, 1),
        Def("first_unit", Kind.UNITS, 1),
        Def("words_100", Kind.WORDS, 100),
        Def("xp_1000", Kind.XP, 1000),
        Def("streak_30", Kind.STREAK, 30),
        Def("second_course", Kind.COURSES, 2),
        Def("level_done", Kind.LEVELS, 1),
    )

    fun def(id: String): Def? = all.firstOrNull { it.id == id }

    /** Current value of a metric. */
    fun value(st: AppState, kind: Kind): Int = when (kind) {
        Kind.LESSONS -> st.lessons
        Kind.WORDS -> st.mem.keys.count { Memory.kindOf(it) == 'w' }
        Kind.STREAK -> st.streak
        Kind.PERFECT -> st.perfectLessons
        Kind.UNITS -> unitsDone(st.done)
        Kind.LEVELS -> st.levelsDone
        Kind.COURSES -> st.done.mapNotNull { it.substringBefore('.', "").ifEmpty { null } }.toSet().size
        Kind.XP -> st.xp
    }

    /** Progress 0..1 towards [d]; 1 once unlocked. */
    fun progress(st: AppState, d: Def): Float =
        if (d.id in st.achievements) 1f else (value(st, d.kind).toFloat() / d.target).coerceIn(0f, 1f)

    /** Achievements whose target is reached but which are not unlocked yet, in [all] order. */
    fun reached(st: AppState): List<Def> = all.filter { it.id !in st.achievements && value(st, it.kind) >= it.target }

    /** Unlocks everything [reached] and returns it. */
    fun check(st: AppState, now: Long): Changed<List<Def>> {
        val new = reached(st)
        return Changed(st.copy(achievements = st.achievements + new.associate { it.id to now }), new)
    }

    /** Units with all their lessons done: lesson keys are "<unit id>#<lesson>" (see Memory.lessonKey). */
    fun unitsDone(done: Set<String>): Int {
        // reading, writing and the test of a topic do not stand in for a lesson
        val lessons = (0 until UnitSteps.LESSONS).map { "$it" }.toSet()
        return done
            .filter { '#' in it && '|' !in it && it.substringAfterLast('#') in lessons }
            .groupBy { it.substringBeforeLast('#') }
            .count { (_, keys) ->
                keys.size == lessons.size
            }
    }
}
