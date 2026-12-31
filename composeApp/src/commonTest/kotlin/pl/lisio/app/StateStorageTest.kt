package pl.lisio.app

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import pl.lisio.app.data.AppState
import pl.lisio.app.data.LoadProblem
import pl.lisio.app.data.SkillMem
import pl.lisio.app.data.StateMigrations
import pl.lisio.app.data.StateStorage
import pl.lisio.app.platform.KeyValueStore
import kotlin.test.*

class StateStorageTest {
    private class MapStorage(vararg entries: Pair<String, String>) : KeyValueStore {
        val map = mutableMapOf(*entries)
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String): Boolean {
            map[key] = value
            return true
        }
        override fun remove(key: String) {
            map.remove(key)
        }
    }

    /** A realistic state saved before versioning (no schemaVersion field). */
    private val v1 = """
        {"level":"A1","done":["A1|0|0","A1|0|1"],"mem":{"w|A1|0|3":{"b":3,"due":100,"last":50,"n":4,"bad":1,"lastOk":true}},
         "xp":120,"streak":5,"goal":30,"someRemovedField":true}
    """.trimIndent()

    @Test
    fun missingStateGivesDefaults() {
        val r = StateStorage.load(MapStorage())
        assertNull(r.problem)
        assertEquals(AppState(), r.state)
    }

    @Test
    fun unversionedStateIsMigratedToContentIdsWithoutLoss() {
        val storage = MapStorage(StateStorage.KEY to v1)
        val r = StateStorage.load(storage)
        assertNull(r.problem)
        assertEquals(120, r.state.xp)
        assertEquals(5, r.state.streak)
        assertEquals(3, r.state.mem.getValue("en.w.no").b)
        assertEquals(setOf("en.u01.powitania#0", "en.u01.powitania#1"), r.state.done)
        assertEquals(StateMigrations.CURRENT, r.state.schemaVersion)
        assertEquals(v1, storage.map[StateStorage.backupKey(1)])
    }

    @Test
    fun migrationV1ToV2MovesAllPositionalKeys() {
        val old = """
            {"done":["A1|3|0","A1|3|5","B2|0|0"],
             "mem":{"w|A1|0|3":{"b":2},"s|A1|3|2":{"b":1},"g|A1|3|1":{"b":4},"w|A1|99|0":{"b":1}},
             "log":[{"k":"s|A1|3|2","x":"build","g":2,"r":false,"b":0,"t":5}],
             "writes":{"A1|3":"I like red."},"xp":10}
        """.trimIndent()
        val r = StateStorage.load(MapStorage(StateStorage.KEY to old))
        assertNull(r.problem)
        val st = r.state
        assertEquals(setOf("en.w.no", "en.s.u04.03", "en.g.u04.02", "w|A1|99|0"), st.mem.keys) // unknown keys kept
        assertEquals(4, st.mem.getValue("en.g.u04.02").b)
        assertEquals(setOf("en.u04.kolory#0", "en.u04.kolory#5", "B2|0|0"), st.done)
        assertEquals("en.s.u04.03", st.log.single().k)
        assertEquals(mapOf("en.u04.kolory" to "I like red."), st.writes)
        assertEquals(10, st.xp)
    }

    @Test
    fun migrationsRunInOrderAndBackupIsKept() {
        val steps = mapOf<Int, (JsonObject) -> JsonObject>(
            1 to { o -> JsonObject(o + ("xp" to JsonPrimitive(o.getValue("xp").jsonPrimitive.int * 2))) },
            2 to { o -> JsonObject(o + ("goal" to JsonPrimitive(50))) },
        )
        val storage = MapStorage(StateStorage.KEY to v1)
        val r = StateStorage.load(storage, steps, target = 3)
        assertNull(r.problem)
        assertEquals(240, r.state.xp)
        assertEquals(50, r.state.goal)
        assertEquals(3, r.state.schemaVersion)
        assertEquals(v1, storage.map[StateStorage.backupKey(1)])
    }

    @Test
    fun onlyTheNewestBackupStaysAndWithoutTheApiKey() {
        val v4 = """{"schemaVersion":4,"apiKey":"secret","xp":7}"""
        val storage = MapStorage(StateStorage.KEY to v4, StateStorage.backupKey(1) to v1, StateStorage.backupKey(3) to "{}")
        assertEquals("secret", StateStorage.load(storage).secret)
        assertEquals(setOf(StateStorage.KEY, StateStorage.backupKey(4)), storage.map.keys.toSet())
        assertEquals("""{"schemaVersion":4,"xp":7}""", storage.map[StateStorage.backupKey(4)])
    }

    @Test
    fun missingMigrationStepKeepsData() {
        val storage = MapStorage(StateStorage.KEY to v1)
        val r = StateStorage.load(storage, steps = emptyMap(), target = 2)
        assertEquals(LoadProblem.CORRUPTED, r.problem)
        assertEquals(v1, storage.map[StateStorage.KEY_UNREADABLE])
        assertEquals(v1, storage.map[StateStorage.KEY])
    }

    @Test
    fun stateFromNewerVersionIsKept() {
        val raw = """{"schemaVersion":99,"xp":7}"""
        val storage = MapStorage(StateStorage.KEY to raw)
        val r = StateStorage.load(storage)
        assertEquals(LoadProblem.NEWER_VERSION, r.problem)
        assertEquals(AppState(), r.state)
        assertEquals(mapOf(StateStorage.KEY to raw), storage.map.toMap(), "nothing is written")
    }

    @Test
    fun everyCorruptedStateIsKeptWhileThereIsRoom() {
        val storage = MapStorage()
        fun open(raw: String) {
            storage.map[StateStorage.KEY] = raw
            StateStorage.load(storage)
        }
        fun copies() = StateStorage.unreadableKeys.map { storage.map[it] }
        open("{first")
        open("{first")
        open("{second")
        assertEquals(listOf<String?>("{first", "{second", null), copies(), "the same data is kept once")
        open("{third")
        open("{fourth")
        assertEquals(listOf<String?>("{first", "{second", "{fourth"), copies(), "the oldest copies stay")
    }

    @Test
    fun corruptedJsonIsKept() {
        val raw = """{"xp": 12, "mem": {"""
        val storage = MapStorage(StateStorage.KEY to raw)
        val r = StateStorage.load(storage)
        assertEquals(LoadProblem.CORRUPTED, r.problem)
        assertEquals(raw, storage.map[StateStorage.KEY_UNREADABLE])
    }

    @Test
    fun savedStateRoundTripsWithVersion() {
        val state = AppState(xp = 42, streak = 3)
        val storage = MapStorage(StateStorage.KEY to StateStorage.encode(state))
        val r = StateStorage.load(storage)
        assertNull(r.problem)
        assertEquals(state, r.state)
        assertTrue(""""schemaVersion":${StateMigrations.CURRENT}""" in StateStorage.encode(state))
    }

    @Test
    fun migrationV2ToV3MovesLevelAndPlacementIntoTheEnglishCourse() {
        val v2 = """{"schemaVersion":2,"level":"A1","placementDone":true,"xp":55,"done":["en.u01.powitania#0"]}"""
        val storage = MapStorage(StateStorage.KEY to v2)
        val r = StateStorage.load(storage)
        assertNull(r.problem)
        assertEquals("en", r.state.course)
        assertEquals(setOf("en"), r.state.courses.keys)
        assertTrue(r.state.courses.getValue("en").placementDone)
        assertTrue(r.state.placementDone)
        assertEquals("A1", r.state.level)
        assertEquals(55, r.state.xp)
        assertEquals(v2, storage.map[StateStorage.backupKey(2)])
        assertFalse(""""level"""" in StateStorage.encode(r.state).substringBefore("\"courses\""))
    }

    @Test
    fun switchingCoursesKeepsEachCoursesProgress() {
        var st = AppState()
        st = st.withProgress { copy(placementDone = true) }
        st = st.copy(course = "es")
        assertFalse(st.placementDone)
        st = st.withLevel("A2")
        st = st.copy(course = "en")
        assertTrue(st.placementDone)
        assertEquals("A1", st.level)
        val reloaded = StateStorage.load(MapStorage(StateStorage.KEY to StateStorage.encode(st))).state
        assertEquals("A2", reloaded.courses.getValue("es").level)
        assertTrue(reloaded.courses.getValue("en").placementDone)
    }

    @Test
    fun migrationV4ToV5FillsSkillsWithoutLosingProgress() {
        val v4 = """
            {"schemaVersion":4,"xp":9,"mem":{
              "en.w.cat":{"b":4,"due":900,"last":500,"n":6,"bad":1,"lastOk":true,"f":1},
              "en.w.dog":{"b":2,"due":800,"last":400,"n":2,"bad":0,"lastOk":true,"f":1},
              "en.w.old":{"b":5,"due":700,"last":300,"n":9,"bad":0,"lastOk":true,"f":0}},
             "log":[{"k":"en.w.cat","x":"dict","g":2,"r":false,"b":3,"t":450},{"k":"en.w.cat","x":"type","g":2,"r":false,"b":3,"t":460},
                    {"k":"en.w.cat","x":"dict","g":0,"r":false,"b":3,"t":500},{"k":"en.w.dog","x":"mc","g":2,"r":false,"b":1,"t":400}]}
        """.trimIndent()
        val storage = MapStorage(StateStorage.KEY to v4)
        val r = StateStorage.load(storage)
        assertNull(r.problem)
        assertEquals(v4, storage.map[StateStorage.backupKey(4)])
        assertEquals(9, r.state.xp)
        assertEquals(4, r.state.log.size)
        val cat = r.state.mem.getValue("en.w.cat")
        assertEquals(listOf(4, 6, 1), listOf(cat.b, cat.n, cat.bad))
        assertEquals(900L, cat.due)
        assertEquals(mapOf("r" to SkillMem(4, 500), "h" to SkillMem(2, 500, ok = false), "w" to SkillMem(4, 460)), cat.s.toMap())
        assertEquals(mapOf("r" to SkillMem(2, 400)), r.state.mem.getValue("en.w.dog").s.toMap())
        assertEquals(setOf("r", "w"), r.state.mem.getValue("en.w.old").s.keys) // box 5 needed a produced answer
    }

    @Test
    fun migrationV5ToV6KeepsThePolishInterface() {
        val v5 = """{"schemaVersion":5,"xp":7,"theme":"dark"}"""
        val storage = MapStorage(StateStorage.KEY to v5)
        val r = StateStorage.load(storage)
        assertNull(r.problem)
        assertEquals(v5, storage.map[StateStorage.backupKey(5)])
        assertEquals(listOf("pl", "dark", 7), listOf(r.state.language, r.state.theme, r.state.xp))
        assertEquals("pl", StateStorage.load(MapStorage(StateStorage.KEY to v1)).state.language)
        assertEquals("system", StateStorage.load(MapStorage()).state.language) // a new install follows the device
    }

    @Test
    fun migrationV3ToV4MarksExistingUsersAsOnboarded() {
        val v3 = """{"schemaVersion":3,"course":"en","courses":{"en":{"level":"A1"}},"xp":5}"""
        val r = StateStorage.load(MapStorage(StateStorage.KEY to v3))
        assertNull(r.problem)
        assertTrue(r.state.onboarded)
        assertEquals(5, r.state.xp)
        assertFalse(StateStorage.load(MapStorage()).state.onboarded) // new install sees onboarding
    }
}
