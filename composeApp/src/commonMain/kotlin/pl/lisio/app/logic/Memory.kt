package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Mem
import pl.lisio.app.model.Course
import kotlin.math.pow

/** Ocena odpowiedzi. */
enum class Grade {
    /** Błąd: pudełko spada o połowę, powtórka od razu. */
    AGAIN,
    /** Poprawnie, ale z trudem (literówka, druga próba po podpowiedzi): bez awansu. */
    HARD,
    /** Poprawnie: awans, jeśli od ostatniej odpowiedzi minęła co najmniej połowa przerwy. */
    GOOD,
}

/** Rodzaj wysiłku w ćwiczeniu. */
enum class Effort {
    /** Wybór spośród podanych opcji (obrazek, wybór, luka, pary, quiz). */
    RECOGNITION,
    /** Samodzielne odtworzenie (wpisz, dyktando, ułóż zdanie, powiedz). */
    RECALL,
}

/** Co zmieniła odpowiedź w pamięci elementu. */
data class AnswerOutcome(
    val wasNew: Boolean,      // pierwsze spotkanie z elementem
    val wasReview: Boolean,   // element wrócił po przerwie i był zaległy (miara retencji)
    val boxBefore: Int,
    val boxAfter: Int,
)

/**
 * Rozłożone powtórki (system pudełek, inspirowany Leitnerem i modelem „half-life” Duolingo).
 * Zasady: docs/04-silnik-nauki.md, decyzja: docs/adr/0009-silnik-nauki-v2.md.
 */
object Memory {
    const val DAY = 86_400_000L
    val INTERVAL_DAYS = doubleArrayOf(0.0, 1.0, 2.0, 4.0, 7.0, 15.0, 30.0, 60.0)
    val MAX_BOX = INTERVAL_DAYS.lastIndex

    /** Najwyższe pudełko, do którego słowo albo zdanie może dojść samym rozpoznawaniem. */
    const val RECOGNITION_CAP = 2

    /** Minimalna przerwa, po której odpowiedź na zaległy element liczy się jako powtórka (nie ta sama sesja). */
    const val REVIEW_GAP = 6 * 60 * 60 * 1000L

    fun keyWord(level: String, unit: Int, i: Int) = "w|$level|$unit|$i"
    fun keySent(level: String, unit: Int, i: Int) = "s|$level|$unit|$i"
    fun keyGram(level: String, unit: Int, i: Int) = "g|$level|$unit|$i"

    fun interval(box: Int): Long = (INTERVAL_DAYS[box] * DAY).toLong()

    /** Limit rozpoznania dotyczy słów i zdań; pytania gramatyczne nie mają jeszcze ćwiczeń produkcyjnych. */
    private fun recognitionCapped(key: String) = key.startsWith("w|") || key.startsWith("s|")

    /** Zapisuje odpowiedź i aktualizuje pamięć elementu. */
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

    /** Skrót: poprawnie = GOOD, błąd = AGAIN, ćwiczenie przypominania. */
    fun mark(st: AppState, key: String?, ok: Boolean, now: Long) {
        if (key == null) return
        answer(st, key, if (ok) Grade.GOOD else Grade.AGAIN, Effort.RECALL, now)
    }

    /** Dodaje element jako „prawdopodobnie znany” (test poziomujący). Nie nadpisuje istniejącej pamięci. */
    fun seed(st: AppState, key: String, box: Int, due: Long, now: Long) {
        if (key in st.mem) return
        st.mem[key] = Mem(b = box, due = due, last = now, f = now)
    }

    /** Szacowane prawdopodobieństwo przypomnienia: p = 2^(-Δ/h). */
    fun recall(st: AppState, key: String, now: Long): Double {
        val m = st.mem[key] ?: return 0.0
        if (m.lastOk == false) return 0.05
        val h = INTERVAL_DAYS[m.b].takeIf { it > 0 } ?: 0.3
        val delta = (now - m.last).toDouble() / DAY
        return 2.0.pow(-delta / h)
    }

    /** 0 = nowe, 1 = do powtórki, 2 = słabnie, 3 = dobre, 4 = mocne. */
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

    fun parse(key: String, level: String, course: Course): Ref? {
        val p = key.split("|")
        if (p.size != 4 || p[1] != level) return null
        val ui = p[2].toIntOrNull() ?: return null
        val i = p[3].toIntOrNull() ?: return null
        val u = course.units.getOrNull(ui) ?: return null
        val ok = when (p[0]) {
            "w" -> i in u.words.indices
            "s" -> i in u.sent.indices
            "g" -> i in u.gram.quiz.indices
            else -> false
        }
        return if (ok) Ref(p[0][0], ui, i) else null
    }

    fun levelKeys(st: AppState, course: Course): List<String> =
        st.mem.keys.filter { parse(it, st.level, course) != null }

    fun dueKeys(st: AppState, course: Course, now: Long): List<String> =
        levelKeys(st, course).filter { st.mem.getValue(it).due <= now }

    fun mistakeKeys(st: AppState, course: Course): List<String> =
        levelKeys(st, course).filter { st.mem.getValue(it).lastOk == false }
}
