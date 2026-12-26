package pl.lisio.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The reminder switch must tell the truth (#173). */
class ReminderTest : ScreenShots() {
    private val services = FakeServices().apply { remindersAvailable = true }

    @Test fun refusedPermissionTurnsTheSwitchOff() {
        val a = app(services = services)
        services.reminder = 18
        services.notificationsAllowed = false
        a.store.update { it.copy(reminder = true) }
        a.applyReminder("title", "body")
        assertFalse(a.st.reminder)
        assertNull(services.reminder)
        assertNotNull(a.toast)
        shot("app-reminder-not-allowed", width = Device.S24.w, height = Device.S24.h) { Root(a) }
    }

    @Test fun startSetsTheReminderAgain() {
        app(services = services).store.update { it.copy(reminder = true, reminderHour = 20) }
        shot("app-reminder-start", width = Device.S24.w, height = Device.S24.h) { App(services) }
        assertEquals(20, services.reminder)
        services.reminder = null
        app(services = services).store.update { it.copy(reminder = false) }
        shot("app-reminder-start", width = Device.S24.w, height = Device.S24.h) { App(services) }
        assertNull(services.reminder)
    }

    @Test fun allowedReminderStaysOn() {
        val a = app(services = services)
        a.store.update { it.copy(reminder = true, reminderHour = 8) }
        a.applyReminder("title", "body")
        assertTrue(a.st.reminder)
        assertEquals(8, services.reminder)
        assertNull(a.toast)
    }
}
