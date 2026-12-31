package pl.lisio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.lisio.app.data.Mem
import pl.lisio.app.data.Store
import pl.lisio.app.logic.AnswerOutcome
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.MistakeType
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.platform.*
import pl.lisio.app.ui.*
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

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
        repeat(2) { a.store.update { st -> st.copy(done = st.done + Memory.lessonKey(course, 0, it)) } }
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
            a.nav.home(tab)
            b.nav.home(tab)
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
        for ((name, wanted) in listOf<Pair<String, (Ex) -> Boolean>>("pick" to { it is Ex.Pick }, "mc" to { it is Ex.Mc })) {
            everywhere("lesson-$name") { a ->
                val lc = androidx.compose.runtime.remember {
                    a.startLesson(20, 1)
                    assertNotNull(a.lesson).also { lc -> while (!wanted(lc.current)) answer(lc, true) }
                }
                LessonScreen(a, lc)
            }
        }
        everywhere("lesson-wrong") { a ->
            val lc = androidx.compose.runtime.remember {
                a.startLesson(20, 1)
                assertNotNull(a.lesson).also { lc ->
                    while (lc.current !is Ex.Pick) answer(lc, true)
                    val w = (lc.current as Ex.Pick).w
                    lc.submit(false, answer = "${w.text} – ${w.translation}", mnemonicWord = w)
                }
            }
            LessonScreen(a, lc)
        }
    }

    /** Results, moments and the other full-screen pages (#145). */
    @Test fun pagesOnRealDevices() {
        val points = listOf(
            "Potrafię się przywitać i pożegnać o każdej porze dnia",
            "Potrafię grzecznie podziękować, poprosić i przeprosić",
        )
        val done = LessonResult(
            raw("Bezbłędnie!"),
            raw("Seria: 23 dni"),
            15,
            100,
            252,
            art = "greetings",
            words = course.units[0].words.take(6),
        )
        everywhere("done") { DoneScreen(it, done) }
        everywhere("done-topic") { DoneScreen(it, done.copy(words = emptyList(), cando = points, candoConfirmed = true)) }
        everywhere("done-review") { DoneScreen(it, done.copy(kind = ResultKind.REVIEW, art = ScreenArt.REVIEW, tasks = 12, firstTry = 10)) }
        everywhere("goal") { GoalReachedScreen(it) {} }
        everywhere("badge") { AchievementUnlockedScreen(it, "streak_7") {} }
        everywhere("exam-intro") { a ->
            ExamScreen(
                a,
                androidx.compose.runtime.remember {
                    ExamSession(a, 0, List(20) { pl.lisio.app.logic.ExamQuestion(pl.lisio.app.logic.ExamSkill.GRAMMAR, "?", "!") })
                },
            )
        }
        everywhere("welcome") { OnboardingScreen(it) }
        everywhere("courses") { CoursePickerScreen(it) }
        everywhere("plan") { planned("en", "B1").let { level -> CoursePlanScreen(level, plan(level)) {} } }
        everywhere("stats") { StatsScreen(it) }
        everywhere("achievements") { a ->
            a.store.update { st -> st.copy(achievements = st.achievements + ("first_lesson" to 1L)) }
            a.store
                .update { st ->
                    st.copy(achievements = st.achievements + ("words_25" to 2L))
                }
            AchievementsScreen(a)
        }
        everywhere("word") { WordDetailScreen(it, 3, 0) }
    }

    /** The speed round (#90): rules, a question, a mistake, the result with a record and the words to review. */
    @Test fun speedRound() {
        fun open(a: AppController) = a.also { it.startSpeedRound() }.let { assertNotNull(it.speed) }
        everywhere("speed-intro") { a -> SpeedRoundScreen(a, androidx.compose.runtime.remember { open(a) }) }
        everywhere("speed-run") { a ->
            SpeedRoundScreen(
                a,
                androidx.compose.runtime.remember {
                    open(a).also { s ->
                        s.started = true
                        repeat(3) {
                            s.pick(s.question.right)
                            s.tick(400)
                        }
                    }
                },
            )
        }
        val a = busy(ThemeMode.LIGHT)
        val s = open(a)
        s.started = true
        a.answerSpeedRound(s, s.question.right)
        s.tick(400)
        shot("speed-wrong", width = Device.S24.w, height = Device.S24.h, midway = { a.answerSpeedRound(s, (s.question.right + 1) % 4) }) {
            SpeedRoundScreen(a, s)
        }
        // the longest meanings of the course
        val long = SpeedSession(
            course,
            listOf("best friend", "colleague").map { en -> course.units.flatMap { it.words }.first { it.text == en }.id },
        ).also { it.started = true }
        for (d in listOf(Device.SMALL, Device.S24)) device("speed-long", d, ThemeMode.LIGHT) { SpeedRoundScreen(a, long) }
        while (!s.finished) s.tick(1000)
        a.finishSpeedRound(s)
        val result = (a.screen as Screen.Done).result
        assertEquals(1, assertNotNull(result.speed).right)
        assertEquals(1, a.st.progress.speedBest)
        everywhere("speed-done") {
            DoneScreen(
                it,
                result.copy(goalHit = false, achievements = emptyList(), speed = SpeedResult(17, 9, 14, course.units[2].words.take(3))),
            )
        }
        val fresh = app()
        fresh.startSpeedRound()
        kotlin.test.assertNull(fresh.speed, "nothing to play with yet")
        assertNotNull(fresh.toast)
    }

    /** Answers right until the task [wanted] is on the screen. */
    private fun until(lc: LessonViewModel, wanted: (Ex) -> Boolean) {
        repeat(30) {
            if (wanted(lc.current)) return
            if (lc.current is Ex.Flash) {
                lc.turnCard()
                lc.rate(Grade.GOOD)
            } else {
                answer(lc, true)
            }
        }
        error("the task did not come up")
    }

    /** Review with flashcards (#96): the card, the answer with ratings, an honest "no" that costs no heart, the result. */
    @Test fun flashcards() {
        fun review(a: AppController): LessonViewModel {
            a.store.update { st -> st.copy(log = emptyList(), mem = st.mem.mapValues { it.value.copy(due = a.now() + 9 * Memory.DAY) }) }
            course.units[2].words.forEach {
                a.store.update { st ->
                    st.copy(mem = st.mem + (it.id to Mem(b = 3, due = 0, last = a.now() - 5 * Memory.DAY, lastOk = true)))
                }
            }
            a.startSession(SessionKind.REVIEW)
            return assertNotNull(a.lesson).also { lc -> until(lc) { it is Ex.Flash } }
        }
        everywhere("flash-front") { a -> LessonScreen(a, androidx.compose.runtime.remember { review(a) }) }
        everywhere("flash-back") { a -> LessonScreen(a, androidx.compose.runtime.remember { review(a).also { it.turnCard() } }) }

        val a = busy(ThemeMode.LIGHT)
        val lc = review(a)
        val card = lc.current as Ex.Flash
        val done = lc.correct
        lc.rate(Grade.EASY)
        assertEquals(card, lc.current, "no rating before the answer was seen")
        lc.turnCard()
        lc.rate(Grade.AGAIN)
        assertEquals(5, lc.hearts)
        assertEquals(done, lc.correct)
        until(lc) { it == card }
        lc.turnCard()
        shot("flash-again", width = Device.S24.w, height = Device.S24.h) { LessonScreen(a, lc) }
        lc.rate(Grade.GOOD)
        val result = (a.screen as Screen.Done).result
        assertEquals(result.tasks - 1, result.firstTry)
        val (before, after) = assertNotNull(result.memory)
        assertEquals(before.sum(), after.sum())
        kotlin.test.assertTrue(after[4] > before[4])
        everywhere("done-review-memory") { DoneScreen(it, result.copy(goalHit = false, achievements = emptyList())) }
    }

    /** Mistakes session (#96): the earlier answer above the task, only until it is answered. */
    @Test fun earlierMistake() {
        fun mistakes(a: AppController): LessonViewModel {
            a.store.update { st -> st.copy(mem = st.mem.mapValues { it.value.copy(lastOk = true) }) }
            val s = course.units[8].sent[0]
            a.store.update { st -> st.copy(mem = st.mem + (s.id to Mem(b = 1, last = a.now(), lastOk = false))) }
            val outcome = AnswerOutcome(wasNew = false, wasReview = false, boxBefore = 2, boxAfter = 1)
            a.store.update {
                Journal
                    .record(
                        it, s.id, pl.lisio.app.logic.ExerciseKind.WRITE, Grade.AGAIN, outcome, a.now() - Memory.DAY, 0,
                        MistakeType.ARTICLE_MISSING,
                        s.text
                            .replace(" the ", " ")
                            .replace(" a ", " ") + " yes",
                    )
            }
            a.startSession(SessionKind.MISTAKES)
            return assertNotNull(a.lesson)
        }
        everywhere("mistake-earlier") { a -> LessonScreen(a, androidx.compose.runtime.remember { mistakes(a) }) }
        val a = busy(ThemeMode.LIGHT)
        val lc = mistakes(a)
        val task = lc.current
        assertNotNull(lc.earlierMistake)
        lc.submit(false, answer = "x", yours = "y")
        assertNotNull(lc.earlierMistake, "the task does not jump when the feedback comes up")
        lc.next()
        until(lc) { it == task }
        kotlin.test.assertNull(lc.earlierMistake)
    }

    /** Every section has its own landscape. */
    @Test fun sectionStarts() {
        val a = app()
        val b = app(ThemeMode.DARK)
        course.sections.forEachIndexed { i, units ->
            for (x in listOf(a, b)) {
                x.pathFocus = units.first
                device("section-${i + 1}", Device.S24, x.st.theme) { HomeScreen(x) }
            }
        }
    }

    /** Messages about a missing voice: on Home, in the profile, in a lesson and in the exam (#109). */
    @Test fun missingVoiceOnRealDevices() {
        fun silent(theme: String, guide: VoiceGuide = VoiceGuide.ANDROID) = app(
            theme,
            services = FakeServices(voice = VoiceStatus.MISSING_DATA, guide = guide),
        )
        fun at(name: String, content: @androidx.compose.runtime.Composable (AppController) -> kotlin.Unit) {
            for (d in Device.entries) device(name, d, ThemeMode.LIGHT) { content(silent(ThemeMode.LIGHT)) }
            device(name, Device.S24, ThemeMode.DARK) { content(silent(ThemeMode.DARK)) }
            device(name, Device.SMALL, ThemeMode.LIGHT, font = 1.5f) { content(silent(ThemeMode.LIGHT)) }
        }
        at("voice-home") { HomeScreen(it) }
        for (guide in VoiceGuide.entries) {
            for (d in listOf(Device.SMALL, Device.S24)) {
                device("voice-sheet-${guide.name.lowercase()}", d, ThemeMode.LIGHT) { VoiceSheet(silent(ThemeMode.LIGHT, guide)) }
            }
        }
        device("voice-sheet-android", Device.S24, ThemeMode.DARK) { VoiceSheet(silent(ThemeMode.DARK)) }
        device("voice-sheet-android", Device.SMALL, ThemeMode.LIGHT, font = 1.5f) { VoiceSheet(silent(ThemeMode.LIGHT)) }
        shot("voice-profile", width = 360, height = 2400) { HomeScreen(silent(ThemeMode.LIGHT).also { it.nav.home(Tab.Profile) }) }
        val a = silent(ThemeMode.LIGHT)
        a.startLesson(20, 1)
        val lc = assertNotNull(a.lesson)
        while (lc.current !is Ex.Mc) answer(lc, true)
        device("voice-lesson", Device.S24, ThemeMode.LIGHT) { LessonScreen(a, lc) }
        device("voice-exam", Device.S24, ThemeMode.LIGHT) {
            ExamScreen(
                a,
                ExamSession(a, null, List(20) { pl.lisio.app.logic.ExamQuestion(pl.lisio.app.logic.ExamSkill.GRAMMAR, "?", "!") }),
            )
        }
    }

    /** The message goes away as soon as the voice is there, without a restart (#109). */
    @Test fun voiceMessageFollowsTheStatus() {
        val services = FakeServices(voice = VoiceStatus.MISSING_DATA)
        val a = app(services = services)
        a.voiceHelp = true
        shot("voice-installed", width = Device.S24.w, height = Device.S24.h, midway = { services.voice = VoiceStatus.READY }) {
            VoiceSheet(a)
        }
        kotlin.test.assertFalse(a.voiceHelp)
    }

    /** The frame around the screens must not squeeze them into a column with empty bars at the sides, also on a big monitor (#207). */
    @Test fun appFillsAWideWindow() {
        val home = FakeServices().also { Store(it).update { st -> st.copy(onboarded = true, courseChosen = true) } }
        for (d in listOf(Device.WIDE, Device.FULL_HD, Device.BIG_MONITOR)) {
            for ((name, services) in listOf("welcome" to FakeServices(), "home" to home)) {
                shot("app-$name-${d.name.lowercase()}", width = d.w, height = d.h) { App(services) }
                val picture = ImageIO.read(File(out, "app-$name-${d.name.lowercase()}.png"))
                assertNotEquals(
                    picture.getRGB(d.w - 10, d.h / 2),
                    picture.getRGB(10, d.h / 2),
                    "$name on $d: only the ground at both edges",
                )
            }
        }
    }

    /** A window bigger than the layouts are drawn for shows them enlarged; phones, tablets and laptops keep their size (#207). */
    @Test fun onlyBigMonitorsEnlarge() {
        for (d in Device.entries - Device.BIG_MONITOR) assertEquals(1f, windowScale(d.w.dp, d.h.dp), "$d")
        assertEquals(1.305f, windowScale(2560.dp, 1305.dp), .001f)
        assertEquals(1f, windowScale(3440.dp, 900.dp), "a low window would lose lines of text")
        assertEquals(2f, windowScale(7680.dp, 4320.dp))
    }

    /** Lesson, results and lists on a 2.5K monitor (#207). */
    @Test fun screensOnABigMonitor() {
        val a = busy(ThemeMode.DARK)
        val d = Device.BIG_MONITOR
        a.startLesson(20, 1)
        val lc = assertNotNull(a.lesson)
        until(lc) { it is Ex.Pick }
        device("lesson-pick", d, ThemeMode.DARK) { LessonScreen(a, lc) }
        a.nav.home(Tab.Words)
        device("tab-words", d, ThemeMode.DARK) { HomeScreen(a) }
        device("done", d, ThemeMode.DARK) {
            DoneScreen(
                a,
                LessonResult(
                    raw("Bezbłędnie!"),
                    raw("Seria: 23 dni"),
                    15,
                    100,
                    252,
                    art = "greetings",
                    words = course.units[0].words.take(6),
                ),
            )
        }
    }
}
