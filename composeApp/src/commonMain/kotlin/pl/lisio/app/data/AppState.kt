package pl.lisio.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import pl.lisio.app.logic.Streak
import pl.lisio.app.platform.PlatformServices
import kotlin.uuid.Uuid

// The records below do not change: an answer puts a new one into the state, so a copy of the state stays as it was (#254).

/** Memory state of a single item (word / sentence / grammar question). */
@Serializable
data class Mem(
    val b: Int = 0,          // box 0–7
    val due: Long = 0,       // when to review next (ms)
    val last: Long = 0,      // last answer (ms)
    val n: Int = 0,          // number of answers
    val bad: Int = 0,        // number of mistakes
    val lastOk: Boolean? = null,
    val f: Long = 0,         // first encounter (ms); 0 = saved before learning engine v2
    val s: Map<String, SkillMem> = emptyMap(), // strength per skill, key = Skill.code (#118)
)

/** Strength of one skill of an item; the item itself decides when to review (ADR-0013). */
@Serializable
data class SkillMem(
    val b: Int = 0,          // box 0–7
    val last: Long = 0,      // last answer with this skill (ms)
    val ok: Boolean = true,  // was it correct
)

/** Answer log entry (the last [pl.lisio.app.logic.Journal.LOG_MAX] answers are kept). */
@Serializable
data class Ans(
    val k: String,           // item key
    val x: String,           // kind of the task (ExerciseKind.code)
    val g: Int,              // grade: 0 = AGAIN, 1 = HARD, 2 = GOOD, 3 = EASY
    val r: Boolean,          // review of a due item (came back after a break)
    val b: Int,              // box before the answer
    val t: Long,             // time (ms)
    val m: String? = null,   // recognised mistake type (MistakeType.code), also when the second try was right (#115)
    val a: String? = null,   // the learner's answer when it was wrong (#96)
)

/** Statistics for one local day. */
@Serializable
data class DayStat(
    val answers: Int = 0,
    val good: Int = 0,       // HARD + GOOD
    val reviews: Int = 0,    // answers to due reviews
    val reviewsOk: Int = 0,
    val newItems: Int = 0,   // items encountered for the first time
    val xp: Int = 0,         // XP earned that day (#85)
    val seconds: Int = 0,    // time spent in lessons and sessions (#85)
)

/** What one device has added to the counters of [AppState], so that merging adds up and never counts twice (#210). */
@Serializable
data class Share(
    val xp: Int = 0,
    val lessons: Int = 0,
    val sessions: Int = 0,
    val perfectLessons: Int = 0,
    val days: Map<Long, DayStat> = emptyMap(),
)

/** Progress that belongs to one course (target language, ADR-0012). */
@Serializable
data class CourseProgress(
    val level: String = "A1",
    val placementDone: Boolean = false,
    /** Section tests ("A1#2") and final exams ("A1"), see [pl.lisio.app.logic.Exam]. */
    val exams: Map<String, ExamRecord> = emptyMap(),
    /** Most right answers in one speed round (#90). */
    val speedBest: Int = 0,
)

/** Result history of one test: best score in percent, whether it was ever passed, number of attempts. */
@Serializable
data class ExamRecord(val best: Int = 0, val passed: Boolean = false, val tries: Int = 0)

/** Mastery check of a unit (#119), see [pl.lisio.app.logic.Mastery]. */
@Serializable
data class UnitCheck(val due: Long = 0, val passed: Boolean = false, val tries: Int = 0)

@Serializable
data class AppState(
    var course: String = "en",                               // selected course (language code, see CourseCatalog)
    val courses: MutableMap<String, CourseProgress> = mutableMapOf(),
    var onboarded: Boolean = false,                          // first-run onboarding done (#81); set for existing users by migration 3→4
    var courseChosen: Boolean = false,                       // the learner picked a course (first-run picker shown)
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
    // ---- learning engine v2 ----
    val log: MutableList<Ans> = mutableListOf(),             // answer log
    val days: MutableMap<Long, DayStat> = mutableMapOf(),    // daily statistics (local day index)
    var newPerDay: Int = 30,                                 // soft daily limit of new items
    var hearts: Boolean = true,                              // false = no-hearts mode
    var freezes: Int = 0,                                    // streak freezes
    var freezeUsed: Int = 0,                                 // freezes used since the last notice
    val achievements: MutableMap<String, Long> = mutableMapOf(), // achievement id -> unlock time (ms), see Achievements
    var perfectLessons: Int = 0,                             // lessons finished without a mistake
    var levelsDone: Int = 0,                                 // levels (all units of a course level) finished
    val postponed: MutableSet<String> = mutableSetOf(),      // listening / speaking tasks put off, "listen|en.w.cat" (#113)
    val checks: MutableMap<String, UnitCheck> = mutableMapOf(), // mastery checks by unit id (#119)
    val situations: MutableSet<String> = mutableSetOf(),     // finished real-life situations by id (#121)
    val met: MutableSet<String> = mutableSetOf(),            // extra sentences already met in reviews (#117)
    val voiceBannerClosed: MutableSet<String> = mutableSetOf(), // courses whose "missing voice" message was closed (#109)
    var theme: String = "system",                            // "system" | "light" | "dark" (#86)
    var language: String = "system",                         // interface: "system" | "pl" | "en" (#228), see AppLanguage
    // ---- merging with other devices (#210), see StateMerge ----
    var device: String = "",                                 // the installation that adds to the counters above
    val others: MutableMap<String, Share> = mutableMapOf(),  // device id -> its part of the counters; the rest is from this device
    val changed: MutableMap<String, Long> = mutableMapOf(),  // when a value was last changed (ms), see Changes
    val frozen: MutableSet<Long> = mutableSetOf(),           // days saved by a streak freeze
    var resets: Int = 0,                                     // how often the progress was started again
    var schemaVersion: Int = StateMigrations.CURRENT,        // saved state format version (see StateMigrations)
) {
    // Item memory, done, log and writes are shared maps: their keys carry the language prefix (ADR-0004).
    // XP, streak, goal and settings are shared by all courses on purpose (ADR-0012).

    /** Progress of the selected course; empty when it was only opened. */
    val progress: CourseProgress get() = courses[course] ?: CourseProgress()

    fun changeProgress(change: CourseProgress.() -> CourseProgress) { courses[course] = progress.change() }

    fun changeDay(day: Long, change: DayStat.() -> DayStat) { days[day] = (days[day] ?: DayStat()).change() }

    var level: String
        get() = progress.level
        set(value) = changeProgress { copy(level = value) }

    var placementDone: Boolean
        get() = progress.placementDone
        set(value) = changeProgress { copy(placementDone = value) }
}

private const val API_KEY = "api-key"
private const val DEVICE_ID = "device-id"

/**
 * Holds the app state, persists it and notifies Compose about changes (version counter).
 */
class Store(private val platform: PlatformServices) {
    // everything is unlocked from the start only for people who work on the app; saved progress keeps its setting (#236)
    private val loaded = StateStorage.load(platform.storage, fresh = { AppState(unlockAll = platform.debugBuild) })
    private var current: AppState = loaded.state
    private var saved = Changes.facts(current)

    /**
     * The app state. Reading it also reads [version], so every composable that uses the state
     * recomposes after a change, even when its parameters did not change (strong skipping).
     */
    var state: AppState
        get() = current.also { version }
        private set(value) { current = value }

    /** Set when saved progress could not be read; the raw data was kept (see [StateStorage]). Reported once. */
    var loadProblem: LoadProblem? = loaded.problem
        private set

    /** A newer app version saved the progress: nothing is written over it, and the app only asks for an update (#170). */
    val needsUpdate: Boolean = loaded.problem == LoadProblem.NEWER_VERSION

    /** The key of the AI service. It is not a part of the progress, so it is in no copy, backup or later sync (#185). */
    var apiKey: String
        get() = platform.secrets.getString(API_KEY).orEmpty().also { version }
        set(value) {
            if (value.isBlank()) platform.secrets.remove(API_KEY) else platform.secrets.putString(API_KEY, value)
            version++
        }

    /** Returns the load problem once, so it is not reported again after a course switch. */
    fun consumeLoadProblem(): LoadProblem? = loadProblem.also { loadProblem = null }

    /** Changes after every modification; the UI reads it to recompose. */
    var version by mutableIntStateOf(0)
        private set

    /** True while the newest progress is not saved: the learner is told once, and every next save tries again (#167). */
    var saveFailed by mutableStateOf(false)
        private set

    init {
        Shares.moveTo(current, deviceId())
        // earlier versions saved the key together with the progress; the next save writes the progress without it
        if (loaded.secret != null) {
            if (loaded.secret.isNotBlank() && apiKey.isEmpty()) apiKey = loaded.secret
            save()
        }
    }

    /** Kept with the secrets: a backup restored on another phone brings the progress, but not the identity of the old one. */
    private fun deviceId(): String = platform.secrets.getString(DEVICE_ID)
        ?: Uuid.random().toHexString().also { platform.secrets.putString(DEVICE_ID, it) }

    private fun save() {
        saved = Changes.stamp(state, saved, platform.nowMillis())
        if (!needsUpdate) saveFailed = !worked { platform.storage.putString(StateStorage.KEY, StateStorage.encode(state)) }
        version++
    }

    /** Call when the app goes to the background: the last chance to save, and Android tells only here that writing failed. */
    fun flush() {
        if (saveFailed) save()
        if (!worked { platform.storage.flush() }) saveFailed = true
    }

    private inline fun worked(write: () -> Boolean): Boolean = try { write() } catch (_: Exception) { false }

    /**
     * The only way to change the progress: [block] and saving it are one step, so nothing waits unsaved (#256).
     * Things that belong together, like the counters and the points of a finished lesson, go into one block.
     */
    fun <T> update(block: AppState.() -> T): T = state.block().also { save() }

    /** Goes on with [next], the progress joined with that of other devices. Its dates are right already and are not renewed. */
    fun replace(next: AppState) {
        state = next
        saved = Changes.facts(next)
        save()
    }

    /** Removes the progress with all its copies and starts with the onboarding, which asks for the goal and the reminder again. Settings stay. */
    fun reset() {
        val keep = state
        state = AppState(
            course = keep.course, unlockAll = keep.unlockAll, goal = keep.goal,
            newPerDay = keep.newPerDay, hearts = keep.hearts,
            audio = keep.audio, sound = keep.sound, speak = keep.speak, useMic = keep.useMic, theme = keep.theme, language = keep.language,
            device = keep.device, resets = keep.resets + 1,
            changed = keep.changed.filterKeys { it == Changes.SETTINGS }.toMutableMap(),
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
        update { Streak.roll(this, today()) }
    }

    companion object {
        const val DAY_MS = 86_400_000L
    }
}
