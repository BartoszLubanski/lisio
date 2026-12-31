package pl.lisio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.Memory
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.LESSONS_PER_UNIT
import pl.lisio.app.ui.LessonController
import pl.lisio.app.ui.LessonScreen
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.LocalCourseLanguage
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.StatsScreen
import pl.lisio.app.ui.Tab
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What TalkBack and VoiceOver get from the screens (#187). */
class ScreenReaderTest : ScreenShots() {
    private operator fun <T> SemanticsNode.get(key: SemanticsPropertyKey<T>): T? = config.getOrNull(key)
    private val SemanticsNode.words: String
        get() = (get(SemanticsProperties.ContentDescription).orEmpty() + get(SemanticsProperties.Text).orEmpty().map { it.text })
            .joinToString(" ")
    private val SemanticsNode.clickable get() = config.contains(SemanticsActions.OnClick)

    private fun read(content: @Composable () -> kotlin.Unit, check: (TestScene) -> kotlin.Unit) = TestScene(360, 780) {
        LisTheme(content = content)
    }.use { scene ->
        settle(scene)
        check(scene)
    }
    private var frame = 0L
    private fun settle(scene: TestScene) = repeat(25) {
        Thread.sleep(6)
        scene.render(++frame * 60_000_000L)
    }
    private fun TestScene.options() = spoken().filter { it[SemanticsProperties.Role] == Role.RadioButton }
    private fun SemanticsNode.click() = assertTrue(assertNotNull(config[SemanticsActions.OnClick].action)())

    private fun lessonAt(wanted: (Ex) -> Boolean): Pair<AppController, LessonController> {
        val a = app()
        a.startLesson(0, 1)
        val lc = assertNotNull(a.lesson)
        var n = 0
        while (!wanted(lc.current)) {
            answer(lc, true)
            assertTrue(n++ < 60, "no such task in the first lesson")
        }
        return a to lc
    }

    @Test fun picturesToChooseFromHaveNamesAndSayWhatIsSelectedAndWhatWasRight() {
        val (a, lc) = lessonAt { it is Ex.Pick }
        val ex = lc.current as Ex.Pick
        read({ LessonScreen(a, lc) }) { scene ->
            assertEquals(ex.opts.map { it.translation }, scene.options().map { it.words })
            assertTrue(scene.options().none { it[SemanticsProperties.Selected] == true })
            val wrong = ex.opts.indexOfFirst { it != ex.w }
            scene.options()[wrong].click()
            settle(scene)
            assertEquals(listOf(wrong), scene.options().indices.filter { scene.options()[it][SemanticsProperties.Selected] == true })
            scene.spoken().single { it.words == "Sprawdź" }.click()
            settle(scene)
            assertEquals("${ex.opts[wrong].translation} Zła odpowiedź", scene.options()[wrong].words)
            assertEquals("${ex.w.translation} Dobra odpowiedź", scene.options()[ex.opts.indexOf(ex.w)].words)
            assertTrue(
                scene.options().none { it.config.contains(SemanticsProperties.StateDescription) },
                "a new state would be read out before the result",
            )
            val said = scene.spoken().single { it[SemanticsProperties.LiveRegion] == LiveRegionMode.Polite }
            assertEquals(ex.w.text + " – " + ex.w.translation, assertNotNull(lc.feedback).answer)
            assertTrue(
                said.words.isNotBlank() && ex.w.translation in said.words,
                "the result is read out with the right answer: ${said.words}",
            )
        }
    }

    @Test fun theNameOfAPictureDoesNotGiveTheAnswerAway() {
        val (a, lc) = lessonAt { it is Ex.Pick }
        val ex = lc.current as Ex.Pick
        read({ LessonScreen(a, lc) }) { scene -> assertTrue(scene.options().none { ex.w.text in it.words.split(' ') }) }
    }

    @Test fun matchedPairsAreNotReadAgain() {
        val (a, lc) = lessonAt { it is Ex.Match }
        val ex = lc.current as Ex.Match
        read({ LessonScreen(a, lc) }) { scene ->
            assertEquals(ex.pairs.size * 2, scene.options().size)
            val w = ex.pairs.first()
            scene.options().single { it.words == w.text }.click()
            settle(scene)
            assertEquals(listOf(w.text), scene.options().filter { it[SemanticsProperties.Selected] == true }.map { it.words })
            scene.options().single { it.words == w.translation }.click()
            settle(scene)
            assertEquals(ex.pairs.size * 2 - 2, scene.options().size)
        }
    }

    /** Everything that can be tapped says what it is; the busy learner has all kinds of cards on these screens. */
    @Test fun everythingToTapHasANameAndAKind() {
        val a = busy(ThemeMode.LIGHT)
        for (tab in Tab.entries) {
            a.nav.home(tab)
            read({ Root(a) }) { scene ->
                val tappable = scene.spoken().filter { it.clickable }
                assertTrue(tappable.size >= 5, "$tab: ${tappable.size}")
                assertEquals(emptyList(), tappable.filter { it.words.isBlank() }.map { "$tab ${it.boundsInRoot}" }, "without a name")
                assertEquals(
                    emptyList(),
                    tappable.filter { it[SemanticsProperties.Role] == null && !it.config.contains(SemanticsActions.SetText) }.map {
                        "$tab ${it.words}"
                    },
                    "without a kind",
                )
            }
        }
    }

    private fun task(
        services: FakeServices = FakeServices(),
        lessons: IntRange = 0..5,
        wanted: (Ex) -> Boolean,
    ): Pair<AppController, LessonController> {
        for (unit in listOf(3, 20, 0)) {
            for (lesson in lessons) {
                val a = app(services = services)
                for (u in 0 until unit) {
                    repeat(LESSONS_PER_UNIT) {
                        a.store.update { st ->
                            st.copy(done = st.done + Memory.lessonKey(course, u, it))
                        }
                    }
                }
                a.startLesson(unit, lesson)
                val lc = a.lesson ?: continue
                var n = 0
                while (a.screen is Screen.Lesson && n++ < 60) {
                    if (wanted(lc.current)) return a to lc
                    if (lc.current is Ex.Flash) {
                        lc.turnCard()
                        lc.rate(Grade.GOOD)
                    } else {
                        answer(lc, true)
                    }
                }
            }
        }
        error("no such task")
    }

    private fun TestScene.all() = spoken().joinToString("\n") { it.words }
    private fun SemanticsNode.languages() = get(SemanticsProperties.Text).orEmpty().flatMap { t ->
        t.spanStyles.mapNotNull {
            it.item.localeList
                ?.first()
                ?.toLanguageTag()
        }
    }

    @Test fun theGapInASentenceIsReadOutAndThenTheChosenWord() {
        val (a, lc) = task { it is Ex.Fill }
        val ex = lc.current as Ex.Fill
        read({ Root(a) }) { scene ->
            val sentence = {
                scene.spoken().single {
                    ", luka, " in it.words ||
                        (ex.toks.size > 2 && ex.toks.filterIndexed { i, _ -> i != ex.blank }.all { t -> t in it.words })
                }
            }
            assertTrue(", luka, " in sentence().words, sentence().words)
            scene.options().first { it.words == ex.opts[ex.opts.indexOf(ex.toks[ex.blank]).coerceAtLeast(0)] }.click()
            settle(scene)
            assertTrue("luka" !in scene.all() && ex.toks[ex.blank] in sentence().words, sentence().words)
        }
    }

    @Test fun nothingReadsOutUnderscores() {
        val unit = course.units[0]
        val word = unit.words.first { w -> unit.sent.any { w.text in it.text.lowercase().split(' ', '!', ',', '.', '?') } }
        val typed = course.units.flatMap { it.gram.quiz }.firstNotNullOf { q -> q.typed?.takeIf { "___" in it.q } }
        val tasks = listOf(
            task { it is Ex.Gq && "___" in it.q }.second.current,
            task { it is Ex.Fill }.second.current,
            Ex.Type(0, word, false, null, context = unit.sent.first { word.text in it.text.lowercase() }),
            Ex.Gw(0, typed, "", null),
        )
        for (ex in tasks) {
            val a = app()
            val lc = LessonController(a, listOf(ex), LessonMode.Lesson(0, 1, replay = false))
            read({ LessonScreen(a, lc) }) { scene ->
                assertTrue("__" !in scene.all(), scene.all())
                assertTrue("luka" in scene.all(), scene.all())
            }
        }
    }

    @Test fun theSentenceMadeOfTilesIsReadOutAfterEveryChange() {
        val (a, lc) = task { it is Ex.Build }
        val ex = lc.current as Ex.Build
        read({ LessonScreen(a, lc) }) { scene ->
            fun said() = scene
                .spoken()
                .single { it[SemanticsProperties.LiveRegion] == LiveRegionMode.Polite && "Twoje zdanie" in it.words }
                .words
            fun tiles(action: String) = scene.spoken().filter { it.clickable && it.config[SemanticsActions.OnClick].label == action }
            assertEquals("Twoje zdanie jest puste", said())
            repeat(2) {
                tiles("dodaj do zdania").first().click()
                settle(scene)
            }
            assertEquals("Twoje zdanie: ${ex.tiles[0]} ${ex.tiles[1]}", said())
            tiles("usuń ze zdania").first().click()
            settle(scene)
            assertEquals("Twoje zdanie: ${ex.tiles[1]}", said())
        }
    }

    /** Otherwise a Polish voice reads English words by Polish rules, which teaches a wrong pronunciation. */
    @Test fun wordsOfTheCourseAreReadByTheVoiceOfItsLanguage() {
        val (a, lc) = task { it is Ex.Mc }
        val w = (lc.current as Ex.Mc).w
        val inEnglish = @Composable { CompositionLocalProvider(LocalCourseLanguage provides "en-US") { LessonScreen(a, lc) } }
        read(inEnglish) { scene ->
            assertEquals(listOf("en-US"), scene.spoken().first { it.words == w.text }.languages())
            assertTrue(scene.options().all { it.languages().isEmpty() }, "the meanings are Polish")
        }
        val (b, match) = task { it is Ex.Match }
        read({ CompositionLocalProvider(LocalCourseLanguage provides "en-US") { LessonScreen(b, match) } }) { scene ->
            val pairs = (match.current as Ex.Match).pairs
            assertEquals(
                pairs.map { it.text }.toSet(),
                scene.options().filter { it.languages() == listOf("en-US") }.map { it.words }.toSet(),
            )
        }
    }

    @Test fun theAppDoesNotTalkOverAScreenReader() {
        for (reader in listOf(false, true)) {
            val services = FakeServices().also { it.screenReader = reader }
            val (a, lc) = task(services) { it is Ex.Pick }
            services.spoken.clear()
            read({ LessonScreen(a, lc) }) { scene ->
                Thread.sleep(350)
                settle(scene)
                lc.submit(true, speakOnOk = (lc.current as Ex.Pick).w.text)
                settle(scene)
                assertEquals(reader, services.spoken.isEmpty(), "screen reader=$reader: ${services.spoken}")
                scene.spoken().first { "Odsłuchaj" in it.words && it.clickable }.click()
                assertTrue(services.spoken.isNotEmpty(), "the button always speaks")
            }
        }
    }

    @Test fun picturesMadeOfColoursHaveWords() {
        val a = busy(ThemeMode.LIGHT)
        read({ LessonScreen(a, a.apply { startLesson(20, 1) }.lesson!!) }) { assertTrue("Serca: 5" in it.all(), it.all()) }
        TestScene(360, 2000) { LisTheme { StatsScreen(a) } }.use { scene ->
            settle(scene)
            assertTrue("Punkty XP dzień po dniu: " in scene.all() && "Dni z nauką w ostatnich 5 tygodniach: " in scene.all(), scene.all())
        }
    }

    @Test fun aNewScreenSaysItsName() {
        val a = busy(ThemeMode.LIGHT)
        read({ Root(a) }) { scene ->
            fun name() = scene.spoken().mapNotNull { it[SemanticsProperties.PaneTitle] }.first()
            assertEquals("Nauka", name())
            a.nav.home(Tab.Words)
            settle(scene)
            assertEquals("Słówka", name())
            a.startLesson(0, 1)
            settle(scene)
            assertEquals("Lekcja", name())
        }
    }

    @Test fun progressAndHeadingAreKnown() {
        val (a, lc) = lessonAt { it is Ex.Pick }
        read({ LessonScreen(a, lc) }) { scene ->
            assertTrue(scene.spoken().any { it[SemanticsProperties.ProgressBarRangeInfo] != null && it.words == "Postęp" })
            assertTrue(scene.spoken().any { it.config.contains(SemanticsProperties.Heading) })
        }
    }
}
