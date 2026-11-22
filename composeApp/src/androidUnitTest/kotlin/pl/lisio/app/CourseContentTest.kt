package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.data.AppState
import pl.lisio.app.data.MigrationV2Map
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExerciseFactory
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.model.ContentValidator
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Runs the real A1 content through the lesson generator: every lesson of every unit is generated and choice
 * exercises contain the correct answer. A JVM test because it reads the file from disk (Compose resources are not available in tests).
 */
class CourseContentTest {
    /** Every content file in the catalog (all courses and levels). */
    private val courses: List<Course> by lazy {
        CourseCatalog.all.flatMap { it.levels }.map { lf ->
            val f = listOf("src/commonMain/composeResources/${lf.file}", "composeApp/src/commonMain/composeResources/${lf.file}")
                .map(::File).first { it.exists() }
            json.decodeFromString(Course.serializer(), f.readText())
        }
    }
    private val english: Course by lazy { courses.first { it.language == "en" && it.level == "A1" } }
    private val Course.name get() = "$language-$level"

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }

    /** All content conventions and stable IDs (ContentValidator, wiki 03 §4.4). */
    @Test fun contentFollowsConventions() {
        courses.forEach { course ->
            ContentValidator.warnings(course).forEach { println("content warning (${course.name}): $it") }
            val problems = ContentValidator.validate(course)
            assertTrue(problems.isEmpty(), "${course.name}:" + System.lineSeparator() + problems.joinToString(System.lineSeparator()))
        }
    }

    /** Migration 1→2 must not point at IDs that no longer exist (content may be reordered, never re-ID'd). */
    @Test fun migrationMapPointsAtExistingIds() {
        val ids = english.units.flatMap { u -> listOf(u.id) + u.words.map { it.id } + u.sent.map { it.id } + u.gram.quiz.map { it.id } }.toSet()
        val mapped = MigrationV2Map.A1.flatMap { listOf(it.unit) + it.words + it.sentences + it.grammar }
        assertTrue(mapped.isNotEmpty())
        val missing = mapped.filter { it !in ids }
        assertTrue(missing.isEmpty(), "IDs missing from en-a1.json: $missing")
    }

    @Test fun everyLessonGeneratesValidSteps() {
        for (course in courses) for (seed in 0 until 5) for (ui in course.units.indices) for (l in 0 until 6) {
            val steps = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(seed)).lesson(ui, l)
            assertTrue(steps.isNotEmpty(), "${course.name} unit $ui, lesson $l: no steps")
            steps.forEach { ex ->
                val ok = when (ex) {
                    is Ex.Pick -> ex.w in ex.opts && ex.opts.size >= 2
                    is Ex.Mc -> ex.w in ex.opts && ex.opts.size >= 2
                    is Ex.Mcs -> ex.s in ex.opts
                    is Ex.Fill -> ex.opts.any { it.equals(ex.ans, ignoreCase = true) } && ex.opts.distinctBy { it.lowercase() }.size == ex.opts.size
                    is Ex.Build -> ex.toks.all { t -> ex.tiles.count { it == t } >= ex.toks.count { it == t } }
                    is Ex.Gq -> ex.ans in ex.opts
                    is Ex.Sq -> ex.ans in ex.opts
                    else -> true
                }
                assertTrue(ok, "${course.name} unit $ui, lesson $l: invalid exercise $ex")
            }
        }
    }

    @Test fun placementQuestionsExistForEveryUnit() {
        for (course in courses) {
        val f = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(1))
        course.units.indices.forEach { ui ->
            assertTrue(f.placementQuestion(ui, 0) is Ex.Mc || f.placementQuestion(ui, 0) is Ex.Pick)
            assertTrue(f.placementQuestion(ui, 1) is Ex.Gq)
        }
        }
    }

    @Test fun sessionsWorkOnFreshState() {
        for (course in courses) {
            val f = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(2))
            val kinds = listOf(SessionKind.LISTEN, SessionKind.SPEAK, SessionKind.GRAMMAR) + if (course.pairs.isNotEmpty()) listOf(SessionKind.PAIRS) else emptyList()
            kinds.forEach { k -> assertTrue(f.session(k).isNotEmpty(), "${course.name}: session $k is empty") }
        }
    }
}
