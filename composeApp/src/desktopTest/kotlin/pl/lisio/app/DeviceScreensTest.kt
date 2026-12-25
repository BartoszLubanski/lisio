package pl.lisio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Memory
import pl.lisio.app.platform.*
import pl.lisio.app.ui.*

/** The same screens at real window sizes, from a small phone to a desktop, in both themes and with a larger font (#144, #145). */
class DeviceScreensTest : ScreenShots() {
    /** The start of the path and the middle of a topic at every size, in both themes and with a larger font (#144). */
    @Test fun pathOnRealDevices() {
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            val start = app(theme)
            val busy = busy(theme)
            for (d in Device.entries) {
                device("path-start", d, theme) { HomeScreen(start) }
                device("path-busy", d, theme) { HomeScreen(busy) }
            }
            for (d in listOf(Device.SMALL, Device.S24)) device("path-busy", d, theme, font = 1.5f) { HomeScreen(busy) }
        }
    }

    @Test fun topicSheetOnRealDevices() {
        val a = app()
        repeat(2) { a.st.done += Memory.lessonKey(course, 0, it) }
        a.topic = 0 to null
        for (d in Device.entries) device("topic", d, ThemeMode.LIGHT) { HomeScreen(a) }
        device("topic", Device.SMALL, ThemeMode.DARK, font = 1.5f) { HomeScreen(a) }
        val locked = app(ThemeMode.DARK)
        locked.topic = 5 to null
        device("topic-locked", Device.S24, ThemeMode.DARK) { HomeScreen(locked) }
    }

    /** The other tabs, the map and the level choice for a learner in the middle of the course. */
    @Test fun tabsOnRealDevices() {
        val a = busy(ThemeMode.LIGHT)
        val b = busy(ThemeMode.DARK)
        for (tab in Tab.entries - Tab.Learn) {
            val name = "tab-${tab.name.lowercase()}"
            a.tab = tab; b.tab = tab
            for (d in listOf(Device.SMALL, Device.S24, Device.BIG_TABLET)) device(name, d, ThemeMode.LIGHT) { HomeScreen(a) }
            device(name, Device.S24, ThemeMode.DARK) { HomeScreen(b) }
            device(name, Device.SMALL, ThemeMode.LIGHT, font = 1.5f) { HomeScreen(a) }
            shot("full-$name", width = 360, height = 2400) { HomeScreen(a) }
        }
        device("map", Device.S24, ThemeMode.LIGHT) { CourseMapScreen(a) }
        device("map", Device.S24, ThemeMode.DARK) { CourseMapScreen(b) }
        device("levels", Device.S24, ThemeMode.LIGHT) { Box(Modifier.fillMaxSize()) { LevelSheet(a) {} } }
    }

    /** Picture and text answers before and after the check (#145). */
    @Test fun lessonOnRealDevices() {
        for ((name, wanted) in listOf<Pair<String, (Ex) -> Boolean>>("pick" to { it is Ex.Pick }, "mc" to { it is Ex.Mc })) everywhere("lesson-$name") { a ->
            val lc = androidx.compose.runtime.remember {
                a.startLesson(20, 1)
                assertNotNull(a.lesson).also { lc -> while (!wanted(lc.current)) answer(lc, true) }
            }
            LessonScreen(a, lc)
        }
        everywhere("lesson-wrong") { a ->
            val lc = androidx.compose.runtime.remember {
                a.startLesson(20, 1)
                assertNotNull(a.lesson).also { lc ->
                    while (lc.current !is Ex.Pick) answer(lc, true)
                    val w = (lc.current as Ex.Pick).w
                    lc.submit(false, answer = "${w.en} – ${w.pl}", mnemonicWord = w)
                }
            }
            LessonScreen(a, lc)
        }
    }

    /** Results, moments and the other full-screen pages (#145). */
    @Test fun pagesOnRealDevices() {
        val points = listOf("Potrafię się przywitać i pożegnać o każdej porze dnia", "Potrafię grzecznie podziękować, poprosić i przeprosić")
        val done = LessonResult(raw("Bezbłędnie!"), raw("Seria: 23 dni"), 15, 100, 252, art = "greetings", words = course.units[0].words.take(6))
        everywhere("done") { DoneScreen(it, done) }
        everywhere("done-topic") { DoneScreen(it, done.copy(words = emptyList(), cando = points, candoConfirmed = true)) }
        everywhere("done-review") { DoneScreen(it, done.copy(kind = ResultKind.REVIEW, art = ScreenArt.REVIEW, tasks = 12, firstTry = 10)) }
        everywhere("goal") { GoalReachedScreen(it) {} }
        everywhere("badge") { AchievementUnlockedScreen(it, "streak_7") {} }
        everywhere("exam-intro") { a -> ExamScreen(a, androidx.compose.runtime.remember { ExamSession(a, 0, List(20) { pl.lisio.app.logic.ExamQuestion(pl.lisio.app.logic.ExamSkill.GRAMMAR, "?", "!") }) }) }
        everywhere("welcome") { OnboardingScreen(it) }
        everywhere("courses") { CoursePickerScreen(it) }
        everywhere("stats") { StatsScreen(it) }
        everywhere("achievements") { a -> a.st.achievements["first_lesson"] = 1L; a.st.achievements["words_25"] = 2L; AchievementsScreen(a) }
        everywhere("word") { WordDetailScreen(it, 3, 0) }
    }

    /** Every section has its own landscape. */
    @Test fun sectionStarts() {
        val a = app()
        val b = app(ThemeMode.DARK)
        course.sections.forEachIndexed { i, units ->
            for (x in listOf(a, b)) { x.pathFocus = units.first; device("section-${i + 1}", Device.S24, x.st.theme) { HomeScreen(x) } }
        }
    }

    /** Messages about a missing voice: on Home, in the profile, in a lesson and in the exam (#109). */
    @Test fun missingVoiceOnRealDevices() {
        fun silent(theme: String, guide: VoiceGuide = VoiceGuide.ANDROID) = app(theme, services = FakeServices(voice = VoiceStatus.MISSING_DATA, guide = guide))
        fun at(name: String, content: @androidx.compose.runtime.Composable (AppController) -> kotlin.Unit) {
            for (d in Device.entries) device(name, d, ThemeMode.LIGHT) { content(silent(ThemeMode.LIGHT)) }
            device(name, Device.S24, ThemeMode.DARK) { content(silent(ThemeMode.DARK)) }
            device(name, Device.SMALL, ThemeMode.LIGHT, font = 1.5f) { content(silent(ThemeMode.LIGHT)) }
        }
        at("voice-home") { HomeScreen(it) }
        for (guide in VoiceGuide.entries) for (d in listOf(Device.SMALL, Device.S24)) device("voice-sheet-${guide.name.lowercase()}", d, ThemeMode.LIGHT) { VoiceSheet(silent(ThemeMode.LIGHT, guide)) }
        device("voice-sheet-android", Device.S24, ThemeMode.DARK) { VoiceSheet(silent(ThemeMode.DARK)) }
        device("voice-sheet-android", Device.SMALL, ThemeMode.LIGHT, font = 1.5f) { VoiceSheet(silent(ThemeMode.LIGHT)) }
        shot("voice-profile", width = 360, height = 2400) { HomeScreen(silent(ThemeMode.LIGHT).also { it.tab = Tab.Profile }) }
        val a = silent(ThemeMode.LIGHT)
        a.startLesson(20, 1)
        val lc = assertNotNull(a.lesson)
        while (lc.current !is Ex.Mc) answer(lc, true)
        device("voice-lesson", Device.S24, ThemeMode.LIGHT) { LessonScreen(a, lc) }
        device("voice-exam", Device.S24, ThemeMode.LIGHT) { ExamScreen(a, ExamSession(a, null, List(20) { pl.lisio.app.logic.ExamQuestion(pl.lisio.app.logic.ExamSkill.GRAMMAR, "?", "!") })) }
    }

    /** The message goes away as soon as the voice is there, without a restart (#109). */
    @Test fun voiceMessageFollowsTheStatus() {
        val services = FakeServices(voice = VoiceStatus.MISSING_DATA)
        val a = app(services = services)
        a.voiceHelp = true
        shot("voice-installed", width = Device.S24.w, height = Device.S24.h, midway = { services.voice = VoiceStatus.READY }) { VoiceSheet(a) }
        kotlin.test.assertFalse(a.voiceHelp)
    }

    /** The frame around the screens must not squeeze their pictures into a phone-like column. */
    @Test fun appFillsAWideWindow() {
        shot("app-welcome-wide", width = Device.WIDE.w, height = Device.WIDE.h) { App(FakeServices()) }
        val picture = ImageIO.read(File(out, "app-welcome-wide.png"))
        assertNotEquals(picture.getRGB(Device.WIDE.w - 10, 300), picture.getRGB(10, 300), "only the ground at both edges")
    }
}
