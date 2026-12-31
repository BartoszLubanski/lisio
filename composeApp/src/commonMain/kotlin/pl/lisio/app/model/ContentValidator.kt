package pl.lisio.app.model

import pl.lisio.app.logic.ANY_ORDER
import pl.lisio.app.logic.Assessment
import pl.lisio.app.logic.FreeAnswer
import pl.lisio.app.logic.LanguageProfile
import pl.lisio.app.logic.LanguageProfiles
import pl.lisio.app.logic.OwnText
import pl.lisio.app.logic.SentenceChecker
import pl.lisio.app.logic.SentenceResult
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.logic.expandChoices

/**
 * Checks the content conventions the code relies on (wiki: 03, "Conventions the code relies on" and §4.4).
 * Every problem names the unit and the item, so a failing test points straight at the content to fix.
 */
object ContentValidator {
    val WORDS_PER_UNIT = setOf(10, 12) // even, so both vocabulary lessons get the same number
    const val MIN_PICTURED_WORDS = 4
    const val MIN_SENTENCES = 7
    private const val MAX_PARTS = 4 // 24 orders
    private const val MIN_READING_QUESTIONS = 4
    private const val TEST_QUESTIONS = 2
    private val GAP_RUN = Regex("_{3,}")

    private val ALLOWED_TAGS = setOf("b", "strong", "s", "br", "table", "tr", "td")
    private val TAG = Regex("""<\s*(/?)\s*([a-zA-Z]+)[^>]*>""")
    private val WORD_PUNCTUATION = Regex("""[.,!?;:"()]""")
    private val SENTENCE_FORBIDDEN = Regex("""[;:"()\[\]…]""")
    private val SPACE_BEFORE_PUNCTUATION = Regex(""" [.,!?]""")

    /** All problems in the course; an empty list means the content is valid. */
    fun validate(course: Course): List<String> = ContentIds.validate(course) + conventions(course)

    /**
     * Soft rules: the app degrades gracefully, but the content should be improved.
     * Fewer than [MIN_PICTURED_WORDS] words with a picture: the picture exercise falls back to a plain choice.
     */
    fun warnings(course: Course): List<String> = course.units.mapIndexedNotNull { ui, u ->
        val pictured = u.words.count { it.pictured }
        if (pictured < MIN_PICTURED_WORDS) {
            "unit ${ui + 1} (${u.title}): $pictured words with a picture, picture exercise needs $MIN_PICTURED_WORDS"
        } else {
            null
        }
    }

    private fun conventions(course: Course): List<String> {
        val p = mutableListOf<String>()
        val lang = LanguageProfiles.of(course.language)
        val checker = SentenceChecker(course)
        val judge = FreeAnswer(course)
        course.units.forEachIndexed { ui, u ->
            val at = "unit ${ui + 1} (${u.title})"

            if (u.cover !in ArtKeys.COVERS) p += "$at: unknown cover '${u.cover}' (see ArtKeys)"
            if ((u.sec == null) != (u.scene == null)) p += "$at: a section needs both a name and a scene"
            if (u.secId != null && u.sec == null) p += "$at: secId outside the first unit of a section"
            if (u.scene != null && u.scene !in ArtKeys.SCENES) p += "$at: unknown scene '${u.scene}' (see ArtKeys)"
            u.story.who.forEach { s ->
                if (s.avatar !in ArtKeys.AVATARS) {
                    p += "$at: speaker ${s.name} has unknown avatar '${s.avatar}' (see ArtKeys)"
                }
            }
            if (u.words.size !in WORDS_PER_UNIT) p += "$at: ${u.words.size} words, expected $WORDS_PER_UNIT"
            if (u.sent.size < MIN_SENTENCES) p += "$at: ${u.sent.size} sentences, expected at least $MIN_SENTENCES"

            u.words.forEach { w ->
                val what = "$at, word '${w.text}'"
                text(p, what, "text", w.text)
                text(p, what, "translation", w.translation)
                w.ex?.let {
                    text(p, what, "ex.text", it.text)
                    text(p, what, "ex.translation", it.translation)
                }
                if (WORD_PUNCTUATION.containsMatchIn(w.text)) p += "$what: punctuation in text"
                w.forms.forEach { text(p, what, "forms", it) }
            }
            (u.sent + u.more).forEach { s ->
                val what = "$at, sentence '${s.text}'"
                text(p, what, "text", s.text)
                text(p, what, "translation", s.translation)
                if (s.text.trimStart(*lang.openingMarks.toCharArray()).firstOrNull()?.isUpperCase() != true) {
                    p += "$what: does not start with a capital letter"
                }
                pairedMarks(p, what, s.text, lang)
                if (SENTENCE_FORBIDDEN.containsMatchIn(s.text)) p += "$what: punctuation other than . , ! ?"
                s.alts.forEach { a ->
                    if (a.split(ANY_ORDER).size > MAX_PARTS || '/' in a.replace(ANY_ORDER, "")) {
                        p += "$what: at most $MAX_PARTS parts in any order, written 'a / b', in '$a'"
                    }
                }
                s.alts.forEach { a ->
                    if (a.count { it == '(' } != a.count { it == ')' } || '|' in expandChoices(a).first()) {
                        p += "$what: broken choices in '$a'"
                    }
                }
                if (s.text.split(' ').count { it.any(Char::isLetterOrDigit) } < 2) p += "$what: fewer than 2 words"
            }

            u.gram.quiz.forEach { q ->
                options(p, "$at, grammar question '${q.q}'", q.o)
                gap(p, "$at, grammar question '${q.q}'", q.q)
            }
            u.gram.quiz.groupBy { it.q to it.o.firstOrNull() }.filterValues { it.size > 1 }.keys.forEach { (q, _) ->
                p +=
                    "$at, grammar question '$q': asked twice"
            }
            u.gram.quiz.forEach { q -> q.typed?.let { typed(p, "$at, typed grammar '${it.q}'", it, checker) } }
            u.gram.cards.forEachIndexed { i, c -> html(p, "$at, grammar card ${i + 1}", c.body) }
            html(p, "$at, common mistake", u.gram.mist.why)
            html(p, "$at, fun fact", u.gram.funFact)

            val speakers = u.story.who.map { it.id }.toSet()
            u.story.lines.forEachIndexed { i, l ->
                val what = "$at, story line ${i + 1}"
                if (l.who !in speakers) p += "$what: unknown speaker '${l.who}'"
                text(p, what, "text", l.text)
                text(p, what, "translation", l.translation)
                pairedMarks(p, what, l.text, lang)
            }
            u.story.q.forEach { q ->
                val what = "$at, story question '${q.q}'"
                options(p, what, q.o)
                if (q.at !in 1..u.story.lines.size) p += "$what: at = ${q.at} outside 1..${u.story.lines.size}"
            }
            u.read?.let { reading(p, "$at, reading", it, lang, judge) }
            u.write?.takeIf { it.check.isNotEmpty() }?.let { ownText(p, "$at, own text", it) }
            u.culture?.let { culture(p, "$at, culture corner", it) }
            u.test?.let { t ->
                if (t.skill != "read" || t.who.isNotEmpty()) p += "$at, topic test: only a text to read"
                if (t.q.size != TEST_QUESTIONS) p += "$at, topic test: ${t.q.size} questions, expected $TEST_QUESTIONS"
                t.lines.forEach { text(p, "$at, topic test", "text", it.text) }
                t.q.forEach { options(p, "$at, topic test, question '${it.q}'", it.o) }
            }
            // steps of a unit in its complete form come together (#290)
            val parts = listOf(
                u.read != null,
                u.write?.check?.isNotEmpty() == true,
                u.culture != null,
                u.test != null,
                UnitSteps.hasPractice(u.gram),
            )
            if (parts.toSet().size > 1) {
                p +=
                    "$at: complete units need a text, a writing task with a list, a culture corner, a test and questions for the grammar practice"
            }
        }
        course.pairs.forEach { g -> html(p, "pronunciation group '${g.sound}'", g.tip) }
        if (course.sectionIds.toSet().size != course.sectionIds.size) {
            p += "two sections with the same number in saved results: ${course.sectionIds}"
        }
        if (course.tasks.size > course.sections.size) p += "more situations than sections"
        course.tasks.forEach { t ->
            val at = "situation ${t.id}"
            if (t.avatar !in ArtKeys.AVATARS) p += "$at: unknown avatar '${t.avatar}'"
            if (t.turns.size < 3) p += "$at: fewer than 3 turns"
            text(p, at, "scene", t.scene)
            text(p, at, "end", t.end)
            t.turns.forEachIndexed { i, turn ->
                val what = "$at, turn ${i + 1}"
                listOf("line" to turn.line, "goal" to turn.goal, "model" to turn.model, "hint" to turn.hint).forEach { (f, v) ->
                    text(p, what, f, v)
                }
                if (judge.assess(turn, turn.model) != Assessment.Good) p += "$what: the model answer is not accepted"
                turn.ok.forEach { o ->
                    if (o.count { it == '(' } != o.count { it == ')' } || '|' in expandChoices(o).first()) {
                        p += "$what: broken choices in '$o'"
                    }
                }
                if (turn.key.isEmpty() || turn.key.any { it.isEmpty() }) p += "$what: no key words"
                if (!judge.isUnderstood(turn, turn.model)) p += "$what: the model answer misses its key words"
            }
        }
        course.exam?.let { pool ->
            val ids = pool.tasks.map { it.id } + pool.tasks.flatMap { t -> t.q.map { it.id } }
            if (ids.any { it.isBlank() } || ids.toSet().size != ids.size) p += "exam: missing or repeated IDs"
            pool.tasks.forEach { t ->
                val at = "exam task ${t.id}"
                if (t.skill !in setOf("listen", "read")) p += "$at: unknown skill '${t.skill}'"
                t.who.forEach { if (it.avatar !in ArtKeys.AVATARS) p += "$at: unknown avatar '${it.avatar}'" }
                val speakers = t.who.map { it.id }.toSet()
                t.lines.forEach {
                    if (t.skill == "listen" && it.who !in speakers) p += "$at: unknown speaker '${it.who}'"
                    text(p, at, "text", it.text)
                }
                t.q.forEach { options(p, "$at, question '${it.q}'", it.o) }
            }
        }
        return p
    }

    private fun reading(p: MutableList<String>, at: String, r: Reading, lang: LanguageProfile, judge: FreeAnswer) {
        listOf("title" to r.title, "intro" to r.intro).forEach { (f, v) -> text(p, at, f, v) }
        r.lines.forEachIndexed { i, l ->
            val what = "$at, sentence ${i + 1}"
            text(p, what, "text", l.text)
            text(p, what, "translation", l.translation)
            pairedMarks(p, what, l.text, lang)
        }
        val all = r.lines.joinToString(" ") { it.text }
        r.words.forEach { w ->
            text(p, "$at, new word '${w.text}'", "translation", w.translation)
            if (w.text !in all) p += "$at: new word '${w.text}' is not in the text"
        }
        if (r.q.size < MIN_READING_QUESTIONS) p += "$at: ${r.q.size} questions, expected at least $MIN_READING_QUESTIONS"
        r.q.forEach { q ->
            val what = "$at, question '${q.q}'"
            if (q.at !in 0..r.lines.size) p += "$what: at = ${q.at} outside 0..${r.lines.size}"
            when (q.kind) {
                ReadQuestion.PICK -> options(p, what, q.o)
                ReadQuestion.TRUE_FALSE -> if (q.o != listOf("yes") && q.o != listOf("no")) p += "$what: o must be yes or no"
                ReadQuestion.FIND -> if (q.at == 0) p += "$what: no sentence to find"
                ReadQuestion.WRITE -> {
                    if (judge.assess(q.turn, q.o[0]) != Assessment.Good) p += "$what: the model answer is not accepted"
                    if (q.key.isEmpty() || !judge.isUnderstood(q.turn, q.o[0])) p += "$what: the model answer misses its key words"
                }
                else -> p += "$what: unknown kind '${q.kind}'"
            }
        }
    }

    /** Words with single spaces, "^" only at the start and "$" only at the end: other marks would mean nothing (#308). */
    private val PHRASE = Regex("""\^?[\p{L}\p{N}'-]+( [\p{L}\p{N}'-]+)*\$?""")

    /** The model text has to pass the list the learner checks their own text against. */
    private fun ownText(p: MutableList<String>, at: String, w: WriteTask) {
        if (w.min <= 0 || OwnText.wordCount(w.ex) < w.min) {
            p +=
                "$at: the model text has ${OwnText.wordCount(w.ex)} words, the learner has to write ${w.min}"
        }
        if (w.ask.isEmpty()) p += "$at: no questions that help to start"
        w.check.forEach { c ->
            text(p, at, "check", c.t)
            (c.find + c.bad).forEach { if (OwnText.wordCount(it) == 0) p += "$at: empty phrase in '${c.t}'" }
            c.bad.filterNot(PHRASE::matches).forEach { p += "$at: '$it' is no phrase to look for" }
            val r = OwnText.check(w.ex, c)
            if (r is OwnText.Result.Missing || r is OwnText.Result.Mistake) p += "$at: the model text fails '${c.t}': $r"
        }
    }

    private fun culture(p: MutableList<String>, at: String, c: Culture) {
        if (c.kind !in Culture.KINDS) p += "$at: unknown kind '${c.kind}'"
        listOf("title" to c.title, "by" to c.by, "body" to c.body).forEach { (f, v) -> if (v.isBlank()) p += "$at: empty $f" }
        html(p, at, c.body)
        if (c.src.map { it.substringAfter("://").substringBefore('/') }.toSet().size < 2) p += "$at: facts need two different sources"
    }

    /** Plain text: not blank, no HTML, no double spaces, no space before punctuation. */
    private fun text(p: MutableList<String>, what: String, field: String, value: String) {
        when {
            value.isBlank() -> p += "$what: empty $field"
            '<' in value -> p += "$what: HTML in $field"
            "  " in value -> p += "$what: double space in $field"
            SPACE_BEFORE_PUNCTUATION.containsMatchIn(value) -> p += "$what: space before punctuation in $field"
        }
    }

    /** Languages with opening marks (Spanish ¿ ¡): every question or exclamation needs its opening mark. */
    private fun pairedMarks(p: MutableList<String>, what: String, text: String, lang: LanguageProfile) {
        lang.pairedMarks.forEach { (closing, opening) ->
            if (text.count { it == closing } != text.count { it == opening }) p += "$what: '$closing' without a matching '$opening'"
        }
    }

    /** o[0] is the correct answer: at least 2 options, no duplicates, o[0] not empty. */
    private fun options(p: MutableList<String>, what: String, o: List<String>) {
        if (o.size < 2) p += "$what: fewer than 2 options"
        if (o.firstOrNull().isNullOrBlank()) p += "$what: empty correct answer o[0]"
        if (o.map { it.trim().lowercase() }.toSet().size != o.size) p += "$what: duplicate options"
    }

    /** A question with a gap has exactly one (the UI fills it with the chosen option). */
    private fun gap(p: MutableList<String>, what: String, q: String) {
        if (GAP_RUN.findAll(q).count() > 1) p += "$what: more than one gap"
    }

    /** The answer must be accepted, the prompt itself must not, and only a gap question has a gap. */
    private fun typed(p: MutableList<String>, what: String, g: TypedGrammar, checker: SentenceChecker) {
        if (g.kind !in TypedGrammar.KINDS) p += "$what: unknown kind '${g.kind}'"
        if (GAP_RUN.findAll(g.q).count() != (if (g.kind == TypedGrammar.GAP) 1 else 0)) p += "$what: wrong number of gaps for '${g.kind}'"
        if (g.a.isBlank() || (g.kind == "fix" && g.translation.isBlank())) p += "$what: empty answer or meaning"
        (listOf(g.a) + g.alts).forEach { if (checker.check(it, g) !is SentenceResult.Correct) p += "$what: '$it' is not accepted" }
        val prompt = Sentence(g.a, g.translation, alts = g.alts)
        if (g.kind != TypedGrammar.GAP && checker.check(g.q, prompt).let { it is SentenceResult.Correct || it is SentenceResult.Almost }) {
            p +=
                "$what: the prompt itself passes as the answer"
        }
    }

    /** Rich text: only tags supported by parseRich, with <b> and <s> closed. */
    private fun html(p: MutableList<String>, what: String, value: String) {
        val open = mutableMapOf<String, Int>()
        TAG.findAll(value).forEach { m ->
            val name = m.groupValues[2].lowercase()
            if (name !in ALLOWED_TAGS) p += "$what: unsupported tag <$name>"
            open[name] = (open[name] ?: 0) + if (m.groupValues[1] == "/") -1 else 1
        }
        listOf("b", "s", "strong").forEach { t -> if ((open[t] ?: 0) != 0) p += "$what: unclosed <$t>" }
    }
}
