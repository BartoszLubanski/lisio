package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Ans
import pl.lisio.app.data.DayStat

/**
 * Dziennik odpowiedzi i statystyki dzienne: dane do mierzenia skuteczności nauki
 * (trafność w zaległych powtórkach, nowy materiał dziennie) i do przyszłego strojenia algorytmu powtórek.
 */
object Journal {
    const val LOG_MAX = 1000
    const val DAYS_MAX = 90

    /** Docelowy przedział trafności w zaległych powtórkach (ok. 85% = optymalna trudność). */
    val TARGET_REVIEW_ACCURACY = 0.80..0.90

    fun record(st: AppState, key: String, code: String, grade: Grade, outcome: AnswerOutcome, now: Long, day: Long) {
        st.log.add(Ans(key, code, grade.ordinal, outcome.wasReview, outcome.boxBefore, now))
        if (st.log.size > LOG_MAX) st.log.subList(0, st.log.size - LOG_MAX).clear()

        val d = st.days.getOrPut(day) { DayStat() }
        val ok = grade != Grade.AGAIN
        d.answers++
        if (ok) d.good++
        if (outcome.wasReview) { d.reviews++; if (ok) d.reviewsOk++ }
        if (outcome.wasNew) d.newItems++
        if (st.days.size > DAYS_MAX) st.days.keys.sorted().take(st.days.size - DAYS_MAX).forEach { st.days.remove(it) }
    }

    fun newToday(st: AppState, day: Long): Int = st.days[day]?.newItems ?: 0

    data class Rate(val ok: Int, val total: Int) {
        val value: Double? get() = if (total == 0) null else ok.toDouble() / total
        val percent: Int? get() = value?.let { (it * 100).toInt() }
    }

    /** Trafność w zaległych powtórkach z ostatnich [days] dni (włącznie z dzisiaj). */
    fun reviewAccuracy(st: AppState, day: Long, days: Int = 7): Rate {
        var ok = 0
        var total = 0
        for (d in (day - days + 1)..day) st.days[d]?.let { ok += it.reviewsOk; total += it.reviews }
        return Rate(ok, total)
    }

    /** Trafność wszystkich odpowiedzi z ostatnich [days] dni. */
    fun accuracy(st: AppState, day: Long, days: Int = 7): Rate {
        var ok = 0
        var total = 0
        for (d in (day - days + 1)..day) st.days[d]?.let { ok += it.good; total += it.answers }
        return Rate(ok, total)
    }
}
