package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.ExerciseKind.*

/** Numbers for the statistics screen (#85), from the daily statistics and the answer log. */
object Stats {
    /** Exercise groups shown in "accuracy by exercise". */
    enum class Category(vararg kinds: ExerciseKind) {
        CHOICE(PICK, CHOOSE, CHOOSE_SENTENCE, FILL, RULE, STORY, MATCH, SPEED),
        LISTENING(DICTATION, LISTEN, PAIR),
        TYPING(TYPE, BUILD, WRITE, WRITE_RULE),
        SPEAKING(SPEAK),
        ;

        /** Codes in the answer log. */
        val codes: Set<String> = kinds.map { it.code }.toSet()
    }

    /** XP per day for the last [days] days, oldest first (today last). */
    fun xpSeries(st: AppState, today: Long, days: Int): List<Int> = (today - days + 1..today).map { st.days[it]?.xp ?: 0 }

    /** Total of the last [days] days and of the [days] days before them. */
    fun xpTotals(st: AppState, today: Long, days: Int): Pair<Int, Int> =
        xpSeries(st, today, days).sum() to xpSeries(st, today - days, days).sum()

    /** Change against the previous period in percent, or null when there is nothing to compare with. */
    fun change(current: Int, previous: Int): Int? = if (previous == 0) null else ((current - previous) * 100) / previous

    fun seconds(st: AppState, today: Long, days: Int): Int = (today - days + 1..today).sumOf { st.days[it]?.seconds ?: 0 }

    /** Days with at least one answer among the last [days] days, oldest first. */
    fun activeDays(st: AppState, today: Long, days: Int): List<Boolean> = (today - days + 1..today).map { (st.days[it]?.answers ?: 0) > 0 }

    /** Accuracy per exercise group for answers since [since] (ms); groups without answers are left out. */
    fun accuracyByCategory(st: AppState, since: Long): Map<Category, Journal.Rate> {
        val out = linkedMapOf<Category, Journal.Rate>()
        Category.entries.forEach { c ->
            val answers = st.log.filter { it.t >= since && it.x in c.codes }
            if (answers.isNotEmpty()) out[c] = Journal.Rate(answers.count { it.g > 0 }, answers.size)
        }
        return out
    }

    /** The weakest group with at least [minAnswers] answers, if it is clearly below the others (under 80%). */
    fun weakest(rates: Map<Category, Journal.Rate>, minAnswers: Int = 5): Category? =
        rates.filter { it.value.total >= minAnswers && (it.value.value ?: 1.0) < 0.8 }.minByOrNull { it.value.value ?: 1.0 }?.key
}
