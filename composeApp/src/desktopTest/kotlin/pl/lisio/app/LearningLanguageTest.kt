package pl.lisio.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.Json
import pl.lisio.app.data.AppState
import pl.lisio.app.data.StateStorage
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Plan
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.ui.*
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The language the learner learns in decides the texts of the whole app and the courses (ADR-0016). */
class LearningLanguageTest : ScreenShots() {
    private val polish = CourseCatalog.all.first { it.id == "pl-en" }
    private val polishCourse: Course = polish.levels.first().file.let { path ->
        val f = listOf("src/commonMain/composeResources/$path", "composeApp/src/commonMain/composeResources/$path").map(::File).first {
            it
                .exists()
        }
        Json { ignoreUnknownKeys = true }.decodeFromString(Course.serializer(), f.readText())
    }

    private val SemanticsNode.words: String
        get() = (
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
            ).joinToString(
            " ",
        )

    /** The whole app in a window, driven by the texts on the screen. */
    private inner class Phone(private val scene: TestScene, private val services: FakeServices) {
        private var frame = 0L
        val state: AppState get() = StateStorage.load(services.storage).state
        val texts: List<String> get() = scene.spoken().map { it.words }.filter { it.isNotEmpty() }
        fun sees(text: String) = texts.any { text in it }

        /** Can the course of [language] be chosen? The planned ones only have a plan to look at. */
        fun offers(language: String) = texts.any { it.startsWith(language) && ("Course taught" in it || "Kurs po" in it) }

        /** Courses are read in the background, so this waits for [text]. */
        fun waitFor(text: String) {
            repeat(200) {
                if (sees(text)) return settle()
                step()
            }
            error("no \"$text\" among $texts")
        }
        private fun step() {
            Thread.sleep(10)
            scene.render(++frame * 60_000_000L)
        }
        fun settle() = repeat(12) { step() }
        fun tap(text: String) {
            waitFor(text)
            val node = scene.spoken().first { text in it.words && it.config.contains(SemanticsActions.OnClick) }
            assertTrue(assertNotNull(node.config[SemanticsActions.OnClick].action)(), text)
            settle()
        }

        fun top(text: String) = scene.spoken().first { text in it.words }.boundsInRoot.top

        /** Down the page until [text] is in the middle of the window. */
        fun scrollTo(text: String) {
            repeat(60) {
                if (top(text) in 200f..500f) return
                scene.wheel(Offset(180f, 400f), 2f)
                settle()
            }
            error("\"$text\" is not on this page")
        }

        /** Is [text] above [other]? */
        fun above(text: String, other: String) = scene.spoken().let { all ->
            all.last { text in it.words }.boundsInRoot.bottom <= all.last { other in it.words }.boundsInRoot.top
        }
        fun picture(name: String) = File(out, "learning-$name.png").writeBytes(
            assertNotNull(scene.render(++frame * 60_000_000L).encodeToData()).bytes,
        )
    }

    private fun phone(services: FakeServices = FakeServices(), device: Device = Device.S24, check: Phone.() -> kotlin.Unit) =
        TestScene(device.w, device.h) { App(services) }.use { Phone(it, services).check() }

    @Test fun theFirstStartOffersOnlyCoursesInTheChosenLanguage() = phone {
        tap("Zacznij")
        waitFor("Czego chcesz się uczyć?")
        assertTrue(sees("Mówię po polsku") && sees("I speak English"), "$texts") // the same in every language
        assertTrue(sees("Angielski") && sees("Hiszpański") && sees("Kurs po polsku") && !sees("Polski"), "$texts")
        picture("first-pl")

        tap("I speak English") // the courses below change at once
        waitFor("What do you want to learn?")
        assertTrue(offers("Polish") && sees("Course taught in English") && sees("A1, 3 units so far") && !offers("Spanish"), "$texts")
        assertTrue(sees("Mówię po polsku"), "$texts")
        picture("first-en")
        tap("Next")
        tap("Next")
        waitFor("Greetings")
        picture("path-en")
        assertEquals("pl-en" to "en", state.course to state.appLanguage)
        assertTrue(sees("Learn") && sees("Profile"), "$texts")
        assertFalse(texts.any { it in listOf("Nauka", "Ucz się", "Profil") }, "$texts")
    }

    /** Both languages and all courses are seen without scrolling, also on the smallest phone. */
    @Test fun theChoiceFitsOnEveryScreen() = listOf(Device.SMALL, Device.WIDE).forEach { d ->
        phone(device = d) {
            tap("Zacznij")
            waitFor("Kurs po polsku")
            picture("first-${d.name.lowercase()}")
            assertTrue(above("I speak English", "Angielski Kurs") && above("Hiszpański", "Dalej"), d.name)
        }
    }

    /** The topics of a course that does not exist yet can be read before the first lesson, and nothing is chosen by that (ADR-0018). */
    @Test fun aPlannedCourseShowsItsTopicsAndIsNotChosen() = phone {
        tap("Zacznij")
        tap("Hiszpański")
        assertFalse(offers("Niemiecki"), "$texts")
        tap("Niemiecki A1")
        waitFor("1 · Powitania")
        assertTrue(sees("Lekcji jeszcze nie ma") && sees("48 · Plany na przyszłość"), "$texts")
        picture("plan-first")
        tap("Wróć")
        tap("Dalej") // the course picked before is still picked
        tap("Dalej")
        waitFor("Profil")
        assertEquals("es", state.course)

        tap("Profil")
        scrollTo("Angielski B1")
        val place = top("Angielski B1")
        tap("Angielski B1")
        waitFor("48 · Własny artykuł")
        picture("plan-profile")
        tap("Wróć")
        waitFor("Kurs i język")
        assertEquals(place, top("Angielski B1"), "the profile stays where it was")
        assertEquals("es", state.course)
    }

    @Test fun profileChangesTheLanguageAndTheCourses() = phone {
        tap("Zacznij")
        tap("Hiszpański")
        tap("Dalej")
        tap("Dalej")
        tap("Profil")
        assertEquals("es" to "pl", state.course to state.appLanguage)

        tap("I speak English") // the only course in English opens at once
        waitFor("Greetings")
        assertEquals("pl-en" to "en", state.course to state.appLanguage)
        tap("Profile")
        waitFor("Course and language")
        picture("profile-en")
        assertFalse(offers("Spanish"), "$texts")

        tap("Mówię po polsku") // nothing learned there yet, so the learner chooses
        waitFor("Czego chcesz się uczyć?")
        picture("picker-pl")
        assertTrue(sees("Angielski") && sees("Hiszpański"), "$texts")
        assertFalse(state.courseChosen)
        tap("Angielski")
        waitFor("Profil")
        assertEquals("en" to "pl", state.course to state.appLanguage)
    }

    private fun answered(st: AppState, key: String, time: Long) = Memory.answer(st, key, Grade.GOOD, Effort.RECALL, time).state

    @Test fun theLearnerGoesBackToTheCourseUsedLast() {
        val a = app()
        a.store.update { st ->
            val start = st.copy(course = "pl-en", courseChosen = true)
            answered(
                answered(answered(start, "en.w.mother", a.now() - 3000), "es.w.la-madre", a.now() - 2000),
                "pl-en.w.mama",
                a.now() - 1000,
            )
        }
        a.learnIn("pl")
        assertEquals("es" to "pl", a.st.course to a.st.appLanguage)
        assertEquals(3, a.st.mem.size)
        a.learnIn("en")
        assertEquals("pl-en" to "en", a.st.course to a.st.appLanguage)
    }

    /** Before #284 the two were separate settings: the course decides now, so nobody loses the place where they learn. */
    @Test fun theChosenCourseDecidesTheLanguage() {
        val chosen = AppState(onboarded = true, courseChosen = true)
        assertEquals("pl", chosen.copy(course = "en", language = "en").appLanguage)
        assertEquals("en", chosen.copy(course = "pl-en", language = "pl").appLanguage)
        assertEquals("system", AppState().appLanguage)
        assertEquals("en", AppState(language = "en").appLanguage)
    }

    @Test fun startingAgainKeepsTheLanguage() {
        val store = Store(FakeServices())
        store.update { it.copy(onboarded = true, courseChosen = true, course = "pl-en") }
        store.reset()
        assertEquals("en", store.state.appLanguage)
    }

    /** Three units are not a level: no "level completed", no achievement for it and no placement test. */
    @Test fun theEndOfAnUnfinishedCourseIsNotTheEndOfALevel() {
        val services = FakeServices()
        val store = Store(services).apply { update { it.copy(onboarded = true, courseChosen = true, course = "pl-en") } }
        val a = AppController(services, store, polish, polishCourse)
        val all = polishCourse.units.indices.flatMap { ui -> (0 until LESSONS_PER_UNIT).map { ui to it } }
        store.update { st -> st.copy(done = all.dropLast(1).mapTo(mutableSetOf()) { (ui, l) -> Memory.lessonKey(polishCourse, ui, l) }) }
        a.startLesson(all.last().first, all.last().second)
        var steps = 0
        while (a.screen == Screen.Lesson && steps++ < 200) answer(assertNotNull(a.lesson), ok = true)
        val result = (a.screen as Screen.Done).result
        assertFalse(result.courseDone)
        assertEquals(0, a.st.levelsDone)
        assertEquals(null, a.firstOpen())

        store.update { it.copy(postponed = emptySet(), mem = emptyMap()) } // the next days, with nothing to review
        assertEquals(Plan.LevelDone, a.plan())
        for (d in listOf(Device.SMALL, Device.S24, Device.WIDE)) {
            device("beta-end", d, ThemeMode.LIGHT) {
                WithLanguage("en") {
                    a.nav.home()
                    a.pathFocus = polishCourse.units.lastIndex
                    HomeScreen(a)
                }
            }
        }
        TestScene(Device.S24.w, 6000) { LisTheme { WithLanguage("en") { HomeScreen(a) } } }.use { scene ->
            repeat(25) {
                Thread.sleep(5)
                scene.render(it * 60_000_000L)
            }
            val texts = scene.spoken().map { it.words }
            assertTrue(texts.any { "More units are on the way" in it }, "$texts")
            assertFalse(texts.any { "Level completed" in it || "End of level" in it || "Take a 3-minute test" in it }, "$texts")
        }
    }
}
