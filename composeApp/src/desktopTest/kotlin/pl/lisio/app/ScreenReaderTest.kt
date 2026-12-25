package pl.lisio.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import pl.lisio.app.logic.Ex
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.LessonController
import pl.lisio.app.ui.LessonScreen
import pl.lisio.app.ui.LisTheme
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
        get() = (get(SemanticsProperties.ContentDescription).orEmpty() + get(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
    private val SemanticsNode.clickable get() = config.contains(SemanticsActions.OnClick)

    private fun read(content: @Composable () -> kotlin.Unit, check: (TestScene) -> kotlin.Unit) = TestScene(360, 780) { LisTheme(content = content) }.use { scene ->
        settle(scene); check(scene)
    }
    private var frame = 0L
    private fun settle(scene: TestScene) = repeat(25) { Thread.sleep(6); scene.render(++frame * 60_000_000L) }
    private fun TestScene.options() = spoken().filter { it[SemanticsProperties.Role] == Role.RadioButton }
    private fun SemanticsNode.click() = assertTrue(assertNotNull(config[SemanticsActions.OnClick].action)())

    private fun lessonAt(wanted: (Ex) -> Boolean): Pair<AppController, LessonController> {
        val a = app()
        a.startLesson(0, 1)
        val lc = assertNotNull(a.lesson)
        var n = 0
        while (!wanted(lc.current)) { answer(lc, true); assertTrue(n++ < 60, "no such task in the first lesson") }
        return a to lc
    }

    @Test fun picturesToChooseFromHaveNamesAndSayWhatIsSelectedAndWhatWasRight() {
        val (a, lc) = lessonAt { it is Ex.Pick }
        val ex = lc.current as Ex.Pick
        read({ LessonScreen(a, lc) }) { scene ->
            assertEquals(ex.opts.map { it.pl }, scene.options().map { it.words })
            assertTrue(scene.options().none { it[SemanticsProperties.Selected] == true })
            val wrong = ex.opts.indexOfFirst { it != ex.w }
            scene.options()[wrong].click(); settle(scene)
            assertEquals(listOf(wrong), scene.options().indices.filter { scene.options()[it][SemanticsProperties.Selected] == true })
            scene.spoken().single { it.words == "Sprawdź" }.click(); settle(scene)
            assertEquals("${ex.opts[wrong].pl} Zła odpowiedź", scene.options()[wrong].words)
            assertEquals("${ex.w.pl} Dobra odpowiedź", scene.options()[ex.opts.indexOf(ex.w)].words)
            assertTrue(scene.options().none { it.config.contains(SemanticsProperties.StateDescription) }, "a new state would be read out before the result")
            val said = scene.spoken().single { it[SemanticsProperties.LiveRegion] == LiveRegionMode.Polite }
            assertEquals(ex.w.en + " – " + ex.w.pl, assertNotNull(lc.feedback).answer)
            assertTrue(said.words.isNotBlank() && ex.w.pl in said.words, "the result is read out with the right answer: ${said.words}")
        }
    }

    @Test fun theNameOfAPictureDoesNotGiveTheAnswerAway() {
        val (a, lc) = lessonAt { it is Ex.Pick }
        val ex = lc.current as Ex.Pick
        read({ LessonScreen(a, lc) }) { scene -> assertTrue(scene.options().none { ex.w.en in it.words.split(' ') }) }
    }

    @Test fun matchedPairsAreNotReadAgain() {
        val (a, lc) = lessonAt { it is Ex.Match }
        val ex = lc.current as Ex.Match
        read({ LessonScreen(a, lc) }) { scene ->
            assertEquals(ex.pairs.size * 2, scene.options().size)
            val w = ex.pairs.first()
            scene.options().single { it.words == w.en }.click(); settle(scene)
            assertEquals(listOf(w.en), scene.options().filter { it[SemanticsProperties.Selected] == true }.map { it.words })
            scene.options().single { it.words == w.pl }.click(); settle(scene)
            assertEquals(ex.pairs.size * 2 - 2, scene.options().size)
        }
    }

    /** Everything that can be tapped says what it is; the busy learner has all kinds of cards on these screens. */
    @Test fun everythingToTapHasANameAndAKind() {
        val a = busy(ThemeMode.LIGHT)
        for (tab in Tab.entries) {
            a.tab = tab
            read({ Root(a) }) { scene ->
                val tappable = scene.spoken().filter { it.clickable }
                assertTrue(tappable.size >= 5, "$tab: ${tappable.size}")
                assertEquals(emptyList(), tappable.filter { it.words.isBlank() }.map { "$tab ${it.boundsInRoot}" }, "without a name")
                assertEquals(emptyList(), tappable.filter { it[SemanticsProperties.Role] == null && !it.config.contains(SemanticsActions.SetText) }.map { "$tab ${it.words}" }, "without a kind")
            }
        }
    }

    @Test fun progressAndHeadingAreKnown() {
        val (a, lc) = lessonAt { it is Ex.Pick }
        read({ LessonScreen(a, lc) }) { scene ->
            assertTrue(scene.spoken().any { it[SemanticsProperties.ProgressBarRangeInfo] != null })
            assertTrue(scene.spoken().any { it.config.contains(SemanticsProperties.Heading) })
        }
    }
}
