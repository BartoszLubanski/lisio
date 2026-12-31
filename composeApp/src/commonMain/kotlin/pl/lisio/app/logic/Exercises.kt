package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.ExerciseKind.*
import pl.lisio.app.model.*
import kotlin.random.Random

/** A single lesson step. key = memory key (spaced repetition), tag = label shown above the task. */
sealed class Ex {
    open val key: String? get() = null
    open val tag: ExTag? get() = null

    data class Pick(val ui: Int, val w: Word, val opts: List<Word>, override val key: String?, override val tag: ExTag? = null) : Ex()
    data class Mc(val ui: Int, val w: Word, val opts: List<Word>, override val key: String?, override val tag: ExTag? = null) : Ex()
    data class Type(
        val ui: Int,
        val w: Word,
        val dictation: Boolean,
        override val key: String?,
        override val tag: ExTag? = null,
        /** The word is missing in this sentence; [w] then holds the form that fits (#117). */
        val context: Sentence? = null,
    ) : Ex()
    data class Mcs(val ui: Int, val s: Sentence, val opts: List<Sentence>, override val key: String?, override val tag: ExTag? = null) :
        Ex()
    data class Fill(
        val ui: Int,
        val s: Sentence,
        val toks: List<String>,
        val blank: Int,
        val ans: String,
        val opts: List<String>,
        override val key: String?,
        override val tag: ExTag? = null,
    ) : Ex()
    data class Build(
        val ui: Int,
        val s: Sentence,
        val toks: List<String>,
        val tiles: List<String>,
        val listen: Boolean,
        override val key: String?,
        override val tag: ExTag? = null,
    ) : Ex()

    /** Type the whole sentence, without tiles (#112). */
    data class Write(val ui: Int, val s: Sentence, override val key: String?, override val tag: ExTag? = null) : Ex()

    /** Say the sentence: from its Polish meaning, or after the speaker ([shadow], #120). */
    data class Speak(
        val ui: Int,
        val s: Sentence,
        override val key: String?,
        override val tag: ExTag? = null,
        val shadow: Boolean = false,
    ) : Ex()

    /** Flashcard: recall the word, turn the card and rate yourself (#96). */
    data class Flash(val ui: Int, val w: Word, override val key: String, override val tag: ExTag? = null) : Ex()
    data class Match(val ui: Int, val pairs: List<Word>) : Ex()
    data class Gq(
        val ui: Int,
        val q: String,
        val ans: String,
        val opts: List<String>,
        val why: String,
        override val key: String?,
        override val tag: ExTag? = null,
        val hasTyped: Boolean = false,
    ) : Ex()

    /** Grammar written instead of chosen (#114). */
    data class Gw(val ui: Int, val g: TypedGrammar, val why: String, override val key: String?, override val tag: ExTag? = null) : Ex()
    data class GCard(val card: GramCard, val n: Int, val of: Int, val topic: String) : Ex()

    /** Common mistake: pick the right version first, then read why. */
    data class GMist(val m: Mistake, val opts: List<String> = listOf(m.good, m.bad)) : Ex()
    data class GFun(val text: String) : Ex()

    /** Story up to line [n]; only the first [shown] lines are readable, the rest is for listening (#116). */
    data class SLine(val ui: Int, val n: Int, val shown: Int = n) : Ex()

    /** Question about a story heard up to line [n]. [reveal]: the hidden lines appear after the answer. */
    data class Sq(
        val ui: Int,
        val n: Int,
        val q: String,
        val ans: String,
        val opts: List<String>,
        val id: String = "",
        val shown: Int = n,
        val reveal: Boolean = true,
    ) : Ex() {
        val byEar get() = shown < n
    }

    /** The whole text of a unit, to be read before the questions (#290). */
    data class Text(val ui: Int) : Ex()

    /** Question [q] about the text of a unit; the text stays above it. [opts] = the answers to pick from. */
    data class TextQuestion(val ui: Int, val q: ReadQuestion, val opts: List<String>) : Ex()

    /** A text in the learner's own words, compared with a model and a list (#290). Nobody grades it. */
    data class OwnWords(val ui: Int, val task: WriteTask) : Ex()
    data class Tip(val culture: Culture) : Ex()
    data class PairEx(val group: PairGroup, val pair: MinimalPair, val targetIsA: Boolean) : Ex() {
        val target get() = if (targetIsA) pair.a else pair.b
    }

    /** Id of the extra sentence shown in this step, if any (#117). */
    val extraSentence: String? get() = when (this) {
        is Type -> context?.id
        is Fill -> s.id.takeIf { s.words.isNotEmpty() }
        else -> null
    }

    /** Is this step read-only (nothing to check)? */
    val isCard get() = this is GCard || this is GFun || this is SLine || this is Text || this is OwnWords || this is Tip

    val kind: ExerciseKind get() = when (this) {
        is Pick -> PICK
        is Mc -> CHOOSE
        is Type -> if (dictation) DICTATION else TYPE
        is Mcs -> CHOOSE_SENTENCE
        is Fill -> FILL
        is Build -> if (listen) LISTEN else BUILD
        is Write -> WRITE
        is Speak -> if (shadow) SHADOW else SPEAK
        is Flash -> FLASHCARD
        is Match -> MATCH
        is Gq -> RULE
        is Gw -> WRITE_RULE
        is Sq -> STORY
        is PairEx -> PAIR
        is GMist -> COMMON_MISTAKE
        is TextQuestion -> READING
        is GCard, is GFun, is SLine, is Text, is OwnWords, is Tip -> CARD
    }

    /** Picking from options (recognition) or producing the answer (recall). */
    val effort: Effort get() = when (this) {
        is Speak -> if (shadow) Effort.RECOGNITION else Effort.RECALL // repeating at once is not remembering
        is Type, is Build, is Write, is Gw, is Flash -> Effort.RECALL
        is Gq -> if (hasTyped) Effort.RECOGNITION else Effort.ONLY_CHOICE
        else -> Effort.RECOGNITION
    }
}

/** Label shown above a task. The UI maps it to a string resource. */
sealed interface ExTag {
    data object NewWord : ExTag
    data class WarmUp(val unitTitle: String) : ExTag
    data class GrammarFromUnit(val unitTitle: String) : ExTag
    data class FromUnit(val unitTitle: String) : ExTag
    data object StorySentence : ExTag
    data class GrammarTopic(val topic: String) : ExTag
    data class Test(val unitNumber: Int) : ExTag
}

enum class SessionKind { REVIEW, MISTAKES, LISTEN, SPEAK, GRAMMAR, PAIRS, PLACEMENT, CATCH_UP_LISTEN, CATCH_UP_SPEAK, FREQUENT_MISTAKE }

class ExerciseFactory(
    private val course: Course,
    private val st: AppState,
    private val audioOn: Boolean,
    private val now: Long,
    private val rnd: Random = Random.Default,
) {
    /** Listening and speaking tasks replaced because sound or speaking is off; a finished lesson postpones them. */
    val replaced = mutableListOf<Pair<QuietSkill, String>>()

    private val lang = LanguageProfiles.of(course.language)
    private fun u(ui: Int) = course.units[ui]
    private fun <T> List<T>.pick(): T = this[rnd.nextInt(size)]
    private fun <T> List<T>.sample(n: Int): List<T> = shuffled(rnd).take(n)

    private class Cycler<T>(private val src: List<T>, private val rnd: Random) {
        private var bag = mutableListOf<T>()
        fun next(): T {
            if (bag.isEmpty()) bag = src.shuffled(rnd).toMutableList()
            return bag.removeAt(bag.lastIndex)
        }
    }

    // ---------- word pools for tiles ----------
    private fun poolFor(unit: CourseUnit, exclude: List<String>): List<String> {
        val ex = exclude.map { it.lowercase() }.toSet()
        val seen = mutableSetOf<String>()
        val out = mutableListOf<String>()
        fun add(w: String) {
            val k = w.lowercase()
            if (w.isEmpty() || k in ex || k in seen) return
            seen += k
            out += w
        }
        unit.words.forEach { if (' ' !in it.text) add(it.text) }
        unit.sent.forEach { s ->
            tokens(s.text, lang).forEachIndexed { i, t ->
                add(if (i == 0 && !lang.keepsCapital(t)) t.lowercase() else t)
            }
        }
        return out
    }

    // ---------- single exercises ----------
    fun word(kind: ExerciseKind, ui: Int, w: Word, tag: ExTag? = null): Ex {
        val unit = u(ui)
        val key = w.id
        val others = unit.words.filter { it.pictured && !SimilarPictures.similar(it.img, w.img) } // for picture options
        var t = kind
        if (t == DICTATION && !audioOn) {
            t = TYPE
            replaced += QuietSkill.LISTEN to key
        }
        if (t == PICK && (!w.pictured || others.size < 3)) t = CHOOSE
        return when (t) {
            PICK -> Ex.Pick(ui, w, (listOf(w) + others.sample(3)).shuffled(rnd), key, tag)
            CHOOSE -> Ex.Mc(ui, w, (listOf(w) + unit.words.filter { it != w }.sample(3)).shuffled(rnd), key, tag)
            DICTATION -> Ex.Type(ui, w, true, key, tag)
            else -> Ex.Type(ui, w, false, key, tag)
        }
    }

    fun sentence(kind: ExerciseKind, ui: Int, s: Sentence, tag: ExTag? = null, speakOn: Boolean = st.speak): Ex {
        val unit = u(ui)
        val idx = unit.sent.indexOf(s)
        val key = if (idx >= 0) Memory.keySent(course, ui, idx) else null
        var t = kind
        if (t == LISTEN && !audioOn) {
            t = BUILD
            key?.let { replaced += QuietSkill.LISTEN to it }
        }
        if (t == SPEAK && !speakOn) {
            t = BUILD
            key?.let { replaced += QuietSkill.SPEAK to it }
        }
        // tiles until the sentence has been answered correctly at least once
        if (t == WRITE && (st.mem[key]?.b ?: 0) < 1) t = BUILD
        return when (t) {
            CHOOSE_SENTENCE -> Ex.Mcs(ui, s, (listOf(s) + unit.sent.filter { it != s }.sample(2)).shuffled(rnd), key, tag)
            FILL -> fill(ui, s, key, tag)
            WRITE -> Ex.Write(ui, s, key, tag)
            // repeated after the speaker until it has been said well once
            SPEAK -> Ex.Speak(ui, s, key, tag, shadow = audioOn && (st.mem[key]?.s?.get(Skill.SAY.code)?.b ?: 0) < 1)
            else -> {
                val tk = tokens(s.text, lang)
                val extra = poolFor(unit, tk).sample(if (tk.size <= 3) 2 else 3)
                Ex.Build(ui, s, tk, (tk + extra).shuffled(rnd), t == LISTEN, key, tag)
            }
        }
    }

    /** [blank] = index of the missing word; by default a word of the unit. */
    private fun fill(ui: Int, s: Sentence, key: String?, tag: ExTag?, blank: Int? = null): Ex.Fill {
        val unit = u(ui)
        val tk = tokens(s.text, lang)
        val uw = unit.words.flatMap { listOf(it.text) + it.alts }.map { it.lowercase() }.toSet()
        var cand = tk.indices.filter { tk[it].lowercase() in uw }
        if (cand.isEmpty()) cand = tk.indices.filter { tk[it].length >= 4 }
        if (cand.isEmpty()) cand = tk.indices.toList()
        val bi = blank ?: cand.pick()
        val ans = tk[bi]
        val unitWords = unit.words.map { it.text }.filter { ' ' !in it && !it.equals(ans, ignoreCase = true) }
        var dis = if (ans.lowercase() in uw) unitWords.sample(2) else emptyList()
        if (dis.size < 2) dis = dis + poolFor(unit, tk).filter { it !in dis }.sample(2 - dis.size)
        val opts = (listOf(ans) + dis).shuffled(rnd).map { if (bi == 0) it.replaceFirstChar { c -> c.uppercaseChar() } else it }
        return Ex.Fill(ui, s, tk, bi, ans, opts, key, tag)
    }

    fun gram(ui: Int, qi: Int, tag: ExTag? = null): Ex.Gq {
        val q = u(ui).gram.quiz[qi]
        return Ex.Gq(ui, q.q, q.o[0], q.o.shuffled(rnd), q.why, Memory.keyGram(course, ui, qi), tag, q.typed != null)
    }

    /** Choice first; once it has been answered correctly the same rule has to be written, if the content has a typed version. */
    private fun grammar(ui: Int, qi: Int, tag: ExTag? = null): Ex {
        val q = u(ui).gram.quiz[qi]
        val typed = q.typed
        if (typed == null || (st.mem[q.id]?.b ?: 0) < 1) return gram(ui, qi, tag)
        return Ex.Gw(ui, typed, typed.why.ifEmpty { q.why }, q.id, tag)
    }

    /**
     * The skill to train now: recognition for a weak item, then always the weakest skill.
     * Without sound or a microphone the next one is trained and the skipped one is postponed.
     */
    private fun skillToTrain(key: String): Skill {
        val m = st.mem[key]
        if (m == null || (m.b <= 1 && (m.s[Skill.RECOGNISE.code]?.b ?: 0) <= 1)) return Skill.RECOGNISE
        val byNeed = Memory.skillsByNeed(st, key)
        val off = mapOf(Skill.HEAR to !audioOn, Skill.SAY to !st.speak)
        if (off[byNeed.first()] == true) replaced += (if (byNeed.first() == Skill.HEAR) QuietSkill.LISTEN else QuietSkill.SPEAK) to key
        return byNeed.first { off[it] != true }
    }

    /** An extra sentence with this word from a started unit, preferably one the learner has not met yet (#117). */
    private fun newSentence(key: String): Pair<Int, Sentence>? {
        val all = practiceUnits().flatMap { ui -> u(ui).more.filter { key in it.words }.map { ui to it } }
        val fresh = all.filter { it.second.id !in st.met }
        return if (fresh.isNotEmpty()) {
            fresh.pick()
        } else if (all.isNotEmpty() && rnd.nextBoolean()) {
            all.pick()
        } else {
            null
        }
    }

    /** The word asked for inside a new sentence: chosen from options or written. Null when there is no such sentence. */
    private fun wordInContext(key: String, ui: Int, w: Word, write: Boolean, tag: ExTag?): Ex? {
        val (_, s) = newSentence(key) ?: return null
        val form = s.words.getValue(key)
        if (write) {
            return Ex.Type(
                ui,
                w.copy(text = form, alts = if (normAnswer(form, lang) == normAnswer(w.text, lang)) w.alts else emptyList()),
                false,
                key,
                tag,
                s,
            )
        }
        val at = tokens(s.text, lang).indexOfFirst { it.equals(form, ignoreCase = true) }
        return if (at < 0) null else fill(ui, s, key, tag, at)
    }

    /** Exercise for a review: weak items → recognition, others → the weakest skill (#118). */
    fun adaptive(key: String, tag: ExTag? = null): Ex? {
        val r = Memory.parse(key, course) ?: return null
        val weak = (st.mem[key]?.b ?: 0) <= 1
        val unit = u(r.unit)
        return when (r.type) {
            'w' -> {
                val skill = skillToTrain(key)
                val inContext = if (weak || skill == Skill.HEAR) {
                    null
                } else {
                    wordInContext(key, r.unit, unit.words[r.index], skill == Skill.WRITE, tag)
                }
                if (inContext != null) return inContext
                val t = when (skill) {
                    Skill.HEAR -> DICTATION
                    Skill.RECOGNISE -> if (rnd.nextBoolean()) PICK else CHOOSE
                    else -> TYPE
                }
                word(t, r.unit, unit.words[r.index], tag)
            }
            's' -> {
                val t = when (skillToTrain(key)) {
                    Skill.HEAR -> LISTEN
                    Skill.SAY -> SPEAK
                    Skill.WRITE -> WRITE
                    Skill.RECOGNISE -> if (weak) {
                        (
                            if (rnd.nextInt(3) > 0) {
                                BUILD
                            } else {
                                CHOOSE_SENTENCE
                            }
                            )
                    } else {
                        listOf(FILL, CHOOSE_SENTENCE).pick()
                    }
                }
                sentence(t, r.unit, unit.sent[r.index], tag)
            }
            else -> grammar(r.unit, r.index, tag)
        }
    }

    // ---------- lessons ----------
    private val plans: List<List<PlanStep>> = listOf(
        listOf(PICK, PICK, CHOOSE, PICK, MATCH, BUILD, TYPE, PICK, CHOOSE, FILL),
        listOf(PICK, CHOOSE, MATCH, PICK, BUILD, TYPE, DICTATION, CHOOSE, FILL, BUILD),
        listOf(BUILD, FILL, CHOOSE_SENTENCE, RULE, LISTEN, SPEAK, BUILD, MATCH, TYPE, LISTEN, FILL),
        listOf(
            TYPE, BUILD, RULE, FILL, DICTATION, CHOOSE_SENTENCE, SPEAK, WRITE, Earlier.RULE, Earlier.WORD, TYPE, FILL, LISTEN, Earlier.WORD,
            WRITE,
        ),
    )

    /** Label for the first encounter with a new word. */
    private val newTag = ExTag.NewWord

    fun lesson(ui: Int, lesson: Int): List<Ex> = when (lesson) {
        0 -> grammarLesson(ui)
        UnitSteps.STORY -> storyLesson(ui)
        UnitSteps.PRACTICE -> grammarPractice(ui)
        UnitSteps.READING -> readingLesson(ui)
        UnitSteps.WRITING -> listOfNotNull(u(ui).write?.let { Ex.OwnWords(ui, it) })
        else -> wordLesson(ui, lesson - 1)
    }

    /** Every question of the unit, written wherever it can be: the rule has been explained and chosen in the grammar lesson. */
    private fun grammarPractice(ui: Int): List<Ex> = u(ui)
        .gram.quiz
        .mapIndexed { i, q ->
            q.typed?.let { Ex.Gw(ui, it, it.why.ifEmpty { q.why }, q.id) } ?: gram(ui, i, null)
        }.shuffled(rnd)

    /** The text first, then questions about it, in the order of the content: from the whole text to details. */
    private fun readingLesson(ui: Int): List<Ex> {
        val text = u(ui).read ?: return emptyList()
        val questions = text.q.map { q -> Ex.TextQuestion(ui, q, if (q.kind == ReadQuestion.PICK) q.o.shuffled(rnd) else emptyList()) }
        return listOf(Ex.Text(ui)) + questions + listOfNotNull(u(ui).culture?.let { Ex.Tip(it) })
    }

    /** Warm-up: up to 3 due items from other units (incidental review). */
    fun warmUp(ui: Int): List<Ex> {
        val due = Memory
            .dueKeys(st, course, now)
            .filter { Memory.parse(it, course)?.unit != ui }
            .sortedBy { Memory.recall(st, it, now) }
            .take(3)
        return due.mapNotNull { key -> Memory.parse(key, course)?.let { adaptive(key, ExTag.WarmUp(u(it.unit).title)) } }
    }

    private fun wordLesson(ui: Int, l: Int): List<Ex> {
        val unit = u(ui)
        val w = unit.words
        val sub = when (l) {
            0 -> w.take(w.size / 2);
            1 -> w.drop(w.size / 2);
            else -> w
        }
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
        val ngq = Cycler((0 until UnitSteps.lessonQuestions(unit.gram)).toList(), rnd)
        // words already encountered (in memory or earlier in this lesson); a lesson of new words introduces them also when a later
        // lesson was opened first (#293)
        val introduces = l < 2 && Memory.lessonKey(course, ui, l + 1) !in st.done
        val seen = (if (introduces) emptyList() else w.filter { it.id in st.mem }).toMutableSet()

        /** First encounter with a word: always recognition (no penalty for mistakes) with the "new word" label. */
        fun newAware(t: ExerciseKind, wd: Word): Ex {
            if (wd in seen) return word(t, ui, wd)
            seen += wd
            val easy = if (t == TYPE || t == DICTATION) (if (wd.pictured) PICK else CHOOSE) else t
            return word(easy, ui, wd, newTag)
        }

        fun task(kind: ExerciseKind): Ex? = when (kind) {
            RULE -> if (unit.gram.quiz.isEmpty()) null else grammar(ui, ngq.next())
            MATCH -> {
                val pairs = if (l >= 2) w.sample(5) else sub
                seen += pairs
                Ex.Match(ui, pairs)
            }
            PICK, CHOOSE, TYPE, DICTATION -> newAware(kind, nw.next())
            CHOOSE_SENTENCE -> sentence(kind, ui, nsAll.next())
            else -> sentence(kind, ui, ns.next())
        }

        val earlier = startedUnits().filter { it < ui } // only what the learner has seen; with everything unlocked it may be nothing (#293)
        return plans[l].mapNotNull { step ->
            when (step) {
                is ExerciseKind -> task(step)
                Earlier.RULE -> if (earlier.isEmpty()) {
                    task(RULE)
                } else {
                    val uj = earlier.pick()
                    val qz = u(uj).gram.quiz
                    if (qz.isEmpty()) null else grammar(uj, rnd.nextInt(qz.size), ExTag.GrammarFromUnit(u(uj).title))
                }
                Earlier.WORD -> if (earlier.isEmpty()) {
                    task(TYPE)
                } else {
                    val uj = earlier.pick()
                    word(if (rnd.nextBoolean()) TYPE else CHOOSE, uj, u(uj).words.pick(), ExTag.FromUnit(u(uj).title))
                }
            }
        }
    }

    private fun grammarLesson(ui: Int): List<Ex> {
        val g = u(ui).gram
        val qs = (0 until UnitSteps.lessonQuestions(g)).shuffled(rnd).map { grammar(ui, it) }
        val steps = mutableListOf<Ex>()
        var qi = 0
        g.cards.forEachIndexed { i, c ->
            steps += Ex.GCard(c, i + 1, g.cards.size, g.topic)
            if (i % 2 == 1 || i == g.cards.lastIndex) repeat(2) { if (qi < qs.size) steps += qs[qi++] }
        }
        steps += Ex.GMist(g.mist, listOf(g.mist.good, g.mist.bad).shuffled(rnd))
        if (qi < qs.size) steps += qs[qi++]
        steps += Ex.GFun(g.funFact)
        while (qi < qs.size) steps += qs[qi++]
        return steps
    }

    /** Lines already covered by an earlier question: their text has been revealed. */
    private fun heardBefore(s: Story, n: Int): Int = s.q.filter { it.at < n }.maxOfOrNull { it.at } ?: 0

    /** The question comes before the text; without sound the text is shown and the listening is postponed. */
    private fun storyQuestion(ui: Int, q: StoryQuestion): Ex.Sq {
        val s = u(ui).story
        if (!audioOn) replaced += QuietSkill.LISTEN to q.id
        return Ex.Sq(
            ui,
            q.at,
            q.q,
            q.o[0],
            q.o.shuffled(rnd),
            q.id,
            if (audioOn) heardBefore(s, q.at) else q.at,
            s.q.last { it.at == q.at } == q,
        )
    }

    private fun storyLesson(ui: Int): List<Ex> {
        val unit = u(ui)
        val s = unit.story
        val steps = mutableListOf<Ex>()
        s.lines.indices.forEach { i ->
            // without a question ahead there is nothing to listen for, so the text is shown at once
            steps += Ex.SLine(ui, i + 1, if (audioOn && s.q.any { it.at > i }) heardBefore(s, i + 1) else i + 1)
            s.q.filter { it.at == i + 1 }.forEach { steps += storyQuestion(ui, it) }
        }
        val cand = s.lines.filter { tokens(it.text, lang).size in 3..8 }
        if (cand.isNotEmpty()) {
            val ln = cand.pick()
            val tk = tokens(ln.text, lang)
            val extra = poolFor(unit, tk).sample(3)
            steps += Ex.Build(ui, Sentence(ln.text, ln.translation), tk, (tk + extra).shuffled(rnd), false, null, ExTag.StorySentence)
        }
        return steps
    }

    // ---------- practice sessions ----------
    private fun startedUnits(): List<Int> = course.units.indices.filter { ui ->
        (0 until UnitSteps.LESSONS).any {
            Memory.lessonKey(course, ui, it) in st.done
        }
    }
    private fun practiceUnits(): List<Int> = startedUnits().ifEmpty { listOf(0) }

    fun session(kind: SessionKind): List<Ex> {
        val keys = Memory.levelKeys(st, course)
        return when (kind) {
            SessionKind.REVIEW -> {
                if (keys.isEmpty()) return emptyList()
                val due = keys.filter { st.mem.getValue(it).due <= now }.sortedBy { Memory.recall(st, it, now) }
                var pick = due.take(12)
                if (pick.size < 8) pick = pick + keys.filter { it !in pick }.sortedBy { Memory.recall(st, it, now) }.take(8 - pick.size)
                val cards = Flashcards.choose(st, pick, now, rnd)
                pick.shuffled(rnd).mapNotNull { k ->
                    if (k in cards) {
                        Memory.parse(k, course)?.let {
                            Ex.Flash(it.unit, u(it.unit).words[it.index], k)
                        }
                    } else {
                        adaptive(k)
                    }
                }
            }
            SessionKind.MISTAKES ->
                Memory
                    .mistakeKeys(st, course)
                    .sortedByDescending { st.mem.getValue(it).last }
                    .take(12)
                    .mapNotNull { k ->
                        val r = Memory.parse(k, course) ?: return@mapNotNull null
                        // the same thing that went wrong is asked again, so the earlier answer can stand next to the task
                        val asked = EarlierMistake.askedFor(st, k)
                        when (r.type) {
                            'w' -> word(
                                if (asked == Asked.WORD || (asked == null && rnd.nextBoolean())) TYPE else CHOOSE,
                                r.unit,
                                u(r.unit).words[r.index],
                            )
                            's' -> sentence(if (asked == Asked.MEANING) CHOOSE_SENTENCE else BUILD, r.unit, u(r.unit).sent[r.index])
                            else -> grammar(r.unit, r.index)
                        }
                    }
            SessionKind.LISTEN -> {
                val pu = practiceUnits()
                List(10) { i ->
                    val ui = pu.pick()
                    if (i % 2 == 1) {
                        word(DICTATION, ui, u(ui).words.pick())
                    } else {
                        sentence(LISTEN, ui, u(ui).sent.pick())
                    }
                }
            }
            SessionKind.SPEAK -> {
                val learned = keys.filter { Memory.kindOf(it) == 's' }
                if (learned.size >= 5) {
                    learned.sample(8).mapNotNull { k ->
                        Memory.parse(k, course)?.let {
                            sentence(SPEAK, it.unit, u(it.unit).sent[it.index], speakOn = true)
                        }
                    }
                } else {
                    val pu = practiceUnits()
                    List(8) {
                        val ui = pu.pick()
                        sentence(SPEAK, ui, u(ui).sent.pick(), speakOn = true)
                    }
                }
            }
            SessionKind.GRAMMAR -> {
                val gu = course.units.indices.filter { Memory.lessonKey(course, it, 0) in st.done }
                val src = when {
                    gu.size >= 2 -> gu
                    practiceUnits().size >= 2 -> practiceUnits()
                    else -> course.units.indices.take(4).toList()
                }
                List(10) {
                    val ui = src.pick()
                    val g = u(ui).gram
                    grammar(ui, rnd.nextInt(g.quiz.size), ExTag.GrammarTopic(g.topic))
                }
            }
            SessionKind.PAIRS -> course.pairs.flatMap { g -> g.pairs.map { p -> Ex.PairEx(g, p, rnd.nextBoolean()) } }.shuffled(rnd).take(
                12,
            )
            SessionKind.CATCH_UP_LISTEN -> catchUp(QuietSkill.LISTEN)
            SessionKind.CATCH_UP_SPEAK -> catchUp(QuietSkill.SPEAK)
            SessionKind.FREQUENT_MISTAKE -> Mistakes.frequent(st)?.let(::mistakePractice).orEmpty()
            SessionKind.PLACEMENT -> emptyList() // the placement test generates questions on the fly: PlacementTest
        }
    }

    /**
     * Practice of one mistake type: the items it was made in (latest first), then "correct the sentence" tasks from
     * started units whose sentence contains the same mistake. Everything is written, also items not known well yet.
     */
    fun mistakePractice(type: MistakeType): List<Ex> {
        val made = st.log.filter { it.m == type.code }.map { it.k }.reversed().distinct().mapNotNull { Memory.parse(it, course) }
        val checker = SentenceChecker(course)
        val similar = practiceUnits().shuffled(rnd).flatMap { ui ->
            u(ui).gram.quiz.mapIndexedNotNull { i, q ->
                q.typed?.takeIf { it.kind == "fix" && checker.diagnose(it.q, it) == type }?.let {
                    Memory
                        .Ref('g', ui, i)
                }
            }
        }
        return (made.take(5) + similar).distinct().take(8).map { r ->
            if (r.type == 's') {
                Ex.Write(r.unit, u(r.unit).sent[r.index], Memory.keySent(course, r.unit, r.index))
            } else {
                u(r.unit).gram.quiz[r.index].let { q ->
                    q.typed?.let { Ex.Gw(r.unit, it, it.why.ifEmpty { q.why }, q.id) } ?: gram(r.unit, r.index)
                }
            }
        }
    }

    /** Mastery check of a unit (#119): everything is written from memory, nothing needs sound or a microphone. */
    fun unitCheck(ui: Int): List<Ex> {
        val unit = u(ui)
        val sentences = unit.sent.sample(2).map { Ex.Write(ui, it, it.id) }
        val rules = unit.gram.quiz.indices
            .sortedBy { unit.gram.quiz[it].typed == null }
            .let { all ->
                all
                    .takeWhile {
                        unit.gram.quiz[it].typed != null
                    }.ifEmpty { all }
            }.sample(2)
            .map { i -> unit.gram.quiz[i].let { q -> q.typed?.let { Ex.Gw(ui, it, it.why.ifEmpty { q.why }, q.id) } ?: gram(ui, i) } }
        val words = unit.words.sample(Mastery.TASKS - sentences.size - rules.size).map { word(TYPE, ui, it) }
        return (words + sentences + rules).shuffled(rnd)
    }

    /** Postponed tasks, oldest first, in the form they were skipped in. */
    private fun catchUp(skill: QuietSkill): List<Ex> = Postponed.keys(st, course, skill).take(10).mapNotNull { k ->
        val r = Memory.parse(k, course) ?: return@mapNotNull null
        when {
            r.type == 'q' -> storyQuestion(r.unit, u(r.unit).story.q[r.index]).copy(reveal = true)
            r.type == 'w' -> word(DICTATION, r.unit, u(r.unit).words[r.index])
            r.type != 's' -> null
            else -> sentence(if (skill == QuietSkill.LISTEN) LISTEN else SPEAK, r.unit, u(r.unit).sent[r.index], speakOn = true)
        }
    }

    /**
     * Placement test question for unit [ui]: [n] = 0 word (meaning), [n] = 1 grammar.
     * The word question is "pick the meaning" because the test should estimate the level quickly, not teach.
     */
    fun placementQuestion(ui: Int, n: Int): Ex {
        val unit = u(ui)
        val tag = ExTag.Test(ui + 1)
        return if (n == 0 || unit.gram.quiz.isEmpty()) {
            word(CHOOSE, ui, unit.words.pick(), tag)
        } else {
            gram(ui, rnd.nextInt(unit.gram.quiz.size), tag)
        }
    }
}
