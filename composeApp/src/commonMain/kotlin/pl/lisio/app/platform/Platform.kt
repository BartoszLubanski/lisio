package pl.lisio.app.platform

/**
 * Platform-dependent services. Each platform (Android, iOS, desktop, web) provides its own implementation
 * and passes it to App(), so all logic and UI stay in common code.
 */
interface PlatformServices {
    val name: String

    /** Text-to-speech. */
    val tts: Tts

    /** Speech recognition. available = false when the system does not support it. */
    val stt: SpeechInput

    /** Simple key-value store for saving progress. */
    val storage: KeyValueStore

    /** Values that must stay on this device, apart from the progress: never in copies, in system backups or in a later sync (#185). */
    val secrets: KeyValueStore

    /** Daily reminders. */
    val reminders: Reminders

    /** True in debug builds. Features that are not ready for release (e.g. AI, ADR-0006) are shown only then. */
    val debugBuild: Boolean

    /** What this build offers around the account. */
    val accounts: Accounts get() = if (debugBuild) Accounts.ALL else Accounts.NONE

    /** A hardware keyboard is the norm here, so its shortcuts are worth showing. */
    val hasKeyboard: Boolean get() = false

    /** A screen reader is on: the app must not talk over it, only the "listen" buttons speak then. Not known on desktop and web. */
    val screenReader: Boolean get() = false

    /** The system asks for less motion. */
    val reducedMotion: Boolean get() = false

    /** The form for signing in when it is not drawn by the app, only in a browser. */
    val signInPage: SignInPage? get() = null

    /** Short sound after an answer. */
    fun beep(ok: Boolean)

    /** Current time in ms since the epoch (UTC). */
    fun nowMillis(): Long

    /** Time zone offset in ms (for computing local days). */
    fun tzOffsetMillis(): Long
}

/**
 * The account in a build (#241). A hidden button is not a lock: the web key of the server is public by design, so creating accounts
 * is really closed only in the console of the server.
 */
enum class Accounts {
    /** Nothing about it is shown, and nothing is sent. */
    NONE,

    /** For people who created their account in another build. */
    SIGN_IN,
    ALL,
}

/** Whether the device can read texts in the current language (#109). */
enum class VoiceStatus {
    /** The check is still running. Almost every device has a voice, so the app acts as if this one had it too. */
    CHECKING,
    READY,

    /** The language is supported, but its voice has to be downloaded first. */
    MISSING_DATA,

    /** No speech engine, or the engine does not know the language. */
    NOT_SUPPORTED,
    ;

    val missing: Boolean get() = this == MISSING_DATA || this == NOT_SUPPORTED
}

/** Which written steps for adding a voice fit this device. */
enum class VoiceGuide { ANDROID, IOS, WINDOWS, MACOS, LINUX, WEB }

interface Tts {
    /** Backed by Compose state, so the screens follow it when a voice is installed or the check ends. */
    val status: VoiceStatus

    /** False when the device has no voice for the current language; exercises then use their non-audio variants. */
    val available: Boolean get() = !status.missing
    val guide: VoiceGuide

    /** There is probably a system screen to open, see [openVoiceSettings]. */
    val opensVoiceSettings: Boolean get() = guide == VoiceGuide.ANDROID

    /** Looks for a missing voice again; called whenever the learner comes back to the app. */
    fun refresh()

    /** Opens the system screen where a voice can be downloaded. False when there is none to open; show the [guide] then. */
    fun openVoiceSettings(): Boolean

    /** Voice language as a BCP 47 tag (e.g. "en-US", "es-ES"), from the course LanguageProfile. */
    fun setLanguage(tag: String)
    fun speak(text: String, slow: Boolean = false, pitch: Float = 1f)
    fun stop()

    /** True while a text passed to [speak] is being read; lets the exam read a dialogue line by line. */
    val speaking: Boolean
}

interface SpeechInput {
    val available: Boolean

    /** Recognition language as a BCP 47 tag, from the course LanguageProfile. */
    fun setLanguage(tag: String)

    /** Listens to one utterance in the current language. Returns the recognition alternatives, or null (error / no permission). */
    fun listen(onResult: (List<String>?) -> kotlin.Unit)
    fun cancel()
}

interface KeyValueStore {
    fun getString(key: String): String?

    /** False when the value was not saved and the old one is still there. Some systems write later and always answer true, see [flush]. */
    fun putString(key: String, value: String): Boolean

    fun remove(key: String)

    /** Waits until everything is really on the disk; false when it is not. */
    fun flush(): Boolean = true
}

interface Reminders {
    val available: Boolean

    /**
     * Schedules a daily reminder at the given hour (0–23) and asks for the permission when needed. [onResult] gets false when
     * notifications are not allowed.
     */
    fun schedule(hour: Int, title: String, body: String, onResult: (allowed: Boolean) -> kotlin.Unit)
    fun cancel()
}
