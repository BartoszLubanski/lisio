package pl.lisio.app

import androidx.compose.ui.unit.Density
import pl.lisio.app.data.Store
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A learner whose progress cannot be saved must know it (#167). */
class FailedSaveTest : ScreenShots() {
    private val services = FakeServices()

    private fun lesson(a: AppController) {
        a.startLesson(0, 0)
        var steps = 0
        while (a.screen == Screen.Lesson && steps++ < 200) answer(a.lesson!!, true)
    }

    @Test fun theNextGoodSaveWritesEverything() {
        val a = app(services = services)
        services.diskFull = true
        lesson(a)
        assertTrue(a.store.saveFailed)
        assertEquals(0, Store(services).state.xp)
        services.diskFull = false
        a.store.update { it.copy(goal = 30) }
        assertFalse(a.store.saveFailed)
        assertEquals(a.st.xp, Store(services).state.xp)
        assertTrue(a.st.xp > 0)
    }

    @Test fun goingToTheBackgroundTriesAgain() {
        val a = app(services = services)
        services.diskFull = true
        lesson(a)
        a.store.flush()
        assertTrue(a.store.saveFailed)
        services.diskFull = false
        a.store.flush()
        assertFalse(a.store.saveFailed)
        assertEquals(a.st.xp, Store(services).state.xp)
    }

    @Test fun aStoreThatWritesLaterReportsInTheBackground() {
        val a = app(services = services)
        services.writesLater = true
        services.diskFull = true
        lesson(a)
        assertFalse(a.store.saveFailed)
        a.store.flush()
        assertTrue(a.store.saveFailed)
    }

    @Test fun theMessageComesOnceAndNotAfterEveryAnswer() {
        val a = app(services = services)
        val scene = TestScene(360, 780, Density(1f)) { LisTheme(ThemeMode.LIGHT) { Root(a) } }
        try {
            fun frames(n: Int) = repeat(n) {
                Thread.sleep(5)
                scene.render(it * 16_000_000L)
            }
            frames(5)
            assertNull(a.toast)
            services.diskFull = true
            a.store.update { it.copy(goal = 30) }
            frames(5)
            assertNotNull(a.toast)
            a.toast = null
            repeat(3) {
                a.store.update { it }
                frames(3)
            }
            assertNull(a.toast, "said once is enough")
            services.diskFull = false
            a.store.update { it }
            frames(3)
            assertNull(a.toast)
        } finally {
            scene.close()
        }
        services.diskFull = true
        a.store.update { it }
        shot("app-save-failed", width = 360, height = 780) { Root(a) }
    }
}
