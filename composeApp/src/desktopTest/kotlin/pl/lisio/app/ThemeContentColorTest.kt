package pl.lisio.app

import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import pl.lisio.app.ui.DarkColors
import pl.lisio.app.ui.LightColors
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

/** Text and icons without an explicit colour follow the theme (#104): black text on the dark ground was the bug. */
class ThemeContentColorTest {
    private fun contentColor(mode: String): Color {
        var seen = Color.Unspecified
        val scene = ImageComposeScene(10, 10) { LisTheme(mode) { seen = LocalContentColor.current } }
        scene.render()
        scene.close()
        return seen
    }

    @Test fun darkThemeContentColorIsLightText() = assertEquals(DarkColors.text, contentColor(ThemeMode.DARK))

    @Test fun lightThemeContentColorIsDarkText() = assertEquals(LightColors.text, contentColor(ThemeMode.LIGHT))
}
