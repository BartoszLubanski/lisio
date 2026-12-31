package pl.lisio.app.logic

import pl.lisio.app.data.AppState

/** Typical mistakes of the learners of each course (#115, #231). [code] goes to the answer log, so it must not change. */
enum class MistakeType(val code: String) {
    ARTICLE_MISSING("art-"),
    ARTICLE_EXTRA("art+"),
    ORDER("order"),
    PREPOSITION("prep"),

    // English
    THIRD_PERSON("3rd"),
    BARE_VERB("bare"),
    TO_MISSING("to-"),
    DO_MISSING("do-"),
    BE_FORM("be"),
    AGE("age"),
    SUBJECT_MISSING("subj-"),
    PLURAL("plural"),
    OBJECT_PRONOUN("objpron"),

    // Spanish
    SER_ESTAR("serestar"),
    HAY_ESTAR("hay"),
    TENER("tener"),
    CONTRACTION("aldel"),
    REFLEXIVE("refl"),
    GENDER("gender"),
    VERB_NUMBER("gustan"),

    // Polish
    SIE("sie"),
    ACCUSATIVE("acc"),
    GENITIVE("gen"),
    INSTRUMENTAL("instr"),
    PERSON("person"),
    AGREEMENT("agree"),
    ;

    companion object {
        fun of(code: String?): MistakeType? = entries.firstOrNull { it.code == code }
    }
}

/**
 * Names the mistake by comparing the learner's words with a correct sentence, both in the common form of [SentenceRules].
 * Only one difference at a time and only patterns that leave no doubt: everything else stays unknown (null),
 * because a wrong explanation is worse than none.
 */
internal object Mistakes {
    /** From this many mistakes of one type among the last [WINDOW] answers on, the app suggests practising it. */
    const val REPEATS = 3
    const val WINDOW = 150

    /** The most frequent repeating type in the current course. */
    fun frequent(st: AppState): MistakeType? = st.log
        .takeLast(WINDOW)
        .filter { it.k.startsWith("${st.course}.") }
        .mapNotNull { MistakeType.of(it.m) }
        .groupingBy { it }
        .eachCount()
        .filter { it.value >= REPEATS }
        .maxByOrNull { it.value }
        ?.key

    /** One correct sentence next to the answer: the same up to [at], then [mine] (null = left out) instead of [good] (null = added). */
    private class Diff(val sentence: List<String>, val at: Int, val mine: String?, val good: String?) {
        fun before(n: Int = 1) = sentence.getOrNull(at - n)
        val next get() = sentence.getOrNull(if (good == null) at else at + 1)
    }

    private fun diff(a: List<String>, g: List<String>): Diff? {
        var i = 0
        while (i < a.size && i < g.size && a[i] == g[i]) i++
        fun rest(l: List<String>, from: Int) = l.subList(minOf(from, l.size), l.size)
        return when {
            i == a.size && i == g.size -> null
            a.size == g.size && rest(a, i + 1) == rest(g, i + 1) -> Diff(g, i, a[i], g[i])
            a.size + 1 == g.size && rest(a, i) == rest(g, i + 1) -> Diff(g, i, null, g[i])
            a.size == g.size + 1 && rest(a, i + 1) == rest(g, i) -> Diff(g, i, a[i], null)
            else -> null
        }
    }

    /**
     * The mistakes depend on both languages: a Pole forgets "a" in English, an English speaker forgets the cases in Polish.
     * [whole] compares complete sentences, [one] a single difference, [order] = false where another order may be right as well.
     */
    private class Register(
        val whole: (List<String>, List<String>) -> MistakeType? = { _, _ -> null },
        val order: Boolean = true,
        val one: (Diff, Set<String>) -> MistakeType?,
    )

    /** By the code of the course. */
    private val REGISTERS = mapOf(
        "en" to Register(::age) { d, _ -> english(d) },
        "es" to Register(::contraction) { d, _ -> spanish(d) },
        "pl-en" to Register(order = false, one = ::polish),
    )

    /** [known] = every word form of the course. */
    fun diagnose(a: List<String>, goods: List<List<String>>, course: String, known: Set<String>): MistakeType? {
        val register = REGISTERS[course] ?: return null
        if (a.size < 2 || a in goods) return null
        goods.firstNotNullOfOrNull { g -> register.whole(a, g) }?.let { return it }
        val near = goods.mapNotNull { diff(a, it) }
        if (near.isEmpty()) return MistakeType.ORDER.takeIf { register.order && goods.any { it.sorted() == a.sorted() } }
        // several correct versions one step away must all point at the same type; otherwise nothing is certain
        return near.map { register.one(it, known) }.toSet().singleOrNull()
    }

    // ---------- English ----------
    private val ARTICLES = setOf("a", "an", "the")
    private val PREPOSITIONS = setOf("in", "on", "at", "to", "for", "from", "by", "with", "of", "about")
    private val SUBJECTS = setOf("i", "you", "he", "she", "it", "we", "they", "there")
    private val THIRD = setOf("he", "she", "it")
    private val FREQUENCY = setOf("always", "usually", "often", "sometimes", "never", "also", "only")
    private val AUX = setOf("do", "does", "did", "can", "must", "should", "will")
    private val DO = setOf("do", "does", "did")
    private val MANY =
        setOf(
            "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen",
            "twenty", "thirty", "forty", "fifty", "many", "these", "those",
        )
    private val NUMBERS = MANY - setOf("many", "these", "those") + setOf("one", "sixty", "seventy", "eighty", "ninety")
    private val OBJECT = mapOf("i" to "me", "he" to "him", "she" to "her", "we" to "us", "they" to "them")
    private val PAST = mapOf(
        "went" to "go", "had" to "have", "saw" to "see", "ate" to "eat", "drank" to "drink", "bought" to "buy", "came" to "come",
        "took" to "take",
        "made" to "make", "met" to "meet", "gave" to "give", "found" to "find", "has" to "have", "goes" to "go", "does" to "do",
        "did" to "do",
    )
    private val IRREGULAR_PLURAL = mapOf(
        "child" to "children",
        "mouse" to "mice",
        "tooth" to "teeth",
        "foot" to "feet",
        "man" to "men",
        "woman" to "women",
        "person" to "people",
    )

    private fun withS(w: String) = setOf(w + "s", w + "es", w.removeSuffix("y") + "ies")
    private fun withEd(w: String) = setOf(w + "ed", w + "d", w.removeSuffix("y") + "ied", w + w.last() + "ed")

    /** "I have thirty years" for "I am thirty": two differences, but one well-known mistake. */
    private fun age(answer: List<String>, g: List<String>): MistakeType? {
        val i = g.lastIndex
        if (i < 1 || g[i] !in NUMBERS || g[i - 1] !in setOf("am", "is", "are")) return null
        val same = answer.take(i - 1) == g.take(i - 1) && answer.getOrNull(i - 1) in setOf("have", "has") && answer.getOrNull(i) == g[i]
        return MistakeType.AGE.takeIf { same && answer.drop(i + 1).let { it.isEmpty() || it == listOf("years") } }
    }

    private fun english(d: Diff): MistakeType? {
        val g = d.sentence
        val mine = d.mine
        val good = d.good

        /** A verb that needs the plain form right after it (with at most the person and "not" in between). */
        val afterAux = (1..3).any { n -> d.before(n) in AUX && (1 until n).all { d.before(it) in SUBJECTS || d.before(it) == "not" } }
        return when {
            mine == null -> when {
                good in ARTICLES -> MistakeType.ARTICLE_MISSING
                good == "to" && (d.before() in setOf("want", "wants") || d.before() == "like" && "would" in g.take(d.at)) -> MistakeType.TO_MISSING
                good in DO && (d.next == "not" || d.next in SUBJECTS) -> MistakeType.DO_MISSING
                d.at == 0 && good in SUBJECTS -> MistakeType.SUBJECT_MISSING
                else -> null
            }
            good == null -> when {
                mine in ARTICLES -> MistakeType.ARTICLE_EXTRA
                mine == "to" && (afterAux || d.before() == "us" && d.before(2) == "let") -> MistakeType.BARE_VERB
                else -> null
            }
            mine in setOf("am", "is", "are") && good in setOf("am", "is", "are") || mine in setOf("was", "were") && good in setOf(
                "was",
                "were",
            ) -> MistakeType.BE_FORM
            good == "does" && mine == "do" || good == "has" && mine == "have" -> MistakeType.THIRD_PERSON
            afterAux && (mine in withS(good) || mine in withEd(good) || PAST[mine] == good) -> MistakeType.BARE_VERB
            good in withS(mine) && (d.before() in THIRD || d.before() in FREQUENCY && d.before(2) in THIRD) -> MistakeType.THIRD_PERSON
            (good in withS(mine) || IRREGULAR_PLURAL[mine] == good) && d.before() in MANY -> MistakeType.PLURAL
            // "with she husband" needs "her" as an owner, which is another rule
            OBJECT[mine] == good && d.at > 0 && (
                good != "her" || d.next == null || d.next in PREPOSITIONS || d.next in setOf("every", "now")
                ) -> MistakeType.OBJECT_PRONOUN
            mine in PREPOSITIONS && good in PREPOSITIONS -> MistakeType.PREPOSITION
            else -> null
        }
    }

    // ---------- Spanish ----------
    private val ES_ARTICLES = setOf("el", "la", "los", "las", "un", "una", "unos", "unas")
    private val ES_PREPOSITIONS = setOf("a", "de", "en", "con", "por", "para")
    private val SER = listOf("soy", "eres", "es", "somos", "sois", "son")
    private val ESTAR = listOf("estoy", "estás", "está", "estamos", "estáis", "están")
    private val TENER = listOf("tengo", "tienes", "tiene", "tenemos", "tenéis", "tienen")
    private val STATES = setOf("hambre", "sed", "miedo", "frío", "calor", "sueño")
    private val REFLEXIVE_VERB = Regex("^(levant|lav|despiert|despert|llam|duch|pong).*")
    private val GENDER_PAIRS = setOf(
        "el" to "la",
        "los" to "las",
        "un" to "una",
        "unos" to "unas",
        "este" to "esta",
        "ese" to "esa",
        "nuestro" to "nuestra",
    )
    private val ADJECTIVES = setOf(
        "rojo", "amarillo", "negro", "blanco", "morado", "contento", "enfadado", "cansado", "aburrido", "nervioso", "enfermo", "barato",
        "caro",
        "bueno", "nuevo", "pequeño", "largo", "simpático", "favorito", "rico", "frío", "médico",
    )
    private val PLURAL_VERBS = mapOf("gusta" to "gustan", "duele" to "duelen", "cuesta" to "cuestan")

    private fun otherGender(a: String, b: String): Boolean {
        fun masculine(w: String) = if (w.endsWith("as")) {
            w.dropLast(2) + "os"
        } else if (w.endsWith("a")) {
            w.dropLast(1) + "o"
        } else {
            w
        }
        return (a to b) in GENDER_PAIRS || (b to a) in GENDER_PAIRS ||
            (masculine(a) == masculine(b) && masculine(a).removeSuffix("s") in ADJECTIVES)
    }

    private fun contraction(answer: List<String>, g: List<String>): MistakeType? {
        for ((split, joined) in listOf(listOf("a", "el") to "al", listOf("de", "el") to "del")) {
            val at = answer.indices.firstOrNull { it + 1 < answer.size && answer.subList(it, it + 2) == split } ?: continue
            if (answer.take(at) + joined + answer.drop(at + 2) == g) return MistakeType.CONTRACTION
        }
        return null
    }

    private fun spanish(d: Diff): MistakeType? {
        val mine = d.mine
        val good = d.good
        return when {
            mine == null -> when {
                good in ES_ARTICLES -> MistakeType.ARTICLE_MISSING
                good in setOf("me", "te", "se", "nos") && d.next?.matches(REFLEXIVE_VERB) == true -> MistakeType.REFLEXIVE
                else -> null
            }
            good == null -> if (mine in ES_ARTICLES) MistakeType.ARTICLE_EXTRA else null
            SER.indexOf(mine).let {
                it >= 0 && it == ESTAR.indexOf(good)
            } || ESTAR.indexOf(mine).let { it >= 0 && it == SER.indexOf(good) } -> MistakeType.SER_ESTAR
            mine == "hay" && good in setOf("está", "están") || good == "hay" && mine in setOf("está", "están") -> MistakeType.HAY_ESTAR
            good in TENER && (mine in SER || mine in ESTAR) && d.next in STATES -> MistakeType.TENER
            PLURAL_VERBS[mine] == good || PLURAL_VERBS[good] == mine -> MistakeType.VERB_NUMBER
            // "el agua" is feminine all the same, so agreement would explain it wrongly
            otherGender(mine, good) && d.next !in setOf("agua", "aula", "hambre") -> MistakeType.GENDER
            mine in ES_PREPOSITIONS && good in ES_PREPOSITIONS -> MistakeType.PREPOSITION
            else -> null
        }
    }

    // ---------- Polish for English speakers ----------
    private val PL_BE = setOf("jestem", "jesteś", "jest", "jesteśmy", "jesteście", "są")
    private val PL_BE_ANY =
        PL_BE + setOf("byłem", "byłam", "byłeś", "byłaś", "był", "była", "było", "byli", "były", "będę", "będziesz", "będzie", "będą")
    private val PL_ADJECTIVES = setOf(
        "dobry", "zły", "nowy", "stary", "duży", "mały", "ładny", "młody", "wysoki", "niski", "polski", "angielski", "czerwony", "czarny",
        "biały", "zielony",
        "niebieski", "żółty", "gorący", "zimny", "tani", "drogi", "smaczny", "świeży", "zmęczony", "głodny", "chory", "wesoły", "smutny",
        "wolny", "zajęty",
    )
    private val PL_GENDERS = listOf(
        listOf("mój", "moja", "moje"),
        listOf("twój", "twoja", "twoje"),
        listOf("nasz", "nasza", "nasze"),
        listOf("wasz", "wasza", "wasze"),
        listOf("ten", "ta", "to"),
        listOf("jaki", "jaka", "jakie"),
        listOf("jeden", "jedna", "jedno"),
        listOf("dwa", "dwie"),
    ) + PL_ADJECTIVES.map { listOf(it, PolishSentenceRules.feminine(it), if (it.endsWith('i')) it + "e" else it.dropLast(1) + "e") }

    /** Endings of ja, ty, on, my, wy, oni. */
    private val PL_PERSONS = listOf(
        listOf("ę", "esz", "e", "emy", "ecie", "ą"),
        listOf("ę", "isz", "i", "imy", "icie", "ą"),
        listOf("ę", "ysz", "y", "ymy", "ycie", "ą"),
        listOf("m", "sz", "", "my", "cie", "ją"),
    )

    /**
     * Another person of the same verb. At least one form must be clearly a verb (-sz, -cie, -am), because "dom" / "domy" ends the same way.
     */
    private fun otherPerson(a: String, b: String): Boolean {
        if (a in PL_BE && b in PL_BE) return true
        if (listOf(a, b).none { it.endsWith("sz") || it.endsWith("cie") || it.endsWith("am") }) return false
        return PL_PERSONS.any { row ->
            row.any { x -> a.endsWith(x) && a.length - x.length >= 2 && row.any { y -> y != x && b == a.removeSuffix(x) + y } }
        }
    }

    private fun polish(d: Diff, known: Set<String>): MistakeType? {
        val good = d.good ?: return null
        val mine = d.mine ?: return MistakeType.SIE.takeIf { good == "się" }
        val before = d.sentence.take(d.at)
        val stem = mine.dropLast(1)
        return when {
            // "w" / "we" and "z" / "ze" differ only in sound
            mine in PolishSentenceRules.PREPOSITIONS && good in PolishSentenceRules.PREPOSITIONS -> MistakeType.PREPOSITION.takeIf {
                mine.removeSuffix("e") != good.removeSuffix("e")
            }
            PL_GENDERS.any { mine in it && good in it } -> MistakeType.AGREEMENT
            otherPerson(mine, good) -> MistakeType.PERSON
            // a preposition asks for a case of its own, and there is no single rule to show
            mine !in known || before.isEmpty() || before.last() in PolishSentenceRules.PREPOSITIONS -> null
            before.takeLast(2).any { it in PL_BE } && "to" !in before &&
                (good == mine + "em" || good == mine + "iem" || mine.endsWith('a') && good == stem + "ą") -> MistakeType.INSTRUMENTAL
            "nie" in before && before.none { it in PL_BE_ANY } && (mine.endsWith('a') || mine.endsWith('ę')) &&
                (good == stem + "y" || good == stem + "i") -> MistakeType.GENITIVE
            mine.endsWith('a') && good == stem + "ę" -> MistakeType.ACCUSATIVE
            else -> null
        }
    }
}
