package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.data.AppState
import pl.lisio.app.data.MigrationV2Map
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Exam
import pl.lisio.app.logic.ExerciseFactory
import pl.lisio.app.logic.LanguageProfiles
import pl.lisio.app.logic.OwnText
import pl.lisio.app.logic.SentenceChecker
import pl.lisio.app.logic.SentenceResult
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.SpeedRound
import pl.lisio.app.logic.WordInfo
import pl.lisio.app.logic.expandChoices
import pl.lisio.app.model.ContentValidator
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.ReadQuestion
import pl.lisio.app.model.TypedGrammar
import pl.lisio.app.model.WriteCheck
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Runs the real A1 content through the lesson generator: every lesson of every unit is generated and choice
 * exercises contain the correct answer. A JVM test because it reads the file from disk (Compose resources are not available in tests).
 */
class CourseContentTest {
    /** Every content file in the catalog (all courses and levels). */
    private val courses: List<Course> by lazy {
        CourseCatalog.all.flatMap { it.levels }.map { lf ->
            json.decodeFromString(Course.serializer(), file("src/commonMain/composeResources/${lf.file}").readText())
        }
    }
    private fun file(path: String) = listOf(path, "composeApp/$path").map(::File).first { it.exists() }
    private val english: Course by lazy { courses.first { it.language == "en" && it.level == "A1" } }
    private val Course.name get() = "$language-$level"

    private companion object {
        val json = Json { ignoreUnknownKeys = true }

        /** People and pets in the texts: a name at the start of a sentence looks like any other word there. */
        val PEOPLE = setOf("adam", "eva", "kate", "pablo", "paul")
    }

    /** All content conventions and stable IDs (ContentValidator, wiki 03 §4.4). */
    @Test fun contentFollowsConventions() {
        courses.forEach { course ->
            ContentValidator.warnings(course).forEach { println("content warning (${course.name}): $it") }
            val problems = ContentValidator.validate(course)
            assertTrue(problems.isEmpty(), "${course.name}:" + System.lineSeparator() + problems.joinToString(System.lineSeparator()))
        }
    }

    /**
     * Levels of one course share the memory (#222): only a word taught twice may have the same ID, never a unit, a sentence or a question.
     */
    @Test fun levelsDoNotShareIds() = courses.groupBy { it.id }.values.forEach { levels ->
        val ids = levels.flatMap { c ->
            c.units.flatMap { u ->
                listOf(u.id) + (u.sent + u.more).map { it.id } + u.gram.quiz.map { it.id } + u.story.q.map { it.id }
            } + c.tasks.map { it.id }
        }
        assertEquals(emptySet(), ids.groupBy { it }.filter { it.value.size > 1 }.keys)
        val words = levels.map { c -> c.units.flatMap { it.words }.associate { it.id to it.text } }
        words.flatMap { it.keys }.toSet().forEach { id ->
            assertEquals(1, words.mapNotNull { it[id] }.toSet().size, "two different words with the ID $id")
        }
    }

    /** Speed round (#90): four different meanings, one of them right, and no other word that means the same. */
    @Test fun speedRoundQuestionsHaveOneRightAnswer() {
        fun parts(translation: String) = translation.lowercase().split(',').map { it.substringBefore('(').trim() }.toSet()
        courses.forEach { course ->
            course.units.flatMap { it.words }.forEach { w ->
                val q = SpeedRound.question(course, w.id, Random(7))
                assertEquals(4, q.options.toSet().size, "${course.name} ${w.text}: ${q.options}")
                assertEquals(w.translation, q.options[q.right])
                assertEquals(
                    1,
                    q.options.count { parts(it).intersect(parts(w.translation)).isNotEmpty() },
                    "${course.name} ${w.text}: ${q.options}",
                )
            }
        }
    }

    /** Migration 1→2 must not point at IDs that no longer exist (content may be reordered, never re-ID'd). */
    @Test fun migrationMapPointsAtExistingIds() {
        val ids = english.units
            .flatMap { u -> listOf(u.id) + u.words.map { it.id } + u.sent.map { it.id } + u.gram.quiz.map { it.id } }
            .toSet()
        val mapped = MigrationV2Map.A1.flatMap { listOf(it.unit) + it.words + it.sentences + it.grammar }
        assertTrue(mapped.isNotEmpty())
        val missing = mapped.filter { it !in ids }
        assertTrue(missing.isEmpty(), "IDs missing from en-a1.json: $missing")
    }

    /** Extra sentences are linked to words taught by then, and every link points at a real form in the sentence. */
    @Test
    fun extraSentencesUseTaughtWords() = courses.forEach { course ->
        val taught = courses
            .takeWhile { it !== course }
            .filter { it.id == course.id }
            .flatMap { c -> c.units.flatMap { u -> u.words.map { it.id } } }
            .toMutableSet() // the levels below
        val lessons = course.units.flatMap { u -> u.sent.map { it.text } + u.story.lines.map { it.text } }.toSet()
        course.units.forEach { u ->
            taught += u.words.map { it.id }
            u.more.forEach { s ->
                assertTrue(s.words.isNotEmpty(), s.text)
                assertTrue(s.text !in lessons, "already in a lesson: ${s.text}")
                s.words.forEach { (id, form) ->
                    assertTrue(id in taught, "$id in ${s.text}")
                    assertNotNull(WordInfo.findWord(s.text, form), "$form in ${s.text}")
                }
            }
        }
    }

    /** Every listed translation is accepted, adds something, and never equals another sentence with a different meaning. */
    @Test fun writtenTranslationsAreAccepted() = courses.forEach { course ->
        val checker = SentenceChecker(course)
        val all = course.units.flatMap { it.sent }
        all.forEach { s ->
            assertEquals(SentenceResult.Correct(true), checker.check(s.text, s), s.text)
            s.alts.flatMap(::expandChoices).forEach { assertTrue(checker.check(it, s) is SentenceResult.Correct, "$it for ${s.text}") }
            all.filter { it.translation != s.translation && checker.check(it.text, s) is SentenceResult.Correct }.forEach {
                println("same translation (${course.name}): ${s.translation} | ${it.translation}: ${it.text}")
            }
        }
    }

    /** Polish shows the meaning in endings (#232): the wrong form is never accepted, and the other gender of the speaker always is. */
    @Test fun polishFormsAreToldApart() {
        val polish = courses.first { it.id == "pl-en" }
        val checker = SentenceChecker(polish)
        fun check(model: String, answer: String) = checker.check(
            answer,
            polish.units.flatMap { it.sent + it.more }.first { it.text == model },
        )
        listOf(
            "Jestem zmęczony." to "Jestem zmęczona.",
            "Nie jestem chory." to "Nie jestem chora.",
            "Skąd jesteś?" to "Skąd pani jest?",
            "Czy jesteś w domu?" to "Jesteś w domu?",
            "On jest w pracy." to "Jest w pracy.",
            "To jest nowy telefon." to "To nowy telefon.",
            "Miło mi." to "Miło mi panią poznać.",
        ).forEach { (model, answer) -> assertTrue(check(model, answer) is SentenceResult.Correct, "$model ← $answer") }
        listOf(
            "Ona jest głodna." to "Ona jest głodny.", "Ona jest głodna." to "On jest głodny.", "On jest w pracy." to "Ona jest w pracy.",
            "On jest w pracy." to "On jest w praca.",
            "Jestem z Polski." to "Jestem z Polska.", "Jestem z Polski." to "Jesteś z Polski.",
            "Dziecko jest głodne." to "Dziecko jest głodny.", "To jest nowy telefon." to "To jest nowa telefon.",
            "Kto to jest?" to "Co to jest?", "To jest pani Nowak." to "To jest pan Nowak.",
            "Czy pani jest zajęta?" to "Czy pani jest zajęty?", "Tak, proszę." to "Tak, prosię.",
        ).forEach { (model, answer) ->
            check(model, answer).let {
                assertTrue(it !is SentenceResult.Correct && it !is SentenceResult.Almost, "$model ← $answer: $it")
            }
        }
    }

    @Test fun everyLessonGeneratesValidSteps() {
        for (course in courses) {
            for (seed in 0 until 5) {
                for (ui in course.units.indices) {
                    for (l in 0 until 6) {
                        val steps = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(seed)).lesson(ui, l)
                        assertTrue(steps.isNotEmpty(), "${course.name} unit $ui, lesson $l: no steps")
                        steps.forEach { ex ->
                            val ok = when (ex) {
                                is Ex.Pick -> ex.w in ex.opts && ex.opts.size >= 2
                                is Ex.Mc -> ex.w in ex.opts && ex.opts.size >= 2
                                is Ex.Mcs -> ex.s in ex.opts
                                is Ex.Fill -> ex.opts.any { it.equals(ex.ans, ignoreCase = true) } &&
                                    ex.opts.distinctBy { it.lowercase() }.size == ex.opts.size
                                is Ex.Build -> ex.toks.all { t -> ex.tiles.count { it == t } >= ex.toks.count { it == t } }
                                is Ex.Gq -> ex.ans in ex.opts
                                is Ex.Sq -> ex.ans in ex.opts
                                else -> true
                            }
                            assertTrue(ok, "${course.name} unit $ui, lesson $l: invalid exercise $ex")
                        }
                    }
                }
            }
        }
    }

    /** The two vocabulary lessons together must introduce every word of the unit. */
    @Test fun vocabularyLessonsCoverEveryWord() {
        for (course in courses) {
            for (ui in course.units.indices) {
                val f = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(3))
                val shown = (f.lesson(ui, 1) + f.lesson(ui, 2))
                    .flatMap { ex ->
                        when (ex) {
                            is Ex.Pick -> listOf(ex.w)
                            is Ex.Mc -> listOf(ex.w)
                            is Ex.Type -> listOf(ex.w)
                            is Ex.Match -> ex.pairs
                            else -> emptyList()
                        }
                    }.map { it.id }
                    .toSet()
                val missing = course.units[ui].words.filter { it.id !in shown }.map { it.text }
                assertTrue(missing.isEmpty(), "${course.name} unit $ui never shows $missing")
            }
        }
    }

    /** A text to read is made of words met before. The few new ones are explained under it, names of people and places aside (#290). */
    @Test fun textsUseKnownWords() {
        val word = Regex("[a-z]+(?:'[a-z]+)?")
        fun words(s: String) = word.findAll(s.lowercase()).map { it.value }.toList()

        /** The word and what it can be a regular form of; who knows "makes" can read "making". */
        fun forms(w: String) = (
            setOf(w) + listOf(
                "s" to "", "es" to "", "ies" to "y", "ed" to "", "ed" to "e", "ied" to "y", "ing" to "", "ing" to "e", "'s" to "",
                "'ll" to "", "n't" to "", "'m" to "", "'re" to "",
            ).filter { (end, _) -> w.endsWith(end) }
                .map { (end, base) -> w.removeSuffix(end) + base }
            ).flatMap { listOf(it, it + "s") }
        val met = PEOPLE.toMutableSet()
        var texts = 0
        for (course in courses.filter { it.language == "en" && it.id == english.id }.sortedBy { it.level }) {
            for (u in course.units) {
                u.words.forEach { w -> met += words(w.text) + w.alts.flatMap(::words) }
                (u.sent + u.more).forEach { met += words(it.text) }
                u.story.lines.forEach { met += words(it.text) }
                u.gram.cards.forEach { c -> c.ex.forEach { met += words(it.text) } }
                u.gram.quiz.forEach { met += words(it.typed?.full.orEmpty()) }
                val r = u.read ?: continue
                texts++
                val explained = r.words.flatMap { words(it.text) }
                fun check(what: String, text: String) {
                    val names = Regex("""(?<=[\p{L},] )\p{Lu}[a-z]+""").findAll(text).map { it.value.lowercase() }.toSet()
                    val left = words(text).filter { w -> forms(w).none { it in met || it in explained || it in names } }.distinct()
                    assertTrue(left.isEmpty(), "${course.name}, ${u.title}, $what: $left never met before")
                }
                val questions = if (r.foreignQuestions) {
                    r.q.joinToString(" ") { q ->
                        (
                            listOf(q.q) + q.o.takeIf { q.kind != ReadQuestion.TRUE_FALSE }.orEmpty()
                            ).joinToString(
                            " ",
                        )
                    }
                } else {
                    ""
                }
                check("text", r.lines.joinToString(" ") { it.text } + " " + questions)
                check("model text", u.write!!.ex)
                check("topic test", u.test!!.lines.joinToString(" ") { it.text })
            }
        }
        assertTrue(texts >= 3, "only $texts texts checked")
    }

    /**
     * A word met in one topic only is soon forgotten: every English word comes back in three later units, near the end of A2 in one (#315).
     */
    @Test fun wordsComeBackInLaterUnits() {
        val units = courses.filter { it.language == "en" && it.id == english.id }.sortedBy { it.level }.flatMap { it.units }
        val texts = units.map { u ->
            val lines =
                (u.sent + u.more).map { it.text } + u.story.lines.map { it.text } + u.read?.lines.orEmpty().map { it.text } +
                    u.test?.lines.orEmpty().map { it.text }
            lines.joinToString("\n").lowercase()
        }

        /** The forms written in the content, plus the regular ones: "tyres", "searched". */
        fun regular(w: String) = listOf(w, w + "s", w + "ing", w + w.last() + "ing", w + w.last() + "ed") + when {
            w.endsWith("e") -> listOf(w + "d", w.dropLast(1) + "ing")
            w.endsWith("y") -> listOf(w.dropLast(1) + "ies", w.dropLast(1) + "ied", w + "ed")
            else -> listOf(w + "es", w + "ed")
        }
        val forms = units.flatMap { it.more }.flatMap { it.words.entries }.groupBy({ it.key }, { it.value })
        val seen = mutableSetOf<String>()
        val rare = units.flatMapIndexed { i, u ->
            val needed = if (i < units.size - 8) {
                3
            } else if (i < units.lastIndex) {
                1
            } else {
                0
            }
            u.words.filter { seen.add(it.id) }.mapNotNull { w ->
                val any = (forms[w.id].orEmpty() + (w.alts + w.text).flatMap { regular(it.removePrefix("the ")) })
                    .map { it.lowercase() }
                    .distinct()
                    .joinToString("|") { Regex.escape(it) }
                val word = Regex("(?<![\\p{L}'])(?:$any)(?!\\p{L}|'t)")
                val back = texts.drop(i + 1).count { word.containsMatchIn(it) }
                "${w.text} (${u.title}): $back".takeIf { back < needed }
            }
        }
        assertTrue(rare.isEmpty(), "words that do not come back often enough: $rare")
    }

    /** The texts to read grow from section to section, like the scale in wiki 03 §5: longer texts, and longer sentences at A2 (#299). */
    @Test fun textsGrowWithTheLevel() {
        val words = mapOf(
            "A1" to listOf(30..60, 40..70, 55..85, 65..95, 75..105, 85..115),
            "A2" to listOf(90..125, 105..140, 120..155, 135..170, 150..190, 170..220, 180..230, 210..260),
        )
        val longestSentence = mapOf("A1" to 15, "A2" to 22)
        courses.filter { it.language == "en" }.forEach { course ->
            var section = -1
            course.units.forEach { u ->
                if (u.sec != null) section++
                val r = u.read ?: return@forEach
                val at = "${course.name}, section ${section + 1}, ${u.title}"
                val count = r.lines.sumOf { OwnText.wordCount(it.text) }
                val range = words.getValue(course.level)[section]
                assertTrue(count in range, "$at: the text has $count words, expected $range")
                r.lines.forEach { l ->
                    assertTrue(OwnText.wordCount(l.text) <= longestSentence.getValue(course.level), "$at: too long: ${l.text}")
                }
            }
        }
    }

    /**
     * What a list calls a mistake is wrong in every sentence, so no correct sentence of the courses or of the file
     * with tricky ones has it (#308).
     */
    @Test fun nothingCorrectIsCalledAMistake() {
        val units = courses.filter { it.language == "en" }.flatMap { it.units }
        val correct = units.flatMap { u ->
            (u.sent + u.more).map { it.text } + u.story.lines.map { it.text } + u.gram.cards.flatMap { c -> c.ex.map { it.text } } +
                u.read?.lines.orEmpty().map { it.text } + listOfNotNull(u.write?.ex) + u.test?.lines.orEmpty().map { it.text }
        } + file("src/androidHostTest/resources/correct-english.txt").readLines()
        val texts = correct.map { it.lowercase() }.distinct()
        val phrases = units.flatMap { u -> u.write?.check.orEmpty().flatMap { c -> c.bad.map { u.title to it } } }
        val alarms = phrases.flatMap { (title, phrase) ->
            val words = phrase.trim('^', '$').lowercase()
            texts.filter { words in it && OwnText.check(it, WriteCheck("", bad = listOf(phrase))) is OwnText.Result.Mistake }.map {
                "$title: '$phrase' in '$it'"
            }
        }
        assertTrue(phrases.size > 2000 && texts.size > 4000, "${phrases.size} phrases, ${texts.size} texts")
        assertTrue(alarms.isEmpty(), alarms.joinToString(System.lineSeparator()))
    }

    /**
     * Every unit has grammar to write; where the prompt repeats the question, both have the same answer and the wrong options stay wrong.
     */
    @Test fun typedGrammarMatchesItsQuestion() = courses.forEach { course ->
        val checker = SentenceChecker(course)
        fun bare(s: String) = s.replace(Regex(""" ?\([^)]*\)"""), "").lowercase()
        course.units.forEach { u ->
            assertTrue(u.gram.quiz.count { it.typed != null } >= 3, "${course.name}, ${u.title}: too little grammar to write")
            u.gram.quiz.forEach { q ->
                val t = q.typed
                if (t != null && t.kind == "gap" && bare(t.q) == bare(q.q)) {
                    assertEquals(q.o[0], t.a, q.q)
                    q.o.drop(1).forEach { assertTrue(checker.check(it, t) !is SentenceResult.Correct, "$it accepted in ${t.q}") }
                }
                // a wrong option put into the sentence is not accepted as its correction
                if (t != null && t.kind != "gap" && "___" in q.q) {
                    q.o
                        .drop(1)
                        .map { bare(q.q).replace("___", it) }
                        .forEach { assertTrue(checker.check(it, t) !is SentenceResult.Correct, "$it accepted for ${t.q}") }
                }
            }
        }
    }

    /** Every section test and many final exams can be built from the real content; the exam tasks have questions with one answer. */
    @Test fun topicTestsWorkOnRealContent() {
        var tests = 0
        for (course in courses) {
            for ((ui, u) in course.units.withIndex()) {
                if (u.test == null) continue
                tests++
                val checker = SentenceChecker(course)
                repeat(40) { seed ->
                    val qs = Exam.topic(course, ui, audioOn = true, Random(seed))
                    assertEquals(12, qs.size, "${course.name}, ${u.title}")
                    assertEquals(
                        qs.size,
                        qs.map { it.key ?: it.prompt }.distinct().size,
                        "${course.name}, ${u.title}: a question comes twice",
                    )
                    qs.forEach { q ->
                        assertTrue(
                            Exam.isCorrect(q, q.grammar?.a ?: q.answer, LanguageProfiles.of(course.language), checker),
                            "${course.name}, ${u.title}: '${q.answer}' is not accepted",
                        )
                        if (!q.typed) {
                            assertTrue(
                                q.answer in q.options && q.options.distinct().size == q.options.size && q.options.size >= 2,
                                "bad options: $q",
                            )
                        }
                        val grammar = q.grammar
                        if (grammar?.kind == TypedGrammar.GAP) {
                            assertTrue(grammar.a !in q.prompt.split(' ', '.', '?', ','), "'${q.prompt}' gives the answer away")
                        }
                    }
                }
            }
        }
        assertTrue(tests >= 3, "only $tests topic tests")
    }

    @Test fun examsWorkOnRealContent() {
        assertTrue(english.exam != null && english.sections.size == 6)
        for (course in courses) {
            for (seed in 0 until 50) {
                val tests = course.sections.indices.map { Exam.section(course, it, audioOn = true, Random(seed)) } + listOfNotNull(
                    course.exam?.let { Exam.final(course, Random(seed)) },
                )
                tests.flatten().forEach { q ->
                    assertTrue(
                        q.typed || (q.answer in q.options && q.options.size >= 2 && q.options.distinct().size == q.options.size),
                        "${course.name}: bad question $q",
                    )
                }
            }
        }
        for (course in courses.filter { it.exam != null }) {
            val pool = course.exam!!.tasks
            assertEquals(course.sections.size, pool.count { it.skill == Exam.LISTEN }, "${course.name}: one text to hear for each section")
            assertEquals(course.sections.size, pool.count { it.skill == Exam.READ }, "${course.name}: one text to read for each section")
            assertEquals(course.sections.size, course.tasks.size, "${course.name}: one situation for each section")
        }
        assertTrue(courses.first { it.language == "es" }.exam != null)
    }

    /**
     * A phone may have only a voice from Latin America, where "casa" and "caza" sound the same: nobody can tell such words apart by ear.
     */
    @Test fun spanishPairsSoundDifferentInEveryCountry() {
        fun sound(w: String) = w
            .lowercase()
            .replace(Regex("c(?=[eiéí])"), "s")
            .replace('z', 's')
            .replace("ll", "y")
            .replace('v', 'b')
            .replace(Regex("(?<!c)h"), "")
        val pairs = courses.first { it.language == "es" }.pairs.flatMap { it.pairs }
        assertTrue(pairs.size >= 12, "one practice asks 12 questions")
        pairs.forEach { assertTrue(sound(it.a) != sound(it.b), "${it.a} / ${it.b}") }
    }

    /**
     * Saved results name a section by its number. "Wśród ludzi" (#276) was added before "W świecie", which
     * keeps the number 3 it always had.
     */
    @Test fun sectionsKeepTheirNumbersInSavedResults() {
        fun keys(c: Course) = c.sections.withIndex().associate { (i, units) ->
            c.units[units.first].sec!!.substringAfter("· ") to Exam.key(c, i)
        }
        val spanish = keys(courses.first { it.language == "es" })
        assertEquals("A1#3", spanish["W świecie"])
        assertEquals("A1#4", spanish["Wśród ludzi"])
        assertEquals("A1#5", spanish["Opowieści"])
        assertEquals(english.sections.indices.map { "A1#$it" }, keys(english).values.toList())
    }

    @Test fun placementQuestionsExistForEveryUnit() {
        for (course in courses) {
            val f = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(1))
            course.units.indices.forEach { ui ->
                assertTrue(f.placementQuestion(ui, 0) is Ex.Mc || f.placementQuestion(ui, 0) is Ex.Pick)
                assertTrue(f.placementQuestion(ui, 1) is Ex.Gq)
            }
        }
    }

    @Test fun sessionsWorkOnFreshState() {
        for (course in courses) {
            val f = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(2))
            val kinds = listOf(SessionKind.LISTEN, SessionKind.SPEAK, SessionKind.GRAMMAR) + if (course.pairs.isNotEmpty()) {
                listOf(SessionKind.PAIRS)
            } else {
                emptyList()
            }
            kinds.forEach { k -> assertTrue(f.session(k).isNotEmpty(), "${course.name}: session $k is empty") }
        }
    }
}
