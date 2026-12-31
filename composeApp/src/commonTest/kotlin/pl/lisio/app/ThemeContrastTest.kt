package pl.lisio.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import pl.lisio.app.ui.DarkColors
import pl.lisio.app.ui.LightColors
import pl.lisio.app.ui.LisColors
import pl.lisio.app.ui.strengthColor
import kotlin.test.Test
import kotlin.test.assertTrue

/** Text tokens reach WCAG AA (4.5:1) on the backgrounds they are used on, in both themes (#86). */
class ThemeContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return maxOf(la, lb).toDouble() / minOf(la, lb)
    }

    private fun pairs(c: LisColors) = listOf(
        "text/ground" to (c.text to c.ground), "text/surface" to (c.text to c.surface), "muted/ground" to (c.muted to c.ground),
        "muted/surface" to (c.muted to c.surface), "primaryText/ground" to (c.primaryText to c.ground),
        "primaryText/surface" to (c.primaryText to c.surface),
        "okText/surface" to (c.okText to c.surface), "badText/surface" to (c.badText to c.surface),
        "blueText/surface" to (c.blueText to c.surface),
        "primaryDeep/primaryLight" to (c.primaryDeep to c.primaryLight), "okDeep/okLight" to (c.okDeep to c.okLight),
        "badDeep/badLight" to (c.badDeep to c.badLight), "blueDeep/blueLight" to (c.blueDeep to c.blueLight),
        "goldDeep/goldLight" to (c.goldDeep to c.goldLight),
        "white/primary" to (Color.White to c.primary), "white/ok" to (Color.White to c.ok), "white/bad" to (Color.White to c.bad),
        "white/blue" to (Color.White to c.blue), "white/ink" to (Color.White to c.ink),
    )

    @Test
    fun lightThemeTextContrast() = check(LightColors)

    @Test
    fun darkThemeTextContrast() = check(DarkColors)

    /** Marks that mean something need 3:1 (WCAG 1.4.11): how well a word is remembered, the borders of fields and switches, progress. */
    @Test
    fun marksCanBeSeen() {
        for (c in listOf(LightColors, DarkColors)) {
            val marks = (1..4).map { "strength $it" to strengthColor(it, c) } + listOf("border" to c.muted, "progress" to c.okText)
            val failing = marks
                .flatMap { (name, color) ->
                    listOf("$name/surface" to ratio(color, c.surface), "$name/ground" to ratio(color, c.ground))
                }.filter { it.second < 3.0 }
            assertTrue(failing.isEmpty(), "below 3:1 (dark=${c.dark}): $failing")
        }
    }

    private fun check(c: LisColors) {
        val failing = pairs(c).map { (name, p) -> name to ratio(p.first, p.second) }.filter { it.second < 4.5 }
        assertTrue(failing.isEmpty(), "below 4.5:1 (dark=${c.dark}): $failing")
    }
}
