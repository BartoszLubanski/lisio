package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Word pictures (#102): every word has one, no file is left over, and the whole set stays small enough to ship in the app. */
class PicturesTest {
    private fun file(path: String) = listOf("src/commonMain/composeResources/$path", "composeApp/src/commonMain/composeResources/$path").map(::File).first { it.exists() }
    private val json = Json { ignoreUnknownKeys = true }
    private val courses = CourseCatalog.all.flatMap { it.levels }.map { json.decodeFromString(Course.serializer(), file(it.file).readText()) }
    private val used = courses.flatMap { c -> c.units.flatMap { u -> u.words.map { it.img } } }.toSet()
    private val files = file("files/pics").listFiles()!!.toList()

    @Test fun everyWordHasAPicture() {
        val missing = used - files.map { it.nameWithoutExtension }.toSet()
        assertTrue("" !in used && missing.isEmpty(), "${missing.size} missing pictures: $missing")
    }

    @Test fun noUnusedPictures() = assertEquals(emptySet(), files.map { it.nameWithoutExtension }.toSet() - used)

    @Test fun picturesAreSmallWebp() {
        files.forEach { f ->
            val head = f.inputStream().use { it.readNBytes(12) }
            assertEquals("RIFFWEBP", String(head, 0, 4) + String(head, 8, 4), f.name)
            assertTrue(f.length() < 60_000, "${f.name}: ${f.length()} B")
        }
        val total = files.sumOf { it.length() }
        assertTrue(total < 10_000_000, "pictures take $total B")
    }
}
