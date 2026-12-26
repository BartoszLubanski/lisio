package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Ans
import pl.lisio.app.data.changeAll

/**
 * Answer log and daily statistics: data for measuring learning effectiveness
 * (accuracy on due reviews, new material per day) and for tuning the spaced repetition algorithm later.
 */
object Journal {
    const val LOG_MAX = 1000
    const val DAYS_MAX = 90
    /** Longer wrong answers are cut, so the log stays small. */
    const val ANSWER_MAX = 80

    /** Target accuracy range for due reviews (about 85% = optimal difficulty). */
    val TARGET_REVIEW_ACCURACY = 0.80..0.90

    fun record(st: AppState, key: String, kind: ExerciseKind, grade: Grade, outcome: AnswerOutcome, now: Long, day: Long, mistake: MistakeType? = null, given: String? = null) {
        val wrong = given?.trim()?.take(ANSWER_MAX)?.takeIf { grade == Grade.AGAIN && it.isNotEmpty() }
        st.log.add(Ans(key, kind.code, grade.ordinal, outcome.wasReview, outcome.boxBefore, now, mistake?.code, wrong))
        if (st.log.size > LOG_MAX) st.log.subList(0, st.log.size - LOG_MAX).clear()

        val ok = grade != Grade.AGAIN
        fun one(counts: Boolean) = if (counts) 1 else 0
        st.changeDay(day) {
            copy(
                answers = answers + 1, good = good + one(ok), newItems = newItems + one(outcome.wasNew),
                reviews = reviews + one(outcome.wasReview), reviewsOk = reviewsOk + one(outcome.wasReview && ok),
            )
        }
        trimDays(st)
    }

    /** Keeps the newest [DAYS_MAX] days. */
    fun trimDays(st: AppState) {
        if (st.days.size > DAYS_MAX) st.days.keys.sorted().take(st.days.size - DAYS_MAX).forEach { st.days.remove(it) }
        val first = st.days.keys.minOrNull() ?: return
        if (st.days.size == DAYS_MAX) st.frozen.removeAll { it < first }
        st.others.changeAll { share -> share.copy(days = share.days.filterKeys { it in st.days }) }
    }

    fun newToday(st: AppState, day: Long): Int = st.days[day]?.newItems ?: 0

    data class Rate(val ok: Int, val total: Int) {
        val value: Double? get() = if (total == 0) null else ok.toDouble() / total
        val percent: Int? get() = value?.let { (it * 100).toInt() }
    }

    /** Accuracy on due reviews over the last [days] days (including today). */
    fun reviewAccuracy(st: AppState, day: Long, days: Int = 7): Rate {
        var ok = 0
        var total = 0
        for (d in (day - days + 1)..day) st.days[d]?.let { ok += it.reviewsOk; total += it.reviews }
        return Rate(ok, total)
    }

    /** Accuracy of all answers over the last [days] days. */
    fun accuracy(st: AppState, day: Long, days: Int = 7): Rate {
        var ok = 0
        var total = 0
        for (d in (day - days + 1)..day) st.days[d]?.let { ok += it.good; total += it.answers }
        return Rate(ok, total)
    }
}
