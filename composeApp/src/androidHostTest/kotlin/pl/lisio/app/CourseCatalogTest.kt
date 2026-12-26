package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.explainedFirst
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every catalog entry points at a bundled file whose language and level match (ADR-0012). */
class CourseCatalogTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun resource(path: String): File =
        listOf("src/commonMain/composeResources/$path", "composeApp/src/commonMain/composeResources/$path").map(::File).first { it.exists() }

    @Test fun everyCourseHasLanguageNamesAndAProfile() {
        CourseCatalog.all.forEach { info ->
            assertTrue(info.language in pl.lisio.app.ui.LanguageNames.codes, "${info.id}: add lang_${info.language}_* strings to LanguageNames")
            assertTrue(info.from in pl.lisio.app.ui.LanguageNames.codes, "${info.id}: add lang_${info.from}_* strings to LanguageNames")
            assertEquals(info.language, pl.lisio.app.logic.LanguageProfiles.of(info.language).code, "${info.id}: add a LanguageProfile")
        }
    }

    /** ADR-0015: the learner sees first what they can read; the order of the catalog decides the rest. */
    @Test fun coursesExplainedInTheLanguageOfTheInterfaceComeFirst() {
        val list = listOf(CourseInfo("en", "GB", emptyList()), CourseInfo("es", "ES", emptyList()), CourseInfo("pl", "PL", emptyList(), from = "en"))
        assertEquals(listOf("en", "es", "pl-en"), list.explainedFirst("pl").map { it.id })
        assertEquals(listOf("pl-en", "en", "es"), list.explainedFirst("en").map { it.id })
    }

    @Test fun catalogFilesExistAndMatch() {
        assertTrue(CourseCatalog.visible.isNotEmpty())
        assertEquals(CourseCatalog.all.size, CourseCatalog.all.map { it.id }.toSet().size, "duplicate course ids")
        CourseCatalog.all.forEach { info ->
            info.levels.forEach { lf ->
                assertEquals("files/${info.id}-${lf.level.lowercase()}.json", lf.file, "file naming")
                val course = json.decodeFromString(Course.serializer(), resource(lf.file).readText())
                assertEquals(info.language to info.from, course.language to course.from, "${lf.file}: languages")
                assertEquals(lf.level, course.level, "${lf.file}: level")
                assertTrue(course.units.all { it.id.startsWith("${info.id}.") }, "${lf.file}: ID prefix")
            }
        }
    }
}
