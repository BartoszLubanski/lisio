package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Mem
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
}

/** Kind of effort an exercise requires. */
enum class Effort {
    /** Picking from given options (picture, choice, gap fill, matching, quiz). */
    RECOGNITION,
    /** Producing the answer (type, dictation, build a sentence, speak). */
    RECALL,
}

/** What an answer changed in the item's memory. */
data class AnswerOutcome(
    val wasNew: Boolean,      // first encounter with the item
    val wasReview: Boolean,   // the item came back after a break and was due (retention measure)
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

    /** Highest box a word or sentence can reach through recognition alone. */
    const val RECOGNITION_CAP = 2

    /** Minimum gap after which an answer to a due item counts as a review (not the same session). */
    const val REVIEW_GAP = 6 * 60 * 60 * 1000L

    // Progress keys are stable content IDs (ADR-0004): "en.w.mother", "en.s.u04.01", "en.g.u04.01".
    fun keyWord(course: Course, unit: Int, i: Int) = course.units[unit].words[i].id
    fun keySent(course: Course, unit: Int, i: Int) = course.units[unit].sent[i].id
    fun keyGram(course: Course, unit: Int, i: Int) = course.units[unit].gram.quiz[i].id

    /** Lesson completion key: "<unit id>#<lesson number>", e.g. "en.u04.kolory#2". */
    fun lessonKey(course: Course, unit: Int, lesson: Int) = "${course.units[unit].id}#$lesson"

    private val KIND = Regex("""^[a-z]{2}\.([wsg])\.""")

    /** Item kind from its key: 'w' word, 's' sentence, 'g' grammar question, null for anything else. */
    fun kindOf(key: String): Char? = KIND.find(key)?.groupValues?.get(1)?.first()

    fun interval(box: Int): Long = (INTERVAL_DAYS[box] * DAY).toLong()

    /** The recognition cap applies to words and sentences; grammar questions have no production exercises yet. */
    private fun recognitionCapped(key: String) = kindOf(key).let { it == 'w' || it == 's' }

    /** Records an answer and updates the item's memory. */
    fun answer(st: AppState, key: String, grade: Grade, effort: Effort, now: Long): AnswerOutcome {
        val existing = st.mem[key]
        val m = existing ?: Mem(f = now).also { st.mem[key] = it }
        val before = m.b
        val elapsed = now - m.last
        val wasReview = existing != null && m.due <= now && elapsed >= REVIEW_GAP
        m.n++
        when (grade) {
            Grade.AGAIN -> {
                m.bad++
                m.b = m.b / 2
                m.due = now
                m.lastOk = false
            }
            Grade.HARD -> {
                if (m.b == 0) m.b = 1
                m.due = now + interval(m.b)
                m.lastOk = true
            }
            Grade.GOOD -> {
                val cap = if (effort == Effort.RECOGNITION && recognitionCapped(key)) RECOGNITION_CAP else MAX_BOX
                val eligible = m.b == 0 || elapsed >= interval(m.b) / 2
                if (eligible && m.b < cap) m.b++
                m.due = now + interval(m.b)
                m.lastOk = true
            }
        }
        m.last = now
        return AnswerOutcome(wasNew = existing == null, wasReview = wasReview, boxBefore = before, boxAfter = m.b)
    }

    /** Shortcut: correct = GOOD, wrong = AGAIN, recall exercise. */
    fun mark(st: AppState, key: String?, ok: Boolean, now: Long) {
        if (key == null) return
        answer(st, key, if (ok) Grade.GOOD else Grade.AGAIN, Effort.RECALL, now)
    }

    /** Adds an item as "probably known" (placement test). Does not overwrite existing memory. */
    fun seed(st: AppState, key: String, box: Int, due: Long, now: Long) {
        if (key in st.mem) return
        st.mem[key] = Mem(b = box, due = due, last = now, f = now)
    }

    /** Estimated recall probability: p = 2^(-Δ/h). */
    fun recall(st: AppState, key: String, now: Long): Double {
        val m = st.mem[key] ?: return 0.0
        if (m.lastOk == false) return 0.05
        val h = INTERVAL_DAYS[m.b].takeIf { it > 0 } ?: 0.3
        val delta = (now - m.last).toDouble() / DAY
        return 2.0.pow(-delta / h)
    }

    /** 0 = new, 1 = due, 2 = fading, 3 = good, 4 = strong. */
    fun strength(st: AppState, key: String, now: Long): Int {
        if (st.mem[key] == null) return 0
        val p = recall(st, key, now)
        return when {
            p >= 0.75 -> 4
            p >= 0.5 -> 3
            p >= 0.3 -> 2
            else -> 1
        }
    }

    data class Ref(val type: Char, val unit: Int, val index: Int)

    /** Where the item with this key is in the course (null = not in this course). */
    fun parse(key: String, course: Course): Ref? = index(course)[key]

    private var indexedCourse: Course? = null
    private var itemIndex: Map<String, Ref> = emptyMap()

    /** ID → position, built once per course object. A word shared by several units maps to its first unit. */
    private fun index(course: Course): Map<String, Ref> {
        if (indexedCourse !== course) {
            val map = mutableMapOf<String, Ref>()
            course.units.forEachIndexed { ui, u ->
                u.words.forEachIndexed { i, w -> map.getOrPut(w.id) { Ref('w', ui, i) } }
                u.sent.forEachIndexed { i, s -> map.getOrPut(s.id) { Ref('s', ui, i) } }
                u.gram.quiz.forEachIndexed { i, q -> map.getOrPut(q.id) { Ref('g', ui, i) } }
                u.story.q.forEachIndexed { i, q -> map.getOrPut(q.id) { Ref('q', ui, i) } } // never in memory, only postponed
            }
            map.remove("")
            itemIndex = map
            indexedCourse = course
        }
        return itemIndex
    }

    fun levelKeys(st: AppState, course: Course): List<String> =
        st.mem.keys.filter { parse(it, course) != null }

    fun dueKeys(st: AppState, course: Course, now: Long): List<String> =
        levelKeys(st, course).filter { st.mem.getValue(it).due <= now }

    fun mistakeKeys(st: AppState, course: Course): List<String> =
        levelKeys(st, course).filter { st.mem.getValue(it).lastOk == false }
}
