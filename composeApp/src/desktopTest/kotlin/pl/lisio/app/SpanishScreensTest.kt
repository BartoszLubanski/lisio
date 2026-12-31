package pl.lisio.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Assessment
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExamSkill
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.ui.AppController
import pl.lisio.app.ui.ExamScreen
import pl.lisio.app.ui.LessonController
import pl.lisio.app.ui.LessonScreen
import pl.lisio.app.ui.LisTheme
import pl.lisio.app.ui.SituationScreen
import pl.lisio.app.ui.WindowFrame
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Situations and the final exam of the Spanish course (#281). */
class SpanishScreensTest : ScreenShots() {
    private val info = CourseCatalog.all.first { it.language == "es" }
    private val spanish = info.file("A1")!!.let { path ->
        val f = listOf("src/commonMain/composeResources/$path", "composeApp/src/commonMain/composeResources/$path").map(::File).first {
            it
                .exists()
        }
        Json { ignoreUnknownKeys = true }.decodeFromString(Course.serializer(), f.readText())
    }

    private fun spanishApp(): AppController {
        val services = FakeServices()
        return AppController(services, Store(services).apply { update { it.copy(onboarded = true, course = info.id) } }, info, spanish)
    }

    @Test fun situationsEndWithATextAboutSpanish() {
        spanish.tasks.forEachIndexed { i, task ->
            val a = spanishApp()
            a.startSituation(i)
            val s = assertNotNull(a.situation)
            runBlocking { s.start() }
            shot("es-situation-$i", width = 360, height = 780) { WindowFrame { SituationScreen(a, s) } }
            task.turns.forEach { turn ->
                runBlocking {
                    s.answer(turn.model)
                    assertEquals(Assessment.Good, s.result, "${task.id}: ${turn.model}")
                    s.advance()
                }
            }
            assertTrue(s.finished)
            TestScene(360, 1600) { LisTheme { WindowFrame { SituationScreen(a, s) } } }.use { scene ->
                var image = scene.render(0)
                for (frame in 1..25) {
                    Thread.sleep(5)
                    image = scene.render(frame * 60_000_000L)
                }
                File(out, "es-situation-$i-done.png").writeBytes(assertNotNull(image.encodeToData()).bytes)
                val texts = scene.spoken().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
                assertTrue(texts.any { "po hiszpańsku" in it } && texts.none { "angielsk" in it }, "$texts")
            }
        }
    }

    /** The longest translations of the word pairs, on a small phone and with a large font. */
    @Test fun wordPairsFitOnASmallPhone() {
        val group = spanish.pairs.maxBy { g -> g.pairs.maxOf { it.bTranslation.length } }
        val pair = group.pairs.maxBy { it.bTranslation.length }
        for (font in listOf(1f, 1.5f)) {
            val a = spanishApp()
            val lc = LessonController(a, listOf(Ex.PairEx(group, pair, targetIsA = true)), LessonMode.Lesson(0, 1, replay = false))
            shot("es-pair-$font", width = 320, height = 640, font = font) { WindowFrame { LessonScreen(a, lc) } }
        }
    }

    @Test fun finalExamCanBePassed() {
        val a = spanishApp()
        a.startExam(null)
        val s = assertNotNull(a.exam)
        shot("es-exam-intro", width = 360, height = 780) { WindowFrame { ExamScreen(a, s) } }
        s.started = true
        val seen = mutableSetOf<ExamSkill>()
        while (s.score == null) {
            val q = s.questions[s.idx]
            if (seen.add(q.skill)) shot("es-exam-${q.skill}".lowercase(), width = 360, height = 780) { WindowFrame { ExamScreen(a, s) } }
            s.answer(q.answer)
        }
        assertEquals(ExamSkill.entries.toSet(), seen)
        shot("es-exam-done", width = 360, height = 780) { WindowFrame { ExamScreen(a, s) } }
        assertTrue(!a.examPending() && a.st.levelsDone == 1)
    }
}
