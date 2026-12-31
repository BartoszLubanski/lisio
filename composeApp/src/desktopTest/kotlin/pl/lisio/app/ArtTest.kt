package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.model.ArtKeys
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.ui.DECOR_KEYS
import pl.lisio.app.ui.ScreenArt
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pictures of the app itself (#144, #145): covers, scenes, decorations, screen pictures and avatars. */
class ArtTest {
    private fun file(path: String) = listOf(path, "composeApp/$path").map(::File).first { it.exists() }
    private val files = file("src/commonMain/composeResources/files/art").listFiles()!!.toList()
    private val keys =
        ArtKeys.COVERS + ArtKeys.SCENES.map { "scene-$it" } + DECOR_KEYS.map { "decor-$it" } + ScreenArt.all +
            ArtKeys.AVATARS.map { "avatar-$it" }

    @Test fun everyKeyHasAPictureAndNoFileIsLeftOver() {
        val names = files.map { it.nameWithoutExtension }.toSet()
        assertEquals(emptySet(), keys - names, "missing pictures")
        assertEquals(emptySet(), names - keys, "unused pictures")
    }

    @Test fun everyAcceptedPictureIsDescribed() {
        val rows = listOf("art/covers.tsv", "../art/covers.tsv").map(::File).first { it.exists() }.readLines().map { it.split('\t') }
        assertEquals(keys, rows.map { it[0] }.toSet())
        assertEquals(emptyList(), rows.filter { it[2] == "0" }.map { it[0] }, "pictures nobody has checked")
    }

    /** A cover no topic uses and a person nobody plays would only make the app bigger. */
    @Test fun coursesUseEveryCoverSceneAndAvatar() {
        val json = Json { ignoreUnknownKeys = true }
        val courses = CourseCatalog.all.flatMap { it.levels }.map {
            json.decodeFromString(Course.serializer(), file("src/commonMain/composeResources/${it.file}").readText())
        }
        val units = courses.flatMap { it.units }
        assertEquals(ArtKeys.COVERS, units.map { it.cover }.toSet())
        assertEquals(ArtKeys.SCENES, units.mapNotNull { it.scene }.toSet())
        assertEquals(
            ArtKeys.AVATARS,
            (
                units.flatMap { u -> u.story.who.map { it.avatar } } +
                    courses.flatMap { c -> c.tasks.map { it.avatar } + c.exam?.tasks.orEmpty().flatMap { t -> t.who.map { it.avatar } } }
                ).toSet(),
        )
    }

    @Test fun picturesAreSmallWebp() {
        files.forEach { f ->
            val head = f.inputStream().use { it.readNBytes(12) }
            assertEquals("RIFFWEBP", String(head, 0, 4) + String(head, 8, 4), f.name)
            assertTrue(f.length() < 90_000, "${f.name}: ${f.length()} B")
        }
        val total = files.sumOf { it.length() }
        assertTrue(total < 3_000_000, "pictures take $total B")
    }
}
