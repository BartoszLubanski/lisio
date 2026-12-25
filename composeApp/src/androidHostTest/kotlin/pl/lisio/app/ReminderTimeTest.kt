package pl.lisio.app

import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** The reminder comes at the same hour of the local clock every day (#173). */
class ReminderTimeTest {
    private val warsaw = ZoneId.of("Europe/Warsaw")

    /** Local date and time of the next reminder. */
    private fun next(from: String, hour: Int, zone: ZoneId = warsaw): String {
        val now = java.time.LocalDateTime.parse(from).atZone(zone).toInstant().toEpochMilli()
        return ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nextReminder(now, hour, zone)), zone).toLocalDateTime().toString()
    }

    @Test fun laterTodayOrTomorrow() {
        assertEquals("2026-12-25T18:00", next("2026-12-25T09:30", 18))
        assertEquals("2026-12-26T18:00", next("2026-12-25T18:00", 18), "the alarm that fires now sets the one for tomorrow")
        assertEquals("2027-01-01T08:00", next("2026-12-31T23:59", 8))
    }

    @Test fun hourStaysTheSameWhenTheClocksChange() {
        assertEquals("2027-03-28T18:00", next("2027-03-27T18:03", 18), "summer time starts")
        assertEquals("2027-10-31T18:00", next("2027-10-30T18:03", 18), "summer time ends")
    }

    @Test fun hourThatDoesNotExistMovesOn() {
        assertEquals("2027-03-28T03:00", next("2027-03-27T12:00", 2))
    }

    @Test fun otherTimeZone() {
        val newYork = ZoneId.of("America/New_York")
        assertEquals("2026-12-25T18:00", next("2026-12-25T17:59", 18, newYork))
    }
}
