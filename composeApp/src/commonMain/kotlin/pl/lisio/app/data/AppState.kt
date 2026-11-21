package pl.lisio.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.lisio.app.logic.Streak
import pl.lisio.app.logic.XpResult
import pl.lisio.app.platform.PlatformServices

/** Memory state of a single item (word / sentence / grammar question). */
@Serializable
data class Mem(
    var b: Int = 0,          // box 0–7
    var due: Long = 0,       // when to review next (ms)
    var last: Long = 0,      // last answer (ms)
    var n: Int = 0,          // number of answers
    var bad: Int = 0,        // number of mistakes
    var lastOk: Boolean? = null,
    var f: Long = 0,         // first encounter (ms); 0 = saved before learning engine v2
)

/** Answer log entry (the last [pl.lisio.app.logic.Journal.LOG_MAX] answers are kept). */
@Serializable
data class Ans(
    val k: String,           // item key
    val x: String,           // exercise code (Ex.code)
    val g: Int,              // grade: 0 = AGAIN, 1 = HARD, 2 = GOOD
    val r: Boolean,          // review of a due item (came back after a break)
    val b: Int,              // box before the answer
    val t: Long,             // time (ms)
)

/** Statistics for one local day. */
@Serializable
data class DayStat(
    var answers: Int = 0,
    var good: Int = 0,       // HARD + GOOD
    var reviews: Int = 0,    // answers to due reviews
    var reviewsOk: Int = 0,
    var newItems: Int = 0,   // items encountered for the first time
)

@Serializable
data class AppState(
    var level: String = "A1",
    val done: MutableSet<String> = mutableSetOf(),          // "A1|unit|lesson"
    val mem: MutableMap<String, Mem> = mutableMapOf(),       // "w|A1|unit|i", "s|…", "g|…"
    val writes: MutableMap<String, String> = mutableMapOf(), // "write about yourself" texts
    var xp: Int = 0,
    var streak: Int = 0,
    var lastDay: Long = -1,
    var dayXp: Int = 0,
    var dayIdx: Long = -1,
    var goal: Int = 20,
    var audio: Boolean = true,
    var sound: Boolean = true,
    var speak: Boolean = true,
    var useMic: Boolean = true,
    var lessons: Int = 0,
    var sessions: Int = 0,
    var unlockAll: Boolean = true,
    var reminder: Boolean = false,
    var reminderHour: Int = 18,
    var apiKey: String = "",
    var placementDone: Boolean = false,
    // ---- learning engine v2 ----
    val log: MutableList<Ans> = mutableListOf(),             // answer log
    val days: MutableMap<Long, DayStat> = mutableMapOf(),    // daily statistics (local day index)
    var newPerDay: Int = 30,                                 // soft daily limit of new items
    var hearts: Boolean = true,                              // false = no-hearts mode
    var freezes: Int = 0,                                    // streak freezes
    var freezeUsed: Int = 0,                                 // freezes used since the last notice
)

/**
 * Holds the app state, persists it and notifies Compose about changes (version counter).
 */
class Store(private val platform: PlatformServices) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    var state: AppState = load()
        private set

    /** Changes after every modification; the UI reads it to recompose. */
    var version by mutableIntStateOf(0)
        private set

    private fun load(): AppState = try {
        platform.storage.getString(KEY)?.let { json.decodeFromString(AppState.serializer(), it) } ?: AppState()
    } catch (e: Exception) {
        AppState()
    }

    fun save() {
        try { platform.storage.putString(KEY, json.encodeToString(AppState.serializer(), state)) } catch (_: Exception) {}
        version++
    }

    inline fun update(block: AppState.() -> kotlin.Unit) {
        state.block()
        save()
    }

    fun reset() {
        val keep = state
        state = AppState(
            unlockAll = keep.unlockAll, goal = keep.goal, apiKey = keep.apiKey,
            newPerDay = keep.newPerDay, hearts = keep.hearts,
        )
        save()
    }

    fun today(): Long = (platform.nowMillis() + platform.tzOffsetMillis()) / DAY_MS

    /** Call on start: resets daily XP and either saves a broken streak with a freeze or resets it. */
    fun rollDay() {
        Streak.roll(state, today())
        save()
    }

    fun addXp(amount: Int): XpResult {
        val r = Streak.addXp(state, today(), amount)
        save()
        return r
    }

    companion object {
        const val KEY = "lisio-state-v1"
        const val DAY_MS = 86_400_000L
    }
}
