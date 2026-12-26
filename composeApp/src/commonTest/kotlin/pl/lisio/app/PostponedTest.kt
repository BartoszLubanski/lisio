package pl.lisio.app

import kotlinx.serialization.json.Json
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.*
import kotlin.random.Random
import kotlin.test.*

class PostponedTest {
    private val course = EngineV2Test.testCourse(2)
    private fun factory(st: AppState, audio: Boolean = true) = ExerciseFactory(course, st, audioOn = audio, now = 0, rnd = Random(1))

    @Test fun aTaskIsStoredOnceAndSettledByTheRightSkill() {
        var st = AppState()
        val s = course.units[0].sent[0]
        st = Postponed.add(st, QuietSkill.LISTEN, s.id)
        st = Postponed.add(st, QuietSkill.LISTEN, s.id) // put off twice is stored once
        st = Postponed.add(st, QuietSkill.SPEAK, s.id)
        assertEquals(2, Postponed.count(st, course))
        st = Postponed.settle(st, factory(st).sentence(ExerciseKind.BUILD, 0, s)) // tiles without sound settle nothing
        assertEquals(2, Postponed.count(st, course))
        st = Postponed.settle(st, factory(st).sentence(ExerciseKind.LISTEN, 0, s))
        assertEquals(listOf(s.id), Postponed.keys(st, course, QuietSkill.SPEAK))
        assertEquals(1, Postponed.count(st, course))
    }

    @Test fun catchUpAsksForTheSkippedSkill() {
        var st = AppState(speak = false)
        st = Postponed.add(st, QuietSkill.LISTEN, course.units[0].words[0].id)
        st = Postponed.add(st, QuietSkill.LISTEN, course.units[1].sent[2].id)
        st = Postponed.add(st, QuietSkill.SPEAK, course.units[1].sent[3].id)
        st = Postponed.add(st, QuietSkill.SPEAK, "es.s.u01.01") // another course
        assertTrue(factory(st).session(SessionKind.CATCH_UP_LISTEN).let { it.size == 2 && it.all(Ex::needsListening) })
        assertTrue(factory(st).session(SessionKind.CATCH_UP_SPEAK).let { it.size == 1 && it.all(Ex::needsSpeaking) })
    }

    @Test fun switchedOffSkillsAreReported() {
        assertTrue(factory(AppState()).apply { lesson(0, 3) }.replaced.isEmpty())
        val quiet = factory(AppState(speak = false), audio = false).apply { lesson(0, 3) }.replaced
        assertEquals(setOf(QuietSkill.LISTEN, QuietSkill.SPEAK), quiet.map { it.first }.toSet())
    }

    @Test fun oldSavesHaveNothingPostponed() =
        assertTrue(Json { ignoreUnknownKeys = true }.decodeFromString(AppState.serializer(), """{"xp":5}""").postponed.isEmpty())

    @Test fun plannerAsksToCatchUpBeforeTheExam() {
        assertEquals(Plan.CatchUp(3), Planner.recommend(0, 0, 10, null, examPending = true, postponed = 3))
        assertEquals(Plan.CatchUp(3), Planner.recommend(0, 0, 10, null, postponed = 3))
        assertEquals(Plan.CatchUp(3), Planner.recommend(0, 31, 30, null, postponed = 3)) // no new material left to limit
        assertTrue(Planner.recommend(0, 0, 10, 0 to 1, postponed = 3) is Plan.Lesson)
    }
}
