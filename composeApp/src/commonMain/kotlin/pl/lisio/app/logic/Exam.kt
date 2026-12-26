@file:MustUseReturnValues

package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changed
import pl.lisio.app.data.ExamRecord
import pl.lisio.app.model.Course
import pl.lisio.app.model.ExamTask
import pl.lisio.app.model.TypedGrammar
import pl.lisio.app.model.Word
import kotlin.random.Random

enum class ExamSkill { VOCABULARY, GRAMMAR, LISTENING, READING }

/**
 * One exam question. [options] empty = the learner types the answer ([accepted] lists every correct form).
 * [task] = the dialogue or text the question is about; [audio] = a sentence to listen to.
 * [key] and [unit] point at the course item, so mistakes go to reviews and the result can name weak units.
 */
data class ExamQuestion(
    val skill: ExamSkill,
    val prompt: String,
    val answer: String,
    val options: List<String> = emptyList(),
    val accepted: List<String> = listOf(answer),
    val task: ExamTask? = null,
    val audio: String? = null,
    val key: String? = null,
    val unit: Int? = null,
    /** Typed grammar; checked by [SentenceChecker] instead of [accepted]. */
    val grammar: TypedGrammar? = null,
) {
    val typed: Boolean get() = options.isEmpty()

    /** The sound is the only source. A vocabulary question also has [audio], but its word can be read. */
    val byEar: Boolean get() = audio != null && prompt.isEmpty()
}

data class SkillScore(val ok: Int, val total: Int) {
    val percent: Int get() = if (total == 0) 0 else ok * 100 / total
}

data class ExamScore(val skills: Map<ExamSkill, SkillScore>) {
    val ok: Int get() = skills.values.sumOf { it.ok }
    val total: Int get() = skills.values.sumOf { it.total }
    val percent: Int get() = if (total == 0) 0 else ok * 100 / total

    /** Enough points overall and no skill far behind: good vocabulary must not hide missing listening. */
    val passed: Boolean get() = total > 0 && ok * 100 >= total * Exam.PASS_TOTAL && skills.values.all { it.ok * 100 >= it.total * Exam.PASS_SKILL }
}

/** Builds and scores section tests and the final level exam. */
object Exam {
    const val PASS_TOTAL = 70
    const val PASS_SKILL = 50
    const val LISTEN = "listen"
    const val READ = "read"

    /** Saved result key of the final exam ([section] = null) or of a section test. */
    fun key(course: Course, section: Int?): String = if (section == null) course.level else "${course.level}#${course.sectionIds[section]}"

    /** Short test after a section: 5 words, 4 grammar questions and 3 sentences to understand by ear (or by reading without audio). */
    fun section(course: Course, section: Int, audioOn: Boolean, rnd: Random = Random.Default): List<ExamQuestion> {
        val units = course.sections[section].toList()
        val words = spread(units, 5, rnd).mapIndexed { i, ui -> word(course, ui, typed = i % 2 == 1, rnd) }
        val grammar = grammar(course, units, 4, rnd)
        val sentences = spread(units, 3, rnd).map { sentence(course, it, audioOn, rnd) }
        return words + grammar + sentences
    }

    /** Final exam: 12 words (half typed), 10 grammar questions, 3 dialogues and 3 texts with 3 questions each. */
    fun final(course: Course, rnd: Random = Random.Default): List<ExamQuestion> {
        val pool = requireNotNull(course.exam) { "${course.language}-${course.level} has no exam" }
        val units = course.units.indices.toList()
        val words = spread(units, 12, rnd).mapIndexed { i, ui -> word(course, ui, typed = i % 2 == 1, rnd) }
        fun tasks(kind: String, skill: ExamSkill) = pool.tasks.filter { it.skill == kind }.shuffled(rnd).take(3).flatMap { t ->
            t.q.map { ExamQuestion(skill, it.q, it.o[0], it.o.shuffled(rnd), task = t) }
        }
        return words + grammar(course, units, 10, rnd) + tasks(LISTEN, ExamSkill.LISTENING) + tasks(READ, ExamSkill.READING)
    }

    /** [n] units spread evenly over [units] (one random unit from each equal slice), in path order. */
    private fun spread(units: List<Int>, n: Int, rnd: Random): List<Int> = List(n) { i ->
        val from = i * units.size / n
        val to = maxOf(from + 1, (i + 1) * units.size / n)
        units[from + rnd.nextInt(to - from)]
    }

    private fun grammar(course: Course, units: List<Int>, n: Int, rnd: Random): List<ExamQuestion> {
        val used = mutableSetOf<String>()
        return spread(units, n, rnd).mapIndexedNotNull { i, ui ->
            // every second question is written, where the unit has something to write
            val free = course.units[ui].gram.quiz.filter { it.id !in used }
            val q = (free.filter { i % 2 == 1 && it.typed != null }.ifEmpty { free }).randomOrNull(rnd) ?: return@mapIndexedNotNull null
            used += q.id
            val typed = q.typed
            if (i % 2 == 1 && typed != null) return@mapIndexedNotNull ExamQuestion(ExamSkill.GRAMMAR, typed.q, typed.full, key = q.id, unit = ui, grammar = typed)
            ExamQuestion(ExamSkill.GRAMMAR, q.q, q.o[0], q.o.shuffled(rnd), key = q.id, unit = ui)
        }
    }

    private fun word(course: Course, ui: Int, typed: Boolean, rnd: Random): ExamQuestion {
        val words = course.units[ui].words
        val w = words.random(rnd)
        if (typed) return ExamQuestion(ExamSkill.VOCABULARY, w.translation, w.text, accepted = accepted(course, w), key = w.id, unit = ui)
        val wrong = otherMeanings(w, words).shuffled(rnd).take(3)
        return ExamQuestion(ExamSkill.VOCABULARY, w.text, w.translation, (wrong + w.translation).shuffled(rnd), audio = w.text, key = w.id, unit = ui)
    }

    private fun sentence(course: Course, ui: Int, audioOn: Boolean, rnd: Random): ExamQuestion {
        val s = course.units[ui].sent.random(rnd)
        val wrong = course.units[ui].sent.map { it.translation }.filter { it != s.translation }.distinct().shuffled(rnd).take(2)
        return ExamQuestion(
            if (audioOn) ExamSkill.LISTENING else ExamSkill.READING, if (audioOn) "" else s.text, s.translation, (wrong + s.translation).shuffled(rnd),
            audio = s.text.takeIf { audioOn }, key = s.id, unit = ui,
        )
    }

    /**
     * Every course word that covers all Polish meanings in the question counts, so a correct synonym is never marked wrong.
     * Notes in brackets stay part of the meaning: they tell "make" from "do".
     */
    private fun accepted(course: Course, w: Word): List<String> {
        fun full(x: Word) = x.translation.lowercase().split(", ").toSet()
        return (listOf(w) + course.units.flatMap { it.words }.filter { full(it).containsAll(full(w)) }).flatMap { listOf(it.text) + it.alts }.distinct()
    }

    /** No typo tolerance; in written grammar another correct sentence counts. */
    fun isCorrect(q: ExamQuestion, given: String, lang: LanguageProfile, checker: SentenceChecker): Boolean =
        if (q.grammar != null) checker.check(given, q.grammar) is SentenceResult.Correct
        else if (q.typed) q.accepted.any { normAnswer(it, lang) == normAnswer(given, lang) } else given == q.answer

    fun score(results: List<Pair<ExamQuestion, Boolean>>): ExamScore =
        ExamScore(results.groupBy { it.first.skill }.mapValues { (_, r) -> SkillScore(r.count { it.second }, r.size) })

    /** Adds the attempt; the result is true when the test is passed for the first time. */
    fun record(st: AppState, key: String, score: ExamScore): Changed<Boolean> {
        val r = st.progress.exams[key] ?: ExamRecord()
        val next = ExamRecord(best = maxOf(r.best, score.percent), passed = r.passed || score.passed, tries = r.tries + 1)
        return Changed(st.withProgress { copy(exams = exams + (key to next)) }, score.passed && !r.passed)
    }

    fun passed(st: AppState, key: String): Boolean = st.progress.exams[key]?.passed == true
}

/**
 * True when [answer] is one letter away from a correct one and is not itself another word of the course:
 * "coffe" is a typo, but "want" for "went" or "love" for "live" is a different word.
 */
fun isTypo(answer: String, goods: List<String>, course: Course, lang: LanguageProfile): Boolean =
    goods.any { it.length > 3 && levenshtein(answer, it) == 1 } && !isCourseWord(answer, course, lang)

/** Whether [answer] (normalized) is a word taught in the course. */
fun isCourseWord(answer: String, course: Course, lang: LanguageProfile): Boolean =
    course.units.any { u -> u.words.any { w -> normAnswer(w.text, lang) == answer || w.alts.any { normAnswer(it, lang) == answer } } }
