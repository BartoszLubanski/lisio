package pl.lisio.app.platform

/**
 * Platform-dependent services. Each platform (Android, iOS) provides its own implementation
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

    /** Daily reminders. */
    val reminders: Reminders

    /** True in debug builds. Features that are not ready for release (e.g. AI, ADR-0006) are shown only then. */
    val debugBuild: Boolean

    /** Short sound after an answer. */
    fun beep(ok: Boolean)

    /** Current time in ms since the epoch (UTC). */
    fun nowMillis(): Long

    /** Time zone offset in ms (for computing local days). */
    fun tzOffsetMillis(): Long
}

interface Tts {
    /** False when the device has no voice for the current language; exercises then use their non-audio variants. */
    val available: Boolean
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
    fun putString(key: String, value: String)
}

interface Reminders {
    val available: Boolean
    /** Schedules a daily reminder at the given hour (0–23). */
    fun schedule(hour: Int, title: String, body: String)
    fun cancel()
}
