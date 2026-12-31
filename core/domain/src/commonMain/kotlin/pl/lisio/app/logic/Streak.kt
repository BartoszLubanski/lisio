@file:MustUseReturnValues

package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changed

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
    fun roll(st: AppState, today: Long): AppState {
        val missed = if (st.lastDay >= 0) today - 1 - st.lastDay else 0
        val kept = when {
            missed <= 0 -> st
            st.streak > 0 && missed <= st.freezes -> st.copy(
                freezes = st.freezes - missed.toInt(),
                freezeUsed = st.freezeUsed + missed.toInt(),
                frozen = st.frozen + (st.lastDay + 1 until today),
                lastDay = today - 1,
            )
            else -> st.copy(streak = 0)
        }
        // 0 on a new day; a day can also come back (see addXp)
        return if (st.dayIdx == today) kept else kept.copy(dayIdx = today, dayXp = st.days[today]?.xp ?: 0)
    }

    fun addXp(st: AppState, today: Long, amount: Int): Changed<XpResult> {
        val before = roll(st, today) // midnight may have passed since the app came to the front
        val added = before.copy(xp = before.xp + amount, dayXp = before.dayXp + amount).withDay(today) { copy(xp = xp + amount) }
        var earned = false
        val next = when {
            before.lastDay < today -> {
                val streak = if (before.lastDay == today - 1) before.streak + 1 else 1
                earned = streak % FREEZE_EVERY == 0 && before.freezes < MAX_FREEZES
                added.copy(streak = streak, lastDay = today, freezes = before.freezes + if (earned) 1 else 0)
            }
            // the clock was ahead and has been corrected; one day back is a flight west and changes nothing
            before.lastDay > today + 1 -> added.copy(lastDay = today)
            else -> added
        }
        return Changed(next, XpResult(goalHit = before.dayXp < st.goal && next.dayXp >= st.goal, freezeEarned = earned))
    }
}
