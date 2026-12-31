package pl.lisio.app.logic

/** What the planner suggests as the next step. */
sealed class Plan {
    /** Due reviews first. */
    data class Review(val due: Int) : Plan()

    /** Next lesson on the path ([warmUp] = how many reviews go into the warm-up). */
    data class Lesson(val unit: Int, val lesson: Int, val warmUp: Int) : Plan()

    /** New material limit reached and nothing is due: practice or a break until tomorrow. */
    data object Rest : Plan()

    /** Short mastery check of a unit finished some days ago (#119). */
    data class Check(val unit: Int) : Plan()

    /** All lessons are finished, but listening or speaking tasks were put off (#113). */
    data class CatchUp(val tasks: Int) : Plan()

    /** All lessons are finished and the final exam is not passed yet. */
    data object Exam : Plan()

    /** The whole level is finished and nothing is due. */
    data object LevelDone : Plan()
}

/**
 * Daily planner behind the single "Learn" button. Order: due reviews → mastery check → new material (with a daily limit).
 * The limit is soft: the planner respects it, but the path still lets the learner continue.
 */
object Planner {
    /** From this many due reviews on, the planner suggests a review first. */
    const val REVIEW_FIRST = 12

    /**
     * After this many reviews in one day (about three sessions) new material gets its turn, even when more are due:
     * hundreds can wait after a long break, and they must not block every new lesson (#183).
     */
    const val REVIEWS_BEFORE_NEW = 36

    /** More is due than one day of reviews: the texts then do not count, they say that a little a day is enough. */
    fun backlog(due: Int) = due > REVIEWS_BEFORE_NEW

    /** How many reviews fit into the warm-up before a vocabulary lesson. */
    const val WARMUP_MAX = 3

    /**
     * @param due number of due reviews
     * @param newToday items encountered for the first time today
     * @param newPerDay daily limit of new items
     * @param examPending the level has a final exam that is not passed yet
     * @param postponed listening and speaking tasks still to be done
     * @param check unit whose mastery check is waiting
     * @param next next lesson on the path (unit, lesson), or null when the level is finished
     * @param reviewedToday reviews already done today
     */
    fun recommend(
        due: Int,
        newToday: Int,
        newPerDay: Int,
        next: Pair<Int, Int>?,
        examPending: Boolean = false,
        postponed: Int = 0,
        check: Int? = null,
        reviewedToday: Int = 0,
    ): Plan = when {
        due >= REVIEW_FIRST && reviewedToday < REVIEWS_BEFORE_NEW -> Plan.Review(due)
        check != null -> Plan.Check(check)
        next != null && newToday >= newPerDay -> if (due > 0) Plan.Review(due) else Plan.Rest
        next != null -> Plan.Lesson(next.first, next.second, warmUp = if (next.second in 1..4) minOf(due, WARMUP_MAX) else 0)
        due > 0 && (reviewedToday < REVIEWS_BEFORE_NEW || (postponed == 0 && !examPending)) -> Plan.Review(due)
        postponed > 0 -> Plan.CatchUp(postponed)
        examPending -> Plan.Exam
        else -> Plan.LevelDone
    }

    /** Whether to warn about the new material limit before starting a new lesson. */
    fun overNewLimit(newToday: Int, newPerDay: Int) = newToday >= newPerDay
}
