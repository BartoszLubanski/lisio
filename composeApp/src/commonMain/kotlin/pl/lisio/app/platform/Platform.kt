package pl.lisio.app.platform

/**
 * Usługi zależne od systemu. Każda platforma (Android, iOS) dostarcza własną implementację
 * i przekazuje ją do App(). Dzięki temu cała logika i UI zostają we wspólnym kodzie.
 */
interface PlatformServices {
    val name: String

    /** Lektor (text-to-speech). */
    val tts: Tts

    /** Rozpoznawanie mowy. available = false, gdy system go nie obsługuje. */
    val stt: SpeechInput

    /** Prosty magazyn klucz–wartość na zapis postępu. */
    val storage: KeyValueStore

    /** Codzienne przypomnienia. */
    val reminders: Reminders

    /** Krótki dźwięk po odpowiedzi. */
    fun beep(ok: Boolean)

    /** Aktualny czas w ms od epoki (UTC). */
    fun nowMillis(): Long

    /** Przesunięcie strefy czasowej w ms (do liczenia dni lokalnych). */
    fun tzOffsetMillis(): Long
}

interface Tts {
    val available: Boolean
    fun speak(text: String, slow: Boolean = false, pitch: Float = 1f)
    fun stop()
}

interface SpeechInput {
    val available: Boolean
    /** Słucha jednej wypowiedzi po angielsku. Zwraca listę wariantów rozpoznania albo null (błąd / brak zgody). */
    fun listen(onResult: (List<String>?) -> kotlin.Unit)
    fun cancel()
}

interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

interface Reminders {
    val available: Boolean
    /** Ustawia codzienne przypomnienie o danej godzinie (0–23). */
    fun schedule(hour: Int, title: String, body: String)
    fun cancel()
}
