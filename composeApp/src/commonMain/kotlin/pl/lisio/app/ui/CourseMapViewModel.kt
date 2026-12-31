package pl.lisio.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.CoursePath
import pl.lisio.app.model.Course

/** All units of a level with what is done in them. */
data class CourseMapUiState(val level: String, val units: List<UnitCard>) {
    val unitsDone: Int get() = units.count { it.done }

    data class UnitCard(
        val title: String,
        val cover: String,
        /** Name of the section that starts with this unit. */
        val section: String?,
        val steps: Int,
        val stepsDone: Int,
        /** The step to do now, counted from 1; null = the learner is in another unit. */
        val now: Int?,
        val locked: Boolean,
    ) {
        val done: Boolean get() = stepsDone == steps
    }
}

/** [chosen] = the lesson picked last, see [CoursePath.next]. */
class CourseMapViewModel(progress: StateFlow<AppState>, private val course: Course, private val chosen: () -> Pair<Int, Int>?) :
    ViewModel() {
    val state: StateFlow<CourseMapUiState> =
        progress.map(::courseMap).stateIn(viewModelScope, WhileShown, courseMap(progress.value))

    private fun courseMap(st: AppState): CourseMapUiState {
        val path = CoursePath(course, st)
        val next = path.next(chosen())
        return CourseMapUiState(
            level = st.level,
            units = course.units.mapIndexed { i, unit ->
                val steps = path.steps(i)
                CourseMapUiState.UnitCard(
                    title = unit.title,
                    cover = unit.cover,
                    section = unit.sec,
                    steps = steps.size,
                    stepsDone = path.stepsDone(i),
                    now = next?.takeIf { it.first == i }?.let { steps.indexOf(it.second) + 1 },
                    locked = !path.available(i, 0),
                )
            },
        )
    }
}
