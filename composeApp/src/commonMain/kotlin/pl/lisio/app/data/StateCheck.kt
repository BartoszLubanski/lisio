package pl.lisio.app.data

import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Streak
import pl.lisio.app.model.CourseCatalog

/**
 * Brings loaded values into the range the app works with (#171): a memory box outside 0–7 would crash every start.
 * The app does not write such values itself; a file, a browser or a server may.
 *
 * Times are left alone on purpose. "Now" may be wrong on a phone with a reset clock, and correcting the times
 * against it would ruin a good review schedule.
 */
object StateCheck {
    private val BOXES = 0..Memory.MAX_BOX
    private val COUNT = 0..Int.MAX_VALUE

    /** Repairs [st] in place and returns true when something had to be changed. */
    fun repair(st: AppState): Boolean {
        var changed = false
        fun fixed(value: Int, range: IntRange = COUNT): Int = value.coerceIn(range).also { if (it != value) changed = true }
        fun fix(value: Int, range: IntRange, set: (Int) -> kotlin.Unit) {
            if (value !in range) set(fixed(value, range))
        }
        fun day(d: DayStat) = DayStat(
            fixed(d.answers), fixed(d.good), fixed(d.reviews), fixed(d.reviewsOk), fixed(d.newItems), fixed(d.xp), fixed(d.seconds),
        )
        st.mem.changeAll { m ->
            m.copy(b = fixed(m.b, BOXES), n = fixed(m.n), bad = fixed(m.bad), s = m.s.mapValues { (_, s) -> s.copy(b = fixed(s.b, BOXES)) })
        }
        st.days.changeAll(::day)
        st.others.changeAll { o ->
            Share(fixed(o.xp), fixed(o.lessons), fixed(o.sessions), fixed(o.perfectLessons), o.days.mapValues { day(it.value) })
        }
        fix(st.resets, COUNT) { st.resets = it }
        st.courses.changeAll { c ->
            c.copy(speedBest = fixed(c.speedBest), exams = c.exams.mapValues { (_, e) -> e.copy(best = fixed(e.best, 0..100), tries = fixed(e.tries)) })
        }
        st.checks.changeAll { it.copy(tries = fixed(it.tries)) }
        fix(st.xp, COUNT) { st.xp = it }
        fix(st.dayXp, COUNT) { st.dayXp = it }
        fix(st.streak, COUNT) { st.streak = it }
        fix(st.freezes, 0..Streak.MAX_FREEZES) { st.freezes = it }
        fix(st.freezeUsed, COUNT) { st.freezeUsed = it }
        fix(st.lessons, COUNT) { st.lessons = it }
        fix(st.sessions, COUNT) { st.sessions = it }
        fix(st.perfectLessons, COUNT) { st.perfectLessons = it }
        fix(st.levelsDone, COUNT) { st.levelsDone = it }
        fix(st.goal, 1..Int.MAX_VALUE) { st.goal = it }
        fix(st.newPerDay, COUNT) { st.newPerDay = it }
        fix(st.reminderHour, 0..23) { st.reminderHour = it }
        if (CourseCatalog.find(st.course) == null) {
            st.course = CourseCatalog.default.id // the app would show this course and save its progress under the unknown code
            changed = true
        }
        return changed
    }
}

/** Puts a changed record in the place of every record. */
internal fun <K, V> MutableMap<K, V>.changeAll(change: (V) -> V) {
    for (entry in entries) entry.setValue(change(entry.value))
}
