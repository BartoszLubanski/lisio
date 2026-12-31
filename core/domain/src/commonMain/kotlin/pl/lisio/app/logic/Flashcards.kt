package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import kotlin.random.Random

/**
 * Flashcards in the daily review (#96): the learner recalls a word and rates themself. Quick, but only a self-assessment, so
 * a card takes at most every fourth place, never follows another card of the same word and trains no more than recognition.
 */
object Flashcards {
    /** Weaker words are asked by the app itself. */
    const val MIN_BOX = 2

    /** Which of the [review] items are shown as cards. */
    fun choose(st: AppState, review: List<String>, now: Long, rnd: Random): Set<String> {
        val last = st.log.associate { it.k to it.x }
        return review
            .filter { k ->
                val m = st.mem.getValue(k)
                Memory.kindOf(k) == 'w' && m.due <= now && m.b >= MIN_BOX && m.lastOk != false && last[k] != ExerciseKind.FLASHCARD.code
            }.shuffled(rnd)
            .take(review.size / 4)
            .toSet()
    }

    /** A possible rating and for how long it puts the word off (0 = it comes back in this session). */
    data class Rating(val grade: Grade, val delay: Long)

    /** Ratings that make a difference now: when two of them lead to the same date, only [Grade.GOOD] stays. */
    fun ratings(st: AppState, key: String, now: Long): List<Rating> {
        val all = Grade.entries.map { Rating(it, Memory.delayAfter(st, key, it, Effort.RECALL, now)) }
        val good = all.first { it.grade == Grade.GOOD }
        return all.filter { it.grade == Grade.GOOD || it.delay != good.delay }
    }
}
