package pl.lisio.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import pl.lisio.app.ui.OnboardingScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The first run asks only about things the device can do. */
class OnboardingTest : ScreenShots() {
    /** Presses the buttons with these texts one after another and returns the texts of the last screen. */
    private fun walk(services: FakeServices, vararg buttons: String): Pair<Boolean, List<String>> {
        val a = app(services = services)
        a.store.update { it.copy(onboarded = false) }
        TestScene(Device.S24.w, Device.S24.h) { OnboardingScreen(a) }.use { scene ->
            fun texts() = scene.spoken().associateBy { n -> n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } }
            fun settle() = repeat(5) {
                scene.render(it * 100_000_000L)
                Thread.sleep(20)
            }
            settle()
            for (b in buttons) {
                val node = texts()[b] ?: error("no button \"$b\" among ${texts().keys}")
                scene.click(node.boundsInRoot.center)
                settle()
            }
            return a.st.onboarded to texts().keys.filterNotNull()
        }
    }

    @Test fun withoutRemindersTheGoalIsTheLastStep() {
        val (done, _) = walk(FakeServices(), "Zacznij", "Dalej", "Dalej")
        assertTrue(done)
    }

    @Test fun withRemindersTheirHourIsAsked() {
        val services = FakeServices().apply { remindersAvailable = true }
        val (done, texts) = walk(services, "Zacznij", "Dalej", "Dalej")
        assertFalse(done)
        assertTrue("Włącz przypomnienia" in texts, "$texts")
        assertEquals(null, services.reminder)
        val (finished, _) = walk(services, "Zacznij", "Dalej", "Dalej", "Nie teraz")
        assertTrue(finished)
    }
}
