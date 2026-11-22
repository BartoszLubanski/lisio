package pl.lisio.app

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import pl.lisio.app.data.AppState
import pl.lisio.app.data.LoadProblem
import pl.lisio.app.data.StateMigrations
import pl.lisio.app.data.StateStorage
import pl.lisio.app.platform.KeyValueStore
import kotlin.test.*

class StateStorageTest {
    private class MapStorage(vararg entries: Pair<String, String>) : KeyValueStore {
        val map = mutableMapOf(*entries)
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String) { map[key] = value }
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
    fun unversionedStateLoadsAsVersion1WithoutLoss() {
        val storage = MapStorage(StateStorage.KEY to v1)
        val r = StateStorage.load(storage)
        assertNull(r.problem)
        assertEquals(120, r.state.xp)
        assertEquals(5, r.state.streak)
        assertEquals(3, r.state.mem.getValue("w|A1|0|3").b)
        assertEquals(setOf("A1|0|0", "A1|0|1"), r.state.done)
        assertEquals(StateMigrations.CURRENT, r.state.schemaVersion)
        assertEquals(setOf(StateStorage.KEY), storage.map.keys) // nothing to migrate, no backup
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
        assertEquals(raw, storage.map[StateStorage.KEY_UNREADABLE])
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
}
