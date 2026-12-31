package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExerciseFactory
import pl.lisio.app.logic.SimilarPictures
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Word pictures (#102): every word has one, no file is left over, and the whole set stays small enough to ship in the app. */
class PicturesTest {
    private fun file(path: String) = listOf("src/commonMain/composeResources/$path", "composeApp/src/commonMain/composeResources/$path")
        .map(::File)
        .first { it.exists() }
    private val json = Json { ignoreUnknownKeys = true }
    private val courses = CourseCatalog.all.flatMap { it.levels }.map {
        json
            .decodeFromString(Course.serializer(), file(it.file).readText())
    }
    private val used = courses.flatMap { c -> c.units.flatMap { u -> u.words.map { it.img } } }.toSet()
    private val files = file("files/pics").listFiles()!!.toList()

    @Test fun everyWordHasAPicture() {
        val missing = used - files.map { it.nameWithoutExtension }.toSet()
        assertTrue("" !in used && missing.isEmpty(), "${missing.size} missing pictures: $missing")
    }

    /** "sometimes" shows a woman eating pizza: without its sentence such a picture would be a riddle in the picture exercise. */
    @Test fun aPictureOfASentenceNeedsTheSentenceInEveryCourse() {
        val words = courses.flatMap { c -> c.units.flatMap { it.words }.map { c.language to it } }
        val ofSentences = words.filter { (_, w) -> w.ex != null }.map { (_, w) -> w.img }.toSet()
        assertEquals(
            emptyList(),
            words.filter { (_, w) -> w.ex == null && w.img in ofSentences }.map { (language, w) -> "$language ${w.text} (${w.img})" },
        )
    }

    @Test fun noUnusedPictures() = assertEquals(emptySet(), files.map { it.nameWithoutExtension }.toSet() - used)

    @Test fun picturesAreSmallWebp() {
        files.forEach { f ->
            val head = f.inputStream().use { it.readNBytes(12) }
            assertEquals("RIFFWEBP", String(head, 0, 4) + String(head, 8, 4), f.name)
            assertTrue(f.length() < 60_000, "${f.name}: ${f.length()} B")
        }
        val total = files.sumOf { it.length() }
        assertTrue(total < 12_000_000, "pictures take $total B")
    }

    @Test fun similarPicturesAreNeverOptionsTogether() {
        assertEquals(emptySet(), SimilarPictures.GROUPS.flatten().toSet() - used, "unknown picture keys")
        var seen = 0
        courses.forEach { c ->
            val factory = ExerciseFactory(c, AppState(), audioOn = true, now = 0, rnd = Random(1))
            c.units.indices.forEach { ui ->
                repeat(5) {
                    (1..2).flatMap { factory.lesson(ui, it) }.filterIsInstance<Ex.Pick>().forEach { pick ->
                        seen++
                        pick.opts.filter { it != pick.w }.forEach {
                            assertFalse(SimilarPictures.similar(it.img, pick.w.img), "${pick.w.text} / ${it.text}")
                        }
                    }
                }
            }
        }
        assertTrue(seen > 500, "only $seen picture exercises checked")
    }
}
