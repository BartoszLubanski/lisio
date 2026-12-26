package pl.lisio.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import pl.lisio.app.logic.Streak
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.platform.PlatformServices
import kotlin.uuid.Uuid

// The state and its records do not change: every rule returns the next state, and [Store] keeps the newest one (#254, #258).
// The files with rules are marked with MustUseReturnValues: the compiler warns when a next state is thrown away.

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

/** All progress and settings of the learner. */
@Serializable
@MustUseReturnValues
data class AppState(
    val course: String = "en",                               // selected course (language code, see CourseCatalog)
    val courses: Map<String, CourseProgress> = emptyMap(),
    val onboarded: Boolean = false,                          // first-run onboarding done (#81); set for existing users by migration 3→4
    val courseChosen: Boolean = false,                       // the learner picked a course (first-run picker shown)
    val done: Set<String> = emptySet(),                      // "A1|unit|lesson"
    val mem: Map<String, Mem> = emptyMap(),                  // "w|A1|unit|i", "s|…", "g|…"
    val writes: Map<String, String> = emptyMap(),            // "write about yourself" texts
    val xp: Int = 0,
    val streak: Int = 0,
    val lastDay: Long = -1,
    val dayXp: Int = 0,
    val dayIdx: Long = -1,
    val goal: Int = 20,
    val audio: Boolean = true,
    val sound: Boolean = true,
    val speak: Boolean = true,
    val useMic: Boolean = true,
    val lessons: Int = 0,
    val sessions: Int = 0,
    val unlockAll: Boolean = true,
    val reminder: Boolean = false,
    val reminderHour: Int = 18,
    // ---- learning engine v2 ----
    val log: List<Ans> = emptyList(),                        // answer log
    val days: Map<Long, DayStat> = emptyMap(),               // daily statistics (local day index)
    val newPerDay: Int = 30,                                 // soft daily limit of new items
    val hearts: Boolean = true,                              // false = no-hearts mode
    val freezes: Int = 0,                                    // streak freezes
    val freezeUsed: Int = 0,                                 // freezes used since the last notice
    val achievements: Map<String, Long> = emptyMap(),        // achievement id -> unlock time (ms), see Achievements
    val perfectLessons: Int = 0,                             // lessons finished without a mistake
    val levelsDone: Int = 0,                                 // levels (all units of a course level) finished
    val postponed: Set<String> = emptySet(),                 // listening / speaking tasks put off, "listen|en.w.cat" (#113)
    val checks: Map<String, UnitCheck> = emptyMap(),         // mastery checks by unit id (#119)
    val situations: Set<String> = emptySet(),                // finished real-life situations by id (#121)
    val met: Set<String> = emptySet(),                       // extra sentences already met in reviews (#117)
    val voiceBannerClosed: Set<String> = emptySet(),         // courses whose "missing voice" message was closed (#109)
    val theme: String = "system",                            // "system" | "light" | "dark" (#86)
    val language: String = "system",                         // language to learn in until a course is chosen: "system" | "pl" | "en", see [appLanguage]
    // ---- merging with other devices (#210), see StateMerge ----
    val device: String = "",                                 // the installation that adds to the counters above
    val others: Map<String, Share> = emptyMap(),             // device id -> its part of the counters; the rest is from this device
    val changed: Map<String, Long> = emptyMap(),             // when a value was last changed (ms), see Changes
    val frozen: Set<Long> = emptySet(),                      // days saved by a streak freeze
    val resets: Int = 0,                                     // how often the progress was started again
    val schemaVersion: Int = StateMigrations.CURRENT,        // saved state format version (see StateMigrations)
) {
    // Item memory, done, log and writes are shared maps: their keys carry the language prefix (ADR-0004).
    // XP, streak, goal and settings are shared by all courses on purpose (ADR-0012).

    /** Progress of the selected course; empty when it was only opened. */
    val progress: CourseProgress get() = courses[course] ?: CourseProgress()
    val level: String get() = progress.level
    val placementDone: Boolean get() = progress.placementDone

    /**
     * The language of the whole app, a value of [pl.lisio.app.ui.AppLanguage]: the one the chosen course is explained in (ADR-0016).
     * It follows the course, so the two cannot differ after signing in on another device.
     */
    val appLanguage: String get() = CourseCatalog.find(course)?.from?.takeIf { courseChosen } ?: language

    fun withProgress(change: CourseProgress.() -> CourseProgress): AppState = copy(courses = courses + (course to progress.change()))
    fun withLevel(level: String): AppState = withProgress { copy(level = level) }
    fun withDay(day: Long, change: DayStat.() -> DayStat): AppState = copy(days = days + (day to (days[day] ?: DayStat()).change()))
}

/** What a rule gives back when it has more to say than the next [state]. */
data class Changed<out T>(val state: AppState, val result: T)

private const val API_KEY = "api-key"
private const val DEVICE_ID = "device-id"

/**
 * Holds the newest progress and saves it. Compose sees every change, because [state] is a snapshot state.
 */
class Store(private val platform: PlatformServices) {
    // everything is unlocked from the start only for people who work on the app; saved progress keeps its setting (#236)
    private val loaded = StateStorage.load(platform.storage, fresh = { AppState(unlockAll = platform.debugBuild) })

    /** The progress as it is now. It does not change: after an [update] read it again. */
    var state: AppState by mutableStateOf(Shares.moveTo(loaded.state, deviceId()))
        private set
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
        if (loaded.secret != null) {
            if (loaded.secret.isNotBlank() && apiKey.isEmpty()) changeApiKey(loaded.secret)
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

    private inline fun worked(write: () -> Boolean): Boolean = try { write() } catch (_: Exception) { false }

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

    /** Removes the progress with all its copies and starts with the onboarding, which asks for the goal and the reminder again. Settings stay. */
    fun reset() {
        val keep = state
        state = AppState(
            course = keep.course, unlockAll = keep.unlockAll, goal = keep.goal,
            newPerDay = keep.newPerDay, hearts = keep.hearts,
            audio = keep.audio, sound = keep.sound, speak = keep.speak, useMic = keep.useMic, theme = keep.theme, language = keep.appLanguage,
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
