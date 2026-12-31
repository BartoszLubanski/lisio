package pl.lisio.app

import pl.lisio.app.data.StateStorage
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Streak
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.ThemeMode
import pl.lisio.app.ui.UpdateAppScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A bad value in the saved progress must not crash the start (#171). */
class DamagedProgressTest : ScreenShots() {
    @Test fun theAppStartsWithBoxesOutOfRange() {
        for (box in listOf(9, -1)) {
            val services = FakeServices()
            val word = course.units[0].words[0].id
            services.saved[StateStorage.KEY] =
                """{"schemaVersion":5,"onboarded":true,"course":"xx","mem":{"$word":{"b":$box,"due":1,"last":1,"n":1,"s":{"h":{"b":$box}}}}}"""
            val a = app(services = services)
            a.wordStrengths()
            assertEquals(1, a.dueCount())
            shot("app-damaged-progress", width = Device.S24.w, height = Device.S24.h) { App(services) }
        }
    }
}

/** An older app must leave the progress of a newer one alone (#170). */
class NewerVersionTest : ScreenShots() {
    private val newer = """{"schemaVersion":99,"xp":9000,"something":{"new":true}}"""

    private fun services() = FakeServices().also { it.saved[StateStorage.KEY] = newer }

    @Test fun nothingIsWritten() {
        val services = services()
        val store = Store(services)
        assertTrue(store.needsUpdate)
        store.rollDay()
        store.update { Streak.addXp(it, store.today(), 50).state }
        store.update { it.copy(goal = 30) }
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
