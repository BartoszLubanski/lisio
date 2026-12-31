package pl.lisio.app

import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import pl.lisio.app.ui.DarkColors
import pl.lisio.app.ui.LightColors
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Text and icons without an explicit colour follow the theme (#104): black text on the dark ground was the bug. */
class ThemeContentColorTest {
    private fun contentColor(mode: String): Color {
        var seen = Color.Unspecified
        val scene = TestScene(10, 10) { LisTheme(mode) { seen = LocalContentColor.current } }
        scene.render()
        scene.close()
        return seen
    }

    @Test fun darkThemeContentColorIsLightText() = assertEquals(DarkColors.text, contentColor(ThemeMode.DARK))

    /** WCAG AA: 4.5 : 1 for every text color on the backgrounds it is used on (#187). */
    @Test fun textIsEasyToRead() {
        fun contrast(a: Color, b: Color): Float {
            val (x, y) = listOf(a.luminance(), b.luminance()).sortedDescending()
            return (x + 0.05f) / (y + 0.05f)
        }
        for (c in listOf(LightColors, DarkColors)) {
            val grounds = listOf(c.ground, c.surface)
            val pairs = listOf(c.text, c.muted, c.primaryText, c.okText, c.badText, c.blueText).flatMap { t -> grounds.map { t to it } } +
                listOf(c.text to c.soft, c.muted to c.soft) + listOf(
                    c.okLight,
                    c.badLight,
                    c.primaryLight,
                    c.blueLight,
                    c.goldLight,
                    c.funBg,
                ).map { c.text to it } +
                listOf(
                    c.primaryDeep to c.primaryLight,
                    c.okDeep to c.okLight,
                    c.badDeep to c.badLight,
                    c.blueDeep to c.blueLight,
                    c.goldDeep to c.goldLight,
                ) +
                listOf(c.primary, c.ok, c.bad, c.blue).map { Color.White to it }
            for ((text, ground) in pairs) assertTrue(contrast(text, ground) >= 4.5f, "$text on $ground: ${contrast(text, ground)}")
        }
    }

    @Test fun lightThemeContentColorIsDarkText() = assertEquals(LightColors.text, contentColor(ThemeMode.LIGHT))
}
