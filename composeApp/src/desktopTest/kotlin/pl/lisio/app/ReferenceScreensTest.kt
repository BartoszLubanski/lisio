package pl.lisio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import pl.lisio.app.data.DayStat
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Mastery
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.ReadQuestion
import pl.lisio.app.ui.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Shows in a pull request what changed on the screens (#139). A few screens of every kind are drawn and compared with the pictures in
 * `src/desktopTest/references`.
 *
 * They are compared only where `LISIO_REFERENCES` names the folder: in CI, on Linux. Another system draws letters a bit differently.
 * How to accept a change: docs/09-conventions-and-testing.md, "Reference pictures of the screens".
 */
class ReferenceScreensTest : ScreenShots() {
    private class Drawn(
        val device: Device = Device.S24,
        val theme: String = ThemeMode.LIGHT,
        val font: Float = 1f,
        val language: String = AppLanguage.POLISH,
        val screen: () -> @Composable () -> kotlin.Unit,
    )

    /** Units "Zwierzęta" (every word has a picture) and "Mój dzień" (in its complete form). */
    private val animals = course.units.indexOfFirst { it.id == "en.u07.zwierzeta" }
    private val myDay = course.units.indexOfFirst { it.id == "en.u15.moj-dzien" }

    private val references = System.getenv("LISIO_REFERENCES")?.takeIf { it.isNotBlank() }?.let(::File)
    private val folder = File(out.parentFile, "reference-screens")
    private val drawnFolder = File(folder, "drawn")
    private val changedFolder = File(folder, "changed")

    /** The same moment, the same choices and no motion each time. */
    private fun still() = FakeServices().apply {
        stoppedAt = Instant.parse("2026-12-16T10:00:00Z").toEpochMilliseconds() // a Wednesday
        reducedMotion = true
    }

    private fun beginner(theme: String = ThemeMode.LIGHT) = app(theme, services = still(), rnd = Random(1))

    private fun learner(theme: String = ThemeMode.LIGHT) = busy(beginner(theme)).also { a ->
        val today = a.store.today()
        val day = DayStat(answers = 60, good = 53, reviews = 20, reviewsOk = 17, seconds = 420)
        a.store.update { st -> st.copy(days = (0..19).associate { today - it to day.copy(xp = 15 + it * 7 % 30) }) }
    }

    private fun home(theme: String = ThemeMode.LIGHT, change: AppController.() -> kotlin.Unit = {}): @Composable () -> kotlin.Unit {
        val a = learner(theme).apply(change)
        return { HomeScreen(a) }
    }

    /** Goes on in a lesson until the task that [wanted] accepts and then does [then]. */
    private fun lesson(
        ui: Int,
        step: Int,
        theme: String = ThemeMode.LIGHT,
        then: (LessonController) -> kotlin.Unit = {},
        wanted: (Ex) -> Boolean,
    ): @Composable () -> kotlin.Unit {
        val a = learner(theme)
        a.startLesson(ui, step)
        val lc = assertNotNull(a.lesson)
        while (!wanted(lc.current)) answer(lc, true)
        then(lc)
        return { LessonScreen(a, lc) }
    }

    private fun page(theme: String = ThemeMode.LIGHT, screen: @Composable (AppController) -> kotlin.Unit): @Composable () -> kotlin.Unit {
        val a = learner(theme)
        return { screen(a) }
    }

    private fun conversation(): @Composable () -> kotlin.Unit {
        val a = learner()
        a.startSituation(1)
        val talk = assertNotNull(a.situation)
        runBlocking {
            talk.start()
            talk.answer(course.tasks[1].turns[0].model)
        }
        return { SituationScreen(a, talk) }
    }

    private fun examStart(): @Composable () -> kotlin.Unit {
        val a = learner()
        a.startExam(0)
        val exam = assertNotNull(a.exam)
        return { ExamScreen(a, exam) }
    }

    private fun result() = LessonResult(
        raw("Bezbłędnie!"),
        raw("Seria: 23 dni"),
        15,
        100,
        252,
        art = "greetings",
        words = course.units[0].words.take(6),
    )

    private fun screens(): Map<String, Drawn> = mapOf(
        "path" to Drawn { home() },
        "path-dark" to Drawn(theme = ThemeMode.DARK) { home(ThemeMode.DARK) },
        "path-small-large-font" to Drawn(Device.SMALL, font = 1.5f) { home() },
        "path-tablet" to Drawn(Device.BIG_TABLET) { home() },
        "path-wide" to Drawn(Device.WIDE) { home() },
        "path-start" to Drawn { beginner().let { a -> { HomeScreen(a) } } },
        "path-english" to Drawn(language = AppLanguage.ENGLISH) { home() },
        "topic" to Drawn { home { topic = 0 to null } },
        "practice" to Drawn { home { nav.home(Tab.Train) } },
        "grammar" to Drawn { home { nav.home(Tab.Grammar) } },
        "words" to Drawn { home { nav.home(Tab.Words) } },
        "profile" to Drawn { home { nav.home(Tab.Profile) } },
        "profile-dark" to Drawn(theme = ThemeMode.DARK) { home(ThemeMode.DARK) { nav.home(Tab.Profile) } },
        "lesson-pick" to Drawn { lesson(animals, 1) { it is Ex.Pick } },
        "lesson-pick-wide" to Drawn(Device.WIDE) { lesson(animals, 1) { it is Ex.Pick } },
        "lesson-choose-dark" to Drawn(theme = ThemeMode.DARK) { lesson(animals, 1, ThemeMode.DARK) { it is Ex.Mc } },
        "lesson-right" to Drawn { lesson(animals, 1, then = { it.submit(true) }) { it is Ex.Pick } },
        "lesson-wrong" to Drawn {
            lesson(animals, 1, then = { lc ->
                val w = (lc.current as Ex.Pick).w
                lc.submit(false, answer = "${w.text} – ${w.translation}", mnemonicWord = w)
            }) { it is Ex.Pick }
        },
        "lesson-pairs" to Drawn { lesson(animals, 1) { it is Ex.Match } },
        "lesson-text-question" to
            Drawn { lesson(myDay, UnitSteps.READING) { (it as? Ex.TextQuestion)?.q?.kind == ReadQuestion.TRUE_FALSE } },
        "conversation" to Drawn { conversation() },
        "exam-start" to Drawn { examStart() },
        "result" to Drawn { page { DoneScreen(it, result()) } },
        "result-dark" to Drawn(theme = ThemeMode.DARK) { page(ThemeMode.DARK) { DoneScreen(it, result()) } },
        "goal-reached" to Drawn { page { GoalReachedScreen(it) {} } },
        "achievement" to Drawn { page { AchievementUnlockedScreen(it, "streak_7") {} } },
        "statistics" to Drawn { page { StatsScreen(it) } },
        "word" to Drawn { page { WordDetailScreen(it, 3, 0) } },
        "courses" to Drawn { page { CoursePickerScreen(it) } },
        "welcome" to Drawn { beginner().let { a -> { OnboardingScreen(a) } } },
    )

    /** Draws until nothing moves any more. While the picture is not the [expected] one, a text or a drawing may still be loading. */
    private fun draw(screen: Drawn, expected: BufferedImage?): BufferedImage {
        val content = screen.screen()
        val scene = TestScene(screen.device.w, screen.device.h, Density(1f, screen.font)) {
            LisTheme(screen.theme) {
                CompositionLocalProvider(LocalCalm provides true) {
                    WindowFrame { WithLanguage(screen.language) { Box(Modifier.fillMaxSize()) { content() } } }
                }
            }
        }
        return scene.use {
            var last = ByteArray(0)
            var same = 0
            var frame = 0
            var picture: BufferedImage? = null
            var end = MAX_FRAMES
            while (frame < end) {
                Thread.sleep(FRAME_MS)
                val bytes = assertNotNull(scene.render(frame++ * 60_000_000L).encodeToData(EncodedImageFormat.PNG)).bytes
                same = if (bytes.contentEquals(last)) same + 1 else 0
                last = bytes
                if (same < STILL_FRAMES) continue
                picture = ImageIO.read(bytes.inputStream())
                if (expected == null || !PictureDifference(expected, picture).visible) break
                if (end == MAX_FRAMES) end = frame + LATE_FRAMES
            }
            picture ?: ImageIO.read(last.inputStream())
        }
    }

    @Test fun screensLookLikeTheirReferences() {
        for (f in listOf(drawnFolder, changedFolder)) f.apply { mkdirs() }.listFiles()?.forEach(File::delete)
        val screens = screens()
        val changes = screens.mapNotNull { (name, screen) ->
            val expected = references?.resolve("$name.png")?.takeIf(File::exists)?.let(ImageIO::read)
            val now = draw(screen, expected)
            ImageIO.write(now, "png", File(drawnFolder, "$name.png"))
            val difference = expected?.let { PictureDifference(it, now) }
            when {
                references == null -> null
                difference == null -> "$name: new, it has no reference yet"
                !difference.visible -> null
                else -> {
                    ImageIO.write(difference.sideBySide(), "png", File(changedFolder, "$name.png"))
                    "$name: %.2f%% of the picture changed".format(java.util.Locale.ROOT, difference.percent)
                }
            }
        }
        val gone = references?.list().orEmpty().filter { it.endsWith(".png") && it.removeSuffix(".png") !in screens }
        val report = changes + gone.map { "${it.removeSuffix(".png")}: the reference is not used any more" }
        if (report.isNotEmpty()) File(folder, "changes.md").writeText(report.joinToString("\n", postfix = "\n") { "- $it" })
        assertTrue(
            report.isEmpty(),
            "Screens changed. If this is intended, accept the new pictures with scripts/accept_screens.py:\n${report.joinToString("\n")}",
        )
    }

    /** What the comparison has to notice, and what not. */
    @Test fun aChangedButtonColourIsNoticed() {
        fun button(color: androidx.compose.ui.graphics.Color?) = draw(
            Drawn(Device.SMALL) { { Btn3D("Dalej", color = color ?: C.Primary) {} } },
            expected = null,
        )
        val before = button(null)
        assertEquals(0, PictureDifference(before, button(null)).pixels, "the same screen is drawn the same")
        val changed = PictureDifference(before, button(LightColors.primary.run { copy(red = red + 0.03f) }))
        assertTrue(changed.visible, "${changed.pixels} pixels")
        assertTrue(PictureDifference(before, before.getSubimage(0, 0, before.width, before.height - 1)).visible, "another size")
    }

    private companion object {
        const val FRAME_MS = 6L
        const val STILL_FRAMES = 20
        const val MAX_FRAMES = 500
        const val LATE_FRAMES = 60
    }
}
