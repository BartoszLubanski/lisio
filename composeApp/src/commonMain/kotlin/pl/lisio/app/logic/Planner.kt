package pl.lisio.app.logic

/** Co planer proponuje jako następny krok. */
sealed class Plan {
    /** Najpierw zaległe powtórki. */
    data class Review(val due: Int) : Plan()

    /** Następna lekcja na ścieżce ([warmUp] = ile powtórek trafi do rozgrzewki). */
    data class Lesson(val unit: Int, val lesson: Int, val warmUp: Int) : Plan()

    /** Limit nowego materiału osiągnięty i nic nie czeka: trening albo przerwa do jutra. */
    data object Rest : Plan()

    /** Cały poziom ukończony i nic nie czeka. */
    data object LevelDone : Plan()
}

/**
 * Planer dnia: jeden przycisk „Ucz się”. Kolejność: zaległe powtórki → nowy materiał (z limitem dziennym).
 * Limit jest miękki: planer go pilnuje, ale ścieżka pozwala uczyć się dalej.
 */
object Planner {
    /** Od tylu zaległych powtórek planer kieruje najpierw do powtórki. */
    const val REVIEW_FIRST = 12

    /** Ile powtórek mieści rozgrzewka przed lekcją słowną. */
    const val WARMUP_MAX = 3

    /**
     * @param due liczba zaległych powtórek
     * @param newToday elementy spotkane dziś pierwszy raz
     * @param newPerDay dzienny limit nowych elementów
     * @param next następna lekcja na ścieżce (część, lekcja) albo null, gdy poziom ukończony
     */
    fun recommend(due: Int, newToday: Int, newPerDay: Int, next: Pair<Int, Int>?): Plan = when {
        due >= REVIEW_FIRST -> Plan.Review(due)
        newToday >= newPerDay -> if (due > 0) Plan.Review(due) else Plan.Rest
        next != null -> Plan.Lesson(next.first, next.second, warmUp = if (next.second in 1..4) minOf(due, WARMUP_MAX) else 0)
        due > 0 -> Plan.Review(due)
        else -> Plan.LevelDone
    }

    /** Czy przed rozpoczęciem nowej lekcji warto ostrzec o limicie nowego materiału. */
    fun overNewLimit(newToday: Int, newPerDay: Int) = newToday >= newPerDay
}
