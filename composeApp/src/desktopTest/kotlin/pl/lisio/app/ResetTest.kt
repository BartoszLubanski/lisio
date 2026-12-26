package pl.lisio.app

import pl.lisio.app.data.StateStorage
import pl.lisio.app.data.Store
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** "Start again" must leave nothing of the old progress behind (#164). */
class ResetTest : ScreenShots() {
    private val services = FakeServices().also { s ->
        s.saved[StateStorage.KEY] = """{"schemaVersion":4,"onboarded":true,"xp":70,"writes":{"en.u02.o-mnie":"My name is Ewa"}}"""
        StateStorage.unreadableKeys.forEach { s.saved[it] = "{Ewa" }
        s.reminder = 18
    }

    @Test fun everyCopyAndTheReminderAreGone() {
        val store = Store(services)
        assertEquals("My name is Ewa", store.state.writes.values.single())
        store.reset()
        assertEquals(setOf(StateStorage.KEY), services.saved.keys.toSet())
        assertFalse("Ewa" in services.saved.getValue(StateStorage.KEY))
        assertEquals(0, store.state.xp)
        assertNull(services.reminder)
        assertFalse(store.state.reminder)
    }

    @Test fun settingsStay() {
        val store = Store(services)
        store.update { it.copy(theme = "dark", sound = false, audio = false, speak = false, useMic = false, goal = 50) }
        store.reset()
        val st = store.state
        assertEquals("dark", st.theme)
        assertEquals(50, st.goal)
        assertEquals(listOf(false, false, false, false), listOf(st.sound, st.audio, st.speak, st.useMic))
    }
}
