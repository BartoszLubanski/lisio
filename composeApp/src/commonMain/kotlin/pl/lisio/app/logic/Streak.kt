package pl.lisio.app.logic

import pl.lisio.app.data.AppState

/** Wynik dodania XP: czy właśnie osiągnięto cel dnia i czy zdobyto ochronę serii. */
data class XpResult(val goalHit: Boolean, val freezeEarned: Boolean)

/**
 * Seria dni, cel dzienny i ochrona serii. Czyste funkcje na stanie (dzień = indeks dnia lokalnego).
 *
 * Seria rośnie przy pierwszym XP dnia, niezależnie od celu dziennego (oddzielenie celu od serii sprzyja nawykowi).
 * Co [FREEZE_EVERY] dni serii uczeń dostaje ochronę (maks. [MAX_FREEZES]); każda ochrona ratuje jeden opuszczony dzień.
 */
object Streak {
    const val FREEZE_EVERY = 7
    const val MAX_FREEZES = 2

    /** Przy starcie aplikacji: nowy dzień zeruje dzienne XP; opuszczone dni zużywają ochrony albo zerują serię. */
    fun roll(st: AppState, today: Long) {
        if (st.lastDay >= 0 && st.lastDay < today - 1) {
            val missed = (today - 1 - st.lastDay).toInt()
            if (st.streak > 0 && missed <= st.freezes) {
                st.freezes -= missed
                st.freezeUsed += missed
                st.lastDay = today - 1
            } else {
                st.streak = 0
            }
        }
        if (st.dayIdx != today) { st.dayIdx = today; st.dayXp = 0 }
    }

    fun addXp(st: AppState, today: Long, amount: Int): XpResult {
        if (st.dayIdx != today) { st.dayIdx = today; st.dayXp = 0 }
        val before = st.dayXp
        st.xp += amount
        st.dayXp += amount
        var earned = false
        if (st.lastDay != today) {
            st.streak = if (st.lastDay == today - 1) st.streak + 1 else 1
            st.lastDay = today
            if (st.streak % FREEZE_EVERY == 0 && st.freezes < MAX_FREEZES) { st.freezes++; earned = true }
        }
        return XpResult(goalHit = before < st.goal && st.dayXp >= st.goal, freezeEarned = earned)
    }
}
