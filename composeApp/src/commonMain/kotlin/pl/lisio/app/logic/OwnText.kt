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
    private val SENTENCE_END = Regex("""[.!?\n]+""")

    private fun words(text: String): List<String> = WORD.findAll(text.lowercase().replace('’', '\'')).map { it.value }.toList()

    fun wordCount(text: String): Int = words(text).size

    fun check(text: String, c: WriteCheck): Result {
        val sentences = text.split(SENTENCE_END).map(::words).filter { it.isNotEmpty() }
        c.bad.firstOrNull { phrase -> sentences.any { has(it, phrase) } }?.let { return Result.Mistake(it.removePrefix("^")) }
        if (c.find.isEmpty()) return Result.Ask
        val found = c.find.sumOf { phrase -> words(phrase).let { p -> sentences.sumOf { s -> s.windowed(p.size).count { it == p } } } }
        return if (found >= c.n) Result.Found else Result.Missing
    }

    private fun has(sentence: List<String>, phrase: String): Boolean {
        val p = words(phrase)
        return if (phrase.startsWith("^")) sentence.take(p.size) == p else sentence.windowed(p.size).any { it == p }
    }
}
