package pl.lisio.app

import pl.lisio.app.platform.PageHistory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PageHistoryTest {
    /** The history of a browser: [below] entries of other pages, then those of the app. */
    private class Browser(var below: Int = 1, reloadedAt: Int = 0) {
        var depth = reloadedAt
        var left = false
        val page: PageHistory = PageHistory(reloadedAt, push = {
            assertEquals(depth + 1, it)
            depth = it
        }, go = ::move)
        fun back() = move(-1)
        private fun move(steps: Int) {
            if (depth + steps < 0) {
                if (below > 0) left = true
                return
            }
            depth += steps
            page.onMoved(depth)
        }
    }

    private val log = mutableListOf<String>()
    private fun handler(name: String): () -> kotlin.Unit = { log += name }

    @Test fun backGoesToTheNewestHandler() {
        val b = Browser()
        val lesson = handler("lesson")
        val question = handler("question")
        b.page.register(lesson)
        b.back()
        b.page.register(question)
        b.back()
        b.page.unregister(question)
        b.back()
        assertEquals(listOf("lesson", "question", "lesson"), log)
        assertTrue(!b.left)
    }

    @Test fun touchesKeepAReserveSoBackWorksSeveralTimesInARow() {
        val b = Browser()
        b.page.register(handler("lesson"))
        repeat(10) { b.page.onTouch() }
        assertEquals(PageHistory.RESERVE, b.depth)
        b.back()
        b.back()
        assertEquals(1, b.depth, "no entry is added without a touch while the reserve lasts")
        b.page.onTouch()
        assertEquals(2, b.depth)
        assertEquals(2, log.size)
    }

    @Test fun withoutAnythingToCloseOneBackLeavesThePage() {
        val b = Browser()
        b.back()
        assertTrue(b.left)
        val c = Browser()
        val sheet = handler("sheet")
        c.page.register(sheet)
        c.page.onTouch()
        c.page.onTouch()
        c.page.unregister(sheet)
        c.page.onTouch()
        assertEquals(3, c.depth)
        c.back()
        assertTrue(c.left)
        assertEquals(emptyList(), log)
    }

    @Test fun aPageOpenedInANewTabStaysAtItsBaseEntry() {
        val b = Browser(below = 0)
        val sheet = handler("sheet")
        b.page.register(sheet)
        b.page.onTouch()
        b.page.unregister(sheet)
        b.back()
        assertEquals(0, b.depth) // the next "back" closes the tab
    }

    @Test fun reloadAndForwardDoNotConfuseIt() {
        val b = Browser(reloadedAt = 2)
        b.page.register(handler("lesson"))
        assertEquals(2, b.depth)
        b.back()
        b.page.onMoved(2) // forward
        assertEquals(listOf("lesson"), log)
    }
}
