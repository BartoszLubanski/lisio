package pl.lisio.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.Bitmap
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.SpeedRound
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.ui.*
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Rules that every screen has to keep (#238): names, kinds, sizes and headings for screen readers, a large font, a keyboard. */
class AccessibilityTest : ScreenShots() {
    private val SemanticsNode.words: String
        get() = (
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
            ).joinToString(
            " ",
        )

    /** Every screen and every kind of task; tall windows show the whole page. */
    private fun screens(look: (name: String, height: Int, content: @Composable () -> kotlin.Unit) -> kotlin.Unit) {
        val a = busy(ThemeMode.LIGHT)
        for (tab in Tab.entries) {
            a.nav.home(tab)
            look("tab $tab", if (tab == Tab.Learn) 780 else 2600) { HomeScreen(a) }
        }
        val sheet = app().also { it.topic = 0 to null }
        look("topic", 780) { HomeScreen(sheet) }
        look("map", 780) { CourseMapScreen(a) }
        look("levels", 780) { LevelSheet(a) {} }
        look("welcome", 780) { OnboardingScreen(app()) }
        look("courses", 780) { CoursePickerScreen(a) }
        look("plan", 780) { planned().let { CoursePlanScreen(it, plan(it)) {} } }
        look("statistics", 2000) { StatsScreen(a) }
        look("achievements", 2000) { AchievementsScreen(a) }
        look("word", 1600) { WordDetailScreen(a, 3, 0) }
        a.nav.start(Screen.Reader(3))
        look("grammar", 2600) { Root(a) }
        a.nav.home()
        val done = LessonResult(
            raw("Bezbłędnie!"),
            raw("Seria: 23 dni"),
            15,
            100,
            252,
            art = "greetings",
            words = course.units[0].words.take(6),
        )
        look("result", 780) { DoneScreen(a, done) }
        look("result of a part", 780) {
            DoneScreen(
                a,
                done.copy(
                    words = emptyList(),
                    cando = listOf("Potrafię się przywitać i pożegnać o każdej porze dnia"),
                    candoConfirmed = true,
                ),
            )
        }
        look("goal", 780) { GoalReachedScreen(a) {} }
        look("badge", 780) { AchievementUnlockedScreen(a, "streak_7") {} }
        val fast = busy(ThemeMode.LIGHT)
        val round = SpeedSession(course, SpeedRound.known(fast.st, course), Random(1))
        look("speed round, start", 780) { SpeedRoundScreen(fast, round) }
        round.started = true
        look("speed round", 780) { SpeedRoundScreen(fast, round) }
        val seen = mutableSetOf<String>()
        val complete = course.units.indexOfFirst { it.read != null }
        val steps =
            (0 until LESSONS_PER_UNIT).flatMap { listOf(3 to it, 20 to it) } +
                listOf(UnitSteps.READING, UnitSteps.WRITING).map { complete to it }
        for ((unit, lesson) in steps) {
            val x = busy(ThemeMode.LIGHT).also { it.startLesson(unit, lesson) }
            val lc = x.lesson ?: continue
            var n = 0
            while (x.screen is Screen.Lesson && n++ < 60) {
                val kind = lc.current::class.simpleName!! + ((lc.current as? Ex.TextQuestion)?.q?.kind ?: "")
                if (seen.add(kind)) look("task $kind", 780) { LessonScreen(x, lc) }
                if (lc.current is Ex.Flash) {
                    lc.turnCard()
                    lc.rate(Grade.GOOD)
                } else {
                    answer(lc, true)
                }
            }
        }
        for (kind in listOf(SessionKind.REVIEW, SessionKind.GRAMMAR, SessionKind.LISTEN, SessionKind.SPEAK)) {
            val x = busy(ThemeMode.LIGHT).also { it.startSession(kind) }
            val lc = x.lesson ?: continue
            var n = 0
            while (x.screen is Screen.Lesson && n++ < 60) {
                val task = lc.current::class.simpleName!!
                if (seen.add(task)) look("task $task", 780) { LessonScreen(x, lc) }
                if (lc.current is Ex.Flash) {
                    lc.turnCard()
                    lc.rate(Grade.GOOD)
                } else {
                    answer(lc, true)
                }
            }
        }
        assertTrue(seen.size >= 14, "kinds of tasks: $seen")
    }

    private fun faults(font: Float, find: (name: String, TestScene) -> List<String>): List<String> = buildList {
        screens { name, height, content ->
            TestScene(360, height, Density(1f, font)) { LisTheme { WindowFrame { content() } } }.use { scene ->
                repeat(20) {
                    Thread.sleep(5)
                    scene.render((it + 1) * 60_000_000L)
                }
                addAll(find(name, scene).distinct().map { "$name: $it" })
            }
        }
    }

    @Test fun everyScreenHasAHeadingAndNamesKindsAndSizesOfWhatCanBeTapped() {
        val faults = faults(font = 1f) { name, scene ->
            val nodes = scene.spoken()
            val sheetEdge = "Zamknij arkusz" // the dimmed page behind a sheet, made by Material
            val tappable = nodes.filter { it.config.contains(SemanticsActions.OnClick) && it.words != sheetEdge }
            buildList {
                if (nodes.none { it.config.contains(SemanticsProperties.Heading) }) add("no heading")
                if (name.startsWith("task") &&
                    nodes.none { it.config.getOrNull(SemanticsProperties.Focused) == true && it.words.isNotBlank() }
                ) {
                    add("nothing has the focus, so a screen reader does not notice the new task")
                }
                for (n in tappable) {
                    if (n.words.isBlank()) add("no name at ${n.boundsInRoot}")
                    if (n.config.getOrNull(SemanticsProperties.Role) == null && !n.config.contains(SemanticsActions.SetText)) {
                        add("no kind: ${n.words}")
                    }
                    val target = n.touchBoundsInRoot
                    if (target.width > 0f && (target.width < 47.5f || target.height < 47.5f)) {
                        add("${target.width} x ${target.height}: ${n.words}")
                    }
                }
            }
        }
        assertEquals(emptyList(), faults)
    }

    /** With a system font of 200% words may get a bit smaller, but none is broken in two and no title is cut at the side. */
    @Test fun aFontTwiceAsLargeBreaksNoWord() = assertEquals(emptyList(), faults(font = 2f) { _, scene -> brokenWords(scene) })

    /** Which words are asked is a matter of chance, so the longest meanings of the course are checked one by one (#249). */
    @Test fun aFontTwiceAsLargeBreaksNoLongAnswerOfASpeedRound() {
        val a = busy(ThemeMode.LIGHT)
        val longest = levels().flatMap { c ->
            c.units.flatMap { it.words }.sortedByDescending { longestWord(it.translation) }.take(8).map {
                c to it
            }
        }
        val faults = longest.flatMap { (c, w) ->
            val round = SpeedSession(c, listOf(w.id), Random(1)).apply { started = true }
            TestScene(360, 780, Density(1f, 2f)) { LisTheme { WindowFrame { SpeedRoundScreen(a, round) } } }.use { scene ->
                repeat(20) {
                    Thread.sleep(5)
                    scene.render((it + 1) * 1_000_000L)
                }
                assertTrue(scene.spoken().any { w.translation in it.words }, "${w.translation} is on the screen")
                brokenWords(scene)
            }
        }
        assertEquals(emptyList(), faults)
    }

    @Test fun aFontTwiceAsLargeBreaksNoLongWordOfALesson() {
        val a = busy(ThemeMode.LIGHT)
        val tasks = levels().flatMap { c ->
            c.units.flatMap { it.sent }.sortedByDescending { longestWord(it.translation) }.take(4).map { Ex.Write(0, it, it.id) } +
                c.units.map { it.gram.funFact }.sortedByDescending(::longestWord).take(4).map { Ex.GFun(it) }
        }
        val faults = tasks.flatMap { ex ->
            val lc = lessonOf(a, listOf(ex), LessonMode.Lesson(0, 1, replay = false))
            TestScene(360, 780, Density(1f, 2f)) { LisTheme { WindowFrame { LessonScreen(a, lc) } } }.use { scene ->
                repeat(20) {
                    Thread.sleep(5)
                    scene.render((it + 1) * 60_000_000L)
                }
                brokenWords(scene)
            }
        }
        assertEquals(emptyList(), faults)
    }

    private fun levels() = listOf(course, course("A2"))
    private fun longestWord(text: String) = text.split(' ').maxOf { it.length }

    private fun brokenWords(scene: TestScene): List<String> = scene.spoken().flatMap { n ->
        val layouts = mutableListOf<TextLayoutResult>()
        n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        layouts.flatMap { l ->
            val text = l.layoutInput.text.text
            val broken = (0 until l.lineCount - 1).map { l.getLineEnd(it) }.filter {
                it in 1 until text.length && text[it - 1].isLetter() && text[it].isLetter()
            }
            val wide = l.lineCount == 1 && l.multiParagraph.maxIntrinsicWidth > l.size.width + 3 && l.layoutInput.softWrap && ' ' in text
            broken.map { "'${text.take(it)}|${text.drop(it)}'" } + if (wide) listOf("cut: '$text'") else emptyList()
        }
    }

    private class Walk(val scene: TestScene) {
        private var frame = 0L
        fun settle(): Bitmap = Bitmap.makeFromImage(
            (1..12)
                .map {
                    Thread.sleep(4)
                    scene.render(++frame * 60_000_000L)
                }.last(),
        )
        fun focused(): SemanticsNode? = scene.spoken().lastOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }
        fun press(key: Key): Bitmap {
            scene.press(key)
            return settle()
        }
    }

    private fun walk(content: @Composable () -> kotlin.Unit, check: Walk.() -> kotlin.Unit) =
        TestScene(360, 780) { LisTheme { WindowFrame { content() } } }.use {
            Walk(it).apply {
                settle()
                settle()
                check()
            }
        }

    /** Strongest change of a colour inside [n], 0–255. */
    private fun change(before: Bitmap, after: Bitmap, n: SemanticsNode): Int {
        val b = n.boundsInRoot
        var strongest = 0
        for (x in b.left.toInt().coerceAtLeast(0) until b.right.toInt().coerceAtMost(360)) {
            for (y in b.top.toInt().coerceAtLeast(0) until
                b.bottom.toInt().coerceAtMost(780)) {
                val p = before.getColor(x, y)
                val q = after.getColor(x, y)
                strongest = maxOf(strongest, listOf(0, 8, 16).maxOf { abs((p shr it and 255) - (q shr it and 255)) })
            }
        }
        return strongest
    }

    @Test fun theElementWithTheKeyboardFocusCanBeSeen() {
        val a = busy(ThemeMode.LIGHT)
        a.nav.home(Tab.Profile)
        // how often Tab moves to another element: the welcome screen has only its button
        for ((times, content) in listOf<Pair<Int, @Composable () -> kotlin.Unit>>(
            8 to { HomeScreen(a) },
            1 to { OnboardingScreen(app()) },
            4 to { CoursePickerScreen(app()) },
        )) {
            walk(content) {
                var before = settle()
                repeat(times) {
                    val after = press(Key.Tab)
                    val n = assertNotNull(focused(), "Tab goes to something")
                    assertTrue(change(before, after, n) > 100, "'${n.words}' looks nearly the same with the focus")
                    before = after
                }
            }
        }
    }

    /** The tabs are below the path, which has hundreds of lessons. */
    @Test fun theTabsAreReachedBeforeThePath() {
        val a = busy(ThemeMode.LIGHT)
        walk({ HomeScreen(a) }) {
            val order = (1..7).map {
                press(Key.Tab)
                focused()?.words.orEmpty()
            }
            assertTrue(order.any { "Profil" in it }, "$order")
        }
    }

    @Test fun aLessonCanBeDoneWithTheKeyboard() {
        val a = app()
        a.startLesson(0, 1)
        val lc = assertNotNull(a.lesson)
        while (lc.current !is Ex.Pick) answer(lc, true)
        walk({ LessonScreen(a, lc) }) {
            assertEquals("Co to jest?", focused()?.words, "a new task starts at its title")
            press(Key.Two)
            press(Key.Enter)
            assertNotNull(lc.feedback, "Enter checks the answer picked with a number")
            val step = lc.stepId
            press(Key.Enter)
            assertTrue(lc.stepId != step, "and goes on to the next task")
        }
        while (lc.current !is Ex.Pick) answer(lc, true)
        val options = (lc.current as Ex.Pick).opts.map { it.translation }
        walk({ LessonScreen(a, lc) }) {
            var n = 0
            while (focused()?.words !in options) {
                press(Key.Tab)
                assertTrue(n++ < 10, "Tab gets to the answers")
            }
            press(Key.Enter)
            assertEquals(null, lc.feedback, "Enter on an answer picks it")
            assertEquals(true, focused()?.config?.getOrNull(SemanticsProperties.Selected))
            assertEquals(Role.RadioButton, focused()?.config?.getOrNull(SemanticsProperties.Role))
        }
    }
}
