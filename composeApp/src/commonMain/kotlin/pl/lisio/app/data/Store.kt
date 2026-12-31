package pl.lisio.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.lisio.app.logic.Streak
import pl.lisio.app.platform.PlatformServices
import kotlin.uuid.Uuid

private const val API_KEY = "api-key"
private const val DEVICE_ID = "device-id"

/**
 * Holds the newest progress and saves it. Compose sees every change, because [state] is a snapshot state.
 */
class Store(private val platform: PlatformServices) {
    // everything is unlocked from the start only for people who work on the app; saved progress keeps its setting (#236)
    private val loaded = StateStorage.load(platform.storage, fresh = { AppState(unlockAll = platform.debugBuild) })

    private val changes = MutableStateFlow(Shares.moveTo(loaded.state, deviceId()))
    private var shown by mutableStateOf(changes.value)

    /** The progress for ViewModels, which know nothing about Compose. */
    val progress: StateFlow<AppState> = changes.asStateFlow()

    /** The progress as it is now. It does not change: after an [update] read it again. */
    var state: AppState
        get() = shown
        private set(value) {
            shown = value
            changes.value = value
        }
    private var saved = Changes.facts(state)

    /** Set when saved progress could not be read; the raw data was kept (see [StateStorage]). Reported once. */
    var loadProblem: LoadProblem? = loaded.problem
        private set

    /** A newer app version saved the progress: nothing is written over it, and the app only asks for an update (#170). */
    val needsUpdate: Boolean = loaded.problem == LoadProblem.NEWER_VERSION

    /** The key of the AI service. It is not a part of the progress, so it is in no copy, backup or later sync (#185). */
    var apiKey: String by mutableStateOf(platform.secrets.getString(API_KEY).orEmpty())
        private set

    fun changeApiKey(value: String) {
        if (value.isBlank()) platform.secrets.remove(API_KEY) else platform.secrets.putString(API_KEY, value)
        apiKey = value
    }

    /** Returns the load problem once, so it is not reported again after a course switch. */
    fun consumeLoadProblem(): LoadProblem? = loadProblem.also { loadProblem = null }

    /** True while the newest progress is not saved: the learner is told once, and every next save tries again (#167). */
    var saveFailed by mutableStateOf(false)
        private set

    init {
        // earlier versions saved the key together with the progress; the next save writes the progress without it
        val secret = loaded.secret
        if (secret != null) {
            if (secret.isNotBlank() && apiKey.isEmpty()) changeApiKey(secret)
            save()
        }
    }

    /** Kept with the secrets: a backup restored on another phone brings the progress, but not the identity of the old one. */
    private fun deviceId(): String = platform.secrets.getString(DEVICE_ID)
        ?: Uuid.random().toHexString().also { platform.secrets.putString(DEVICE_ID, it) }

    private fun save() {
        state = Changes.stamp(state, saved, platform.nowMillis())
        saved = Changes.facts(state)
        if (!needsUpdate) saveFailed = !worked { platform.storage.putString(StateStorage.KEY, StateStorage.encode(state)) }
    }

    /** Call when the app goes to the background: the last chance to save, and Android tells only here that writing failed. */
    fun flush() {
        if (saveFailed) save()
        if (!worked { platform.storage.flush() }) saveFailed = true
    }

    private inline fun worked(write: () -> Boolean): Boolean = try {
        write()
    } catch (_: Exception) {
        false
    }

    /**
     * The only way to change the progress: [next] returns the new state, and it is saved in the same step, so nothing waits unsaved (#256).
     * Things that belong together, like the counters and the points of a finished lesson, go into one step.
     */
    fun update(next: (AppState) -> AppState) {
        state = next(state)
        save()
    }

    /** Like [update], for a rule that also tells what it found out. */
    fun <T> change(rule: (AppState) -> Changed<T>): T {
        val (next, result) = rule(state)
        update { next }
        return result
    }

    /** Goes on with [next], the progress joined with that of other devices. Its dates are right already and are not renewed. */
    fun replace(next: AppState) {
        state = next
        saved = Changes.facts(next)
        save()
    }

    /**
     * Removes the progress with all its copies and starts with the onboarding, which asks for the goal and the
     * reminder again. Settings stay.
     */
    fun reset() {
        val keep = state
        state = AppState(
            course = keep.course, unlockAll = keep.unlockAll, goal = keep.goal,
            newPerDay = keep.newPerDay, hearts = keep.hearts,
            audio = keep.audio, sound = keep.sound, speak = keep.speak, useMic = keep.useMic, theme = keep.theme,
            language = keep.appLanguage,
            device = keep.device, resets = keep.resets + 1,
            changed = keep.changed.filterKeys { it == Changes.SETTINGS },
        )
        saved = Changes.facts(state)
        save()
        StateStorage.removeCopies(platform.storage)
        platform.reminders.cancel()
    }

    /** Local calendar days between [time] and now: 0 = today, 1 = yesterday. */
    fun daysAgo(time: Long): Int = (today() - (time + platform.tzOffsetMillis()) / DAY_MS).toInt()
    fun today(): Long = (platform.nowMillis() + platform.tzOffsetMillis()) / DAY_MS

    /** Notices a new day: daily XP starts again, and a freeze saves a broken streak or the streak is reset. */
    fun rollDay() {
        if (state.dayIdx == today()) return
        update { Streak.roll(it, today()) }
    }

    companion object {
        const val DAY_MS = 86_400_000L
    }
}
