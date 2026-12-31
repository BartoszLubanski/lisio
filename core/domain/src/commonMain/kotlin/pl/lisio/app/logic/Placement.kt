@file:MustUseReturnValues

package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.model.Course
import kotlin.math.ceil
import kotlin.math.ln

/**
 * Placement test: binary search for the starting unit.
 *
 * Each probe checks one unit with two questions (word + grammar). Both correct = the learner knows the unit
 * (search later units); a mistake = they do not (search earlier units; the second question is skipped).
 * [result] is the first unit to study. Two questions per probe lower the chance of passing by guessing (about 1/4 · 1/3 ≈ 8%).
 */
class PlacementTest(val unitCount: Int, val maxProbes: Int = probesFor(unitCount) + 1) {
    var lo = 0
        private set
    var hi = unitCount
        private set
    var probes = 0
        private set

    /** Question number within the current probe: 0 = word, 1 = grammar. */
    var step = 0
        private set

    val finished: Boolean get() = lo >= hi || probes >= maxProbes

    /** First unit to study (0 = from the beginning, [unitCount] = the whole level is known). */
    val result: Int get() = lo

    /** Unit being checked. */
    val currentUnit: Int get() = (lo + hi) / 2

    /** Estimated number of questions (for the progress bar). */
    val expectedQuestions: Int get() = 2 * probesFor(unitCount)

    fun answer(ok: Boolean) {
        if (finished) return
        if (!ok) {
            hi = currentUnit
            endProbe()
            return
        }
        if (step == 0) {
            step = 1
            return
        }
        lo = currentUnit + 1
        endProbe()
    }

    private fun endProbe() {
        step = 0
        probes++
    }

    companion object {
        fun probesFor(n: Int): Int = if (n <= 0) 0 else ceil(ln(n + 1.0) / ln(2.0)).toInt()

        /** Number of days over which the due dates of seeded items are spread. */
        const val SEED_SPREAD_DAYS = 14

        /**
         * Words and grammar questions from units before [untilUnit] are added to memory in box 2,
         * with due dates spread over [SEED_SPREAD_DAYS] days, so reviews quickly verify whether the learner knows them.
         */
        fun seedKnown(st: AppState, course: Course, untilUnit: Int, now: Long): AppState {
            val keys = (0 until minOf(untilUnit, course.units.size)).flatMap { ui ->
                val u = course.units[ui]
                u.words.indices.map { Memory.keyWord(course, ui, it) } +
                    u.gram.quiz.indices.map { Memory.keyGram(course, ui, it) }
            }
            val due = keys.distinct().withIndex().associate { (i, key) -> key to now + (1 + i % SEED_SPREAD_DAYS) * Memory.DAY }
            return Memory.seed(st, due, box = 2, now = now)
        }
    }
}
