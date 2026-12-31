package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.explainedIn
import pl.lisio.app.ui.AppLanguage
import pl.lisio.app.ui.Flags
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Every catalog entry points at a bundled file whose language and level match (ADR-0012). */
class CourseCatalogTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun resource(path: String): File =
        listOf("src/commonMain/composeResources/$path", "composeApp/src/commonMain/composeResources/$path").map(::File).first {
            it.exists()
        }

    @Test fun everyCourseHasLanguageNamesAndAProfile() {
        CourseCatalog.all.forEach { info ->
            assertTrue(
                info.language in pl.lisio.app.ui.LanguageNames.codes,
                "${info.id}: add lang_${info.language}_* strings to LanguageNames",
            )
            assertTrue(info.from in pl.lisio.app.ui.LanguageNames.codes, "${info.id}: add lang_${info.from}_* strings to LanguageNames")
            assertTrue(setOf(info.language, info.from).all { it in Flags.codes }, "${info.id}: draw the flags of both languages in Flags")
            assertEquals(info.language, pl.lisio.app.logic.LanguageProfiles.of(info.language).code, "${info.id}: add a LanguageProfile")
        }
    }

    /** ADR-0016: the learner sees the courses explained in the language they speak, and every such language has one. */
    @Test fun everyLanguageOfTheAppHasACourse() {
        val list = listOf(CourseInfo("en", emptyList()), CourseInfo("es", emptyList()), CourseInfo("pl", emptyList(), from = "en"))
        assertEquals(listOf("en", "es"), list.explainedIn("pl").map { it.id })
        assertEquals(listOf("pl-en"), list.explainedIn("en").map { it.id })
        assertEquals(setOf(AppLanguage.POLISH, AppLanguage.ENGLISH), CourseCatalog.visible.map { it.from }.toSet())
    }

    /** A course that is still being written says how many units it has; a complete first level ends with an exam. */
    @Test fun theCatalogTellsTheTruth() {
        CourseCatalog.all.forEach { info ->
            val first = json.decodeFromString(Course.serializer(), resource(info.levels.first().file).readText())
            if (!info.complete) assertEquals(first.units.size to 1, info.unitsSoFar to info.levels.size, info.id)
            if (info.visible) assertEquals(info.complete, first.exam != null, info.id)
        }
    }

    /** Texts nobody with a good knowledge of the language has read are not sold as finished; English, the main course, comes first. */
    @Test fun uncheckedCoursesAreOfferedAsBeta() {
        assertEquals(listOf("es", "pl-en"), CourseCatalog.visible.filter { it.beta }.map { it.id })
        assertFalse(CourseCatalog.default.beta)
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
