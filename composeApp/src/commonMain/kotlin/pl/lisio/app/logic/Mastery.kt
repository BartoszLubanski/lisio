@file:MustUseReturnValues

package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changed
import pl.lisio.app.data.UnitCheck
import pl.lisio.app.model.Course

/**
 * Mastery check of a unit some days after its last lesson (#119): only what is still remembered then counts as
 * "now you can". It is offered, never required: lessons, the path and the exam do not wait for it.
 */
object Mastery {
    const val DELAY_DAYS = 3
    const val RETRY_DAYS = 2
    const val TASKS = 8

    /** Share of right answers that confirms the unit. */
    const val PASS = 0.75

    /** The last lesson of the unit is done: the check waits [DELAY_DAYS] days. */
    fun schedule(st: AppState, unitId: String, now: Long): AppState =
        if (unitId in st.checks) st else st.copy(checks = st.checks + (unitId to UnitCheck(due = now + DELAY_DAYS * Memory.DAY)))

    /** Index of the unit whose check waits the longest, or null. */
    fun waiting(st: AppState, course: Course, now: Long): Int? = course.units.indices
        .filter { ui -> st.checks[course.units[ui].id]?.let { !it.passed && it.due <= now } == true }
        .minByOrNull { st.checks.getValue(course.units[it].id).due }

    fun passed(st: AppState, unitId: String): Boolean = st.checks[unitId]?.passed == true

    /** Opened: whoever leaves it unfinished is asked again the next day, so the main button is never stuck on it. */
    fun open(st: AppState, unitId: String, now: Long): AppState {
        val c = st.checks[unitId] ?: UnitCheck()
        return st.copy(checks = st.checks + (unitId to c.copy(due = maxOf(c.due, now + Memory.DAY))))
    }

    /** Adds the attempt; the result is whether the unit is confirmed. A later failure does not take a confirmation away. */
    fun finish(st: AppState, unitId: String, ok: Int, total: Int, now: Long): Changed<Boolean> {
        val c = st.checks[unitId] ?: UnitCheck()
        val pass = total > 0 && ok >= total * PASS
        val next = UnitCheck(due = now + RETRY_DAYS * Memory.DAY, passed = c.passed || pass, tries = c.tries + 1)
        return Changed(st.copy(checks = st.checks + (unitId to next)), pass)
    }
}
