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
        fun fix(value: Int, range: IntRange, set: (Int) -> kotlin.Unit) {
            if (value !in range) { set(value.coerceIn(range)); changed = true }
        }
        st.mem.values.forEach { m ->
            fix(m.b, BOXES) { m.b = it }
            fix(m.n, COUNT) { m.n = it }
            fix(m.bad, COUNT) { m.bad = it }
            m.s.values.forEach { s -> fix(s.b, BOXES) { s.b = it } }
        }
        (st.days.values + st.others.values.flatMap { it.days.values }).forEach { d ->
            fix(d.answers, COUNT) { d.answers = it }
            fix(d.good, COUNT) { d.good = it }
            fix(d.reviews, COUNT) { d.reviews = it }
            fix(d.reviewsOk, COUNT) { d.reviewsOk = it }
            fix(d.newItems, COUNT) { d.newItems = it }
            fix(d.xp, COUNT) { d.xp = it }
            fix(d.seconds, COUNT) { d.seconds = it }
        }
        st.others.values.forEach { o ->
            fix(o.xp, COUNT) { o.xp = it }
            fix(o.lessons, COUNT) { o.lessons = it }
            fix(o.sessions, COUNT) { o.sessions = it }
            fix(o.perfectLessons, COUNT) { o.perfectLessons = it }
        }
        fix(st.resets, COUNT) { st.resets = it }
        st.courses.values.forEach { c ->
            fix(c.speedBest, COUNT) { c.speedBest = it }
            c.exams.values.forEach { e ->
                fix(e.best, 0..100) { e.best = it }
                fix(e.tries, COUNT) { e.tries = it }
            }
        }
        st.checks.values.forEach { c -> fix(c.tries, COUNT) { c.tries = it } }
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
