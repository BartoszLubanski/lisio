package pl.lisio.app

import pl.lisio.app.data.*
import pl.lisio.app.logic.Memory
import pl.lisio.app.platform.KeyValueStore
import kotlin.test.*

/** Saved values out of range must never crash the app (#171). */
class StateCheckTest {
    private class MapStorage(vararg entries: Pair<String, String>) : KeyValueStore {
        val map = mutableMapOf(*entries)
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String): Boolean { map[key] = value; return true }
        override fun remove(key: String) { map.remove(key) }
    }

    private fun good() = AppState(xp = 40, streak = 3, freezes = 2, lastDay = 50, dayIdx = 50, dayXp = 10, goal = 20, reminderHour = 23).apply {
        mem["en.w.cat"] = Mem(b = 7, due = Long.MAX_VALUE, last = 5, n = 9, bad = 2, s = mutableMapOf("h" to SkillMem(b = 0), "w" to SkillMem(b = 7)))
        days[50] = DayStat(answers = 5, good = 4, xp = 10, seconds = 60)
        courses["es"] = CourseProgress(speedBest = 12, exams = mutableMapOf("A1" to ExamRecord(best = 100, passed = true, tries = 1)))
        checks["en.u01.powitania"] = UnitCheck(due = 9, tries = 1)
    }

    @Test fun goodStateIsNotChanged() {
        val st = good()
        assertFalse(StateCheck.repair(st))
        assertEquals(good(), st)
        assertFalse(StateCheck.repair(AppState()))
    }

    @Test fun boxesStayInTheirRange() {
        val st = good()
        st.mem["en.w.dog"] = Mem(b = 9, n = -1, bad = -2, s = mutableMapOf("h" to SkillMem(b = 40), "w" to SkillMem(b = -1)))
        st.mem["en.w.cow"] = Mem(b = -1)
        assertTrue(StateCheck.repair(st))
        val dog = st.mem.getValue("en.w.dog")
        assertEquals(listOf(Memory.MAX_BOX, 0, 0), listOf(dog.b, dog.n, dog.bad))
        assertEquals(listOf(Memory.MAX_BOX, 0), listOf("h", "w").map { dog.s.getValue(it).b })
        assertEquals(0, st.mem.getValue("en.w.cow").b)
        assertEquals(good().mem.getValue("en.w.cat"), st.mem.getValue("en.w.cat"))
        st.mem.values.forEach { Memory.interval(it.b) }
    }

    @Test fun countersAndSettingsStayInTheirRange() {
        val st = AppState(xp = -5, dayXp = -1, streak = -3, freezes = 99, freezeUsed = -1, lessons = -1, sessions = -1, perfectLessons = -1,
            levelsDone = -1, goal = 0, newPerDay = -4, reminderHour = 24)
        st.days[1] = DayStat(-1, -1, -1, -1, -1, -1, -1)
        st.courses["en"] = CourseProgress(speedBest = -1, exams = mutableMapOf("A1" to ExamRecord(best = 400, tries = -1)))
        st.checks["en.u01.powitania"] = UnitCheck(tries = -1)
        assertTrue(StateCheck.repair(st))
        assertEquals(AppState(freezes = 2, goal = 1, newPerDay = 0, reminderHour = 23).apply {
            days[1] = DayStat()
            courses["en"] = CourseProgress(exams = mutableMapOf("A1" to ExamRecord(best = 100)))
            checks["en.u01.powitania"] = UnitCheck()
        }, st)
    }

    @Test fun unknownCourseFallsBackToTheDefaultOne() {
        val st = good().apply { course = "xx" }
        assertTrue(StateCheck.repair(st))
        assertEquals("en", st.course)
        assertFalse("xx" in st.courses)
    }

    @Test fun rawDataIsKeptWhenSomethingWasCorrected() {
        val raw = """{"schemaVersion":${StateMigrations.CURRENT},"xp":7,"mem":{"en.w.cat":{"b":9}}}"""
        val storage = MapStorage(StateStorage.KEY to raw)
        val r = StateStorage.load(storage)
        assertNull(r.problem)
        assertEquals(7, r.state.xp)
        assertEquals(Memory.MAX_BOX, r.state.mem.getValue("en.w.cat").b)
        assertEquals(raw, storage.map[StateStorage.KEY_UNREADABLE])
    }
}
