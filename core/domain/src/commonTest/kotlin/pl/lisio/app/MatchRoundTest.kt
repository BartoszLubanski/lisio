package pl.lisio.app

import pl.lisio.app.logic.MatchRound
import pl.lisio.app.logic.MatchRound.Outcome
import kotlin.test.*

class MatchRoundTest {
    @Test
    fun matchingAllPairsFinishesTheRound() {
        val round = MatchRound(listOf("hello", "yes", "no"))
        listOf("hello", "yes", "no").forEach { w ->
            assertEquals(Outcome.NONE, round.pickLeft(w))
            assertEquals(Outcome.MATCH, round.pickRight(w))
        }
        assertTrue(round.done)
        assertEquals(3, round.matchedCount)
    }

    @Test
    fun aWrongPairClearsTheSelectionAndIsRemembered() {
        val round = MatchRound(listOf("hello", "yes"))
        round.pickLeft("hello")
        assertEquals(Outcome.MISS, round.pickRight("yes"))
        assertNull(round.left)
        assertNull(round.right)
        assertTrue(round.wasMissed("hello"))
        assertFalse(round.done)
        // pick order does not matter: right first, then left
        assertEquals(Outcome.NONE, round.pickRight("hello"))
        assertEquals(Outcome.MATCH, round.pickLeft("hello"))
        assertTrue(round.isMatched("hello"))
    }

    @Test
    fun matchedItemsCannotBePickedAgain() {
        val round = MatchRound(listOf("hello", "yes"))
        round.pickLeft("hello")
        round.pickRight("hello")
        assertEquals(Outcome.NONE, round.pickLeft("hello"))
        assertNull(round.left)
        assertEquals(1, round.matchedCount)
    }
}
