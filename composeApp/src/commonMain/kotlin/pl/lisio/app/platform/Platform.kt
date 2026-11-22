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
    val available: Boolean
    fun speak(text: String, slow: Boolean = false, pitch: Float = 1f)
    fun stop()
}

interface SpeechInput {
    val available: Boolean
    /** Listens to one utterance in English. Returns the recognition alternatives, or null (error / no permission). */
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
