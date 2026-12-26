package pl.lisio.app

import pl.lisio.app.data.Changes
import pl.lisio.app.data.StateStorage
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Streak
import kotlin.test.*

/** What the store adds to the progress, so it can be merged with another device (#210). */
class StoreIdentityTest : ScreenShots() {
    private fun Store.earn(xp: Int) = update { Streak.addXp(it, today(), xp).state }

    @Test fun theIdentityIsKeptOutsideTheProgress() {
        val phone = FakeServices()
        val id = Store(phone).state.device
        assertTrue(id.isNotEmpty())
        assertEquals(id, Store(phone).state.device, "the same after the next start")
        assertNotEquals(id, Store(FakeServices()).state.device)
    }

    @Test fun aBackupOnAnotherPhoneGetsItsOwnIdentity() {
        val old = FakeServices()
        Store(old).earn(30)
        val new = FakeServices().also { it.saved += old.saved } // a backup has the progress, but not the secrets
        val store = Store(new)
        val st = store.state
        assertEquals(30, st.xp)
        assertNotEquals(Store(old).state.device, st.device)
        assertEquals(30, st.others.getValue(Store(old).state.device).xp)
        store.earn(5)
        val again = Store(new).state
        assertEquals(35, again.xp)
        assertEquals(1, again.others.size)
    }

    @Test fun onlyRealChangesGetADate() {
        val services = FakeServices()
        val store = Store(services)
        store.update { it.copy(theme = "dark", courses = mapOf("en" to it.progress), xp = 5) }
        assertTrue(store.state.changed.isEmpty(), "${store.state.changed}")
        store.update { it.copy(goal = 50, postponed = setOf("listen|en.w.cat")) }
        assertEquals(setOf(Changes.SETTINGS, Changes.postponed("listen|en.w.cat")), store.state.changed.keys)
        assertEquals(services.nowMillis() / 100_000, store.state.changed.getValue(Changes.SETTINGS) / 100_000)
        val loaded = Store(services)
        val before = loaded.state.changed
        loaded.update { it }
        assertEquals(before, loaded.state.changed, "loading is not a change")
    }

    @Test fun startingAgainIsRemembered() {
        val store = Store(FakeServices())
        store.update { it.copy(goal = 50, writes = mapOf("en.u02.o-mnie" to "I am Ewa"), onboarded = true) }
        val device = store.state.device
        store.reset()
        assertEquals(1, store.state.resets)
        assertEquals(device, store.state.device)
        assertEquals(setOf(Changes.SETTINGS), store.state.changed.keys)
        assertFalse("en.u02" in StateStorage.encode(store.state))
    }
}
