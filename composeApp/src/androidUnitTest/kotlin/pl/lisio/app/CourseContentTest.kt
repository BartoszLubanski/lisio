package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExerciseFactory
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.model.Course
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Prawdziwa treść A1 przez generator lekcji: każda lekcja każdej części powstaje, a ćwiczenia wyboru
 * zawierają poprawną odpowiedź. Test JVM, bo czyta plik z dysku (zasoby Compose nie są dostępne w testach).
 */
class CourseContentTest {
    private val course: Course by lazy {
        val f = listOf("src/commonMain/composeResources/files/a1.json", "composeApp/src/commonMain/composeResources/files/a1.json")
            .map(::File).first { it.exists() }
        json.decodeFromString(Course.serializer(), f.readText())
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }

    @Test fun everyLessonGeneratesValidSteps() {
        for (seed in 0 until 5) for (ui in course.units.indices) for (l in 0 until 6) {
            val steps = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(seed)).lesson(ui, l)
            assertTrue(steps.isNotEmpty(), "część $ui, lekcja $l: brak kroków")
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
                assertTrue(ok, "część $ui, lekcja $l: niepoprawne ćwiczenie $ex")
            }
        }
    }

    @Test fun placementQuestionsExistForEveryUnit() {
        val f = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(1))
        course.units.indices.forEach { ui ->
            assertTrue(f.placementQuestion(ui, 0) is Ex.Mc || f.placementQuestion(ui, 0) is Ex.Pick)
            assertTrue(f.placementQuestion(ui, 1) is Ex.Gq)
        }
    }

    @Test fun sessionsWorkOnFreshState() {
        val f = ExerciseFactory(course, AppState(), audioOn = true, now = 0, rnd = Random(2))
        listOf(SessionKind.LISTEN, SessionKind.SPEAK, SessionKind.GRAMMAR, SessionKind.PAIRS).forEach { k ->
            assertTrue(f.session(k).isNotEmpty(), "sesja $k pusta")
        }
    }
}
