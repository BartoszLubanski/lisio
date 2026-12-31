@file:MustUseReturnValues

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
    /** [st] with every value in its range; equal to [st] when nothing had to be corrected. */
    fun repaired(st: AppState): AppState = st.copy(
        // the app would show the default course and save its progress under the unknown code
        course = if (CourseCatalog.find(st.course) == null) CourseCatalog.default.id else st.course,
        courses = st.courses.mapValues { (_, c) ->
            c.copy(
                speedBest = count(c.speedBest),
                exams = c.exams.mapValues { (_, e) -> e.copy(best = e.best.coerceIn(0, 100), tries = count(e.tries)) },
            )
        },
        mem = st.mem.mapValues { (_, m) ->
            m.copy(b = box(m.b), n = count(m.n), bad = count(m.bad), s = m.s.mapValues { (_, s) -> s.copy(b = box(s.b)) })
        },
        days = st.days.mapValues { day(it.value) },
        others = st.others.mapValues { (_, o) ->
            Share(count(o.xp), count(o.lessons), count(o.sessions), count(o.perfectLessons), o.days.mapValues { day(it.value) })
        },
        checks = st.checks.mapValues { (_, c) -> c.copy(tries = count(c.tries)) },
        xp = count(st.xp), dayXp = count(st.dayXp), streak = count(st.streak),
        freezes = st.freezes.coerceIn(0, Streak.MAX_FREEZES), freezeUsed = count(st.freezeUsed),
        lessons = count(st.lessons), sessions = count(st.sessions), perfectLessons = count(st.perfectLessons),
        levelsDone = count(st.levelsDone),
        goal = st.goal.coerceAtLeast(1), newPerDay = count(st.newPerDay), reminderHour = st.reminderHour.coerceIn(0, 23),
        resets = count(st.resets),
    )

    private fun box(value: Int) = value.coerceIn(0, Memory.MAX_BOX)
    private fun count(value: Int) = value.coerceAtLeast(0)
    private fun day(d: DayStat) =
        DayStat(count(d.answers), count(d.good), count(d.reviews), count(d.reviewsOk), count(d.newItems), count(d.xp), count(d.seconds))
}
