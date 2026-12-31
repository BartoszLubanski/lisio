package pl.lisio.app.logic

import pl.lisio.app.model.WriteCheck

/** What the app can say about a text in the learner's own words without understanding it (#290). */
object OwnText {
    /** What came out of one [WriteCheck]. */
    sealed interface Result {
        /** The app found what it was looking for. */
        data object Found : Result

        /** There is less of it than there should be. */
        data object Missing : Result

        /** [phrase] is a mistake for sure. */
        data class Mistake(val phrase: String) : Result

        /** Only the learner can tell. */
        data object Ask : Result
    }

    private val WORD = Regex("""[\p{L}\p{N}]+(?:'\p{L}+)?""")

    /** A hyphenated word is one word, and every other mark is a piece of its own, so no phrase reaches over a comma (#308). */
    private val PIECE = Regex("""[\p{L}\p{N}]+(?:['-][\p{L}\p{N}]+)*|[^\s\p{L}\p{N}]""")
    private val SENTENCE_END = Regex("""[.!?\n]+""")

    private fun split(text: String, by: Regex): List<String> = by.findAll(text.lowercase().replace('’', '\'')).map { it.value }.toList()

    private fun words(text: String): List<String> = split(text, WORD)

    fun wordCount(text: String): Int = words(text).size

    fun check(text: String, c: WriteCheck): Result {
        val sentences = text.split(SENTENCE_END)
        val pieces = sentences.map { split(it, PIECE) }
        c.bad
            .firstOrNull { phrase ->
                val p = split(phrase.removePrefix("^").removeSuffix("$"), PIECE)
                pieces.any { has(it, p, first = phrase.startsWith("^"), last = phrase.endsWith("$")) }
            }?.let { return Result.Mistake(it.removePrefix("^").removeSuffix("$")) }
        if (c.find.isEmpty()) return Result.Ask
        val said = sentences.map(::words)
        val found = c.find.sumOf { phrase -> words(phrase).let { p -> said.sumOf { s -> s.windowed(p.size).count { it == p } } } }
        return if (found >= c.n) Result.Found else Result.Missing
    }

    /** [phrase] stands in the [sentence]: at its start, when it has to be [first], and at its end, when it has to be [last]. */
    private fun has(sentence: List<String>, phrase: List<String>, first: Boolean, last: Boolean): Boolean {
        val end = sentence.size - phrase.size
        return (0..end).any { at -> (!first || at == 0) && (!last || at == end) && sentence.subList(at, at + phrase.size) == phrase }
    }
}
