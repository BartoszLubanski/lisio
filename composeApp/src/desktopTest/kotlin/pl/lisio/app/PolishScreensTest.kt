package pl.lisio.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.PolishProfile
import pl.lisio.app.logic.tokens
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.LevelFile
import pl.lisio.app.model.Sentence
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.LessonController
import pl.lisio.app.ui.LessonScreen
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.WindowFrame
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Exercises of a course that teaches Polish (#231); the sentences are written here, so that changes to the course do not break them. */
class PolishScreensTest : ScreenShots() {
    private val home = Sentence("Mama jest w domu.", "Mum is at home.", "pl-en.s.u01.01", alts = listOf("Mama / jest / w domu"))

    private fun polishApp(): AppController {
        val services = FakeServices()
        val store = Store(services).apply { update { it.copy(onboarded = true, course = "pl-en") } }
        return AppController(
            services,
            store,
            CourseInfo("pl", listOf(LevelFile("A1", "files/pl-en-a1.json")), from = "en"),
            course.copy(language = "pl", from = "en"),
        )
    }

    private val SemanticsNode.words: String
        get() = (
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
            ).joinToString(
            " ",
        )

    private var frame = 0L
    private fun TestScene.settle() = (1..25)
        .map {
            Thread.sleep(5)
            render(++frame * 60_000_000L)
        }.last()
    private fun TestScene.tap(words: String) {
        val node = spoken().first { it.words == words && it.config.contains(SemanticsActions.OnClick) }
        assertTrue(assertNotNull(node.config[SemanticsActions.OnClick].action)())
        settle()
    }
    private fun TestScene.typed() = spoken().firstNotNullOf { it.config.getOrNull(SemanticsProperties.EditableText) }.text

    @Test fun allPolishLettersFitWithoutScrolling() {
        for ((width, font) in listOf(320 to 1f, 320 to 2f, 360 to 1f, 360 to 2f, 800 to 1f)) {
            val height = if (font > 1f) 1100 else 568 // a large font moves the letters down the page
            val a = polishApp()
            val lc = LessonController(a, listOf(Ex.Write(0, home, home.id)), LessonMode.Lesson(0, 1, replay = false))
            TestScene(width, height, Density(1f, font)) { LisTheme { WindowFrame { LessonScreen(a, lc) } } }.use { scene ->
                scene.settle()
                val keys = scene.spoken().filter { it.words.length == 1 && it.words[0] in PolishProfile.typingExtras }
                assertEquals(PolishProfile.typingExtras, keys.joinToString("") { it.words }, "$width dp")
                keys.forEach { k ->
                    val b = k.boundsInRoot
                    assertTrue(
                        b.left >= 0 && b.right <= width && b.width >= 24 && b.height >= 40,
                        "${k.words} on $width dp, font $font: $b",
                    )
                }
                scene.tap("ś")
                scene.tap("ż")
                assertEquals("śż", scene.typed())
                File(out, "polish-letters-$width-$font.png").writeBytes(assertNotNull(scene.settle().encodeToData()).bytes)
            }
        }
    }

    private fun build(vararg words: String, check: (TestScene, LessonController) -> kotlin.Unit) {
        val a = polishApp()
        val toks = tokens(home.text, PolishProfile)
        val lc = LessonController(
            a,
            listOf(Ex.Build(0, home, toks, toks + "kot", listen = false, key = home.id, tag = null)),
            LessonMode.Lesson(0, 1, replay = false),
        )
        TestScene(360, 780) { LisTheme { WindowFrame { LessonScreen(a, lc) } } }.use { scene ->
            scene.settle()
            words.forEach { scene.tap(it) }
            scene.tap("Sprawdź")
            check(scene, lc)
        }
    }

    @Test fun anotherRightOrderOfTheTilesIsAccepted() = build("w", "domu", "jest", "Mama") { scene, lc ->
        assertEquals(true, assertNotNull(lc.feedback).ok)
        assertTrue(scene.spoken().any { "Też dobrze! W kursie: Mama jest w domu." in it.words })
    }

    @Test fun anUnlistedOrderGetsAHintAndCostsNoHeart() = build("Mama", "w", "jest", "domu") { scene, lc ->
        assertEquals(null, lc.feedback)
        assertTrue(scene.spoken().any { "częściej spotykanej kolejności" in it.words })
        val hearts = lc.hearts
        scene.tap("Sprawdź")
        assertEquals(false, assertNotNull(lc.feedback).ok)
        assertEquals(hearts, lc.hearts)
    }
}
