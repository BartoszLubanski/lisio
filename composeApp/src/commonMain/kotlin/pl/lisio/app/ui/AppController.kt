package pl.lisio.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pl.lisio.app.ai.ClaudeClient
import pl.lisio.app.data.Store
import pl.lisio.app.logic.ExerciseFactory
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.PlacementTest
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.model.Course
import pl.lisio.app.platform.PlatformServices

sealed class Screen {
    data object Home : Screen()
    data object Lesson : Screen()
    data class Done(val result: LessonResult) : Screen()
    data class Reader(val unit: Int) : Screen()
    data class Chat(val unit: Int) : Screen()
    data class Write(val unit: Int) : Screen()
}

enum class Tab(val icon: String, val label: String) {
    Learn("🏠", "Nauka"), Train("🏋️", "Trening"), Grammar("📘", "Gramatyka"), Words("📖", "Słówka"), Profile("🦊", "Profil")
}

val LESSON_NAMES = listOf("Gramatyka", "Nowe słowa I", "Nowe słowa II", "Zdania", "Powtórka", "Historyjka")
val LESSON_ICONS = listOf("📘", "🌱", "🌿", "💬", "🔁", "📖")
val LESSON_DESC = listOf(
    "Objaśnienie reguły, częsty błąd, ciekawostka i ćwiczenia",
    "Poznajesz pierwsze 5 słówek",
    "Poznajesz kolejne 5 słówek",
    "Słówka w zdaniach, słuchanie i mówienie",
    "Trudniejsze zadania + powtórka z wcześniejszych części",
    "Dialog do posłuchania i pytania o treść",
)
const val LESSONS_PER_UNIT = 6

data class LevelInfo(val id: String, val name: String, val ready: Boolean)
val LEVELS = listOf(
    LevelInfo("A1", "Początkujący", true), LevelInfo("A2", "Podstawowy", false), LevelInfo("B1", "Średni", false),
    LevelInfo("B2", "Śr. zaawansowany", false), LevelInfo("C1", "Zaawansowany", false), LevelInfo("C2", "Biegły", false),
)

/** Ties together course data, state, platform services and navigation. */
class AppController(val platform: PlatformServices, val courseA1: Course) {
    val store = Store(platform)
    val ai = ClaudeClient { store.state.apiKey }

    var screen by mutableStateOf<Screen>(Screen.Home)
    var tab by mutableStateOf(Tab.Learn)
    var lesson by mutableStateOf<LessonController?>(null)
    var toast by mutableStateOf<String?>(null)

    init {
        store.rollDay()
        val used = store.state.freezeUsed
        if (used > 0) {
            toast = "🧊 Ochrona serii uratowała Twoją serię (${store.state.streak} dni)!"
            store.update { freezeUsed = 0 }
        }
    }

    val st get() = store.state
    /** Course for the current level (null = level not available yet). */
    val course: Course? get() = if (st.level == "A1") courseA1 else null
    fun now() = platform.nowMillis()
    val audioOn get() = platform.tts.available && st.audio
    val micOn get() = platform.stt.available && st.useMic

    fun factory(c: Course = course ?: courseA1) = ExerciseFactory(c, st, audioOn, now())

    // ---------- progress ----------
    fun isDone(ui: Int, l: Int) = "${st.level}|$ui|$l" in st.done
    fun unitDone(ui: Int) = (0 until LESSONS_PER_UNIT).all { isDone(ui, it) }
    fun available(ui: Int, l: Int): Boolean {
        if (st.unlockAll || isDone(ui, l)) return true
        val g = ui * LESSONS_PER_UNIT + l
        if (g == 0) return true
        return isDone((g - 1) / LESSONS_PER_UNIT, (g - 1) % LESSONS_PER_UNIT)
    }
    fun firstOpen(): Pair<Int, Int>? {
        val c = course ?: return null
        for (ui in c.units.indices) for (l in 0 until LESSONS_PER_UNIT) if (!isDone(ui, l)) return ui to l
        return null
    }
    fun dueCount(): Int = course?.let { Memory.dueKeys(st, it, now()).size } ?: 0
    fun mistakeCount(): Int = course?.let { Memory.mistakeKeys(st, it).size } ?: 0
    fun learnedCount(): Int = course?.let { Memory.levelKeys(st, it).size } ?: 0
    fun newToday(): Int = Journal.newToday(st, store.today())
    fun overNewLimit(): Boolean = Planner.overNewLimit(newToday(), st.newPerDay)

    /** Daily planner recommendation (the "Learn" button). */
    fun plan(): Plan = Planner.recommend(dueCount(), newToday(), st.newPerDay, firstOpen())

    fun startPlan(p: Plan = plan()) {
        when (p) {
            is Plan.Review -> startSession(SessionKind.REVIEW)
            is Plan.Lesson -> startLesson(p.unit, p.lesson)
            Plan.Rest -> startSession(if (audioOn) SessionKind.LISTEN else SessionKind.GRAMMAR)
            Plan.LevelDone -> startSession(SessionKind.REVIEW)
        }
    }

    fun showToast(msg: String) { toast = msg }

    // ---------- starting lessons / sessions ----------
    fun startLesson(ui: Int, l: Int) {
        val c = course ?: return
        val f = factory(c)
        var steps = f.lesson(ui, l)
        // warm-up before vocabulary lessons: 3 due items from other units
        if (l in 1..4) steps = f.warmUp(ui) + steps
        lesson = LessonController(this, steps, LessonMode.Lesson(ui, l, replay = isDone(ui, l)))
        screen = Screen.Lesson
    }

    fun startSession(kind: SessionKind) {
        val c = course ?: return
        val f = factory(c)
        if (kind == SessionKind.PLACEMENT) {
            val test = PlacementTest(c.units.size)
            val first = f.placementQuestion(test.currentUnit, test.step)
            lesson = LessonController(this, listOf(first), LessonMode.Placement(test))
            screen = Screen.Lesson
            return
        }
        val steps = f.session(kind)
        if (steps.isEmpty()) {
            showToast(if (kind == SessionKind.MISTAKES) "Nie masz błędów do poprawy 🎉" else "Najpierw ukończ kilka lekcji – słówka trafią do powtórek")
            return
        }
        lesson = LessonController(this, steps, LessonMode.Session(kind))
        screen = Screen.Lesson
    }

    fun goHome() {
        platform.tts.stop()
        platform.stt.cancel()
        lesson = null
        screen = Screen.Home
    }

    fun applyReminder() {
        if (st.reminder && platform.reminders.available) {
            platform.reminders.schedule(st.reminderHour, "Czas na naukę z Lisio! 🦊", "Twoje słówka czekają na powtórkę – wystarczy 5 minut.")
        } else platform.reminders.cancel()
    }
}
