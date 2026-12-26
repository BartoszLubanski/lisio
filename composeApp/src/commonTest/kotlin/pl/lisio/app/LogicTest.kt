package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.logic.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LogicTest {
    @Test fun weekdayOfLocalDayIndex() {
        assertEquals(3, Streak.weekday(0))      // 1970-01-01 was a Thursday
        assertEquals(0, Streak.weekday(4))      // 1970-01-05, Monday
        assertEquals(6, Streak.weekday(20415))  // 2025-11-23, Sunday
    }
    @Test fun normalizesAnswers() {
        assertEquals("apple", normAnswer("  An Apple! "))
        assertEquals("thank you", normAnswer("Thank   you."))
    }

    @Test fun tokensDropPunctuation() {
        assertEquals(listOf("Hello", "my", "name", "is", "Anna"), tokens("Hello, my name is Anna."))
    }

    @Test fun speechScoreTolerant() {
        assertTrue(speechScore("I have a dog.", "i have a dog") >= 0.99)
        assertTrue(speechScore("The cat is black.", "the cat is back") >= 0.75)
        assertTrue(speechScore("I like horses.", "hello") < 0.5)
    }

    @Test fun memoryMovesBoxesAndResetsOnError() {
        var st = AppState()
        val day = Memory.DAY
        val k = "w|A1|0|0"
        st = Memory.mark(st, k, true, 0)
        assertEquals(1, st.mem[k]!!.b)
        // same session: no promotion (cramming does not extend the interval)
        st = Memory.mark(st, k, true, 1000)
        assertEquals(1, st.mem[k]!!.b)
        // next day: promotion
        st = Memory.mark(st, k, true, day + 2000)
        assertEquals(2, st.mem[k]!!.b)
        st = Memory.mark(st, k, false, day + 3000)
        assertEquals(1, st.mem[k]!!.b)
        assertEquals(day + 3000, st.mem[k]!!.due)
    }

    @Test fun parsesRichText() {
        val blocks = parseRich("Hi <b>bold</b><br>x<table class=\"gt\"><tr><td>a</td><td><b>b</b></td></tr></table>end")
        assertEquals(3, blocks.size)
        val t = blocks[1] as RichBlock.Table
        assertEquals(2, t.rows[0].size)
    }
}
