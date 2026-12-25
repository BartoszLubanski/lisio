package pl.lisio.app

import pl.lisio.app.data.Ans
import pl.lisio.app.data.AppState
import pl.lisio.app.data.DayStat
import pl.lisio.app.data.Mem
import pl.lisio.app.data.StateStorage
import pl.lisio.app.logic.Achievements
import pl.lisio.app.logic.Stats
import pl.lisio.app.logic.Streak
import kotlin.test.*

class AchievementsStatsTest {
    @Test
    fun achievementsUnlockOnceWhenTargetsAreReached() {
        val st = AppState()
        assertTrue(Achievements.check(st, now = 1).isEmpty())
        st.lessons = 1
        assertEquals(listOf("first_lesson"), Achievements.check(st, now = 5).map { it.id })
        assertEquals(5L, st.achievements["first_lesson"])
        assertTrue(Achievements.check(st, now = 9).isEmpty()) // not unlocked again
        st.lessons = 0
        assertEquals(1f, Achievements.progress(st, Achievements.def("first_lesson")!!)) // never taken back
    }

    @Test
    fun metricsComeFromTheState() {
        val st = AppState()
        repeat(30) { st.mem["en.w.word$it"] = Mem() }
        st.mem["en.s.u01.01"] = Mem()
        assertEquals(30, Achievements.value(st, Achievements.Kind.WORDS))
        (0..5).forEach { st.done += "en.u01.powitania#$it" }
        st.done += "en.u02.o-mnie#0"
        st.done += "es.u01.saludos#0"
        assertEquals(1, Achievements.unitsDone(st.done))
        assertEquals(2, Achievements.value(st, Achievements.Kind.COURSES))
        val ids = Achievements.check(st, 1).map { it.id }
        assertTrue("words_25" in ids && "first_unit" in ids && "second_course" in ids)
        assertEquals(0.3f, Achievements.progress(st, Achievements.def("words_100")!!), 0.001f)
    }

    @Test
    fun achievementsSurviveSaving() {
        val st = AppState(lessons = 1)
        Achievements.check(st, 42)
        val reloaded = StateStorage.load(MapStore(StateStorage.KEY to StateStorage.encode(st))).state
        assertEquals(42L, reloaded.achievements["first_lesson"])
    }

    @Test
    fun dailyXpIsRecordedAndCompared() {
        val st = AppState()
        Streak.addXp(st, today = 100, amount = 15)
        Streak.addXp(st, today = 100, amount = 10)
        assertEquals(25, st.days[100]?.xp)
        st.days[95] = DayStat(xp = 20)
        st.days[90] = DayStat(xp = 10) // previous week
        assertEquals(listOf(0, 20, 0, 0, 0, 0, 25), Stats.xpSeries(st, 100, 7)) // days 94..100
        assertEquals(45 to 10, Stats.xpTotals(st, 100, 7))
        assertEquals(350, Stats.change(45, 10))
        assertNull(Stats.change(45, 0))
    }

    @Test
    fun accuracyIsGroupedByExerciseType() {
        val st = AppState()
        fun ans(x: String, g: Int, t: Long = 10) = st.log.add(Ans("k", x, g, false, 0, t))
        repeat(9) { ans("pick", 2) }; ans("pick", 0)
        repeat(3) { ans("speak", 2) }; repeat(3) { ans("speak", 0) }
        ans("type", 0, t = 1) // older than the period
        val rates = Stats.accuracyByCategory(st, since = 5)
        assertEquals(90, rates[Stats.Category.CHOICE]?.percent)
        assertEquals(50, rates[Stats.Category.SPEAKING]?.percent)
        assertNull(rates[Stats.Category.TYPING])
        assertEquals(Stats.Category.SPEAKING, Stats.weakest(rates))
    }

    private class MapStore(vararg entries: Pair<String, String>) : pl.lisio.app.platform.KeyValueStore {
        val map = mutableMapOf(*entries)
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String): Boolean { map[key] = value; return true }
        override fun remove(key: String) { map.remove(key) }
    }
}
