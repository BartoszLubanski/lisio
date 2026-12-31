package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Mem
import pl.lisio.app.logic.*
import pl.lisio.app.model.*
import kotlin.random.Random
import kotlin.test.*

/** Learning engine v2 (ADR-0009): grades, recognition cap, answer log, streak, planner, placement test, lesson generator. */
class EngineV2Test {
    private val day = Memory.DAY
    private val w = "en.w.word00"
    private val g = "en.g.u01.01"

    // ---------- memory ----------

    @Test fun recognitionAloneStopsAtBox2() {
        var st = AppState()
        var t = 0L
        repeat(8) {
            st = Memory.answer(st, w, Grade.GOOD, Effort.RECOGNITION, t).state
            t += 40 * day
        }
        assertEquals(Memory.RECOGNITION_CAP, st.mem[w]!!.b)
        // recall goes higher
        st = Memory.answer(st, w, Grade.GOOD, Effort.RECALL, t).state
        assertEquals(Memory.RECOGNITION_CAP + 1, st.mem[w]!!.b)
    }

    @Test fun recognitionDoesNotDemoteHigherBox() {
        var st = AppState()
        var t = 0L
        repeat(5) {
            st = Memory.answer(st, w, Grade.GOOD, Effort.RECALL, t).state
            t += 40 * day
        }
        val b = st.mem[w]!!.b
        assertTrue(b > Memory.RECOGNITION_CAP)
        st = Memory.answer(st, w, Grade.GOOD, Effort.RECOGNITION, t).state
        assertEquals(b, st.mem[w]!!.b)
    }

    @Test fun choosingCountsFullyOnlyWithoutATypedVersion() {
        for ((effort, capped) in listOf(Effort.ONLY_CHOICE to false, Effort.RECOGNITION to true)) {
            var st = AppState()
            var t = 0L
            repeat(6) {
                st = Memory.answer(st, g, Grade.GOOD, effort, t).state
                t += 40 * day
            }
            assertEquals(capped, st.mem[g]!!.b == Memory.RECOGNITION_CAP)
        }
    }

    @Test fun hardKeepsBoxButSchedules() {
        var st = AppState()
        st = Memory.answer(st, w, Grade.HARD, Effort.RECALL, 0).state
        assertEquals(1, st.mem[w]!!.b) // new item: "seen and recalled with effort"
        st = Memory.answer(st, w, Grade.HARD, Effort.RECALL, 5 * day).state
        assertEquals(1, st.mem[w]!!.b)
        assertEquals(5 * day + Memory.interval(1), st.mem[w]!!.due)
    }

    @Test fun correctRightAfterErrorDoesNotRestoreBox() {
        var st = AppState()
        var t = 0L
        repeat(4) {
            st = Memory.answer(st, w, Grade.GOOD, Effort.RECALL, t).state
            t += 40 * day
        }
        assertEquals(4, st.mem[w]!!.b)
        st = Memory.answer(st, w, Grade.AGAIN, Effort.RECALL, t).state
        assertEquals(2, st.mem[w]!!.b)
        // the task comes back at the end of the lesson, a minute later
        st = Memory.answer(st, w, Grade.GOOD, Effort.RECALL, t + 60_000).state
        assertEquals(2, st.mem[w]!!.b)
        assertEquals(t + 60_000 + Memory.interval(2), st.mem[w]!!.due)
    }

    @Test fun outcomeFlagsNewAndReview() {
        val l = Learner()
        val first = l.change { Memory.answer(it, w, Grade.GOOD, Effort.RECALL, 0) }
        assertTrue(first.wasNew)
        assertFalse(first.wasReview)
        val sameSession = l.change { Memory.answer(it, w, Grade.GOOD, Effort.RECALL, 1000) }
        assertFalse(sameSession.wasNew)
        assertFalse(sameSession.wasReview)
        val later = l.change { Memory.answer(it, w, Grade.GOOD, Effort.RECALL, 3 * day) }
        assertTrue(later.wasReview)
    }

    @Test fun seedDoesNotOverwrite() {
        var st = AppState()
        st = Memory.answer(st, w, Grade.AGAIN, Effort.RECALL, 0).state
        st = Memory.seed(st, mapOf(w to day), box = 2, now = 0)
        assertEquals(0, st.mem[w]!!.b)
    }

    // ---------- saved state ----------

    @Test fun stateWithJournalRoundTrips() {
        val json = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        var st = AppState(freezes = 1, newPerDay = 15, hearts = false)
        val (next, o) = Memory.answer(st, w, Grade.GOOD, Effort.RECALL, 0)
        st = Journal.record(next, w, ExerciseKind.TYPE, Grade.GOOD, o, 0, day = 20_000)
        val back = json.decodeFromString(AppState.serializer(), json.encodeToString(AppState.serializer(), st))
        assertEquals(st, back)
        assertEquals(1, back.days[20_000L]!!.newItems)
    }

    @Test fun stateSavedBeforeV2StillLoads() {
        val old = """{"level":"A1","done":["A1|0|0"],""" +
            """"mem":{"w|A1|0|0":{"b":3,"due":5,"last":1,"n":4,"bad":1,"lastOk":true}},"xp":40,"streak":2}"""
        val storage = object : pl.lisio.app.platform.KeyValueStore {
            override fun getString(key: String) = if (key == pl.lisio.app.data.StateStorage.KEY) old else null
            override fun putString(key: String, value: String) = true
            override fun remove(key: String) {}
        }
        val st = pl.lisio.app.data.StateStorage.load(storage).state
        val hello = "en.w.hello" // word 0 of unit 0 in a1.json (migration 1→2)
        assertEquals(3, st.mem[hello]!!.b)
        assertEquals(0, st.mem[hello]!!.f)
        assertEquals(30, st.newPerDay)
        assertTrue(st.hearts)
        assertTrue(st.log.isEmpty())
    }

    // ---------- answer log ----------

    @Test fun journalCountsReviewsAndNewItems() {
        var st = AppState()
        val today = 100L
        fun ans(key: String, grade: Grade, t: Long) {
            val (next, o) = Memory.answer(st, key, grade, Effort.RECALL, t)
            st = Journal.record(next, key, ExerciseKind.TYPE, grade, o, t, today)
        }
        ans("w|A1|0|1", Grade.GOOD, 0)
        ans("w|A1|0|2", Grade.AGAIN, 0)
        assertEquals(2, Journal.newToday(st, today))
        ans("w|A1|0|1", Grade.GOOD, 2 * day) // due review, correct
        ans("w|A1|0|2", Grade.AGAIN, 2 * day) // due review, wrong
        val r = Journal.reviewAccuracy(st, today)
        assertEquals(2, r.total)
        assertEquals(1, r.ok)
        assertEquals(50, r.percent)
        assertEquals(4, st.log.size)
    }

    @Test fun journalLogIsCapped() {
        var st = AppState()
        repeat(Journal.LOG_MAX + 50) { i ->
            val (next, o) = Memory.answer(st, "w|A1|0|${i % 10}", Grade.GOOD, Effort.RECALL, i.toLong())
            st = Journal.record(next, "w|A1|0|${i % 10}", ExerciseKind.TYPE, Grade.GOOD, o, i.toLong(), 1)
        }
        assertEquals(Journal.LOG_MAX, st.log.size)
    }

    // ---------- streak and freezes ----------

    @Test fun freezeEarnedEverySevenDaysAndCapped() {
        val l = Learner()
        var earned = 0
        for (d in 1L..21L) if (l.change { Streak.addXp(it, d, 10) }.freezeEarned) earned++
        assertEquals(21, l.st.streak)
        assertEquals(Streak.MAX_FREEZES, l.st.freezes)
        assertEquals(2, earned)
    }

    @Test fun freezeSavesStreakForMissedDay() {
        var st = AppState(streak = 10, lastDay = 50, freezes = 1)
        st = Streak.roll(st, 52) // day 51 missed
        assertEquals(10, st.streak)
        assertEquals(0, st.freezes)
        assertEquals(1, st.freezeUsed)
        assertEquals(51, st.lastDay)
        st = Streak.addXp(st, 52, 10).state
        assertEquals(11, st.streak)
    }

    @Test fun streakBreaksWhenNotEnoughFreezes() {
        var st = AppState(streak = 10, lastDay = 50, freezes = 1)
        st = Streak.roll(st, 53) // 2 days missed
        assertEquals(0, st.streak)
        assertEquals(1, st.freezes)
    }

    @Test fun addingXpNoticesTheMissedDayItself() {
        var st = AppState(streak = 30, lastDay = 50, freezes = 2)
        st = Streak.addXp(st, 52, 10).state // the app stayed in memory, nobody called roll (#163)
        assertEquals(31, st.streak)
        assertEquals(1, st.freezes)
        assertEquals(1, st.freezeUsed)
        st = Streak.addXp(st, 60, 10).state
        assertEquals(1, st.streak)
        assertEquals(1, st.freezes)
    }

    @Test fun flightWestKeepsTheStreak() {
        var st = AppState(streak = 100, lastDay = 49)
        st = Streak.addXp(st, 50, 15).state
        for (day in listOf(49L, 50L)) { // back to yesterday, then the same day once more
            st = Streak.addXp(st, day, 10).state
            assertEquals(101, st.streak)
            assertEquals(50, st.lastDay)
        }
        assertEquals(25, st.dayXp, "the day that came back goes on with its points")
        st = Streak.addXp(st, 51, 10).state
        assertEquals(102, st.streak)
        assertEquals(10, st.dayXp)
    }

    @Test fun correctedClockKeepsTheStreakAndDoesNotFreezeIt() {
        var st = AppState(streak = 50, lastDay = 53) // the clock was three days ahead
        st = Streak.addXp(st, 50, 10).state
        assertEquals(50, st.streak)
        assertEquals(50, st.lastDay)
        st = Streak.addXp(st, 51, 10).state
        assertEquals(51, st.streak)
    }

    @Test fun goalOfADayThatComesBackIsReportedOnce() {
        val l = Learner(AppState(goal = 20))
        assertTrue(l.change { Streak.addXp(it, 50, 20) }.goalHit)
        l.change { Streak.addXp(it, 49, 5) }
        assertFalse(l.change { Streak.addXp(it, 50, 10) }.goalHit)
    }

    @Test fun goalHitReportedOnce() {
        val l = Learner(AppState(goal = 20))
        assertFalse(l.change { Streak.addXp(it, 1, 10) }.goalHit)
        assertTrue(l.change { Streak.addXp(it, 1, 10) }.goalHit)
        assertFalse(l.change { Streak.addXp(it, 1, 10) }.goalHit)
    }

    // ---------- planner ----------

    @Test fun plannerPrefersReviewWhenBacklogBig() {
        assertEquals(Plan.Review(15), Planner.recommend(due = 15, newToday = 0, newPerDay = 30, next = 3 to 1))
    }

    @Test fun plannerProposesLessonWithWarmUp() {
        assertEquals(Plan.Lesson(3, 1, warmUp = 3), Planner.recommend(due = 5, newToday = 0, newPerDay = 30, next = 3 to 1))
        assertEquals(Plan.Lesson(3, 0, warmUp = 0), Planner.recommend(due = 5, newToday = 0, newPerDay = 30, next = 3 to 0))
    }

    @Test fun plannerRespectsNewLimit() {
        assertEquals(Plan.Review(4), Planner.recommend(due = 4, newToday = 30, newPerDay = 30, next = 3 to 1))
        assertEquals(Plan.Rest, Planner.recommend(due = 0, newToday = 31, newPerDay = 30, next = 3 to 1))
    }

    @Test fun plannerLevelDone() {
        assertEquals(Plan.LevelDone, Planner.recommend(due = 0, newToday = 0, newPerDay = 30, next = null))
        assertEquals(Plan.Review(2), Planner.recommend(due = 2, newToday = 0, newPerDay = 30, next = null))
    }

    // ---------- placement test ----------

    /** Simulates a learner who knows units < [knows] and always answers according to that knowledge. */
    private fun runPlacement(units: Int, knows: Int): Pair<Int, Int> {
        val t = PlacementTest(units)
        var asked = 0
        while (!t.finished) {
            t.answer(t.currentUnit < knows)
            asked++
        }
        return t.result to asked
    }

    @Test fun placementFindsStartUnit() {
        for (k in 0..22) {
            val (result, asked) = runPlacement(22, k)
            assertEquals(k, result, "learner knows $k units")
            assertTrue(asked <= 2 * PlacementTest(22).maxProbes)
        }
    }

    @Test fun placementSeedsSkippedUnits() {
        var st = AppState()
        val course = testCourse(3)
        st = PlacementTest.seedKnown(st, course, untilUnit = 2, now = 0)
        val seeded = st.mem.keys
        assertEquals(2 * (10 + 6), seeded.size)
        assertTrue(seeded.none { it.startsWith("en.w.word2") || it.startsWith("en.g.u03.") })
        assertTrue(st.mem.values.all { it.b == 2 && it.due in day..(PlacementTest.SEED_SPREAD_DAYS * day) })
    }

    // ---------- lesson generator ----------

    @Test fun newWordsFirstAppearAsRecognitionWithTag() {
        val course = testCourse(2)
        repeat(20) { seed ->
            val st = AppState()
            val steps = ExerciseFactory(course, st, audioOn = true, now = 0, rnd = Random(seed)).lesson(0, 1)
            assertTrue(steps.isNotEmpty())
            val firstPerWord = steps.filter { it.key?.startsWith("w|") == true && it !is Ex.Match }.groupBy { it.key }.mapValues {
                it.value
                    .first()
            }
            val matchIdx = steps.indexOfFirst { it is Ex.Match }
            firstPerWord.values.forEach { ex ->
                if (steps.indexOf(ex) < matchIdx || matchIdx < 0) {
                    assertTrue(ex is Ex.Pick || ex is Ex.Mc, "the first encounter should be recognition: $ex")
                    assertEquals(ExTag.NewWord, ex.tag)
                }
            }
        }
    }

    @Test fun reviewLessonInterleavesEarlierGrammar() {
        val course = testCourse(3)
        fun earlier(st: AppState) = (0 until 30).any { seed ->
            ExerciseFactory(course, st, audioOn = true, now = 0, rnd = Random(seed))
                .lesson(2, 4)
                .any { it is Ex.Gq && it.ui < 2 }
        }
        assertTrue(earlier(AppState(done = setOf(Memory.lessonKey(course, 0, 0)))))
        assertFalse(earlier(AppState()), "units never started are not a review (#293)")
    }

    /** Tiles while a sentence is new, typing once it was answered correctly (#112). */
    @Test fun knownSentencesAreTyped() {
        val course = testCourse(1)
        fun review(st: AppState) = (0 until 20).flatMap {
            ExerciseFactory(course, st, audioOn = true, now = 0, rnd = Random(it)).lesson(0, 4)
        }
        assertTrue(review(AppState()).none { it is Ex.Write })
        val st = AppState(mem = course.units[0].sent.associate { it.id to Mem(b = 1) })
        val typed = review(st).filterIsInstance<Ex.Write>()
        assertTrue(typed.isNotEmpty() && typed.all { it.effort == Effort.RECALL && it.kind == ExerciseKind.WRITE && it.key != null })
    }

    @Test fun exerciseEffortClassification() {
        val wd = Word("cat", "kot", img = "cat")
        assertEquals(Effort.RECOGNITION, Ex.Pick(0, wd, listOf(wd), null).effort)
        assertEquals(Effort.RECALL, Ex.Type(0, wd, dictation = true, key = null).effort)
        assertEquals(ExerciseKind.DICTATION, Ex.Type(0, wd, dictation = true, key = null).kind)
    }

    companion object {

        private fun nn(n: Int) = n.toString().padStart(2, '0')

        fun testCourse(units: Int) = Course(
            level = "A1",
            units = List(units) { ui ->
                CourseUnit(
                    id = "en.u${nn(ui + 1)}.unit$ui",
                    title = "Unit $ui",
                    desc = "",
                    cover = "greetings",
                    words = List(10) { i -> Word("word$ui$i", "słowo$ui$i", id = "en.w.word$ui$i", img = "pic$i") },
                    sent = List(10) { i ->
                        Sentence("I see word$ui$i today.", "Widzę słowo$ui$i dziś.", "en.s.u${nn(ui + 1)}.${nn(i + 1)}")
                    },
                    gram = Grammar(
                        topic = "Topic $ui",
                        cards = listOf(GramCard("h", "body")),
                        mist = Mistake("bad", "good", "why"),
                        funFact = "fun",
                        quiz = List(6) { i -> Quiz("Q$ui$i ___", listOf("a$i", "b$i", "c$i"), id = "en.g.u${nn(ui + 1)}.${nn(i + 1)}") },
                    ),
                    story = Story(
                        "S",
                        listOf(Speaker("A", "Tom", "boy")),
                        listOf(StoryLine("A", "Hello there my friend.", "Cześć.")),
                        emptyList(),
                    ),
                )
            },
        )
    }
}
