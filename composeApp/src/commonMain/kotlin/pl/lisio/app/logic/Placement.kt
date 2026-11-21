package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.model.Course
import kotlin.math.ceil
import kotlin.math.ln

/**
 * Test poziomujący: wyszukiwanie połówkowe części startowej.
 *
 * Każda próba sprawdza jedną część dwoma pytaniami (słowo + gramatyka). Obie dobre odpowiedzi = uczeń zna tę część
 * (szukamy dalej), błąd = nie zna (szukamy wcześniej; drugie pytanie pomijamy). Wynik [result] to pierwsza część do nauki.
 * Dwa pytania na próbę obniżają szansę „przejścia na zgadywanie” (ok. 1/4 · 1/3 ≈ 8%).
 */
class PlacementTest(val unitCount: Int, val maxProbes: Int = probesFor(unitCount) + 1) {
    var lo = 0
        private set
    var hi = unitCount
        private set
    var probes = 0
        private set

    /** Numer pytania w bieżącej próbie: 0 = słowo, 1 = gramatyka. */
    var step = 0
        private set

    val finished: Boolean get() = lo >= hi || probes >= maxProbes

    /** Pierwsza część do nauki (0 = od początku, [unitCount] = cały poziom znany). */
    val result: Int get() = lo

    /** Sprawdzana część. */
    val currentUnit: Int get() = (lo + hi) / 2

    /** Szacowana liczba pytań (do paska postępu). */
    val expectedQuestions: Int get() = 2 * probesFor(unitCount)

    fun answer(ok: Boolean) {
        if (finished) return
        if (!ok) { hi = currentUnit; endProbe(); return }
        if (step == 0) { step = 1; return }
        lo = currentUnit + 1
        endProbe()
    }

    private fun endProbe() { step = 0; probes++ }

    companion object {
        fun probesFor(n: Int): Int = if (n <= 0) 0 else ceil(ln(n + 1.0) / ln(2.0)).toInt()

        /** Odstęp, na jaki rozkładamy terminy powtórek zasianych elementów. */
        const val SEED_SPREAD_DAYS = 14

        /**
         * Słowa i pytania gramatyczne z części przed [untilUnit] trafiają do pamięci w pudełku 2
         * z terminami rozłożonymi na [SEED_SPREAD_DAYS] dni: powtórki szybko zweryfikują, czy uczeń je zna.
         */
        fun seedKnown(st: AppState, course: Course, untilUnit: Int, now: Long) {
            var i = 0
            for (ui in 0 until minOf(untilUnit, course.units.size)) {
                val u = course.units[ui]
                val keys = u.words.indices.map { Memory.keyWord(st.level, ui, it) } +
                    u.gram.quiz.indices.map { Memory.keyGram(st.level, ui, it) }
                keys.forEach { k ->
                    Memory.seed(st, k, box = 2, due = now + (1 + i % SEED_SPREAD_DAYS) * Memory.DAY, now = now)
                    i++
                }
            }
        }
    }
}
