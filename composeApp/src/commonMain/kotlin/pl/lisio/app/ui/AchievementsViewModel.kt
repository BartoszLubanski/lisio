package pl.lisio.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.Achievements

/** [newest] = id of the badge that came last, null = there is none yet. */
data class AchievementsUiState(val badges: List<Badge>, val newest: String?) {
    val unlocked: Int get() = badges.count { it.unlocked }

    /** [progress] goes from 0 to 1. */
    data class Badge(val id: String, val unlocked: Boolean, val progress: Float)
}

class AchievementsViewModel(progress: StateFlow<AppState>) : ViewModel() {
    val state: StateFlow<AchievementsUiState> =
        progress.map(::achievements).stateIn(viewModelScope, WhileShown, achievements(progress.value))

    private fun achievements(st: AppState) = AchievementsUiState(
        badges = Achievements.all.map { AchievementsUiState.Badge(it.id, it.id in st.achievements, Achievements.progress(st, it)) },
        newest = st.achievements.maxByOrNull { it.value }?.key,
    )
}
