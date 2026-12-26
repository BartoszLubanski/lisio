package pl.lisio.app.logic

import pl.lisio.app.data.AppState

/** Result of adding XP: whether the daily goal was just reached and whether a streak freeze was earned. */
data class XpResult(val goalHit: Boolean, val freezeEarned: Boolean)

/**
 * Day streak, daily goal and streak freezes. Pure functions on the state (day = local day index).
 *
 * The streak grows with the first XP of the day, independent of the daily goal (separating them helps habit forming).
 * Every [FREEZE_EVERY] streak days the learner earns a freeze (max [MAX_FREEZES]); each freeze saves one missed day.
 */
object Streak {
    const val FREEZE_EVERY = 7
    const val MAX_FREEZES = 2

    /** Day of the week for a local day index: 0 = Monday … 6 = Sunday (day 0, 1970-01-01, was a Thursday). */
    fun weekday(day: Long): Int = (((day + 3) % 7 + 7) % 7).toInt()

    /** Call when the app comes to the front and before XP is added: missed days use up freezes or reset the streak. */
    fun roll(st: AppState, today: Long) {
        if (st.lastDay >= 0 && st.lastDay < today - 1) {
            val missed = (today - 1 - st.lastDay).toInt()
            if (st.streak > 0 && missed <= st.freezes) {
                st.freezes -= missed
                st.freezeUsed += missed
                for (day in st.lastDay + 1 until today) st.frozen += day
                st.lastDay = today - 1
            } else {
                st.streak = 0
            }
        }
        if (st.dayIdx != today) {
            st.dayIdx = today
            st.dayXp = st.days[today]?.xp ?: 0 // 0 on a new day; a day can also come back (see addXp)
        }
    }

    fun addXp(st: AppState, today: Long, amount: Int): XpResult {
        roll(st, today) // midnight may have passed since the app came to the front
        val before = st.dayXp
        st.xp += amount
        st.dayXp += amount
        st.days.getOrPut(today) { pl.lisio.app.data.DayStat() }.xp += amount
        var earned = false
        if (st.lastDay < today) {
            st.streak = if (st.lastDay == today - 1) st.streak + 1 else 1
            st.lastDay = today
            if (st.streak % FREEZE_EVERY == 0 && st.freezes < MAX_FREEZES) { st.freezes++; earned = true }
        } else if (st.lastDay > today + 1) {
            st.lastDay = today // the clock was ahead and has been corrected; one day back is a flight west and changes nothing
        }
        return XpResult(goalHit = before < st.goal && st.dayXp >= st.goal, freezeEarned = earned)
    }
}
