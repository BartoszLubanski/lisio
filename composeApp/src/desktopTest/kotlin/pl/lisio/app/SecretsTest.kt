package pl.lisio.app

import pl.lisio.app.data.StateStorage
import pl.lisio.app.data.Store
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The API key is kept apart from the progress (#185). */
class SecretsTest : ScreenShots() {
    private val services = FakeServices()
    private fun progress() = services.saved.getValue(StateStorage.KEY)

    @Test fun keyOfAnEarlierVersionMovesOut() {
        services.saved[StateStorage.KEY] = """{"schemaVersion":5,"xp":70,"apiKey":"sk-old"}"""
        val store = Store(services)
        assertEquals("sk-old", store.apiKey)
        assertEquals(70, store.state.xp)
        assertFalse("sk-old" in progress() || "apiKey" in progress(), "the key leaves the progress at the first start")
        assertEquals("sk-old", Store(services).apiKey, "and is still there after the next one")
    }

    @Test fun noCopyHasTheKey() {
        // migrated and corrected, so two copies are made
        services.saved[StateStorage.KEY] = """{"schemaVersion":4,"xp":-3,"apiKey":"sk-old"}"""
        Store(services)
        assertTrue(services.saved.size >= 3, services.saved.keys.toString())
        assertFalse(services.saved.values.any { "sk-old" in it })
    }

    @Test fun newerKeyIsNotReplacedByAnOldOne() {
        services.savedSecrets["api-key"] = "sk-new"
        services.saved[StateStorage.KEY] = """{"schemaVersion":5,"apiKey":"sk-old"}"""
        assertEquals("sk-new", Store(services).apiKey)
    }

    @Test fun emptyFieldOfAnEarlierVersionJustGoes() {
        services.saved[StateStorage.KEY] = """{"schemaVersion":5,"xp":70,"apiKey":""}"""
        assertEquals("", Store(services).apiKey)
        assertFalse("apiKey" in progress())
        assertFalse("api-key" in services.savedSecrets)
    }

    @Test fun keyCanBeChangedAndRemovedAndSurvivesAReset() {
        val store = Store(services)
        store.changeApiKey("sk-1")
        store.reset()
        assertEquals("sk-1", store.apiKey)
        store.changeApiKey("")
        assertFalse("api-key" in services.savedSecrets)
    }
}
