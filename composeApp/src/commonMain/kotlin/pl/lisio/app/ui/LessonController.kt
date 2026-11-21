package pl.lisio.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.PlacementTest
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.model.Word

sealed class LessonMode {
    data class Lesson(val unit: Int, val lesson: Int, val replay: Boolean) : LessonMode()
    data class Session(val kind: SessionKind) : LessonMode()
    data class Placement(val test: PlacementTest) : LessonMode()
}

data class LessonResult(val title: String, val sub: String, val xp: Int, val accuracy: Int, val seconds: Int, val cando: List<String> = emptyList())

data class Feedback(
    val ok: Boolean,
    val title: String,
    val answer: String? = null,
    val yours: String? = null,
    val why: String? = null,
    val note: String? = null,
    val mnemonicWord: Word? = null,
    /** Pierwsze spotkanie ze słowem: błąd to zgadywanie, informacja zwrotna uczy. */
    val firstTime: Boolean = false,
)

private val PRAISE = listOf("Świetnie!", "Doskonale!", "Brawo!", "Super!", "Tak jest!", "Znakomicie!", "Pięknie!")

/**
 * Silnik lekcji: kolejka kroków, serca, powtarzanie błędnych zadań na końcu, zapis do pamięci i dziennika.
 * Zasady oceniania: docs/04-silnik-nauki.md (silnik v2, ADR-0009).
 */
class LessonController(private val app: AppController, steps: List<Ex>, val mode: LessonMode) {
    val queue = steps.toMutableList()
    var total = steps.size
        private set
    var idx by mutableIntStateOf(0)
        private set
    var stepId by mutableIntStateOf(0)
        private set
    var correct by mutableIntStateOf(0)
        private set
    var hearts by mutableIntStateOf(5)
        private set
    var feedback by mutableStateOf<Feedback?>(null)
        private set
    var outOfHearts by mutableStateOf(false)
    var mistakes = 0
        private set
    private var combo = 0
    private val start = app.now()

    private val placement: PlacementTest? get() = (mode as? LessonMode.Placement)?.test
    private val isPlacement get() = placement != null

    /** Czy w tej lekcji obowiązują serca (ustawienie „tryb bez serc” je wyłącza). */
    val heartsOn: Boolean get() = app.st.hearts && !isPlacement

    val current: Ex get() = queue[idx]
    val progress: Float get() = correct.toFloat() / maxOf(total, placement?.expectedQuestions ?: 0, 1)

    /** Zapis odpowiedzi do pamięci elementu i dziennika. */
    fun mark(key: String?, grade: Grade, effort: Effort, code: String) {
        if (key == null) return
        val now = app.now()
        val outcome = Memory.answer(app.st, key, grade, effort, now)
        Journal.record(app.st, key, code, grade, outcome, now, app.store.today())
        app.store.save()
    }

    /** Pojedyncza para w ćwiczeniu „połącz pary” (rozpoznanie). */
    fun markMatch(key: String, ok: Boolean) = mark(key, if (ok) Grade.GOOD else Grade.AGAIN, Effort.RECOGNITION, "match")

    /** Krok do przeczytania (karta gramatyki, linia historyjki). */
    fun cardNext() { correct++; advance() }

    /**
     * Zgłoszenie odpowiedzi.
     * soft = błąd nie zabiera serca i zadanie nie wraca (historyjki, samoocena mówienia).
     * grade = ocena dla pamięci; domyślnie GOOD przy poprawnej, AGAIN przy błędnej. HARD = poprawnie z trudem.
     */
    fun submit(
        ok: Boolean,
        answer: String? = null,
        yours: String? = null,
        why: String? = null,
        note: String? = null,
        soft: Boolean = false,
        speakOnOk: String? = null,
        mnemonicWord: Word? = null,
        markKey: Boolean = true,
        grade: Grade? = null,
    ) {
        val ex = current
        val g = grade ?: if (ok) Grade.GOOD else Grade.AGAIN
        // pierwsze spotkanie ze słowem = zgadywanie (pretest): błąd bez kary, informacja zwrotna uczy.
        // Zdania i pytania gramatyczne pojawiają się po poznaniu słów / reguły, więc tam błąd jest sygnałem.
        val firstTime = ex.key?.let { it.startsWith("w|") && it !in app.st.mem } == true
        if (markKey && !isPlacement) mark(ex.key, g, ex.effort, ex.code)
        if (app.st.sound) app.platform.beep(ok)
        if (ok) {
            correct++; combo++
            if (speakOnOk != null && app.audioOn) app.platform.tts.speak(speakOnOk)
            if (combo == 5 || combo == 8 || combo == 12) app.showToast("🔥 $combo poprawnych z rzędu!")
            feedback = Feedback(true, "✓ " + PRAISE.random(), note = note, why = why)
        } else {
            mistakes++; combo = 0
            when {
                soft || isPlacement -> correct++
                else -> {
                    if (heartsOn && !firstTime) hearts--
                    queue.add(ex)
                }
            }
            val title = when {
                soft -> "Poprawnie:"
                firstTime && !isPlacement -> "✨ Nowe! Zapamiętaj:"
                else -> "✗ Poprawna odpowiedź:"
            }
            feedback = Feedback(false, title, answer = answer, yours = yours, why = why, mnemonicWord = mnemonicWord, firstTime = firstTime)
        }
        placement?.let { onPlacementAnswer(it, ok) }
    }

    /** Test poziomujący generuje kolejne pytanie na podstawie odpowiedzi. */
    private fun onPlacementAnswer(test: PlacementTest, ok: Boolean) {
        test.answer(ok)
        if (!test.finished) {
            queue.add(app.factory().placementQuestion(test.currentUnit, test.step))
            total = queue.size
        }
    }

    /** Dla ćwiczenia „połącz pary”: błąd nie kończy zadania. */
    fun matchMistake() { mistakes++; if (app.st.sound) app.platform.beep(false) }

    fun next() {
        feedback = null
        if (heartsOn && hearts <= 0) { outOfHearts = true; return }
        advance()
    }

    private fun advance() {
        if (correct >= total || idx + 1 >= queue.size) { finish(); return }
        idx++
        stepId++
    }

    fun restart() {
        when (val m = mode) {
            is LessonMode.Lesson -> app.startLesson(m.unit, m.lesson)
            is LessonMode.Session -> app.startSession(m.kind)
            is LessonMode.Placement -> app.startSession(SessionKind.PLACEMENT)
        }
    }

    private fun finish() {
        val st = app.st
        val perfect = mistakes == 0
        val title: String
        var sub = ""
        var cando = emptyList<String>()
        val xp: Int
        when (val m = mode) {
            is LessonMode.Session -> {
                xp = 10 + if (perfect) 5 else 0
                st.sessions++
                title = m.kind.title + " – gotowe!"
                val due = app.dueCount()
                sub = if (due > 0) "Do powtórki zostało jeszcze: $due" else "Wszystko powtórzone na dziś 🧠"
            }
            is LessonMode.Placement -> {
                xp = 10
                val startUnit = m.test.result
                for (ui in 0 until startUnit) for (l in 0 until LESSONS_PER_UNIT) st.done += "${st.level}|$ui|$l"
                app.course?.let { PlacementTest.seedKnown(st, it, startUnit, app.now()) }
                st.placementDone = true
                title = "Wynik testu"
                val n = app.course?.units?.size ?: 0
                sub = when {
                    startUnit == 0 -> "Zaczynasz od początku – to najlepsza droga! 🌱"
                    startUnit >= n -> "Znasz cały poziom ${st.level}! Słówka trafiły do powtórek – sprawdzimy, czy na pewno. 🎓"
                    else -> "Zaczynasz od części ${startUnit + 1}: ${app.course?.units?.get(startUnit)?.title}. " +
                        "Słówka z wcześniejszych części trafiły do powtórek – w najbliższych dniach sprawdzimy, czy je znasz."
                }
            }
            is LessonMode.Lesson -> {
                xp = (if (m.replay) 5 else 10) + if (perfect) 5 else 0
                val wasDone = app.unitDone(m.unit)
                st.done += "${st.level}|${m.unit}|${m.lesson}"
                st.lessons++
                val justDone = !wasDone && app.unitDone(m.unit)
                val c = app.course
                title = when {
                    justDone -> "Część ukończona! 🏆"
                    perfect -> "Bezbłędnie!"
                    else -> "Lekcja ukończona!"
                }
                if (justDone && c != null) {
                    cando = c.units[m.unit].cando
                    if (m.unit < c.units.size - 1) sub = "Następna część: " + c.units[m.unit + 1].title
                } else {
                    val due = app.dueCount()
                    if (due >= 8) sub = "🔁 $due elementów czeka na powtórkę"
                }
            }
        }
        val r = app.store.addXp(xp)
        if (r.goalHit) sub = "🎯 Cel dnia osiągnięty!"
        if (r.freezeEarned) app.showToast("🧊 Zdobywasz ochronę serii – jeden opuszczony dzień nie przerwie serii")
        if (sub.isEmpty()) sub = "🔥 Seria: ${st.streak} ${if (st.streak == 1) "dzień" else "dni"}"
        app.store.save()
        val secs = ((app.now() - start) / 1000).toInt()
        val acc = (total * 100) / maxOf(1, total + mistakes)
        app.platform.beep(true)
        app.screen = Screen.Done(LessonResult(title, sub, xp, acc, secs, cando))
    }
}
