package pl.lisio.app

import pl.lisio.app.logic.ActiveTime
import kotlin.test.*

/** Learning time in the statistics (#165). */
class ActiveTimeTest {
    private val minute = 60_000L

    @Test fun stepsAddUp() {
        val t = ActiveTime(1000)
        t.step(11_000)
        t.step(26_000)
        assertEquals(30, t.seconds(31_900))
    }

    @Test fun backgroundDoesNotCount() {
        val t = ActiveTime(0)
        t.pause(20_000)
        t.resume(8 * 60 * minute)
        assertEquals(30, t.seconds(8 * 60 * minute + 10_000))
    }

    @Test fun longStepCountsForTwoMinutes() {
        val t = ActiveTime(0)
        t.step(8 * 60 * minute)
        assertEquals(130, t.seconds(8 * 60 * minute + 10_000))
    }

    @Test fun clockThatGoesBackTakesNothingAway() {
        val t = ActiveTime(100 * minute)
        t.step(100 * minute + 5_000)
        t.step(40 * minute)
        assertEquals(12, t.seconds(40 * minute + 7_000))
    }

    @Test fun secondResumeOrPauseChangesNothing() {
        val t = ActiveTime(0)
        t.resume(5_000)
        t.pause(10_000)
        t.pause(20_000)
        t.resume(30_000)
        t.resume(35_000)
        assertEquals(20, t.seconds(40_000))
    }
}
