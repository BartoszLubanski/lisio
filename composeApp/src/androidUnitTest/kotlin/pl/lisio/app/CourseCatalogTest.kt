package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every catalog entry points at a bundled file whose language and level match (ADR-0012). */
class CourseCatalogTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun resource(path: String): File =
        listOf("src/commonMain/composeResources/$path", "composeApp/src/commonMain/composeResources/$path").map(::File).first { it.exists() }

    @Test fun catalogFilesExistAndMatch() {
        assertTrue(CourseCatalog.visible.isNotEmpty())
        assertEquals(CourseCatalog.all.size, CourseCatalog.all.map { it.id }.toSet().size, "duplicate course ids")
        CourseCatalog.all.forEach { info ->
            info.levels.forEach { lf ->
                assertEquals("files/${info.id}-${lf.level.lowercase()}.json", lf.file, "file naming")
                val course = json.decodeFromString(Course.serializer(), resource(lf.file).readText())
                assertEquals(info.id, course.language, "${lf.file}: language")
                assertEquals(lf.level, course.level, "${lf.file}: level")
                assertTrue(course.units.all { it.id.startsWith("${info.id}.") }, "${lf.file}: ID prefix")
            }
        }
    }
}
