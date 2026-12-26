package pl.lisio.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import pl.lisio.app.ui.OnboardingScreen
import pl.lisio.app.ui.WithLanguage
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
            fun settle() = repeat(5) { scene.render(it * 100_000_000L); Thread.sleep(20) }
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

    /** Somebody who does not know the language of the first screen can change it there (#228). */
    @Test fun theFirstScreenChangesTheLanguage() {
        val a = app()
        a.store.update { it.copy(onboarded = false) }
        TestScene(Device.S24.w, Device.S24.h) { WithLanguage(a.st.language) { OnboardingScreen(a) } }.use { scene ->
            fun texts() = scene.spoken().associateBy { n -> n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } }
            fun settle() = repeat(5) { scene.render(it * 100_000_000L); Thread.sleep(20) }
            settle()
            assertTrue("Zacznij" in texts(), "${texts().keys}")
            for ((label, language, button) in listOf(Triple("English", "en", "Start"), Triple("Polski", "pl", "Zacznij"))) {
                scene.click(texts().getValue(label).boundsInRoot.center)
                settle()
                assertEquals(language, a.st.language)
                assertTrue(button in texts(), "${texts().keys}")
            }
        }
    }

    /** With English buttons the learner should know before the start that the course itself speaks Polish (#229). */
    @Test fun theCourseSaysThatItIsExplainedInAnotherLanguage() {
        for ((language, start, expected) in listOf(Triple("en", "Start", 2), Triple("pl", "Zacznij", 0))) {
            val a = app()
            a.store.update { it.copy(onboarded = false, language = language) }
            TestScene(Device.S24.w, Device.S24.h) { WithLanguage(a.st.language) { OnboardingScreen(a) } }.use { scene ->
                fun texts() = scene.spoken().mapNotNull { n -> n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }?.let { it to n } }
                fun settle() = repeat(5) { scene.render(it * 100_000_000L); Thread.sleep(20) }
                settle()
                scene.click(texts().first { it.first == start }.second.boundsInRoot.center)
                settle()
                assertEquals(expected, texts().count { "Explained in Polish" in it.first }, "${texts().map { it.first }}")
            }
        }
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
