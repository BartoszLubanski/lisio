package pl.lisio.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.lisio.app.logic.Streak
import pl.lisio.app.logic.XpResult
import pl.lisio.app.platform.PlatformServices

/** Stan pamięci jednego elementu (słowo / zdanie / pytanie gramatyczne). */
@Serializable
data class Mem(
    var b: Int = 0,          // „pudełko” 0–7
    var due: Long = 0,       // kiedy powtórzyć (ms)
    var last: Long = 0,      // ostatnia odpowiedź (ms)
    var n: Int = 0,          // liczba odpowiedzi
    var bad: Int = 0,        // liczba błędów
    var lastOk: Boolean? = null,
    var f: Long = 0,         // pierwsze spotkanie (ms); 0 = zapis sprzed silnika v2
)

/** Wpis dziennika odpowiedzi (ostatnie [pl.lisio.app.logic.Journal.LOG_MAX] odpowiedzi). */
@Serializable
data class Ans(
    val k: String,           // klucz elementu
    val x: String,           // kod ćwiczenia (Ex.code)
    val g: Int,              // ocena: 0 = AGAIN, 1 = HARD, 2 = GOOD
    val r: Boolean,          // powtórka zaległego elementu (wrócił po przerwie)
    val b: Int,              // pudełko przed odpowiedzią
    val t: Long,             // czas (ms)
)

/** Statystyki jednego dnia lokalnego. */
@Serializable
data class DayStat(
    var answers: Int = 0,
    var good: Int = 0,       // HARD + GOOD
    var reviews: Int = 0,    // odpowiedzi na zaległe powtórki
    var reviewsOk: Int = 0,
    var newItems: Int = 0,   // elementy spotkane pierwszy raz
)

@Serializable
data class AppState(
    var level: String = "A1",
    val done: MutableSet<String> = mutableSetOf(),          // "A1|unit|lesson"
    val mem: MutableMap<String, Mem> = mutableMapOf(),       // "w|A1|unit|i", "s|…", "g|…"
    val writes: MutableMap<String, String> = mutableMapOf(), // teksty „napisz o sobie”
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
    // ---- silnik nauki v2 ----
    val log: MutableList<Ans> = mutableListOf(),             // dziennik odpowiedzi
    val days: MutableMap<Long, DayStat> = mutableMapOf(),    // statystyki dzienne (indeks dnia lokalnego)
    var newPerDay: Int = 30,                                 // miękki limit nowych elementów dziennie
    var hearts: Boolean = true,                              // false = tryb bez serc
    var freezes: Int = 0,                                    // ochrony serii
    var freezeUsed: Int = 0,                                 // ile ochron zużyto od ostatniego komunikatu
)

/**
 * Trzyma stan aplikacji, zapisuje go i powiadamia Compose o zmianach (licznik version).
 */
class Store(private val platform: PlatformServices) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    var state: AppState = load()
        private set

    /** Zmienia się po każdej modyfikacji – UI czyta tę wartość, żeby się odświeżyć. */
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

    /** Wywołać przy starcie: zeruje dzienne XP, a przerwaną serię ratuje ochroną albo zeruje. */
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
