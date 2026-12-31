package pl.lisio.app

import pl.lisio.app.data.*
import pl.lisio.app.logic.*
import kotlin.random.Random
import kotlin.test.*

/** Joining the progress of two devices (#210). */
class StateMergeTest {
    private val now = 20_000 * DAY + 12 * HOUR
    private val today = now / DAY

    /** An app on one device: changes go through the real rules, and every change is dated like in Store.update. */
    private inner class Device(val id: String, start: AppState = AppState(onboarded = true), var time: Long = now) {
        var st = Shares.moveTo(start, id)
        val day get() = time / DAY

        fun act(next: (AppState) -> AppState) = apply { st = Changes.stamp(next(st), Changes.facts(st), time) }

        fun answer(key: String, ok: Boolean = true) = act {
            val grade = if (ok) Grade.GOOD else Grade.AGAIN
            val (next, outcome) = Memory.answer(it, key, grade, Effort.RECALL, time)
            Journal.record(next, key, ExerciseKind.TYPE, grade, outcome, time, day)
        }

        fun lesson(xp: Int = 10) = act { st ->
            Streak.addXp(st, day, xp).state.withDay(day) { copy(seconds = seconds + 60) }.copy(lessons = st.lessons + 1)
        }
        fun learnsOn(vararg days: Long) = apply {
            days.forEach {
                time = it * DAY + 12 * HOUR
                lesson()
            }
        }
    }

    private fun merge(a: AppState, b: AppState) = StateMerge.merge(a, b, now, today)

    /** The part of the state that has to be the same on every device in the end. */
    private fun shared(st: AppState): AppState = st.copy(
        course = "", audio = true, sound = true, speak = true, useMic = true, theme = "", reminder = false, reminderHour = 0,
        freezeUsed = 0,
        voiceBannerClosed = emptySet(), device = "", others = Shares.all(st),
    )

    private fun assertSame(expected: AppState, actual: AppState, message: String? = null) = assertEquals(
        shared(expected),
        shared(actual),
        message,
    )

    // ---------------- counters ----------------

    @Test fun countersOfBothDevicesAddUp() {
        val phone = Device("phone").lesson(10).lesson(20)
        val laptop = Device("laptop").lesson(5)
        val st = merge(phone.st, laptop.st)
        assertEquals(35, st.xp)
        assertEquals(3, st.lessons)
        assertEquals(35, st.dayXp)
        assertEquals(DayStat(xp = 35, seconds = 180), st.days.getValue(today))
        assertEquals("phone", st.device)
        assertEquals(5, st.others.getValue("laptop").xp)
    }

    @Test fun nothingIsCountedTwice() {
        val phone = Device("phone").lesson()
        val laptop = Device("laptop").lesson()
        repeat(3) {
            phone.st = merge(phone.st, laptop.st)
            laptop.st = merge(laptop.st, phone.st)
        }
        assertEquals(20, phone.st.xp)
        phone.lesson()
        laptop.st = merge(laptop.st, phone.st)
        assertEquals(30, laptop.st.xp)
        assertEquals(30, laptop.st.days.getValue(today).xp)
    }

    @Test fun restoredBackupCountsAsANewDevice() {
        val old = Device("old").lesson(100)
        val new = Device("new", merge(old.st, AppState())) // the backup brought the whole state, the identity is new
        assertEquals(100, new.st.xp)
        old.lesson(1)
        new.lesson(2)
        assertEquals(103, merge(old.st, new.st).xp)
        assertEquals(103, merge(new.st, old.st).xp)
    }

    @Test fun progressFromBeforeThisVersionBelongsToTheDevice() {
        val st = Shares.moveTo(AppState(xp = 70, lessons = 4, days = mapOf(today to DayStat(xp = 70))), "phone")
        assertEquals("phone", st.device)
        assertEquals(70, st.xp)
        assertEquals(Share(xp = 70, lessons = 4, days = mapOf(today to DayStat(xp = 70))), Shares.own(st))
    }

    // ---------------- memory and answers ----------------

    @Test fun laterAnswerWins() {
        val phone = Device("phone").answer("en.w.cat").answer("en.w.dog")
        val laptop = Device("laptop", time = now - DAY).answer("en.w.cat", ok = false).answer("en.w.cow")
        val st = merge(phone.st, laptop.st)
        assertEquals(phone.st.mem["en.w.cat"]!!.b, st.mem["en.w.cat"]!!.b)
        assertEquals(1, st.mem["en.w.cat"]!!.bad, "the mistake is not forgotten")
        assertEquals(now - DAY, st.mem["en.w.cat"]!!.f, "met for the first time on the laptop")
        assertEquals(setOf("en.w.cat", "en.w.dog", "en.w.cow"), st.mem.keys)
        assertEquals(listOf("en.w.cat", "en.w.cow", "en.w.cat", "en.w.dog"), st.log.map { it.k })
    }

    @Test fun eachSkillIsMergedOnItsOwn() {
        fun mem(last: Long, vararg s: Pair<String, SkillMem>) = AppState(
            mem = mapOf("en.w.cat" to Mem(b = 3, last = last, n = 1, s = mapOf(*s))),
        )
        val st = merge(mem(50, "w" to SkillMem(3, 50), "h" to SkillMem(1, 10)), mem(40, "w" to SkillMem(1, 30), "h" to SkillMem(2, 40)))
        assertEquals(mapOf("w" to SkillMem(3, 50), "h" to SkillMem(2, 40)), st.mem.getValue("en.w.cat").s.toMap())
    }

    @Test fun logKeepsOnlyTheNewestAnswers() {
        fun full(id: String, from: Long) = AppState(
            device = id,
            log = List(Journal.LOG_MAX) { Ans("en.w.cat", "type", 2, false, 0, from + 2 * it) },
        )
        val st = merge(full("a", 0), full("b", 1))
        assertEquals(Journal.LOG_MAX, st.log.size)
        assertEquals(2L * Journal.LOG_MAX - 1, st.log.last().t)
        assertEquals(st.log.map { it.t }.sorted(), st.log.map { it.t })
    }

    @Test fun answersFromTheFutureDoNotWinForever() {
        val wrongClock = Device("phone", time = now + 5 * 365 * DAY).answer("en.w.cat").lesson()
        val laptop = Device("laptop").answer("en.w.cat")
        val st = merge(laptop.st, wrongClock.st)
        val m = st.mem.getValue("en.w.cat")
        assertEquals(now, m.last)
        assertTrue(m.due - now <= Memory.interval(m.b), "the review does not wait five years")
        assertTrue(st.log.all { it.t <= now } && st.changed.values.all { it <= now })
        assertTrue(st.lastDay <= today + 1 && st.days.keys.all { it <= today + 1 })
        assertEquals(10, st.xp, "the learner keeps the XP")
        assertFalse(
            StateMerge
                .merge(st, Device("tablet", time = now + HOUR).answer("en.w.cat", ok = false).st, now + HOUR, today)
                .mem
                .getValue("en.w.cat")
                .lastOk!!,
        )
    }

    // ---------------- values that change back and forth ----------------

    @Test fun laterChangeOfSettingsWins() {
        val phone = Device("phone", time = now - 5).act { it.copy(goal = 50) }
        val laptop = Device("laptop", time = now - 9).act { it.copy(goal = 10, hearts = false, theme = "dark") }
        listOf(merge(phone.st, laptop.st), merge(laptop.st, phone.st)).forEach {
            assertEquals(50, it.goal)
            assertTrue(it.hearts)
        }
        assertEquals("dark", merge(laptop.st, phone.st).theme, "the look belongs to the device")
        assertEquals("system", merge(phone.st, laptop.st).theme)
    }

    @Test fun newDeviceTakesOverTheSettings() {
        val phone = Device("phone", AppState(onboarded = true, courseChosen = true, course = "es", goal = 10)) // set before dates were kept
        val new = merge(Device("new", AppState()).st, phone.st)
        assertEquals(10, new.goal)
        assertEquals("es", new.course)
        assertTrue(new.onboarded && new.courseChosen)
        val used = merge(Device("laptop").st, phone.st)
        assertEquals("en" to false, used.course to used.courseChosen, "a device in use keeps its course, also when it is just being chosen")
    }

    @Test fun postponedTaskStaysSettled() {
        val phone = Device("phone", time = now - 9).act { Postponed.add(it, QuietSkill.LISTEN, "en.w.cat") }
        val laptop = Device("laptop", merge(AppState(), phone.st), time = now - 5)
        assertEquals(1, laptop.st.postponed.size)
        laptop.act { it.copy(postponed = emptySet()) }
        assertTrue(merge(phone.st, laptop.st).postponed.isEmpty())
        phone.time = now - 1
        phone.act { it.copy(postponed = emptySet()) }.act { Postponed.add(it, QuietSkill.LISTEN, "en.w.cat") }
        assertEquals(1, merge(laptop.st, phone.st).postponed.size, "put off again later")
    }

    @Test fun laterTextWins() {
        val phone = Device("phone", time = now - 9).act {
            it.copy(writes = mapOf("en.u02.o-mnie" to "I am Ewa", "en.u03.dom" to "My flat"))
        }
        val laptop = Device("laptop", time = now - 5).act { it.copy(writes = mapOf("en.u02.o-mnie" to "I am Ewa and I like tea")) }
        assertEquals(
            mapOf("en.u02.o-mnie" to "I am Ewa and I like tea", "en.u03.dom" to "My flat"),
            merge(phone.st, laptop.st).writes.toMap(),
        )
    }

    @Test fun openingACourseIsNotAChoiceOfItsLevel() {
        val phone = Device("phone", time = now - 9).act { it.withLevel("A2") }
        val laptop = Device("laptop").act { it.copy(courses = mapOf("en" to CourseProgress())) }
        assertEquals("A2", merge(laptop.st, phone.st).courses.getValue("en").level)
        laptop.st = merge(laptop.st, phone.st)
        laptop.act { it.withLevel("A1") }
        assertEquals("A1", merge(phone.st, laptop.st).courses.getValue("en").level)
    }

    @Test fun passedStaysPassed() {
        val a = AppState(
            courses = mapOf("en" to CourseProgress(placementDone = true, exams = mapOf("A1" to ExamRecord(60, false, 3)), speedBest = 7)),
            checks = mapOf("u" to UnitCheck(5, true, 1)),
        )
        val b = AppState(
            courses = mapOf("en" to CourseProgress(exams = mapOf("A1" to ExamRecord(90, true, 1)), speedBest = 9)),
            checks = mapOf("u" to UnitCheck(9, false, 2)),
        )
        val st = merge(a, b)
        assertEquals(
            CourseProgress(placementDone = true, exams = mutableMapOf("A1" to ExamRecord(90, true, 3)), speedBest = 9),
            st.courses["en"],
        )
        assertEquals(UnitCheck(9, true, 2), st.checks["u"])
    }

    // ---------------- streak ----------------

    @Test fun streakOfAlternatingDevices() {
        val phone = Device("phone").learnsOn(today - 5, today - 4, today - 2)
        val laptop = Device("laptop").learnsOn(today - 3, today - 1, today)
        assertEquals(2, laptop.st.streak)
        assertEquals(6, merge(phone.st, laptop.st).streak)
    }

    @Test fun gapOnBothDevicesBreaksTheStreak() =
        assertEquals(2, merge(Device("a").learnsOn(today - 5, today - 4).st, Device("b").learnsOn(today - 1, today).st).streak)

    @Test fun frozenDayIsABridge() {
        val phone = Device("phone", AppState(onboarded = true, freezes = 1)).learnsOn(today - 4, today - 2)
        assertEquals(setOf(today - 3), phone.st.frozen.toSet())
        val st = merge(phone.st, Device("laptop").learnsOn(today - 1).st)
        assertEquals(3, st.streak)
        assertEquals(0, merge(Device("laptop").learnsOn(today - 4).st, phone.st).freezes, "the used freeze does not come back")
    }

    @Test fun streakLongerThanTheStatisticsGoesOn() {
        val phone = AppState(
            device = "phone",
            streak = 400,
            lastDay = today - 1,
            days = (today - 90 until today).associateWith { DayStat(xp = 1) },
        )
        val laptop = Device("laptop").learnsOn(today).st
        assertEquals(401, merge(phone, laptop).streak)
        assertEquals(401, merge(laptop, phone).streak)
    }

    // ---------------- start again ----------------

    @Test fun resetBeatsOlderProgress() {
        val phone = Device("phone").lesson().answer("en.w.cat").act { it.copy(goal = 40) }
        val laptop = Device("laptop", AppState(resets = 1, goal = 40)).lesson(3)
        listOf(merge(phone.st, laptop.st), merge(laptop.st, phone.st)).forEach {
            assertEquals(3, it.xp)
            assertEquals(1, it.streak)
            assertEquals(1, it.resets)
            assertTrue(it.mem.isEmpty() && it.log.isEmpty())
            assertEquals(40, it.goal)
        }
        assertFalse(merge(Device("laptop", AppState(resets = 1)).st, phone.st).onboarded, "the first start is not skipped by old progress")
    }

    // ---------------- laws ----------------

    /** Random learning on three devices in the last days before [now], without any exchange. */
    private fun random(rnd: Random, id: String): AppState {
        val d = Device(id, AppState(onboarded = rnd.nextInt(5) > 0, resets = if (rnd.nextInt(6) == 0) 1 else 0))
        d.time = now - rnd.nextLong(1, 20) * DAY
        val keys = listOf("en.w.cat", "en.w.dog", "es.w.gato", "en.s.u01.01")
        repeat(rnd.nextInt(25)) {
            d.time = minOf(now, d.time + rnd.nextLong(1, 2 * DAY))
            when (rnd.nextInt(8)) {
                0, 1 -> d.lesson(rnd.nextInt(1, 30))
                2, 3 -> d.answer(keys.random(rnd), rnd.nextBoolean())
                4 -> d.act { it.copy(goal = rnd.nextInt(1, 5) * 10) }
                5 -> d.act {
                    val e = "listen|" + keys.random(rnd)
                    it.copy(postponed = if (e in it.postponed) it.postponed - e else it.postponed + e)
                }
                6 -> d.act {
                    it.copy(
                        writes = it.writes + ("en.u0${rnd.nextInt(1, 4)}" to "text ${rnd.nextInt(3)}"),
                        done = it.done + "en.u01#${rnd.nextInt(6)}",
                    )
                }
                else -> d.act { it.withLevel(listOf("A1", "A2").random(rnd)) }
            }
        }
        return d.st
    }

    @Test fun orderAndRepetitionDoNotMatter() = repeat(500) { seed ->
        val rnd = Random(seed)
        val (a, b, c) = listOf("a", "b", "c").map { random(rnd, it) }
        val ab = merge(a, b)
        assertSame(ab, merge(b, a), "a+b = b+a, seed $seed")
        assertSame(ab, merge(ab, b), "merging again changes nothing, seed $seed")
        assertSame(ab, merge(ab, a), "merging again changes nothing, seed $seed")
        assertSame(merge(ab, c), merge(a, merge(b, c)), "(a+b)+c = a+(b+c), seed $seed")
    }

    @Test fun mergedStateIsValidAndSurvivesSaving() = repeat(50) { seed ->
        val st = merge(random(Random(seed), "a"), random(Random(seed + 1000), "b"))
        assertEquals(st, StateCheck.repaired(st), "seed $seed")
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
    }
}
