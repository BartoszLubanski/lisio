package pl.lisio.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import pl.lisio.app.data.Mem
import pl.lisio.app.logic.Memory
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.HomeScreen
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The lists of words and grammar topics: filters, search and how much of them is built at once (#216). */
class LongListsTest : ScreenShots() {
    private val all = "Wszystkie"
    private val fading = "Słabnące"
    private val new = "Nowe"

    /** Six units learned; the words of the second and the fifth are still strong, in the others only a part is. */
    private fun afterSomeUnits(): AppController = app().also { a ->
        course.units.take(6).forEachIndexed { ui, u ->
            u.words.forEachIndexed { i, w ->
                val days = if (ui == 1 || ui == 4) 0 else listOf(0, 3, 4, 9)[(ui + i) % 4]
                a.store.update { st ->
                    st.copy(mem = st.mem + (w.id to Mem(b = 2, due = a.now() + Memory.DAY, last = a.now() - days * Memory.DAY, n = 3)))
                }
            }
        }
    }

    private inner class Page(a: AppController) : AutoCloseable {
        private val scene = TestScene(420, 900) { LisTheme("light") { HomeScreen(a) } }
        private var time = 0L

        init {
            settle()
        }

        fun settle() = repeat(12) {
            Thread.sleep(4)
            time += 40_000_000L
            scene.render(time)
        }
        private fun textOf(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ")
        val texts: List<String> get() = scene.spoken().map(::textOf).filter { it.isNotEmpty() }
        fun shows(text: String) = texts.any { text in it }
        fun tap(text: String) {
            val node = assertNotNull(
                scene.spoken().firstOrNull { textOf(it).startsWith(text) && SemanticsActions.OnClick in it.config },
                "no button $text",
            )
            onMainThread { node.config[SemanticsActions.OnClick].action!!() }
            settle()
        }
        fun type(text: String) {
            onMainThread {
                scene.spoken().first { SemanticsActions.SetText in it.config }.config[SemanticsActions.SetText].action!!(
                    AnnotatedString(text),
                )
            }
            settle()
        }
        fun wheel(by: Float) {
            repeat(10) {
                scene.wheel(Offset(210f, 500f), by)
                time += 40_000_000L
                scene.render(time)
            }
            settle()
        }
        override fun close() = scene.close()
    }

    @Test fun filtersOfWordsInAnyOrder() {
        val a = afterSomeUnits().also { it.nav.home(Tab.Words) }
        // the first unit on the page: the whole list, the first with fading words, the first not learned yet
        val first = mapOf(all to 0, fading to 0, new to 6)
        for (x in first.keys) {
            for (y in first.keys) {
                for (z in first.keys) {
                    Page(a).use { page ->
                        for (filter in listOf(x, y, z)) {
                            page.tap(filter)
                            val units = page.texts.mapNotNull { text ->
                                course.units.indexOfFirst { text.startsWith(it.title + " ") }.takeIf { it >= 0 }
                            }
                            assertEquals(first[filter], units.firstOrNull(), "$filter in $x, $y, $z")
                            assertEquals(filter == all, 1 in units, "nothing is new or fades in the second unit: $filter in $x, $y, $z")
                        }
                    }
                }
            }
        }
    }

    @Test fun searchOfGrammarTopics() {
        val a = afterSomeUnits().also { it.nav.home(Tab.Grammar) }
        Page(a).use { page ->
            val topic = course.units[7].gram.topic
            for (query in listOf("a", "zz", "", topic, "e", topic, "")) page.type(query)
            assertTrue(page.shows(course.units[0].gram.topic))
            page.type(topic)
            assertTrue(page.shows(topic))
        }
    }

    /** Every picture takes 1 MB, so a list may hold only those near the screen. */
    @Test fun onlyWordsNearTheScreenAreBuilt() {
        val a = app().also { it.nav.home(Tab.Words) }
        Page(a).use { page ->
            page.tap(new)
            val words = course.units.flatMap { it.words }.map { it.text }.toSet()
            val built = page.texts.count { text -> text.substringBefore(' ') in words || text in words }
            assertTrue(built in 5..60, "$built of ${words.size} words")
        }
    }

    @Test fun openUnitStaysOpenAfterScrolling() {
        val a = afterSomeUnits().also { it.nav.home(Tab.Words) }
        Page(a).use { page ->
            val unit = course.units[0]
            page.tap(unit.title)
            assertTrue(page.shows(unit.words[1].translation))
            page.wheel(60f)
            assertTrue(!page.shows(unit.words[1].translation), "the unit is far above the screen")
            page.wheel(-60f)
            assertTrue(page.shows(unit.words[1].translation))
        }
    }
}
