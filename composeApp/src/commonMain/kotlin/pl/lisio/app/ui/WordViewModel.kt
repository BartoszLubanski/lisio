package pl.lisio.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Skill
import pl.lisio.app.logic.WordInfo
import pl.lisio.app.model.Course
import pl.lisio.app.model.Sentence
import pl.lisio.app.model.Word
import pl.lisio.app.platform.Tts

/** A word with what the learner remembers of it. [strength] goes from 0 (new) to 4, see [Memory.strength]. */
data class WordUiState(
    /** Title of the unit. */
    val unit: String,
    val word: Word,
    val strength: Int,
    /** Null = the learner has not met the word yet. */
    val memory: WordMemory?,
    val examples: List<Sentence>,
    /** The other words of the unit with their numbers in it. */
    val others: List<IndexedValue<Word>>,
) {
    /** The next review comes in [days] days (0 = today). [skills] = strength of each skill. */
    data class WordMemory(val days: Int, val right: Int, val answers: Int, val skills: Map<Skill, Int>)
}

class WordViewModel(
    progress: StateFlow<AppState>,
    course: Course,
    unit: Int,
    word: Int,
    private val tts: Tts,
    private val now: () -> Long,
) : ViewModel() {
    private val key = Memory.keyWord(course, unit, word)
    private val words = course.units[unit].words
    private val word = words[word]
    private val title = course.units[unit].title
    private val examples = WordInfo.examples(course, unit, this.word.text)
    private val others = words.withIndex().filter { it.index != word }

    val state: StateFlow<WordUiState> = progress.map(::show).stateIn(viewModelScope, WhileShown, show(progress.value))

    fun say(text: String, slow: Boolean = false) = tts.speak(text, slow)

    private fun show(st: AppState): WordUiState {
        val now = now()
        val memory = st.mem[key]?.let { m ->
            WordUiState.WordMemory(
                days = WordInfo.daysUntil(m.due, now),
                right = (m.n - m.bad).coerceAtLeast(0),
                answers = m.n,
                skills = Skill.entries.associateWith { Memory.strength(st, key, it, now) },
            )
        }
        return WordUiState(title, word, Memory.strength(st, key, now), memory, examples, others)
    }
}
