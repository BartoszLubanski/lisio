package pl.lisio.app

import pl.lisio.app.data.*
import pl.lisio.app.logic.*
import kotlin.test.*

/** The saved state and its records do not change: whoever holds an earlier state still has what was there (#254, #258). */
class RecordsTest {
    private val key = "en.w.cat"
    private val day = 20_000L
    private val now = day * Memory.DAY

    private fun learn(before: AppState, now: Long): AppState {
        val today = now / Memory.DAY
        val (answered, outcome) = Memory.answer(before, key, Grade.GOOD, Effort.RECALL, now)
        var st = Journal.record(answered, key, ExerciseKind.TYPE, Grade.GOOD, outcome, now, today)
        st = Memory.recogniseQuickly(st, key, ok = false, now).state
        st = Streak.addXp(st, today, 10).state
        st = Exam.record(st, "A1", ExamScore(mapOf(ExamSkill.entries.first() to SkillScore(9, 10)))).state
        st = Mastery.open(st, "u", now)
        st = Mastery.finish(st, "u", ok = 1, total = 8, now).state
        st = Achievements.check(Postponed.add(Streak.roll(st, today + 2), QuietSkill.LISTEN, key), now).state
        return st.withProgress { copy(speedBest = speedBest + 1) }
    }

    @Test fun learningLeavesAnEarlierCopyAlone() {
        val st = learn(AppState(streak = 3, freezes = 2), now)
        val before = StateStorage.encode(st)
        val later = learn(learn(st, now + 60_000), now + 9 * Memory.DAY)
        assertNotEquals(before, StateStorage.encode(later))
        assertEquals(before, StateStorage.encode(st))
    }

    @Test fun readingTheProgressOfACourseDoesNotCreateIt() {
        var st = AppState()
        assertEquals("A1", st.level)
        assertFalse(st.placementDone)
        assertTrue(st.courses.isEmpty())
        st = st.withLevel("A2").withProgress { copy(placementDone = true) }
        assertEquals(mapOf("en" to CourseProgress(level = "A2", placementDone = true)), st.courses)
    }

    @Test fun savedRecordsLookTheSame() {
        val st = AppState(
            courses = mapOf("en" to CourseProgress("A2", true, mapOf("A1" to ExamRecord(90, true, 2)), 7)),
            mem = mapOf(key to Mem(3, 50, 40, 6, 1, true, 10, mapOf("w" to SkillMem(2, 40, false)))),
            days = mapOf(day to DayStat(1, 2, 3, 4, 5, 6, 7)),
            checks = mapOf("u" to UnitCheck(8, true, 1)),
            others = mapOf("phone" to Share(1, 2, 3, 4, mapOf(day to DayStat(xp = 1)))),
        )
        val json = StateStorage.toJson(st)
        assertEquals(
            """{"en":{"level":"A2","placementDone":true,"exams":{"A1":{"best":90,"passed":true,"tries":2}},"speedBest":7}}""",
            json["courses"].toString(),
        )
        assertEquals(
            """{"en.w.cat":{"b":3,"due":50,"last":40,"n":6,"bad":1,"lastOk":true,"f":10,"s":{"w":{"b":2,"last":40,"ok":false}}}}""",
            json["mem"].toString(),
        )
        assertEquals(
            """{"20000":{"answers":1,"good":2,"reviews":3,"reviewsOk":4,"newItems":5,"xp":6,"seconds":7}}""",
            json["days"].toString(),
        )
        assertEquals("""{"u":{"due":8,"passed":true,"tries":1}}""", json["checks"].toString())
        assertEquals(
            """{"phone":{"xp":1,"lessons":2,"sessions":3,"perfectLessons":4,""" +
                """"days":{"20000":{"answers":0,"good":0,"reviews":0,"reviewsOk":0,"newItems":0,"xp":1,"seconds":0}}}}""",
            json["others"].toString(),
        )
        assertEquals(st, StateStorage.fromJson(json))
    }
}
