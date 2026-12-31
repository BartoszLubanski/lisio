package pl.lisio.app.logic

/**
 * Polish as the language being learned (#231). What English and Spanish do not have:
 * - the speaker's gender shows in verbs and adjectives, so "Byłem zmęczony" and "Byłam zmęczona" translate the same sentence ([versions]),
 * - a time expression may stand first, second or last ([canonical]); any other free order is written in the content with " / "
 *   ([expandChoices]),
 * - a letter without its tail can be another form of the word: "piję" (I drink), "pije" (he drinks).
 */
object PolishSentenceRules : SentenceRules() {
    private const val LETTERS = "ąćęłńóśźż"

    override val numbers = mapOf(
        "0" to "zero", "1" to "jeden", "2" to "dwa", "3" to "trzy", "4" to "cztery", "5" to "pięć", "6" to "sześć", "7" to "siedem",
        "8" to "osiem", "9" to "dziewięć",
        "10" to "dziesięć", "11" to "jedenaście", "12" to "dwanaście", "13" to "trzynaście", "14" to "czternaście", "15" to "piętnaście",
        "16" to "szesnaście",
        "17" to "siedemnaście", "18" to "osiemnaście", "19" to "dziewiętnaście", "20" to "dwadzieścia", "30" to "trzydzieści",
        "40" to "czterdzieści",
        "50" to "pięćdziesiąt", "60" to "sześćdziesiąt", "70" to "siedemdziesiąt", "80" to "osiemdziesiąt", "90" to "dziewięćdziesiąt",
        "100" to "sto",
    )
    private val WORDS = numbers + mapOf("dzisiaj" to "dziś", "hej" to "cześć", "tutaj" to "tu", "także" to "też", "okej" to "ok")

    internal val PREPOSITIONS =
        setOf("w", "we", "na", "do", "z", "ze", "od", "u", "o", "po", "pod", "nad", "przed", "za", "przez", "dla", "bez", "przy", "między")
    override val negations = setOf("nie", "nigdy", "nikt", "nic", "żaden", "żadna", "żadne")

    override fun canonical(s: String): List<String> {
        val w = words(s, LETTERS).replace("'", "").split(' ').filter { it.isNotEmpty() }.map { WORDS[it] ?: it }
        return timeInOnePlace(withoutSubject(politeInOnePlace(w)))
    }

    // ---------- please and thank you ----------
    private val NOT_PLEASE = setOf("bardzo", "o", "pana", "panią", "państwa")

    /** "Proszę kawę" = "Kawę, proszę", "Bardzo dziękuję" = "Dziękuję bardzo". */
    private fun politeInOnePlace(w: List<String>): List<String> {
        val at = w.indexOf("bardzo")
        if (at >= 0 && w.getOrNull(at + 1) in setOf("dziękuję", "przepraszam")) return w.take(at) + w[at + 1] + "bardzo" + w.drop(at + 2)
        // "Proszę czekać" is another construction and has one order
        val please = w.size > 1 && w[0] == "proszę" && w[1] !in NOT_PLEASE && !w[1].endsWith('ć')
        return if (please) w.drop(1) + w[0] else w
    }

    // ---------- subject ----------
    private val ENDING = mapOf("ja" to Regex(".*[ęm]"), "ty" to Regex(".*(sz|ś|s)"), "my" to Regex(".*my"), "wy" to Regex(".*cie"))
    private val BEFORE_VERB = setOf(
        "nie", "też", "się", "zawsze", "często", "czasem", "nigdy", "bardzo", "dobrze", "źle", "zle", "chyba", "już", "jeszcze", "tylko",
        "tu",
        "teraz", "dziś", "jutro", "rano", "wieczorem", "codziennie",
    )

    /** The verb ending already says who: "Ja lubię kawę" = "Lubię kawę". Without such a verb the pronoun is needed ("A ty?", "Ty i ja"). */
    private fun withoutSubject(w: List<String>): List<String> {
        val out = w.toMutableList()
        val plain = w.none { word -> word.any { it in LETTERS } } // typed without Polish letters: "Ja pije kawe" means "piję"
        for (i in w.indices.reversed()) {
            val ending = ENDING[w[i]] ?: continue
            val at = (i + 1..w.lastIndex).firstOrNull { w[it] !in BEFORE_VERB } ?: continue
            if (ending.matches(w[at])) {
                out.removeAt(i)
            } else if (plain && w[i] == "ja" && w[at].endsWith('e')) {
                out[at] = w[at].dropLast(1) + "ę"
                out.removeAt(i)
            }
        }
        return out
    }

    // ---------- time ----------
    private fun folded(vararg words: String) = words.mapTo(HashSet(), PolishProfile::foldAccents)
    private val TIME = folded("dziś", "jutro", "wczoraj", "teraz", "rano", "wieczorem", "codziennie", "latem", "zimą", "wiosną", "jesienią")
    private val NOW = setOf("dziś", "jutro", "wczoraj", "teraz") // "Co dziś robisz?"; "co rano" means every morning
    private val TIME_IN = folded(
        "poniedziałek", "wtorek", "środę", "czwartek", "piątek", "sobotę", "niedzielę", "weekend", "nocy",
        "styczniu", "lutym", "marcu", "kwietniu", "maju", "czerwcu", "lipcu", "sierpniu", "wrześniu", "październiku", "listopadzie",
        "grudniu",
    )
    private val HOURS = folded(
        "pierwszej", "drugiej", "trzeciej", "czwartej", "piątej", "szóstej", "siódmej", "ósmej", "dziewiątej", "dziesiątej", "jedenastej",
        "dwunastej",
    )

    /** With two clauses it is no longer clear which one the time belongs to. */
    private val CLAUSES = setOf("a", "ale", "bo", "że", "więc", "gdy", "jeśli", "żeby")
    private val QUESTIONS = setOf("czy", "kto", "co", "gdzie", "kiedy", "jak", "dlaczego", "ile", "skąd", "dokąd", "jaki", "jaka", "jakie")

    /** Words that belong to the next one: nothing can stand between them. */
    private val HOLDS_NEXT = PREPOSITIONS + listOf("mój", "twój", "nasz", "wasz").flatMap { p ->
        listOf(p, p.replace('ó', 'o') + "a", p.replace('ó', 'o') + "e")
    } +
        setOf("jego", "jej", "ich", "ten", "ta", "to", "tę", "bardzo", "nie", "co", "i", "każdy", "każda", "każde")

    /** How many words from [i] on are a time expression: "jutro rano", "w piątek", "o ósmej". */
    private fun timeAt(w: List<String>, i: Int): Int {
        var n = 0
        while (i + n < w.size) {
            val word = PolishProfile.foldAccents(w[i + n])
            val next = w.getOrNull(i + n + 1)?.let(PolishProfile::foldAccents)
            n += when {
                word in TIME -> 1
                (word == "w" || word == "we") && next in TIME_IN -> 2
                word == "po" && next == "poludniu" -> 2
                word == "o" && next in HOURS -> 2
                else -> return n
            }
        }
        return n
    }

    /** "Rano piję kawę" = "Mama rano pije kawę" = "Piję kawę rano": first and second place count as the last one. */
    private fun timeInOnePlace(w: List<String>): List<String> {
        if (w.any { it in CLAUSES }) return w
        val at = if (timeAt(w, 0) > 0) {
            0
        } else if ((w.isNotEmpty() && w[0] !in HOLDS_NEXT) || (w.firstOrNull() == "co" && w.getOrNull(1) in NOW)) {
            1
        } else {
            return w
        }
        val n = timeAt(w, at)
        val rest = w.drop(at + n)
        if (n == 0 || rest.isEmpty()) return w
        val time = w.subList(at, at + n)
        return when {
            // "Dziś jest zimno" = "Jest dziś zimno", but not "Jest poniedziałek dziś"
            at == 1 && w[0] in setOf("jest", "są") -> time + w[0] + rest
            at == 0 && (rest[0] in setOf("jest", "są") || rest[0] in QUESTIONS) -> w
            else -> w.take(at) + rest + time
        }
    }

    // ---------- gender ----------

    /**
     * The sentence as a man and as a woman would say it, and as it is said to a man and to a woman. The whole sentence changes together,
     * so "Byłem zmęczona" is still a mistake. "On / ona / oni…" may also be left out; the other pronoun ("on" for "she") stays a mistake.
     */
    override fun versions(s: String): List<String> {
        val speaker = listOf(s, otherGender(s, 'm')).distinct()
        val all = speaker.flatMap { listOf(it, otherGender(it, 'ś')) }.distinct()
        val w = s.split(' ')
        val pronoun = bare(w[0]) in setOf("on", "ona", "ono", "oni", "one") && w.size > 1 && bare(w[1]) !in setOf(
            "i",
            "a",
            "to",
            "też",
            "oraz",
            "lub",
        )
        return if (pronoun) all + all.map { it.substringAfter(' ') } else all
    }

    private fun bare(word: String) = word.lowercase().trim { !it.isLetter() }

    private val BE = mapOf('m' to setOf("jestem", "byłem", "byłam", "będę"), 'ś' to setOf("jesteś", "byłeś", "byłaś", "będziesz"))
    private val DEGREE =
        setOf(
            "bardzo", "trochę", "już", "dziś", "dzisiaj", "teraz", "zawsze", "nie", "też", "tylko", "naprawdę", "zbyt", "za", "dość",
            "taki", "jeszcze", "wczoraj",
        )
    private val AND = setOf("i", "ale", "oraz", "ani", "lub")
    private val NOT_ADJECTIVES = setOf("trzy", "cztery")

    /** Nouns that end like "byłem". */
    private val NOUNS = setOf(
        "stołem", "kościołem", "zespołem", "krzesłem", "masłem", "mydłem", "hasłem", "szkłem", "światłem", "ciałem", "dziełem", "działem",
        "artykułem", "tytułem",
        "aniołem", "kołem", "czołem", "dołem", "osłem", "orłem", "źródłem", "skrzydłem", "materiałem", "kanałem", "przemysłem", "pomysłem",
        "umysłem",
    )

    /** [s] with the other gender of the speaker ([person] `m`: "byłem") or of the listener (`ś`: "byłeś"). */
    private fun otherGender(s: String, person: Char): String {
        val w = s.split(' ').toMutableList()
        fun set(i: Int, new: String) {
            val old = w[i].trim { !it.isLetter() }
            w[i] = w[i].replace(old, if (old[0].isUpperCase()) new.replaceFirstChar { it.uppercase() } else new)
        }
        val before = w.map(::bare)
        before.forEachIndexed { i, word ->
            val name = i > 0 && w[i].firstOrNull { it.isLetter() }?.isUpperCase() == true
            if (!name && word !in NOUNS && before.getOrNull(i - 1) !in PREPOSITIONS) otherVerb(word, person)?.let { set(i, it) }
            if (word in BE.getValue(person)) describing(w, before, i + 1).forEach { (at, new) -> set(at, new) }
        }
        return w.joinToString(" ")
    }

    /** Adjectives after "jestem" and participles after "będę": "bardzo głodny i zmęczony", "pracował". */
    private fun describing(w: List<String>, bare: List<String>, from: Int): List<Pair<Int, String>> {
        val out = mutableListOf<Pair<Int, String>>()
        var masculine: Boolean? = null
        var i = from
        while (true) {
            while (bare.getOrNull(i) in DEGREE) i++
            val word = bare.getOrNull(i)?.takeIf { it.isNotEmpty() } ?: return out
            val future = bare[from - 1] in setOf("będę", "będziesz")
            val isMasculine = word.last() in "yi" || (future && word.endsWith('ł'))
            val fits =
                word.length >= (if (future) 3 else 4) && word !in NOT_ADJECTIVES && bare.getOrNull(i + 1) != "raz" &&
                    w[i].none { it.isUpperCase() } &&
                    (isMasculine || word.last() == 'a') && (masculine == null || masculine == isMasculine)
            if (!fits) return out
            masculine = isMasculine
            out += i to when {
                word.endsWith('ł') -> feminineVerb(word)
                future && word.endsWith("ła") -> masculineVerb(word).replace(Regex("o([gsz])ł$"), "ó$1ł")
                isMasculine -> feminine(word)
                else -> masculine(word)
            }
            if (bare.getOrNull(i + 1) !in AND || w[i].last() in ".!?") return out
            i += 2
        }
    }

    /** "zmęczony" → "zmęczona", "wysoki" → "wysoka", "głupi" → "głupia". */
    internal fun feminine(adjective: String): String = when {
        adjective.endsWith("ki") || adjective.endsWith("gi") -> adjective.dropLast(1) + "a"
        adjective.endsWith('i') -> adjective + "a"
        else -> adjective.dropLast(1) + "a"
    }

    private fun masculine(adjective: String): String = when {
        adjective == "sama" -> "sam"
        adjective.endsWith("ka") || adjective.endsWith("ga") -> adjective.dropLast(1) + "i"
        adjective.endsWith("ia") -> adjective.dropLast(1)
        else -> adjective.dropLast(1) + "y"
    }

    /**
     * "byłem" ↔ "byłam", "poszedłem" ↔ "poszłam", "wziąłem" ↔ "wzięłam", "chciałbym" ↔ "chciałabym"; null = not a past form of [person].
     */
    private fun otherVerb(word: String, person: Char): String? = when {
        word == "powinienem" || word == "powinieneś" -> "powinna$person"
        word == "powinnam" || word == "powinnaś" -> "powiniene$person"
        word.none { it in "aeiouyąęó" } && word != "szłam" && word != "szłaś" -> null
        word.endsWith("łaby$person") -> masculineVerb(word.dropLast(3)).replace(Regex("o([gsz])ł$"), "ó$1ł") + "by$person"
        word.endsWith("łby$person") -> feminineVerb(word.dropLast(3)) + "by$person"
        word.endsWith("łe$person") -> feminineVerb(word.dropLast(2)) + person
        word.endsWith("ła$person") && !(word.startsWith("po") && word.length < 6) -> masculineVerb(word.dropLast(1)) + "e$person"
        else -> null
    }

    private val WITH_E = setOf("w", "z", "od", "pod", "nad", "ob") // "wszedł" → "weszła"

    private fun feminineVerb(he: String): String = when {
        he.endsWith("szedł") -> he.dropLast(5).let { if (it in WITH_E) it + "e" else it } + "szła"
        he.endsWith("ął") -> he.dropLast(2) + "ęła"
        else -> he.replace(Regex("ó([gsz])ł$"), "o$1ł") + "a"
    }

    private fun masculineVerb(she: String): String = when {
        she.endsWith("szła") -> she.dropLast(4).let { if (it.dropLast(1) in WITH_E && it.endsWith('e')) it.dropLast(1) else it } + "szedł"
        she.endsWith("ęła") -> she.dropLast(3) + "ął"
        else -> she.dropLast(1)
    }

    // ---------- comparing words ----------
    override val lettersMakeForms get() = true

    /** Polish has no articles. */
    override fun sameArticle(a: String, b: String) = false

    /** Endings carry case, gender, number and person: "kawa" / "kawę", "czytam" / "czytasz", "byłem" / "byłam". */
    override fun isOtherForm(a: String, b: String): Boolean = maxOf(a.length, b.length) - a.commonPrefixWith(b).length <= 2
}
