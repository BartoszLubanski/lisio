package pl.lisio.app

import pl.lisio.app.platform.DesktopBack
import pl.lisio.app.ui.HomeScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Back closes the sheet on top and nothing else; on desktop it is Esc, in a browser its back button (#199). */
class SheetBackTest : ScreenShots() {
    @Test fun backClosesTheTopicSheet() {
        val a = app()
        TestScene(Device.S24.w, Device.S24.h) { HomeScreen(a) }.use { scene ->
            fun settle() = repeat(3) { scene.render(it * 100_000_000L) }
            settle()
            assertFalse(DesktopBack.dispatch(), "nothing to close on Home")
            a.topic = 0 to null
            settle()
            assertTrue(DesktopBack.dispatch())
            assertNull(a.topic)
            settle()
            assertFalse(DesktopBack.dispatch(), "the closed sheet no longer listens")
            assertEquals(pl.lisio.app.ui.Screen.Home, a.screen)
        }
    }
}
