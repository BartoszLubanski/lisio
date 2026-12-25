package pl.lisio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import pl.lisio.app.resources.*
import pl.lisio.app.ui.plural
import pl.lisio.app.ui.polishPlural
import pl.lisio.app.ui.resolve
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** The real texts keep their Polish form on a device set to another language (#122). */
class PolishPluralTextTest {
    private val numbers = listOf(1, 3, 9, 12, 22)

    private fun texts(language: String): List<String> {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag(language))
        var shown = emptyList<String>()
        val scene = ImageComposeScene(10, 10, Density(1f)) {
            shown = numbers.map { polishPlural(Res.array.lesson_quit_left, it, it, 2).substringBefore(',') } +
                numbers.map { plural(Res.array.done_due_waiting, it).resolve() }
        }
        try {
            for (frame in 0..200) {
                scene.render(frame * 1_000_000L)
                if (shown.none { it.isEmpty() }) break
                Thread.sleep(10) // the texts load in the background
            }
        } finally {
            scene.close()
            Locale.setDefault(before)
        }
        return shown
    }

    @Test
    fun formsDoNotFollowTheDeviceLanguage() {
        val expected = listOf(
            "Zostało tylko 1 zadanie", "Zostały tylko 3 zadania", "Zostało tylko 9 zadań", "Zostało tylko 12 zadań", "Zostały tylko 22 zadania",
            "1 element czeka na powtórkę", "3 elementy czekają na powtórkę", "9 elementów czeka na powtórkę",
            "12 elementów czeka na powtórkę", "22 elementy czekają na powtórkę",
        )
        for (language in listOf("en-US", "pl-PL", "es-ES")) assertEquals(expected, texts(language), "device language $language")
    }
}
