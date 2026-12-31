package pl.lisio.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import pl.lisio.app.data.Ans
import pl.lisio.app.data.DayStat
import pl.lisio.app.data.Mem
import pl.lisio.app.data.SkillMem
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.ReadQuestion
import pl.lisio.app.ui.*
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pictures of the README (#296): `composeApp/build/screens/readme/`, twice as sharp as the other ones.
 * `scripts/readme_images.py` turns them into `docs/images`. The answers are typed and checked like in the app, so the pictures cannot show
 * what it does not do.
 */
class ReadmePicturesTest : ScreenShots() {
    /** The unit in its complete form, "Mój dzień". */
    private val unit = course.units.indexOfFirst { it.id == "en.u15.moj-dzien" }

    private inner class Page(private val theme: String, d: Device, content: @Composable () -> kotlin.Unit) : AutoCloseable {
        private val scene = TestScene(d.w * 2, d.h * 2, Density(2f)) { LisTheme(theme) { WindowFrame { content() } } }
        private var time = 0L

        init {
            settle()
        }

        fun settle() = repeat(20) {
            Thread.sleep(6)
            time += 60_000_000L
            scene.render(time)
        }
        fun type(text: String) {
            onMainThread {
                scene.spoken().first { SemanticsActions.SetText in it.config }.config[SemanticsActions.SetText].action!!(
                    AnnotatedString(text),
                )
            }
            settle()
        }
        fun tap(text: String) {
            val button = scene.spoken().firstOrNull { n ->
                SemanticsActions.OnClick in n.config && n.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text.startsWith(text) }
            }
            onMainThread { assertNotNull(button, "no button $text").config[SemanticsActions.OnClick].action!!() }
            settle()
        }
        fun click(x: Int, y: Int) {
            scene.click(Offset(x * 2f, y * 2f))
            settle()
        }
        fun scroll() = repeat(10) {
            scene.wheel(Offset(360f, 900f), 6f)
            settle()
        }
        fun save(name: String) {
            val folder = File(out, "readme").apply { mkdirs() }
            File(folder, "$name.png").writeBytes(assertNotNull(scene.render(time).encodeToData(EncodedImageFormat.PNG)).bytes)
        }
        override fun close() = scene.close()
    }

    private fun picture(
        name: String,
        theme: String = ThemeMode.LIGHT,
        d: Device = Device.S24,
        then: Page.() -> kotlin.Unit = {},
        content: @Composable () -> kotlin.Unit,
    ) = Page(theme, d, content).use {
        it.then()
        it.save(name)
    }

    /** Seven weeks of learning: the topic "Mój dzień" is open, most words are fresh and [waiting] tells whether a few wait for a review. */
    private fun learner(theme: String = ThemeMode.LIGHT, waiting: Boolean = true): AppController = app(theme).also { a ->
        val now = a.now()
        val today = a.store.today()
        val lessons = (0 until unit).flatMap { ui -> (0 until LESSONS_PER_UNIT).map { ui to it } } + (0..3).map { unit to it }
        val words = course.units.take(unit + 1).flatMap { it.words }.mapIndexed { i, w ->
            val box = 2 + i % 5
            val waits = waiting && i % 25 == 7
            w.id to Mem(
                b = box,
                due = if (waits) now - Memory.DAY else now + (1 + i % 9) * Memory.DAY,
                last = now - (if (waits) 20 else i % 4) * Memory.DAY,
                n = box + 1,
                lastOk = true,
                f = 1,
            )
        }
        val points = listOf(35, 20, 45, 30, 25, 55, 40, 20, 30, 15, 35, 25, 40, 20)
        val log = listOf("pick" to 9, "type" to 8, "dict" to 7, "speak" to 8).flatMap { (kind, right) ->
            (0..9).map {
                Ans(course.units[it].words[0].id, kind, if (it < right) 2 else 0, true, 2, now - it * 3_600_000L)
            }
        }
        a.store.update { st ->
            st.copy(
                done = lessons.mapTo(mutableSetOf()) { (ui, l) -> Memory.lessonKey(course, ui, l) }, mem = st.mem + words, log = log,
                xp = 1840, dayXp = 10, dayIdx = today, streak = 23, lastDay = today, lessons = lessons.size, sessions = 61,
                achievements = listOf(
                    "first_lesson",
                    "words_25",
                    "streak_7",
                    "perfect_lesson",
                    "first_unit",
                    "words_100",
                    "xp_1000",
                ).associateWith { 1L },
                days = (1..34).filter { it != 27 }.associate {
                    today - it to DayStat(
                        answers = 60,
                        good = 53,
                        reviews = 20,
                        reviewsOk = 17,
                        newItems = 8,
                        xp = points[it % points.size],
                        seconds = 420 + it % 5 * 60,
                    )
                } +
                    (today to DayStat(answers = 18, good = 16, reviews = 6, reviewsOk = 5, xp = 10, seconds = 260)),
            )
        }
        a.pathFocus = unit
    }

    private fun until(lc: LessonController, wanted: (Ex) -> Boolean) {
        repeat(30) { if (wanted(lc.current)) return else answer(lc, true) }
        error("the task did not come up")
    }

    private fun lesson(a: AppController, ui: Int, step: Int, wanted: (Ex) -> Boolean = { true }): LessonController {
        a.startLesson(ui, step)
        return assertNotNull(a.lesson).also { lc -> until(lc, wanted) }
    }

    @Test fun lessonFromPathToResult() {
        val a = learner()
        picture("path") { HomeScreen(a) }
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            picture("wide-path-$theme", theme, Device.WIDE) {
                HomeScreen(remembered { learner(theme, waiting = false) })
            }
        }
        picture("path-dark", ThemeMode.DARK) { HomeScreen(remembered { learner(ThemeMode.DARK) }) }
        val b = learner().also { it.topic = unit to null }
        picture("topic") { HomeScreen(b) }
        val c = learner()
        val pick = lesson(c, ANIMALS, 1) { it is Ex.Pick }
        picture("pick") { LessonScreen(c, pick) }
        picture("wide-pick", d = Device.WIDE) { LessonScreen(c, pick) }
        val points = course.units[unit].cando
        picture("done") {
            DoneScreen(
                a,
                LessonResult(
                    raw("Bezbłędnie!"),
                    raw("Seria: 23 dni"),
                    15,
                    100,
                    252,
                    art = course.units[unit].cover,
                    words = course.units[unit].words.take(6),
                ),
            )
        }
        picture("done-topic") {
            DoneScreen(
                a,
                LessonResult(
                    raw("Bezbłędnie!"),
                    raw("Seria: 23 dni"),
                    15,
                    100,
                    252,
                    art = course.units[unit].cover,
                    cando = points,
                    candoConfirmed = true,
                ),
            )
        }
    }

    /** A typed sentence with a mistake typical for Polish speakers, a conversation, speaking and what the app remembers about a word. */
    @Test fun usingTheLanguage() {
        val a = learner()
        val s = course.units[unit].sent.first { it.text == "He watches TV every evening." }
        a.store.update { st -> st.copy(mem = st.mem + (s.id to Mem(b = 2, last = 1, lastOk = true))) }
        val lc = LessonController(a, List(4) { Ex.Write(unit, s, key = s.id) }, LessonMode.Lesson(unit, 3, replay = false))
        picture("write", then = {
            type("He watch TV every evening")
            tap("Sprawdź")
            tap("Sprawdź")
        }) { LessonScreen(a, lc) }

        a.startSituation(1)
        val talk = assertNotNull(a.situation)
        runBlocking {
            talk.start()
            for (turn in course.tasks[1].turns.take(2)) {
                talk.answer(turn.model)
                talk.advance()
            }
            talk.answer(course.tasks[1].turns[2].model)
        }
        picture("conversation") { SituationScreen(a, talk) }

        val speaker = app(heard = "he watches TV")
        val say = LessonController(
            speaker,
            List(4) { Ex.Speak(unit, s, key = s.id, shadow = true) },
            LessonMode.Lesson(unit, 3, replay = false),
        )
        picture("speak", then = { click(180, 480) }) { LessonScreen(speaker, say) }

        val word = course.units[unit].words.first { it.text == "wake up" }
        val now = a.now()
        a.store.update { st ->
            st.copy(
                mem = st.mem + (
                    word.id to Mem(
                        b = 4,
                        due = now + 5 * Memory.DAY,
                        last = now - Memory.DAY,
                        n = 9,
                        bad = 1,
                        lastOk = true,
                        s = mapOf(
                            "r" to SkillMem(6, now - Memory.DAY),
                            "w" to SkillMem(4, now - 2 * Memory.DAY),
                            "h" to SkillMem(3, now - 3 * Memory.DAY),
                        ),
                    )
                    ),
            )
        }
        picture("word") { WordDetailScreen(a, unit, course.units[unit].words.indexOf(word)) }
    }

    /** What a unit in its complete form adds: a text, questions to it, the learner's own text and a test. */
    @Test fun completeUnit() {
        val a = learner()
        val text = lesson(a, unit, UnitSteps.READING)
        picture("text", then = { click(110, 235) }) { LessonScreen(a, text) }
        until(text) { (it as? Ex.TextQuestion)?.q?.kind == ReadQuestion.TRUE_FALSE }
        text.submit(true, soft = true)
        picture("text-question") { LessonScreen(a, text) }

        val b = learner()
        b.store.update {
            it.copy(
                writes =
                it.writes + (
                    course.units[unit].id to
                        "I get up at seven. I always drink tea. My brother don't eat breakfast. In the evening we watch TV and read books together."
                    ),
            )
        }
        val own = lesson(b, unit, UnitSteps.WRITING)
        picture("own-text", then = {
            tap("Porównaj")
            scroll()
        }) { LessonScreen(b, own) }

        val c = learner()
        c.store.update { it.copy(dayXp = 25) } // the goal of the day would cover the result
        c.startLesson(unit, UnitSteps.TEST)
        val questions = assertNotNull(c.exam).questions
        val test = ExamSession(c, null, questions, topic = unit).also { t ->
            t.started = true
            questions.forEachIndexed { i, q ->
                t.answer(if (i == 7) "x" else q.answer)
            }
        }
        assertTrue(assertNotNull(test.score).passed)
        picture("test") { ExamScreen(c, test) }
    }

    @Test fun progressAndChoice() {
        val a = learner()
        picture("stats") { StatsScreen(a) }
        picture("courses") { CoursePickerScreen(a) }
        a.nav.home(Tab.Train)
        picture("practice") { HomeScreen(a) }
    }

    @Composable private fun <T> remembered(make: () -> T): T = androidx.compose.runtime.remember { make() }

    private companion object {
        /** The unit "Zwierzęta": every word has a picture. */
        const val ANIMALS = 8
    }
}

/** The app in English, for somebody who learns Polish. */
class ReadmeEnglishPicturesTest : ScreenShots(CourseCatalog.all.first { it.from == "en" }) {
    @Test fun english() {
        val a = busy(ThemeMode.LIGHT)
        a.store.update { it.copy(xp = 180, streak = 6) }
        a.startLesson(1, 3)
        val folder = File(out, "readme").apply { mkdirs() }
        for ((name, content) in listOf<Pair<String, @Composable () -> kotlin.Unit>>(
            "english-path" to { HomeScreen(a) },
            "english-lesson" to { LessonScreen(a, a.lesson!!) },
        )) {
            val scene = TestScene(720, 1560, Density(2f)) {
                LisTheme(ThemeMode.LIGHT) { WindowFrame { WithLanguage(AppLanguage.ENGLISH) { content() } } }
            }
            scene.use { s ->
                repeat(25) {
                    Thread.sleep(6)
                    s.render(it * 60_000_000L)
                }
                File(folder, "$name.png").writeBytes(assertNotNull(s.render(26 * 60_000_000L).encodeToData(EncodedImageFormat.PNG)).bytes)
            }
        }
    }
}
