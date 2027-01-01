package pl.lisio.app.logic

import pl.lisio.app.model.Course
import pl.lisio.app.model.Sentence
import pl.lisio.app.model.TypedGrammar

/** Result of checking a typed sentence (#112). */
sealed interface SentenceResult {
    /** Right. [same] = false: another correct translation than the one the course teaches. */
    data class Correct(val same: Boolean) : SentenceResult

    /** Accepted with a note: the meaning is right, a detail is not. */
    data class Almost(val detail: Detail) : SentenceResult

    /** Close enough for a hint and a second chance. [word] = the learner's word that does not fit. */
    data class Close(val problem: Problem, val word: String? = null) : SentenceResult
    data object Wrong : SentenceResult

    enum class Detail { TYPO, ACCENT, ARTICLE }
    enum class Problem { ORDER, MISSING, EXTRA, WORD }
}

/**
 * Checks typed sentences. The rule of the exercise: never call a correct sentence wrong.
 * Both sides are brought to a common form ([SentenceRules]): full forms instead of contractions, "I've got" = "I have",
 * "Yesterday I…" = "I… yesterday", British = American words. Translations that differ more are listed in [Sentence.alts].
 */
class SentenceChecker(course: Course) {
    private val courseId = course.id
    private val rules = SentenceRules.of(course.language)
    private val lang = LanguageProfiles.of(course.language)

    /** Every word form used in the course: such a word is a different word, not a typo. */
    private val known: Set<String> by lazy {
        val texts = course.units.flatMap { u ->
            u.words.flatMap { listOf(it.text) + it.alts + it.forms } + u.sent.flatMap { s ->
                listOf(s.text) + s.alts.flatMap(::expandChoices)
            } + u.story.lines.map { it.text }
        }
        texts.flatMapTo(HashSet()) { rules.canonical(it) }
    }

    fun check(answer: String, s: Sentence): SentenceResult {
        val a = rules.canonical(answer)
        if (a.isEmpty()) return SentenceResult.Wrong
        rules.brokenForm(answer)?.let { return SentenceResult.Close(SentenceResult.Problem.WORD, it) }
        val model = rules.canonical(s.text)
        if (a == model) return SentenceResult.Correct(same = true)
        val goods = goods(s)
        if (a in goods) return SentenceResult.Correct(same = false)

        val folded = a.map(lang::foldAccents)
        val accents = goods.filter { g -> g.map(lang::foldAccents) == folded }
        if (accents.isNotEmpty()) {
            val otherForms = accents.map { g -> a.indices.firstOrNull { a[it] != g[it] && isOtherWord(a[it], g[it], answer) } }
            return if (null in otherForms) {
                SentenceResult.Almost(SentenceResult.Detail.ACCENT)
            } else {
                SentenceResult.Close(SentenceResult.Problem.WORD, asTyped(a[otherForms.first()!!], answer))
            }
        }

        val differences = goods.filter { it.size == a.size }.map { g -> a.indices.filter { a[it] != g[it] }.map { a[it] to g[it] } }
        if (differences.any { d -> d.size == 1 && rules.sameArticle(d[0].first, d[0].second) }) {
            return SentenceResult.Almost(SentenceResult.Detail.ARTICLE)
        }
        if (differences.any { d -> d.size == 1 && isTypo(d[0].first, d[0].second) }) {
            return SentenceResult.Almost(SentenceResult.Detail.TYPO)
        }

        return closest(a, goods, answer)
    }

    /** Every correct version of the sentence in the common form; the first one is the sentence of the course. */
    private fun goods(s: Sentence): List<List<String>> = (listOf(s.text) + s.alts.flatMap(::expandChoices))
        .flatMap(rules::versions)
        .map(rules::canonical)
        .distinct()

    /** The common form may contain words the learner did not type; show only their own. */
    private fun asTyped(word: String, answer: String): String? =
        answer.split(' ').map { w -> w.trim { !it.isLetterOrDigit() } }.firstOrNull { it.equals(word, ignoreCase = true) }

    /**
     * Where a letter makes another form ("pije" = he drinks, "piję" = I drink), it is only a spelling slip
     * when the learner types without such letters at all: many foreign keyboards do not have them. A letter with a tail
     * where the correct word has none is never such a slip.
     */
    private fun isOtherWord(word: String, good: String, answer: String): Boolean = rules.lettersMakeForms &&
        (
            word.indices.any { word[it] != good[it] && word[it] in lang.extraLetters } ||
                (word in known && answer.lowercase().any { it in lang.extraLetters })
            )

    /** Checks typed grammar: a single form must be exact (accents aside), a whole sentence follows the rules of [check]. */
    fun check(answer: String, g: TypedGrammar): SentenceResult {
        if (g.kind != TypedGrammar.GAP) {
            // sending the sentence back unchanged is never right, however close it is
            if (rules.canonical(answer) == rules.canonical(g.q)) return SentenceResult.Wrong
            return check(answer, Sentence(g.a, g.translation, alts = g.alts))
        }
        fun plain(s: String) = s.lowercase().replace('’', '\'').replace(Regex("[^\\p{L}\\p{N}' ]"), " ").replace(Regex(" +"), " ").trim()
        val a = plain(answer)
        val goods = (listOf(g.a) + g.alts).map(::plain)
        // the learner may type the whole sentence
        val whole = (listOf(g.a) + g.alts).flatMap { rules.versions(g.copy(a = it).full) }.map(::plain)
        return when {
            a in goods || a in whole -> SentenceResult.Correct(same = a == goods[0] || a == whole[0])
            (goods + whole).any { lang.foldAccents(it) == lang.foldAccents(a) } -> SentenceResult.Almost(SentenceResult.Detail.ACCENT)
            else -> SentenceResult.Wrong
        }
    }

    /** Words the course writes with a small letter: they are not names. */
    private val lowercase: Set<String> by lazy {
        val texts = course.units.flatMap { u -> u.words.map { it.text } + u.sent.map { it.text } + u.story.lines.map { it.text } }
        texts.flatMap { it.split(' ') }.filter { it.firstOrNull()?.isLowerCase() == true }.flatMapTo(HashSet()) { rules.canonical(it) }
    }

    /** Does the answer fit a pattern with "*" = one to three words of the learner's own (a name)? */
    fun fits(answer: String, pattern: String): Boolean {
        if (rules.brokenForm(answer) != null) return false
        val a = rules.canonical(answer)
        return expandChoices(pattern).flatMap(rules::versions).any { option ->
            val p = rules.canonical(option.replace("*", OWN))
            val at = p.indexOf(OWN)
            if (at < 0) return@any p == a
            val own = a.size - (p.size - 1)
            own in 1..3 && a.take(at) == p.take(at) && a.takeLast(p.size - at - 1) == p.drop(at + 1) &&
                a.subList(at, at + own).none { it in lowercase }
        }
    }

    /** Is one phrase of every group in the answer? A negation the [model] does not have changes the meaning, so then the answer is "no". */
    fun contains(answer: String, groups: List<List<String>>, model: String): Boolean {
        val a = rules.canonical(answer)
        val m = rules.canonical(model)
        if (rules.negations.any { it in a && it !in m }) return false
        return groups.all { g ->
            g.any { phrase -> rules.canonical(phrase).let { p -> p.isNotEmpty() && a.windowed(p.size).any { it == p } } }
        }
    }

    /** Type of the mistake in a wrong answer, or null when it is not certain (#115). */
    fun diagnose(answer: String, s: Sentence): MistakeType? = Mistakes
        .diagnose(rules.canonical(answer), goods(s), courseId, known)
        // "Nie, lubię książki": this "nie" is an answer and changes nothing in the sentence; the common form has no commas
        ?.takeIf { it != MistakeType.GENITIVE || !s.text.startsWith("Nie,") }

    fun diagnose(answer: String, g: TypedGrammar): MistakeType? {
        if (g.kind != TypedGrammar.GAP) return diagnose(answer, Sentence(g.a, g.translation, alts = g.alts))
        return diagnose(g.copy(a = answer.trim()).full, Sentence(g.full, g.translation, alts = g.alts.map { g.copy(a = it).full }))
    }

    private fun isTypo(mine: String, good: String): Boolean =
        good.length >= 4 && oneSlip(mine, good) && mine !in known && !rules.isOtherForm(mine, good)

    /** One letter too many, missing, different, or two neighbours swapped. */
    private fun oneSlip(a: String, b: String): Boolean {
        if (levenshtein(a, b) == 1) return true
        if (a.length != b.length) return false
        val d = a.indices.filter { a[it] != b[it] }
        return d.size == 2 && d[1] == d[0] + 1 && a[d[0]] == b[d[1]] && a[d[1]] == b[d[0]]
    }

    private fun closest(a: List<String>, goods: List<List<String>>, answer: String): SentenceResult {
        if (a.size < 2) return SentenceResult.Wrong
        val sorted = a.sorted()
        if (goods.any { it.sorted() == sorted }) return SentenceResult.Close(SentenceResult.Problem.ORDER)
        goods.forEach { g ->
            when (g.size - a.size) {
                0 -> a.indices.singleOrNull { a[it] != g[it] }?.let { i ->
                    return SentenceResult.Close(SentenceResult.Problem.WORD, asTyped(a[i], answer))
                }
                1 -> if (g.size > 2 && g.indices.any { i -> g.filterIndexed { j, _ -> j != i } == a }) {
                    return SentenceResult.Close(SentenceResult.Problem.MISSING)
                }
                -1 -> if (a.indices.any { i -> a.filterIndexed { j, _ -> j != i } == g }) {
                    return SentenceResult.Close(SentenceResult.Problem.EXTRA)
                }
            }
        }
        return SentenceResult.Wrong
    }

    private companion object {
        const val OWN = "xownx"
    }
}

private val CHOICE = Regex("""\(([^()]*\|[^()]*)\)""")

/** Parts of a sentence that may stand in any order: "Lubię / kawę / rano". */
const val ANY_ORDER = " / "

/**
 * "(I'm|I am) (fine|well)" → every combination. An empty option means the words may be left out.
 * "Lubię / kawę / rano" → every order of the parts, for languages with a free word order.
 */
fun expandChoices(pattern: String): List<String> {
    val m = CHOICE.find(pattern) ?: return orders(pattern.split(ANY_ORDER)).map { it.joinToString(" ").replace(Regex(" {2,}"), " ").trim() }
    return m.groupValues[1].split('|').flatMap { expandChoices(pattern.replaceRange(m.range, it)) }
}

private fun orders(parts: List<String>): List<List<String>> = if (parts.size < 2) {
    listOf(parts)
} else {
    parts.indices.flatMap { i ->
        orders(parts.filterIndexed { j, _ -> j != i }).map {
            listOf(parts[i]) + it
        }
    }
}

/** Common form of a sentence: two sentences with the same common form say the same in the same way. */
abstract class SentenceRules {
    abstract fun canonical(s: String): List<String>

    /** [s] and what else it can be without a choice in the content, e.g. the same said by a woman. */
    open fun versions(s: String): List<String> = listOf(s)

    /** Digits → words. */
    abstract val numbers: Map<String, String>

    /** Both are articles that differ only in "a" / "the": Polish has no articles, so often both fit. */
    abstract fun sameArticle(a: String, b: String): Boolean

    /** A different grammatical form of the same word ("work" / "works") is a mistake, not a typo. */
    abstract fun isOtherForm(a: String, b: String): Boolean

    /**
     * Does a letter with a mark make another form of the word (Polish "pije" / "piję")? Then leaving it out is not always a spelling slip.
     */
    open val lettersMakeForms: Boolean get() = false

    /** Words that turn the meaning round. */
    abstract val negations: Set<String>

    /** A form that is wrong wherever it stands, although its common form looks right ("Yes, I'm."). */
    open fun brokenForm(s: String): String? = null

    protected fun words(s: String, letters: String): String = s
        .lowercase()
        .replace('’', '\'')
        .replace('`', '\'')
        .replace('´', '\'')
        .replace(Regex("[^a-z0-9$letters' ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    companion object {
        fun of(language: String): SentenceRules = when (language) {
            "es" -> SpanishSentenceRules
            "pl" -> PolishSentenceRules
            else -> EnglishSentenceRules
        }
    }
}

object EnglishSentenceRules : SentenceRules() {
    override val numbers = mapOf(
        "0" to "zero", "1" to "one", "2" to "two", "3" to "three", "4" to "four", "5" to "five", "6" to "six", "7" to "seven",
        "8" to "eight",
        "9" to "nine", "10" to "ten", "11" to "eleven", "12" to "twelve", "13" to "thirteen", "14" to "fourteen", "15" to "fifteen",
        "16" to "sixteen", "17" to "seventeen", "18" to "eighteen", "19" to "nineteen", "20" to "twenty", "30" to "thirty", "40" to "forty",
        "50" to "fifty", "60" to "sixty", "70" to "seventy", "80" to "eighty", "90" to "ninety", "200" to "two hundred",
        "5000" to "five thousand",
        "1st" to "first", "3rd" to "third",
    )

    /** Different spelling or an equally good word; whole words, applied to both sides. */
    private val WORDS = numbers + mapOf(
        "hi" to "hello", "bye" to "goodbye", "goodnight" to "good night", "thanks" to "thank you", "ok" to "okay",
        "mum" to "mother", "mom" to "mother", "mam" to "mother", "dad" to "father", "grandma" to "grandmother", "grandpa" to "grandfather",
        "television" to "tv", "telephone" to "phone", "movie" to "film", "movies" to "films", "sick" to "ill", "vacation" to "holiday",
        "picture" to "photo", "pictures" to "photos", "gift" to "present", "gifts" to "presents", "couch" to "sofa",
        "bicycle" to "bike", "bicycles" to "bikes", "elevator" to "lift", "trash" to "rubbish", "garbage" to "rubbish",
        "pants" to "trousers", "cab" to "taxi", "soccer" to "football", "supper" to "dinner", "baggage" to "luggage", "apartment" to "flat",
        "shut" to "close", "begins" to "starts", "begin" to "start", "each" to "every", "pupil" to "student", "pupils" to "students",
        "color" to "colour", "favorite" to "favourite", "neighbor" to "neighbour", "neighbors" to "neighbours", "gray" to "grey",
        "theater" to "theatre", "center" to "centre", "traveling" to "travelling", "tshirt" to "t shirt", "tshirts" to "t shirts",
        "email" to "e mail", "cannot" to "can not", "refrigerator" to "fridge", "beside" to "next to",
        "mondays" to "monday", "tuesdays" to "tuesday", "wednesdays" to "wednesday", "thursdays" to "thursday", "fridays" to "friday",
        "saturdays" to "saturday", "sundays" to "sunday", "mornings" to "morning", "evenings" to "evening", "afternoons" to "afternoon",
    )

    private const val HOUR = "one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve"
    private const val IS = "i|he|she|it|that|this|there|here|what|where|who|when|how|name"
    private val PHRASES: List<Pair<Regex, String>> = listOf(
        "\\bwon't\\b" to "will not", "\\bcan't\\b" to "can not", "n't\\b" to " not",
        "\\blet's\\b" to "let us", "\\b(he|she|it|who)'s (not )?got\\b" to "$1 has $2got", "\\b($IS)'s\\b" to "$1 is",
        "'m\\b" to " am", "'re\\b" to " are", "'ve\\b" to " have", "'ll\\b" to " will", "'d\\b" to " would", "' ?" to "'",
        "\\b($HOUR) o'clock\\b" to "$1", "\\b(\\w+) years old\\b" to "$1",
        // have got = have
        "\\b(have|has) not got\\b" to "$1 not_got", "\\bhave not_got\\b" to "do not have", "\\bhas not_got\\b" to "does not have",
        "^((?:where|what|how many [a-z]+) )?have (\\w+(?: \\w+)?) got\\b" to "$1do $2 have",
        "^((?:where|what) )?has (\\w+(?: \\w+)?) got\\b" to "$1does $2 have",
        "\\b(have|has) (only |also )?got\\b" to "$1 $2", " {2,}" to " ",
        // "I have to" = "I must", but only where the form is right: "she have to" and "did you must" stay mistakes
        "\\b(do|does|did) ((?:(?:the|my|your|his|her|our|their) )?\\w+) have to\\b" to "$1 $2 have_to",
        "(?<!not )(?<!he )(?<!it )(?<!will )(?<!would )(?<!may )(?<!might )(?<!to )\\bhave to\\b" to "must",
        "(?<!not )(?<!\\bi )(?<!you )(?<!we )(?<!they )\\bhas to\\b" to "must", "have_to" to "have to",
        "\\b(having) (breakfast|lunch|dinner)\\b" to "eating $2", "\\bhave (breakfast|lunch|dinner)\\b" to "eat $1",
        "\\bhas (breakfast|lunch|dinner)\\b" to "eats $1",
        "\\bthis evening\\b" to "tonight", "\\bright now\\b" to "now", "\\blots of\\b" to "a lot of", "\\bclose to\\b" to "near",
        "\\bin (?:the )?(winter|spring|summer|autumn)\\b" to "in $1", "\\bin (?:the )?fall\\b" to "in autumn",
        "\\bat the weekends?\\b" to "at weekend",
    ).map { (a, b) -> Regex(a) to b }

    private const val DAY = "monday|tuesday|wednesday|thursday|friday|saturday|sunday"
    private const val MONTH = "january|february|march|april|may|june|july|august|september|october|november|december"
    private const val TIME =
        "yesterday|today|tomorrow|now|tonight|last (?:week|summer|year|month)|two days ago|" +
            "every (?:day|morning|evening|night|week|summer|year|$DAY)|" +
            "on (?:$DAY)(?: and (?:on )?(?:$DAY))?|" +
            "in (?:the morning|the afternoon|the evening|winter|spring|summer|autumn|$MONTH)|" +
            "at night|after school|at (?:$HOUR)"

    /** "Yesterday I was…" → "I was … yesterday"; only before a subject, so "Today is Monday" and questions stay as they are. */
    private val TIME_FIRST = Regex(
        "^($TIME) ((?:i|you|he|she|it|we|they|the|my|your|his|her|our|their|there|a|flowers|leaves|school|christmas) .+)$",
    )
    private val PLACE_FIRST = Regex("^((?:in|on|at) .+?) (there (?:is|are) .+)$")
    private val PLEASE_FIRST = Regex("^please (.+)$")
    private val PLEASE_INSIDE = Regex("^((?:can|could|may|will|would) (?:i|you|we)) please (.+)$")

    override fun canonical(s: String): List<String> {
        var t = words(s.replace('é', 'e').replace('É', 'e'), "").split(' ').joinToString(" ") { WORDS[it] ?: it }
        PHRASES.forEach { (from, to) -> t = from.replace(t, to) }
        t = t.replace(TIME_FIRST, "$2 $1").replace(PLACE_FIRST, "$2 $1").replace(PLEASE_FIRST, "$1 please").replace(
            PLEASE_INSIDE,
            "$1 $2 please",
        )
        return t.split(' ').filter { it.isNotEmpty() }
    }

    override val negations = setOf("not", "no", "never")

    /** A short form cannot end a sentence: "Yes, I am.", never "Yes, I'm." */
    private val STRANDED = Regex(
        "\\b(i'm|(?:you|we|they)'re|(?:he|she|it|that|there)'s|(?:i|you|we|they)'ve)\\s*(?=[.,!?]|$)",
        RegexOption.IGNORE_CASE,
    )
    override fun brokenForm(s: String): String? = STRANDED.find(s.replace('’', '\''))?.groupValues?.get(1)

    private val ARTICLES = setOf("a", "an", "the")
    override fun sameArticle(a: String, b: String) = a in ARTICLES && b in ARTICLES

    private val ENDINGS = setOf("s", "es", "d", "ed", "r", "er", "n", "y", "'s")
    override fun isOtherForm(a: String, b: String): Boolean {
        val (short, long) = if (a.length < b.length) a to b else b to a
        // "coffe" for "coffee" ends the same way as no other form of the word
        return long.startsWith(short) && long.removePrefix(short) in ENDINGS
    }
}

object SpanishSentenceRules : SentenceRules() {
    override val numbers = mapOf(
        "1" to "uno", "2" to "dos", "3" to "tres", "4" to "cuatro", "5" to "cinco", "6" to "seis", "7" to "siete", "8" to "ocho",
        "9" to "nueve", "10" to "diez",
        "12" to "doce", "20" to "veinte", "50" to "cincuenta", "70" to "setenta",
    )
    private val WORDS = numbers + mapOf(
        "mamá" to "madre", "papá" to "padre", "carro" to "coche", "auto" to "coche", "jugo" to "zumo", "apartamento" to "piso",
        "televisión" to "tele",
        "bicicleta" to "bici", "boleto" to "billete", "cabello" to "pelo", "banana" to "plátano", "sandwich" to "sándwich",
    )
    private const val DAY = "lunes|martes|miércoles|jueves|viernes|sábado|domingo|sábados|domingos"
    private const val TIME = "hoy|mañana|(?:el|los) (?:$DAY)|(?:el|los) fin(?:es)? de semana|" +
        "en (?:verano|invierno|otoño|primavera|agosto|mayo|octubre)|por la (?:mañana|tarde|noche)"
    private val TIME_FIRST = Regex("^($TIME) (?!es |son )(\\S+ .+)$")
    private val PLACE_FIRST = Regex("^((?:en|enfrente) .+?) ((?:no )?hay .+)$")
    private val PLEASE = Regex("^(?:(.+) )?por favor (.+)$")
    private val SUBJECTS = setOf("yo", "tú", "nosotros", "nosotras", "vosotros", "vosotras", "él", "ella", "ellos", "ellas")
    private val BEFORE_OBJECT = setOf("a", "de", "con", "para", "por", "sin", "en", "y", "como", "que", "o", "es", "sobre")

    override val negations = setOf("no", "nunca")

    override fun canonical(s: String): List<String> {
        var t = words(s, "áéíóúüñ").replace("'", "").split(' ').joinToString(" ") { WORDS[it] ?: it }
        t = t.replace("a la escuela", "al colegio").replace("la escuela", "el colegio")
        val w = t.split(' ').filter { it.isNotEmpty() }
        // the verb ending already says who: "Yo tengo" = "Tengo"; after a preposition the pronoun is needed
        t = w.filterIndexed { i, x -> !(x in SUBJECTS && i < w.lastIndex && (i == 0 || w[i - 1] !in BEFORE_OBJECT)) }.joinToString(" ")
        t = t.replace(TIME_FIRST, "$2 $1").replace(PLACE_FIRST, "$2 $1")
        PLEASE.find(t)?.let { m -> t = (m.groupValues[1] + " " + m.groupValues[2] + " por favor").trim() }
        return t.split(' ').filter { it.isNotEmpty() }
    }

    private val ARTICLES = listOf(setOf("el", "un"), setOf("la", "una"), setOf("los", "unos"), setOf("las", "unas"))
    override fun sameArticle(a: String, b: String) = ARTICLES.any { a in it && b in it }

    /** Endings carry gender, number and person: "médico" / "médica", "come" / "comen". */
    override fun isOtherForm(a: String, b: String): Boolean {
        val common = a.commonPrefixWith(b).length
        return maxOf(a.length, b.length) - common <= 1
    }
}
