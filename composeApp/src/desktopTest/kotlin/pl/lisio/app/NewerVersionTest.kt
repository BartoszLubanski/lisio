package pl.lisio.app

import pl.lisio.app.data.StateStorage
import pl.lisio.app.data.Store
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.ThemeMode
import pl.lisio.app.ui.UpdateAppScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** An older app must leave the progress of a newer one alone (#170). */
class NewerVersionTest : ScreenShots() {
    private val newer = """{"schemaVersion":99,"xp":9000,"something":{"new":true}}"""

    private fun services() = FakeServices().also { it.saved[StateStorage.KEY] = newer }

    @Test fun nothingIsWritten() {
        val services = services()
        val store = Store(services)
        assertTrue(store.needsUpdate)
        store.rollDay()
        store.addXp(50)
        store.update { goal = 30 }
        store.flush()
        assertFalse(store.saveFailed)
        assertEquals(mapOf(StateStorage.KEY to newer), services.saved.toMap())
    }

    @Test fun theAppOnlyAsksForAnUpdate() {
        val services = services()
        shot("app-update", width = Device.S24.w, height = Device.S24.h) { App(services) }
        assertEquals(mapOf(StateStorage.KEY to newer), services.saved.toMap())
    }

    @Test fun updateScreenOnEveryDevice() {
        for (d in Device.entries) device("update", d, ThemeMode.LIGHT) { UpdateAppScreen() }
        device("update", Device.S24, ThemeMode.DARK) { UpdateAppScreen() }
        device("update", Device.SMALL, ThemeMode.LIGHT, font = 1.5f) { UpdateAppScreen() }
    }
}
