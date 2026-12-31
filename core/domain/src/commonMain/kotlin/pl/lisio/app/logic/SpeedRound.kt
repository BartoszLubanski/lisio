@file:MustUseReturnValues

package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.model.Course
import pl.lisio.app.model.Word
import kotlin.random.Random

/** A known word and four meanings, one of them right. */
data class SpeedQuestion(val word: Word, val options: List<String>) {
    val right: Int get() = options.indexOf(word.translation)
}

/** Speed round (#90): as many meanings of known words as possible in a minute. It trains fluency, not new material. */
object SpeedRound {
    const val SECONDS = 60

    /** With fewer known words the same ones would come back within a round. */
    const val MIN_WORDS = 12
    const val MAX_XP = 10

    /** Words of the course that were answered correctly before and not wrong the last time. */
    fun known(st: AppState, course: Course): List<String> = Memory
        .levelKeys(st, course)
        .filter { Memory.kindOf(it) == 'w' && st.mem.getValue(it).let { m -> m.b >= 1 && m.lastOk != false } }

    fun question(course: Course, key: String, rnd: Random): SpeedQuestion {
        val at = requireNotNull(Memory.parse(key, course)) { "$key is not in the course" }
        val words = course.units[at.unit].words
        val w = words[at.index]
        return SpeedQuestion(w, (otherMeanings(w, words).shuffled(rnd).take(3) + w.translation).shuffled(rnd))
    }

    /** Saves an answer to the item's memory (see [Memory.recogniseQuickly]) and the answer log. */
    fun answer(st: AppState, key: String, ok: Boolean, now: Long, day: Long, given: String? = null): AppState {
        val (next, outcome) = Memory.recogniseQuickly(st, key, ok, now)
        return Journal.record(next, key, ExerciseKind.SPEED, if (ok) Grade.GOOD else Grade.AGAIN, outcome, now, day, given = given)
    }

    fun xp(right: Int): Int = minOf(right / 2, MAX_XP)
}

/** Polish meanings of [words] that would be wrong for [w]: words that share a meaning with it are left out. */
internal fun otherMeanings(w: Word, words: List<Word>): List<String> =
    words.filter { it != w && meanings(it).intersect(meanings(w)).isEmpty() }.map { it.translation }.distinct()

private fun meanings(w: Word) = w.translation.lowercase().split(',').map { it.substringBefore('(').trim() }.toSet()
