@file:MustUseReturnValues

package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changed
import pl.lisio.app.data.Mem
import pl.lisio.app.data.SkillMem
import pl.lisio.app.model.Course
import kotlin.math.pow

/** Answer grade. */
enum class Grade {
    /** Wrong: the box is halved and the item is due immediately. */
    AGAIN,

    /** Correct but with effort (typo, second attempt after a hint): no promotion. */
    HARD,

    /** Correct: promotion if at least half of the interval has passed since the last answer. */
    GOOD,

    /** Rated as easy by the learner (flashcards only): like [GOOD], but promoted by two boxes. */
    EASY,
}

/** Kind of effort an exercise requires. */
enum class Effort {
    /** Picking from given options (picture, choice, gap fill, matching, quiz). */
    RECOGNITION,

    /** Picking from options when the content has no version to produce: there is no stronger exercise to wait for. */
    ONLY_CHOICE,

    /** Producing the answer (type, dictation, build a sentence, speak). */
    RECALL,
}

/** What an answer changed in the item's memory. */
data class AnswerOutcome(
    val wasNew: Boolean, // first encounter with the item
    val wasReview: Boolean, // the item came back after a break and was due (retention measure)
    val boxBefore: Int,
    val boxAfter: Int,
)

/**
 * Spaced repetition (box system inspired by Leitner and Duolingo's half-life model).
 * Rules: see the learning engine chapter of the wiki; decision: ADR-0009.
 */
object Memory {
    const val DAY = 86_400_000L
    val INTERVAL_DAYS = doubleArrayOf(0.0, 1.0, 2.0, 4.0, 7.0, 15.0, 30.0, 60.0)
    val MAX_BOX = INTERVAL_DAYS.lastIndex

    /** Highest box an item with a production exercise can reach through recognition alone. */
    const val RECOGNITION_CAP = 2

    /** Minimum gap after which an answer to a due item counts as a review (not the same session). */
    const val REVIEW_GAP = 6 * 60 * 60 * 1000L

    // Progress keys are stable content IDs (ADR-0004): "en.w.mother", "en.s.u04.01", "en.g.u04.01".
    fun keyWord(course: Course, unit: Int, i: Int) = course.units[unit].words[i].id
    fun keySent(course: Course, unit: Int, i: Int) = course.units[unit].sent[i].id
    fun keyGram(course: Course, unit: Int, i: Int) = course.units[unit].gram.quiz[i].id

    /** Lesson completion key: "<unit id>#<lesson number>", e.g. "en.u04.kolory#2". */
    fun lessonKey(course: Course, unit: Int, lesson: Int) = "${course.units[unit].id}#$lesson"

    private val KIND = Regex("""^[a-z]{2}(?:-[a-z]{2})?\.([wsg])\.""")

    /** Item kind from its key: 'w' word, 's' sentence, 'g' grammar question, null for anything else. */
    fun kindOf(key: String): Char? = KIND.find(key)?.groupValues?.get(1)?.first()

    fun interval(box: Int): Long = (INTERVAL_DAYS[box] * DAY).toLong()

    /** Records an answer and updates the memory of the item and of the trained [skill]. */
    fun answer(
        st: AppState,
        key: String,
        grade: Grade,
        effort: Effort,
        now: Long,
        skill: Skill = if (effort == Effort.RECALL) Skill.WRITE else Skill.RECOGNISE,
    ): Changed<AnswerOutcome> {
        val existing = st.mem[key]
        val m = existing ?: Mem(f = now)
        val right = grade != Grade.AGAIN
        val box = boxAfter(m, grade, effort, now)
        val answered = m.copy(
            b = box,
            due = if (right) now + interval(box) else now,
            last = now,
            n = m.n + 1,
            bad = if (right) m.bad else m.bad + 1,
            lastOk = right,
            s = skillsAfter(m.s, skill, grade, now),
        )
        val wasReview = existing != null && m.due <= now && now - m.last >= REVIEW_GAP
        return Changed(
            st.with(key, answered),
            AnswerOutcome(wasNew = existing == null, wasReview = wasReview, boxBefore = m.b, boxAfter = box),
        )
    }

    private fun AppState.with(key: String, m: Mem) = copy(mem = mem + (key to m))

    private fun boxAfter(m: Mem, grade: Grade, effort: Effort, now: Long): Int = when (grade) {
        Grade.AGAIN -> m.b / 2
        Grade.HARD -> maxOf(m.b, 1)
        Grade.GOOD, Grade.EASY -> {
            val cap = if (effort == Effort.RECOGNITION) RECOGNITION_CAP else MAX_BOX
            val eligible = m.b == 0 || now - m.last >= interval(m.b) / 2
            if (eligible && m.b < cap) minOf(cap, m.b + if (grade == Grade.EASY) 2 else 1) else m.b
        }
    }

    /** For how long [answer] with this grade would put the item off; 0 = it is due at once. */
    fun delayAfter(st: AppState, key: String, grade: Grade, effort: Effort, now: Long): Long =
        if (grade == Grade.AGAIN) 0 else interval(boxAfter(st.mem[key] ?: Mem(), grade, effort, now))

    /**
     * Recognising a known word against the clock ([SpeedRound]). A right answer trains only that skill: the review keeps its date,
     * because it may ask for more than recognition. A wrong one brings the word back now, but haste does not cost it the box.
     */
    fun recogniseQuickly(st: AppState, key: String, ok: Boolean, now: Long): Changed<AnswerOutcome> {
        val m = st.mem.getValue(key)
        val answered = m.copy(n = m.n + 1, s = skillsAfter(m.s, Skill.RECOGNISE, if (ok) Grade.GOOD else Grade.AGAIN, now))
        val next = if (ok) answered else answered.copy(bad = m.bad + 1, due = now, last = now, lastOk = false)
        return Changed(st.with(key, next), AnswerOutcome(wasNew = false, wasReview = false, boxBefore = m.b, boxAfter = m.b))
    }

    private fun skillsAfter(skills: Map<String, SkillMem>, skill: Skill, grade: Grade, now: Long): Map<String, SkillMem> {
        val s = skills[skill.code] ?: SkillMem()
        val right = grade != Grade.AGAIN
        val box = when (grade) {
            Grade.AGAIN -> s.b / 2
            Grade.HARD -> maxOf(s.b, 1)
            Grade.GOOD, Grade.EASY -> if (s.b < MAX_BOX && (s.b == 0 || now - s.last >= interval(s.b) / 2)) s.b + 1 else s.b
        }
        val trained = skills + (skill.code to SkillMem(box, now, right))
        if (skill != Skill.WRITE || !right) return trained
        // whoever can write it also recognises it; hearing and saying prove nothing else
        val recognised = skills[Skill.RECOGNISE.code]?.b ?: 0
        return trained + (Skill.RECOGNISE.code to SkillMem(maxOf(recognised, box), now, ok = true))
    }

    /** Skills of the item from the weakest: lowest box, then the longest not trained. */
    fun skillsByNeed(st: AppState, key: String): List<Skill> {
        val s = st.mem[key]?.s
        return Skill.of(kindOf(key) ?: 'g').sortedWith(compareBy({ s?.get(it.code)?.b ?: 0 }, { s?.get(it.code)?.last ?: 0L }))
    }

    /** Shortcut: correct = GOOD, wrong = AGAIN, recall exercise. */
    fun mark(st: AppState, key: String?, ok: Boolean, now: Long): AppState =
        if (key == null) st else answer(st, key, if (ok) Grade.GOOD else Grade.AGAIN, Effort.RECALL, now).state

    /** Adds items as "probably known" (placement test): [due] = when to review each of them. Does not overwrite existing memory. */
    fun seed(st: AppState, due: Map<String, Long>, box: Int, now: Long): AppState {
        // the test only asks to recognise; the other skills are checked by the first reviews
        val skills = mapOf(Skill.RECOGNISE.code to SkillMem(box, now))
        return st.copy(mem = due.mapValues { Mem(b = box, due = it.value, last = now, f = now, s = skills) } + st.mem)
    }

    /** Estimated recall probability: p = 2^(-Δ/h). */
    fun recall(st: AppState, key: String, now: Long): Double {
        val m = st.mem[key] ?: return 0.0
        return recall(m.b, m.last, m.lastOk != false, now)
    }

    private fun recall(box: Int, last: Long, ok: Boolean, now: Long): Double {
        if (!ok) return 0.05
        val h = INTERVAL_DAYS[box].takeIf { it > 0 } ?: 0.3
        return 2.0.pow(-((now - last).toDouble() / DAY) / h)
    }

    /** 0 = new, 1 = due, 2 = fading, 3 = good, 4 = strong. */
    fun strength(st: AppState, key: String, now: Long): Int {
        if (st.mem[key] == null) return 0
        return strength(recall(st, key, now))
    }

    /** Strength of one skill, on the same scale; 0 = never trained. */
    fun strength(st: AppState, key: String, skill: Skill, now: Long): Int =
        st.mem[key]?.s?.get(skill.code)?.let { strength(recall(it.b, it.last, it.ok, now)) } ?: 0

    private fun strength(p: Double): Int = when {
        p >= 0.75 -> 4
        p >= 0.5 -> 3
        p >= 0.3 -> 2
        else -> 1
    }

    data class Ref(val type: Char, val unit: Int, val index: Int)

    /** Where the item with this key is in the course (null = not in this course). */
    fun parse(key: String, course: Course): Ref? = index(course)[key]

    /** The last two course objects: the level, and everything known up to it. */
    private var indexes: List<Pair<Course, Map<String, Ref>>> = emptyList()

    /** ID → position, built once per course object. A word shared by several units maps to its first unit. */
    private fun index(course: Course): Map<String, Ref> {
        indexes.firstOrNull { it.first === course }?.let { return it.second }
        val map = mutableMapOf<String, Ref>()
        course.units.forEachIndexed { ui, u ->
            u.words.forEachIndexed { i, w -> map.getOrPut(w.id) { Ref('w', ui, i) } }
            u.sent.forEachIndexed { i, s -> map.getOrPut(s.id) { Ref('s', ui, i) } }
            u.gram.quiz.forEachIndexed { i, q -> map.getOrPut(q.id) { Ref('g', ui, i) } }
            u.story.q.forEachIndexed { i, q -> map.getOrPut(q.id) { Ref('q', ui, i) } } // never in memory, only postponed
        }
        map.remove("")
        indexes = (listOf(course to map) + indexes).take(2)
        return map
    }

    fun levelKeys(st: AppState, course: Course): List<String> = st.mem.keys.filter { parse(it, course) != null }

    fun dueKeys(st: AppState, course: Course, now: Long): List<String> = levelKeys(st, course).filter { st.mem.getValue(it).due <= now }

    fun mistakeKeys(st: AppState, course: Course): List<String> = levelKeys(st, course).filter { st.mem.getValue(it).lastOk == false }
}
