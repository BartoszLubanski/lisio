package pl.lisio.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import pl.lisio.app.data.AppState
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Stats

/** What the statistics screen shows, for the last week or [month]. */
data class StatsUiState(
    val month: Boolean,
    val xp: Int,
    /** Against the time before, in percent; null = there is nothing to compare with. */
    val change: Int?,
    val xpByDay: List<Int>,
    val goal: Int,
    val today: Long,
    val seconds: Int,
    val words: Int,
    /** Of all answers, in percent; null = there were none. */
    val accuracy: Int?,
    val rates: Map<Stats.Category, Journal.Rate>,
    val weakest: Stats.Category?,
    val streak: Int,
    val activeDays: List<Boolean>,
)

class StatsViewModel(progress: StateFlow<AppState>, private val today: () -> Long, private val now: () -> Long) : ViewModel() {
    private val month = MutableStateFlow(false)

    val state: StateFlow<StatsUiState> =
        combine(progress, month, ::stats).stateIn(viewModelScope, WhileShown, stats(progress.value, month.value))

    fun showMonth(on: Boolean) {
        month.value = on
    }

    private fun stats(st: AppState, month: Boolean): StatsUiState {
        val today = today()
        val days = if (month) 30 else 7
        val (xp, before) = Stats.xpTotals(st, today, days)
        val rates = Stats.accuracyByCategory(st, since = now() - days * Store.DAY_MS)
        return StatsUiState(
            month = month,
            xp = xp,
            change = Stats.change(xp, before),
            xpByDay = Stats.xpSeries(st, today, days),
            goal = st.goal,
            today = today,
            seconds = Stats.seconds(st, today, days),
            words = st.mem.keys.count { Memory.kindOf(it) == 'w' },
            accuracy = Journal.accuracy(st, today, days).percent,
            rates = rates,
            weakest = Stats.weakest(rates),
            streak = st.streak,
            activeDays = Stats.activeDays(st, today, CALENDAR_DAYS),
        )
    }

    private companion object {
        const val CALENDAR_DAYS = 35
    }
}
