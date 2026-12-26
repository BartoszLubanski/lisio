package pl.lisio.app

import java.awt.Font
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every character the app shows is in a font we bring. Without it, the web version would download a font from Google (#200).
 * A character missing in Nunito is drawn in `scripts/make_symbols_font.py`.
 */
class FontCoverageTest {
    private fun file(path: String) = listOf("src/$path", "composeApp/src/$path").map(::File).first { it.exists() }
    private fun font(path: String) = Font.createFont(Font.TRUETYPE_FONT, file(path))

    private val fonts = listOf(
        font("commonMain/composeResources/font/nunito.ttf"),
        font("wasmJsMain/composeResources/font/lisio_symbols.ttf"),
    )

    private fun missing(text: String) = text.filter { c -> !c.isISOControl() && fonts.none { it.canDisplay(c) } }.toSet()

    @Test
    fun textsUseOnlyCharactersOfOurFonts() {
        val texts = file("commonMain/composeResources/files").listFiles()!!.filter { it.extension == "json" } +
            listOf("values", "values-pl").map { file("commonMain/composeResources/$it/strings.xml") }
        assertEquals(emptyMap(), texts.associate { it.path to missing(it.readText()) }.filterValues { it.isNotEmpty() })
    }

    @Test
    fun uiCodeUsesOnlyCharactersOfOurFonts() {
        val code = file("commonMain/kotlin/pl/lisio/app/ui").walk().filter { it.extension == "kt" }
        assertEquals(emptyMap(), code.associate { it.name to missing(it.readText()) }.filterValues { it.isNotEmpty() })
    }
}
