package pl.lisio.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Code of a course: the target language, and for courses not explained in Polish also the language they are explained in:
 * `en`, `es`, `pl-en` (ADR-0015). Content IDs and file names start with it, and so do the keys of the progress.
 */
fun courseId(language: String, from: String): String = if (from == "pl") language else "$language-$from"

/** Content IDs (`id` fields) are stable: never changed or reused. See ADR-0004 and [ContentIds]. */
@Serializable
data class Course(
    val level: String,
    val units: List<CourseUnit>,
    val pairs: List<PairGroup> = emptyList(),
    /** Target language code (ADR-0012). */
    val language: String = "en",
    /** Language of the explanations and translations (ADR-0015). */
    val from: String = "pl",
    /** Unseen texts for the final exam of the level; null = the level has no exam. */
    val exam: ExamPool? = null,
    /** Real-life situations, one per section, in the order of [sections] (#121). */
    val tasks: List<Situation> = emptyList(),
) {
    /** Code of the course, see [courseId]. */
    val id: String get() = courseId(language, from)

    /** Unit ranges of the sections, in path order: a section starts at a unit with [CourseUnit.sec]. */
    val sections: List<IntRange> by lazy {
        val starts = units.indices.filter { it == 0 || units[it].sec != null }
        starts.mapIndexed { i, s -> s until (starts.getOrNull(i + 1) ?: units.size) }
    }

    /** Numbers of the [sections] in saved test results, see [CourseUnit.secId]. */
    val sectionIds: List<Int> by lazy { sections.mapIndexed { i, s -> units[s.first].secId ?: i } }
}

/** A guided conversation: the other person follows a script, the learner writes or says their own lines. [name] speaks, [end] closes. */
@Serializable
data class Situation(
    val id: String,
    val title: String,
    val scene: String,
    val name: String,
    val avatar: String,
    val pitch: Float = 1f,
    val turns: List<Turn>,
    val end: String,
)

/**
 * The partner says [line], the learner does what [goal] asks. [ok] lists accepted answers ("(a|b)" = choices, "*" = the learner's own
 * one to three words, e.g. a name). [key] = what an understandable answer contains: one phrase of every group.
 */
@Serializable
data class Turn(val line: String, val goal: String, val model: String, val hint: String, val ok: List<String>, val key: List<List<String>>)

/** Listening and reading tasks the final exam draws from. They never appear in lessons. */
@Serializable
data class ExamPool(val tasks: List<ExamTask>)

/** [skill] is "listen" (dialogue read aloud, [who] speaks) or "read" (paragraphs, [who] is empty). */
@Serializable
data class ExamTask(
    val id: String,
    val skill: String,
    val title: String,
    val who: List<Speaker> = emptyList(),
    val lines: List<ExamLine>,
    val q: List<Quiz>,
)

@Serializable
data class ExamLine(val who: String = "", val text: String)

@Serializable
data class CourseUnit(
    val id: String = "",
    val sec: String? = null,
    /** Scene of the section that starts here, a key from [ArtKeys.SCENES]; set together with [sec]. */
    val scene: String? = null,
    /**
     * Number of the section in saved test results, when it is not its place in the course: a section added before others
     * must not take over their results.
     */
    val secId: Int? = null,
    val title: String,
    val desc: String,
    /** Picture of the topic, a key from [ArtKeys.COVERS]. */
    val cover: String,
    val words: List<Word>,
    val sent: List<Sentence>,
    /** Extra sentences built from taught words; reviews ask for a word inside them (#117). */
    val more: List<Sentence> = emptyList(),
    val gram: Grammar,
    val story: Story,
    val cando: List<String> = emptyList(),
    val role: Role? = null,
    val write: WriteTask? = null,
    /** A longer text with questions (#290). This and the next two are missing in units that do not have their complete form yet. */
    val read: Reading? = null,
    /** Something to watch, read or listen to that fits the topic; shown after the text. */
    val culture: Culture? = null,
    /** A short text for the test of the topic. It never appears in lessons; null = the topic has no test. */
    val test: ExamTask? = null,
)

/**
 * A text to read. [intro] says in the learner's language who writes or what it is; [words] = the few words nobody has met yet.
 * [foreignQuestions] = the questions are in the language of the course: from A2 on, at A1 they are in the learner's language.
 */
@Serializable
data class Reading(
    val id: String,
    val title: String,
    val intro: String,
    val lines: List<ReadLine>,
    val words: List<NewWord> = emptyList(),
    val q: List<ReadQuestion>,
    val foreignQuestions: Boolean = false,
)

/** One sentence of the text; [p] = it starts a new paragraph. */
@Serializable
data class ReadLine(val text: String, val translation: String, val p: Boolean = false)

@Serializable
data class NewWord(val text: String, val translation: String)

/**
 * A question about a text. [kind]: "pick" (o[0] is the correct answer), "tf" (true or false: o[0] is "yes" or "no"), "find" (touch the
 * sentence that says it) or "write" (o[0] is a model answer, [ok] and [key] as in [Turn]).
 * [at] = number of the sentence with the answer, from 1; 0 = the answer comes from the whole text.
 */
@Serializable
data class ReadQuestion(
    val id: String,
    val kind: String,
    val q: String,
    val o: List<String> = emptyList(),
    val at: Int = 0,
    val why: String = "",
    val ok: List<String> = emptyList(),
    val key: List<List<String>> = emptyList(),
) {
    /** A "write" question is judged like a line of a conversation. */
    val turn: Turn get() = Turn(line = q, goal = "", model = o[0], hint = "", ok = ok, key = key)

    companion object {
        const val PICK = "pick"
        const val TRUE_FALSE = "tf"
        const val FIND = "find"
        const val WRITE = "write"
        val KINDS = setOf(PICK, TRUE_FALSE, FIND, WRITE)
    }
}

/**
 * A work that fits the topic, told in our own words; never a quotation, a picture or a recording.
 * [kind]: a key of [KINDS]; [local] = the title in the learner's language, [src] = where the facts were checked (not shown).
 */
@Serializable
data class Culture(
    val kind: String,
    val title: String,
    val local: String = "",
    val by: String,
    val year: Int,
    val body: String,
    val src: List<String>,
) {
    companion object {
        val KINDS = setOf("film", "series", "book", "song")
    }
}

@Serializable
data class Word(
    val text: String,
    val translation: String,
    val alts: List<String> = emptyList(),
    val id: String = "",
    /** Picture key: `files/pics/<img>.webp`, described in `art/pictures.tsv`. Courses share pictures. */
    val img: String = "",
    /** Example sentence for words that need context ("because"). */
    val ex: Sentence? = null,
    /**
     * Other forms of the word when no rule gives them: Polish "kawa" → "kawę", "kawy", "kawą". Taught with the grammar, not with the word.
     */
    val forms: List<String> = emptyList(),
) {
    /** The picture shows the word itself. With [ex] it shows the example sentence, so it cannot be guessed from the picture alone. */
    val pictured: Boolean get() = img.isNotEmpty() && ex == null
}

@Serializable
data class Sentence(
    val text: String,
    val translation: String,
    val id: String = "",
    /**
     * Other correct versions of [text]; "(a|b)" lists choices, an empty choice may be left out, "a / b / c" may stand in any
     * order (see `SentenceChecker`).
     */
    val alts: List<String> = emptyList(),
    /** Extra sentences only: word id → its form in [text] (written by `scripts/word_coverage.py`). */
    @SerialName("w") val words: Map<String, String> = emptyMap(),
)

@Serializable
data class Grammar(
    val topic: String,
    val cards: List<GramCard>,
    val mist: Mistake,
    @SerialName("fun") val funFact: String,
    val quiz: List<Quiz>,
)

@Serializable
data class GramCard(val h: String, val body: String, val ex: List<Sentence> = emptyList())

@Serializable
data class Mistake(val bad: String, val good: String, val why: String)

/** Multiple-choice question: o[0] is the correct answer. */
@Serializable
data class Quiz(
    val q: String,
    val o: List<String>,
    val why: String = "",
    val id: String = "",
    /** The same rule to be written instead of chosen; asked once the choice has been answered correctly (#114). */
    val typed: TypedGrammar? = null,
)

/**
 * Grammar to be typed. [kind]: "gap" (type the missing form), "fix" (correct the sentence), "ask" (make a question),
 * "neg" (make a negative). [alts] lists the other correct answers, [translation] the intended meaning when it is needed.
 */
@Serializable
data class TypedGrammar(
    val kind: String,
    val q: String,
    val a: String,
    val alts: List<String> = emptyList(),
    val translation: String = "",
    /** Explanation, when the one of the question does not fit. */
    val why: String = "",
) {
    /** The complete correct sentence, without the hints in brackets. */
    val full: String get() = if (kind == GAP) q.replace(HINT, "").replace("___", a) else a

    companion object {
        const val GAP = "gap"
        private val HINT = Regex(""" ?\([^)]*\)""")
        val KINDS = setOf(GAP, "fix", "ask", "neg")
    }
}

@Serializable
data class Story(val title: String, val who: List<Speaker>, val lines: List<StoryLine>, val q: List<StoryQuestion>)

/** [avatar] is a key from [ArtKeys.AVATARS]. */
@Serializable
data class Speaker(val id: String, val name: String, val avatar: String, val pitch: Float = 1f)

@Serializable
data class StoryLine(val who: String, val text: String, val translation: String)

@Serializable
data class StoryQuestion(val at: Int, val q: String, val o: List<String>, val id: String = "")

@Serializable
data class Role(val title: String, val ai: String, val start: String)

/**
 * A text in the learner's own words. [p] = the task, [ex] = a model text. Units in their complete form (#290) have a step for it:
 * [ask] = questions that help to start, [min] = the fewest words, [check] = what the learner looks at afterwards.
 */
@Serializable
data class WriteTask(
    val p: String,
    val ex: String,
    val ask: List<String> = emptyList(),
    val min: Int = 0,
    val check: List<WriteCheck> = emptyList(),
)

/**
 * One thing to check in the learner's own text. With [find] the app looks itself: at least [n] of these phrases.
 * [bad] = phrases that are a mistake in every sentence ("^" at the start = only at the beginning of a sentence, "$" at the end = only
 * at its end). Without [find] the learner decides.
 */
@Serializable
data class WriteCheck(val t: String, val find: List<String> = emptyList(), val n: Int = 1, val bad: List<String> = emptyList())

@Serializable
data class PairGroup(val sound: String, val tip: String, val pairs: List<MinimalPair>)

@Serializable
data class MinimalPair(val a: String, val b: String, val aTranslation: String, val bTranslation: String)
