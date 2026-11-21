package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.model.*
import kotlin.random.Random

/** Pojedynczy krok lekcji. key = klucz pamięci (rozłożone powtórki), tag = etykieta nad zadaniem. */
sealed class Ex {
    open val key: String? get() = null
    open val tag: String? get() = null

    data class Pick(val ui: Int, val w: Word, val opts: List<Word>, override val key: String?, override val tag: String? = null) : Ex()
    data class Mc(val ui: Int, val w: Word, val opts: List<Word>, override val key: String?, override val tag: String? = null) : Ex()
    data class Type(val ui: Int, val w: Word, val dictation: Boolean, override val key: String?, override val tag: String? = null) : Ex()
    data class Mcs(val ui: Int, val s: Sentence, val opts: List<Sentence>, override val key: String?, override val tag: String? = null) : Ex()
    data class Fill(val ui: Int, val s: Sentence, val toks: List<String>, val blank: Int, val ans: String, val opts: List<String>, override val key: String?, override val tag: String? = null) : Ex()
    data class Build(val ui: Int, val s: Sentence, val toks: List<String>, val tiles: List<String>, val listen: Boolean, override val key: String?, override val tag: String? = null) : Ex()
    data class Speak(val ui: Int, val s: Sentence, override val key: String?, override val tag: String? = null) : Ex()
    data class Match(val ui: Int, val pairs: List<Word>) : Ex()
    data class Gq(val ui: Int, val q: String, val ans: String, val opts: List<String>, val why: String, override val key: String?, override val tag: String? = null) : Ex()
    data class GCard(val card: GramCard, val n: Int, val of: Int, val topic: String) : Ex()
    data class GMist(val m: Mistake) : Ex()
    data class GFun(val text: String) : Ex()
    data class SLine(val ui: Int, val n: Int) : Ex()
    data class Sq(val ui: Int, val n: Int, val q: String, val ans: String, val opts: List<String>) : Ex()
    data class PairEx(val group: PairGroup, val pair: MinimalPair, val targetIsA: Boolean) : Ex() {
        val target get() = if (targetIsA) pair.a else pair.b
    }

    /** Czy krok jest tylko do przeczytania (bez sprawdzania)? */
    val isCard get() = this is GCard || this is GMist || this is GFun || this is SLine

    /** Krótki kod typu ćwiczenia (dziennik odpowiedzi). */
    val code: String get() = when (this) {
        is Pick -> "pick"
        is Mc -> "mc"
        is Type -> if (dictation) "dict" else "type"
        is Mcs -> "mcs"
        is Fill -> "fill"
        is Build -> if (listen) "listen" else "build"
        is Speak -> "speak"
        is Match -> "match"
        is Gq -> "gq"
        is Sq -> "sq"
        is PairEx -> "pair"
        is GCard, is GMist, is GFun, is SLine -> "card"
    }

    /** Wybór z opcji (rozpoznanie) czy samodzielne odtworzenie (przypomnienie). */
    val effort: Effort get() = when (this) {
        is Type, is Build, is Speak -> Effort.RECALL
        else -> Effort.RECOGNITION
    }
}

enum class SessionKind(val title: String) {
    REVIEW("Powtórka dnia"), MISTAKES("Poprawa błędów"), LISTEN("Trening słuchu"),
    SPEAK("Trening mówienia"), GRAMMAR("Gramatyka mieszana"), PAIRS("Trening wymowy"), PLACEMENT("Test poziomujący")
}

class ExerciseFactory(
    private val course: Course,
    private val st: AppState,
    private val audioOn: Boolean,
    private val now: Long,
    private val rnd: Random = Random.Default,
) {
    private val lvl get() = st.level
    private fun u(ui: Int) = course.units[ui]
    private fun <T> List<T>.pick(): T = this[rnd.nextInt(size)]
    private fun <T> List<T>.sample(n: Int): List<T> = shuffled(rnd).take(n)

    private class Cycler<T>(private val src: List<T>, private val rnd: Random) {
        private var bag = mutableListOf<T>()
        fun next(): T { if (bag.isEmpty()) bag = src.shuffled(rnd).toMutableList(); return bag.removeAt(bag.lastIndex) }
    }

    // ---------- pule słów do kafelków ----------
    private fun poolFor(unit: CourseUnit, exclude: List<String>): List<String> {
        val ex = exclude.map { it.lowercase() }.toSet()
        val seen = mutableSetOf<String>()
        val out = mutableListOf<String>()
        fun add(w: String) { val k = w.lowercase(); if (w.isEmpty() || k in ex || k in seen) return; seen += k; out += w }
        unit.words.forEach { if (' ' !in it.en) add(it.en) }
        val dayRe = Regex("^[A-Z][a-z]+day$")
        unit.sent.forEach { s -> tokens(s.en).forEachIndexed { i, t -> add(if (i == 0 && t != "I" && !dayRe.matches(t)) t.lowercase() else t) } }
        return out
    }

    // ---------- pojedyncze ćwiczenia ----------
    fun word(type: String, ui: Int, w: Word, tag: String? = null): Ex {
        val unit = u(ui)
        val key = Memory.keyWord(lvl, ui, unit.words.indexOf(w))
        val withPic = unit.words.filter { it.emoji.isNotEmpty() }
        var t = type
        if (t == "dict" && !audioOn) t = "type"
        if (t == "pick" && (w.emoji.isEmpty() || withPic.size < 4)) t = "mc"
        return when (t) {
            "pick" -> Ex.Pick(ui, w, (listOf(w) + withPic.filter { it != w && it.emoji != w.emoji }.sample(3)).shuffled(rnd), key, tag)
            "mc" -> Ex.Mc(ui, w, (listOf(w) + unit.words.filter { it != w }.sample(3)).shuffled(rnd), key, tag)
            "dict" -> Ex.Type(ui, w, true, key, tag)
            else -> Ex.Type(ui, w, false, key, tag)
        }
    }

    fun sentence(type: String, ui: Int, s: Sentence, tag: String? = null, speakOn: Boolean = st.speak): Ex {
        val unit = u(ui)
        val idx = unit.sent.indexOf(s)
        val key = if (idx >= 0) Memory.keySent(lvl, ui, idx) else null
        var t = type
        if (t == "listen" && !audioOn) t = "build"
        if (t == "speak" && !speakOn) t = "build"
        return when (t) {
            "mcs" -> Ex.Mcs(ui, s, (listOf(s) + unit.sent.filter { it != s }.sample(2)).shuffled(rnd), key, tag)
            "fill" -> fill(ui, s, key, tag)
            "speak" -> Ex.Speak(ui, s, key, tag)
            else -> {
                val tk = tokens(s.en)
                val extra = poolFor(unit, tk).sample(if (tk.size <= 3) 2 else 3)
                Ex.Build(ui, s, tk, (tk + extra).shuffled(rnd), t == "listen", key, tag)
            }
        }
    }

    private fun fill(ui: Int, s: Sentence, key: String?, tag: String?): Ex.Fill {
        val unit = u(ui)
        val tk = tokens(s.en)
        val uw = unit.words.flatMap { listOf(it.en) + it.alts }.map { it.lowercase() }.toSet()
        var cand = tk.indices.filter { tk[it].lowercase() in uw }
        if (cand.isEmpty()) cand = tk.indices.filter { tk[it].length >= 4 }
        if (cand.isEmpty()) cand = tk.indices.toList()
        val bi = cand.pick()
        val ans = tk[bi]
        val unitWords = unit.words.map { it.en }.filter { ' ' !in it && !it.equals(ans, ignoreCase = true) }
        var dis = if (ans.lowercase() in uw) unitWords.sample(2) else emptyList()
        if (dis.size < 2) dis = dis + poolFor(unit, tk).filter { it !in dis }.sample(2 - dis.size)
        val opts = (listOf(ans) + dis).shuffled(rnd).map { if (bi == 0) it.replaceFirstChar { c -> c.uppercaseChar() } else it }
        return Ex.Fill(ui, s, tk, bi, ans, opts, key, tag)
    }

    fun gram(ui: Int, qi: Int, tag: String? = null): Ex.Gq {
        val q = u(ui).gram.quiz[qi]
        return Ex.Gq(ui, q.q, q.o[0], q.o.shuffled(rnd), q.why, Memory.keyGram(lvl, ui, qi), tag)
    }

    /** Ćwiczenie dopasowane do siły pamięci: słabo znane → rozpoznawanie, dobrze znane → przypominanie i mówienie. */
    fun adaptive(key: String, tag: String? = null): Ex? {
        val r = Memory.parse(key, lvl, course) ?: return null
        val b = st.mem[key]?.b ?: 0
        val unit = u(r.unit)
        return when (r.type) {
            'w' -> {
                val t = when {
                    b <= 1 -> if (rnd.nextBoolean()) "pick" else "mc"
                    b <= 3 -> if (rnd.nextBoolean()) "type" else "dict"
                    else -> if (rnd.nextInt(3) > 0) "type" else "dict"
                }
                word(t, r.unit, unit.words[r.index], tag)
            }
            's' -> {
                val t = when {
                    b <= 1 -> if (rnd.nextInt(3) > 0) "build" else "mcs"
                    b <= 3 -> if (rnd.nextBoolean()) "listen" else "fill"
                    else -> if (rnd.nextBoolean()) "speak" else "listen"
                }
                sentence(t, r.unit, unit.sent[r.index], tag)
            }
            else -> gram(r.unit, r.index, tag)
        }
    }

    // ---------- lekcje ----------
    private val plans = listOf(
        listOf("pick", "pick", "mc", "pick", "match", "mc", "type", "pick", "build", "fill"),
        listOf("pick", "mc", "match", "pick", "build", "type", "dict", "mc", "fill", "build"),
        listOf("build", "fill", "mcs", "gq", "listen", "speak", "build", "match", "type", "listen", "fill"),
        listOf("type", "build", "gq", "fill", "dict", "mcs", "speak", "build", "pgq", "prev", "type", "fill", "listen", "prev", "build"),
    )

    /** Etykieta pierwszego spotkania z nowym słowem. */
    private val NEW_TAG = "✨ NOWE SŁOWO"

    fun lesson(ui: Int, lesson: Int): List<Ex> = when (lesson) {
        0 -> grammarLesson(ui)
        5 -> storyLesson(ui)
        else -> wordLesson(ui, lesson - 1)
    }

    /** Rozgrzewka: maks. 3 elementy do powtórki z innych części (powtórka „przy okazji”). */
    fun warmUp(ui: Int): List<Ex> {
        val due = Memory.dueKeys(st, course, now)
            .filter { Memory.parse(it, lvl, course)?.unit != ui }
            .sortedBy { Memory.recall(st, it, now) }
            .take(3)
        return due.mapNotNull { adaptive(it, "🔥 ROZGRZEWKA") }
    }

    private fun wordLesson(ui: Int, l: Int): List<Ex> {
        val unit = u(ui)
        val w = unit.words
        val sub = when (l) { 0 -> w.take(5); 1 -> w.drop(5); else -> w }
        val sents = when (l) {
            0 -> unit.sent.take(4)
            1 -> unit.sent.subList(minOf(3, unit.sent.size), minOf(7, unit.sent.size))
            2 -> unit.sent.drop(5)
            else -> unit.sent
        }
        if (sub.isEmpty() || unit.sent.isEmpty()) return emptyList()
        val nw = Cycler(sub, rnd)
        val ns = Cycler(sents.ifEmpty { unit.sent }, rnd)
        val nsAll = Cycler(unit.sent, rnd)
        val ngq = Cycler(unit.gram.quiz.indices.toList(), rnd)
        // słowa już spotkane (w pamięci albo wcześniej w tej lekcji)
        val seen = w.indices.filter { Memory.keyWord(lvl, ui, it) in st.mem }.map { w[it] }.toMutableSet()

        /** Pierwsze spotkanie ze słowem: zawsze rozpoznanie (bez kary za błąd) z etykietą „nowe słowo”. */
        fun newAware(t: String, wd: Word): Ex {
            if (wd in seen) return word(t, ui, wd)
            seen += wd
            val easy = if (t == "type" || t == "dict") (if (wd.emoji.isNotEmpty()) "pick" else "mc") else t
            return word(easy, ui, wd, NEW_TAG)
        }

        return plans[l].mapNotNull { t ->
            when (t) {
                "gq" -> if (unit.gram.quiz.isEmpty()) null else gram(ui, ngq.next())
                "pgq" -> when {
                    ui > 0 -> {
                        val uj = rnd.nextInt(ui)
                        val qz = u(uj).gram.quiz
                        if (qz.isEmpty()) null else gram(uj, rnd.nextInt(qz.size), "🔀 GRAMATYKA Z CZĘŚCI „${u(uj).title.uppercase()}”")
                    }
                    unit.gram.quiz.isNotEmpty() -> gram(ui, ngq.next())
                    else -> null
                }
                "prev" -> if (ui == 0) newAware("type", nw.next()) else {
                    val uj = rnd.nextInt(ui)
                    word(if (rnd.nextBoolean()) "type" else "mc", uj, u(uj).words.pick(), "🔀 Z CZĘŚCI „${u(uj).title.uppercase()}”")
                }
                "match" -> {
                    val pairs = if (l >= 2) w.sample(5) else sub
                    seen += pairs
                    Ex.Match(ui, pairs)
                }
                "pick", "mc", "type", "dict" -> newAware(t, nw.next())
                "mcs" -> sentence(t, ui, nsAll.next())
                else -> sentence(t, ui, ns.next())
            }
        }
    }

    private fun grammarLesson(ui: Int): List<Ex> {
        val g = u(ui).gram
        val qs = g.quiz.indices.shuffled(rnd).map { gram(ui, it) }
        val steps = mutableListOf<Ex>()
        var qi = 0
        g.cards.forEachIndexed { i, c ->
            steps += Ex.GCard(c, i + 1, g.cards.size, g.topic)
            if (i % 2 == 1 || i == g.cards.lastIndex) repeat(2) { if (qi < qs.size) steps += qs[qi++] }
        }
        steps += Ex.GMist(g.mist)
        if (qi < qs.size) steps += qs[qi++]
        steps += Ex.GFun(g.funFact)
        while (qi < qs.size) steps += qs[qi++]
        return steps
    }

    private fun storyLesson(ui: Int): List<Ex> {
        val unit = u(ui)
        val s = unit.story
        val steps = mutableListOf<Ex>()
        s.lines.forEachIndexed { i, _ ->
            steps += Ex.SLine(ui, i + 1)
            s.q.filter { it.at == i + 1 }.forEach { q -> steps += Ex.Sq(ui, i + 1, q.q, q.o[0], q.o.shuffled(rnd)) }
        }
        val cand = s.lines.filter { tokens(it.en).size in 3..8 }
        if (cand.isNotEmpty()) {
            val ln = cand.pick()
            val tk = tokens(ln.en)
            val extra = poolFor(unit, tk).sample(3)
            steps += Ex.Build(ui, Sentence(ln.en, ln.pl), tk, (tk + extra).shuffled(rnd), false, null, "📖 ZDANIE Z HISTORYJKI")
        }
        return steps
    }

    // ---------- sesje treningowe ----------
    private fun practiceUnits(): List<Int> {
        val r = course.units.indices.filter { ui -> (0 until 6).any { "$lvl|$ui|$it" in st.done } }
        return r.ifEmpty { listOf(0) }
    }

    fun session(kind: SessionKind): List<Ex> {
        val keys = Memory.levelKeys(st, course)
        return when (kind) {
            SessionKind.REVIEW -> {
                if (keys.isEmpty()) return emptyList()
                val due = keys.filter { st.mem.getValue(it).due <= now }.sortedBy { Memory.recall(st, it, now) }
                var pick = due.take(12)
                if (pick.size < 8) pick = pick + keys.filter { it !in pick }.sortedBy { Memory.recall(st, it, now) }.take(8 - pick.size)
                pick.shuffled(rnd).mapNotNull { adaptive(it) }
            }
            SessionKind.MISTAKES -> Memory.mistakeKeys(st, course)
                .sortedByDescending { st.mem.getValue(it).last }.take(12)
                .mapNotNull { k ->
                    val r = Memory.parse(k, lvl, course) ?: return@mapNotNull null
                    when (r.type) {
                        'w' -> word(if (rnd.nextBoolean()) "type" else "mc", r.unit, u(r.unit).words[r.index])
                        's' -> sentence("build", r.unit, u(r.unit).sent[r.index])
                        else -> gram(r.unit, r.index)
                    }
                }
            SessionKind.LISTEN -> {
                val pu = practiceUnits()
                List(10) { i -> val ui = pu.pick(); if (i % 2 == 1) word("dict", ui, u(ui).words.pick()) else sentence("listen", ui, u(ui).sent.pick()) }
            }
            SessionKind.SPEAK -> {
                val learned = keys.filter { it.startsWith("s|") }
                if (learned.size >= 5) learned.sample(8).mapNotNull { k -> Memory.parse(k, lvl, course)?.let { sentence("speak", it.unit, u(it.unit).sent[it.index], speakOn = true) } }
                else { val pu = practiceUnits(); List(8) { val ui = pu.pick(); sentence("speak", ui, u(ui).sent.pick(), speakOn = true) } }
            }
            SessionKind.GRAMMAR -> {
                val gu = course.units.indices.filter { "$lvl|$it|0" in st.done }
                val src = when {
                    gu.size >= 2 -> gu
                    practiceUnits().size >= 2 -> practiceUnits()
                    else -> course.units.indices.take(4).toList()
                }
                List(10) { val ui = src.pick(); val g = u(ui).gram; gram(ui, rnd.nextInt(g.quiz.size), "🔀 ${g.topic.uppercase()}") }
            }
            SessionKind.PAIRS -> course.pairs.flatMap { g -> g.pairs.map { p -> Ex.PairEx(g, p, rnd.nextBoolean()) } }.shuffled(rnd).take(12)
            SessionKind.PLACEMENT -> emptyList() // test poziomujący generuje pytania na bieżąco: PlacementTest
        }
    }

    /**
     * Pytanie testu poziomującego dla części [ui]: [n] = 0 słowo (znaczenie), [n] = 1 gramatyka.
     * Pytanie o słowo jest typu „wybierz znaczenie”, bo test ma szybko oszacować poziom, nie uczyć.
     */
    fun placementQuestion(ui: Int, n: Int): Ex {
        val unit = u(ui)
        val tag = "🎯 TEST · CZĘŚĆ ${ui + 1}"
        return if (n == 0 || unit.gram.quiz.isEmpty()) word("mc", ui, unit.words.pick(), tag)
        else gram(ui, rnd.nextInt(unit.gram.quiz.size), tag)
    }
}
