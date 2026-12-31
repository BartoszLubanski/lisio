package pl.lisio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.*
import pl.lisio.app.ui.AppLanguage
import pl.lisio.app.ui.WithLanguage
import pl.lisio.app.ui.counted
import pl.lisio.app.ui.plural
import pl.lisio.app.ui.resolve
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Interface language (#228): the choice of the learner decides, then the system, then English. */
class AppLanguageTest {
    private val system = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(system)

    /** Draws frames until [ready]: the texts load in the background. */
    private fun TestScene.wait(ready: () -> Boolean) {
        for (frame in 0..200) {
            render(frame * 1_000_000L)
            if (ready()) return
            Thread.sleep(10)
        }
    }

    private fun texts(setting: String): List<String> {
        var shown = emptyList<String>()
        val scene = TestScene(10, 10) {
            WithLanguage(setting) {
                shown =
                    listOf(1, 3, 12).map { counted(Res.array.lesson_quit_left, it, it, 2).substringBefore(',') } + listOf(1, 9, 22).map {
                        plural(Res.array.done_due_waiting, it).resolve()
                    }
            }
        }
        try {
            scene.wait { shown.none { it.isEmpty() } }
        } finally {
            scene.close()
        }
        return shown
    }

    /** On a phone set to English "9 zadania" was shown instead of "9 zadań" (#122). */
    @Test
    fun formsFollowTheLanguageOfTheTexts() {
        val polish = listOf(
            "Zostało tylko 1 zadanie",
            "Zostały tylko 3 zadania",
            "Zostało tylko 12 zadań",
            "1 element czeka na powtórkę",
            "9 elementów czeka na powtórkę",
            "22 elementy czekają na powtórkę",
        )
        val english = listOf(
            "Only 1 task left",
            "Only 3 tasks left",
            "Only 12 tasks left",
            "1 item is waiting for a review",
            "9 items are waiting for a review",
            "22 items are waiting for a review",
        )
        for (device in listOf("en-US", "pl-PL", "es-ES")) {
            Locale.setDefault(Locale.forLanguageTag(device))
            assertEquals(polish, texts(AppLanguage.POLISH), "device language $device")
            Locale.setDefault(Locale.forLanguageTag(device))
            assertEquals(english, texts(AppLanguage.ENGLISH), "device language $device")
        }
    }

    @Test
    fun withoutPolishTextsTheAppIsInEnglish() {
        for ((device, word) in listOf("pl-PL" to "Nauka", "en-US" to "Learn", "de-DE" to "Learn")) {
            Locale.setDefault(Locale.forLanguageTag(device))
            var shown = ""
            val scene = TestScene(10, 10) { shown = stringResource(Res.string.tab_learn) }
            try {
                scene.wait { shown.isNotEmpty() }
            } finally {
                scene.close()
            }
            assertEquals(word, shown, "device language $device")
        }
    }

    /** Otherwise the result of a test would depend on the test before it. */
    @Test
    fun aSceneGivesTheLanguageBack() {
        Locale.setDefault(Locale.forLanguageTag("pl-PL"))
        texts(AppLanguage.ENGLISH)
        assertEquals("pl-PL", Locale.getDefault().toLanguageTag())
    }

    @Test
    fun changeWorksAtOnceAndKeepsTheScreen() {
        var setting by mutableStateOf(AppLanguage.POLISH)
        var shown = ""
        var opened = 0
        val scene = TestScene(10, 10) {
            WithLanguage(setting) {
                remember { opened++ }
                shown = stringResource(Res.string.tab_learn)
            }
        }
        try {
            scene.wait { shown == "Nauka" }
            assertEquals("Nauka", shown)
            setting = AppLanguage.ENGLISH
            scene.wait { shown == "Learn" }
            assertEquals("Learn", shown)
            setting = AppLanguage.SYSTEM
            scene.wait { shown == "Nauka" }
            assertEquals("Nauka", shown, "the tests run with a Polish system")
            assertEquals(1, opened, "the open screen starts from the beginning")
        } finally {
            scene.close()
        }
    }
}
