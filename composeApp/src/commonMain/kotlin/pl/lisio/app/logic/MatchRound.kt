package pl.lisio.app.logic

/**
 * State of one "match the pairs" exercise (#105), free of UI timing: pick a left item and a right item
 * (in any order); when both are picked they are checked and the selection clears.
 * Items are identified by the target-language word.
 */
class MatchRound(private val items: List<String>) {
    enum class Outcome { NONE, MATCH, MISS }

    var left: String? = null
        private set
    var right: String? = null
        private set
    private val matched = mutableSetOf<String>()
    private val missedOnce = mutableSetOf<String>()

    val matchedCount: Int get() = matched.size
    val done: Boolean get() = matched.size == items.size

    fun isMatched(item: String) = item in matched

    /** True when [item] was matched wrongly at least once (its first attempt counts as a mistake). */
    fun wasMissed(item: String) = item in missedOnce

    fun pickLeft(item: String): Outcome {
        if (item !in matched) left = item
        return resolve()
    }
    fun pickRight(item: String): Outcome {
        if (item !in matched) right = item
        return resolve()
    }

    private fun resolve(): Outcome {
        val l = left ?: return Outcome.NONE
        val r = right ?: return Outcome.NONE
        left = null
        right = null
        return if (l == r) {
            matched += l
            Outcome.MATCH
        } else {
            missedOnce += l
            Outcome.MISS
        }
    }
}
