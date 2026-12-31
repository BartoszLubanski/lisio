@file:MustUseReturnValues

package pl.lisio.app.data

import pl.lisio.app.logic.Journal

/**
 * Joins the progress of two devices of one learner (#210). A pure function; neither state is changed.
 *
 * For everything that is shared, the order of merging does not matter and merging the same state again changes nothing,
 * so devices may exchange their states at any time, in any order, and again after a broken connection.
 *
 * | Kind of value | Rule |
 * |---|---|
 * | counters (XP, lessons, statistics of a day) | the parts of all devices added up, see [Shares] |
 * | things done, met, unlocked or passed | done on either side = done |
 * | item memory | the later answer wins, for the item and for each of its skills |
 * | settings about learning, own texts, postponed tasks | the later change wins, see [Changes] |
 * | streak | counted again from the days of both sides |
 * | sound, microphone, reminder, theme, language to learn in, selected course | not merged: they belong to the device |
 */
object StateMerge {
    /**
     * [mine] with everything that [theirs] knows more about.
     *
     * [now] and [today] have to come from the server. The clock of a device can be years ahead, and an answer "from 2030"
     * would win until 2030; cutting the times to a clock that is itself wrong would ruin a good review schedule.
     */
    fun merge(mine: AppState, theirs: AppState, now: Long, today: Long): AppState {
        val generation = maxOf(mine.resets, theirs.resets)
        // progress from before the learner started again is not brought back; the settings stay valid
        val a = notLater(if (mine.resets == generation) mine else startedAgain(mine), now, today)
        val b = notLater(if (theirs.resets == generation) theirs else startedAgain(theirs), now, today)
        // whoever has not finished the first start has only the default settings, whatever their date
        val learning = if (a.onboarded != b.onboarded) {
            if (a.onboarded) a else b
        } else {
            later(a, b, Changes.SETTINGS) { settingsOrder(it) }
        }
        val mineIsNew = !mine.onboarded && b.onboarded

        val settingsChanged = learning.changed[Changes.SETTINGS]

        val merged = AppState(
            course = if (mineIsNew) theirs.course else mine.course,
            onboarded = a.onboarded || b.onboarded,
            courseChosen = if (mineIsNew) theirs.courseChosen else mine.courseChosen,
            goal = learning.goal, newPerDay = learning.newPerDay, hearts = learning.hearts, unlockAll = learning.unlockAll,
            audio = mine.audio, sound = mine.sound, speak = mine.speak, useMic = mine.useMic, theme = mine.theme, language = mine.language,
            reminder = mine.reminder, reminderHour = mine.reminderHour, freezeUsed = mine.freezeUsed,
            voiceBannerClosed = mine.voiceBannerClosed,
            levelsDone = maxOf(a.levelsDone, b.levelsDone),
            device = mine.device, resets = generation,
            courses = joined(a.courses, b.courses, CourseProgress(), ::course).mapValues { (id, c) ->
                c.copy(level = later(a, b, Changes.level(id)) { it.levelOf(id) }.levelOf(id))
            },
            mem = joined(a.mem, b.mem, Mem(), ::memory),
            log = answers(a.log + b.log),
            done = a.done + b.done,
            met = a.met + b.met,
            situations = a.situations + b.situations,
            achievements = joined(a.achievements, b.achievements, Long.MAX_VALUE, ::minOf),
            checks = joined(a.checks, b.checks, UnitCheck(), ::check),
            writes = (a.writes.keys + b.writes.keys)
                .mapNotNull { id ->
                    later(a, b, Changes.text(id)) { it.writes[id].orEmpty() }.writes[id]?.let { id to it }
                }.toMap(),
            postponed = (a.postponed + b.postponed).filterTo(mutableSetOf()) { entry ->
                entry in later(a, b, Changes.postponed(entry)) { if (entry in it.postponed) "1" else "" }.postponed
            },
            changed = joined(a.changed, b.changed, 0, ::maxOf) - Changes.SETTINGS +
                (if (settingsChanged == null) emptyMap() else mapOf(Changes.SETTINGS to settingsChanged)),
            frozen = a.frozen + b.frozen,
        )
        val counted = Shares.put(merged, joined(Shares.all(a), Shares.all(b), Share(), Shares::newer))
        return Journal.trimDays(withStreak(counted, a, b, today))
    }

    /** What stays of [st] when the learner started again on another device. */
    private fun startedAgain(st: AppState) = AppState(
        goal = st.goal,
        newPerDay = st.newPerDay,
        hearts = st.hearts,
        unlockAll = st.unlockAll,
        device = st.device,
        changed = st.changed.filterKeys { it == Changes.SETTINGS },
    )

    /** The side where the value [key] was changed later. Without dates or with equal ones [order] decides, the same way on every device. */
    private fun later(a: AppState, b: AppState, key: String, order: (AppState) -> String): AppState {
        val ta = a.changed[key] ?: 0
        val tb = b.changed[key] ?: 0
        return if (ta != tb) {
            if (ta > tb) a else b
        } else if (order(a) >= order(b)) {
            a
        } else {
            b
        }
    }

    private fun settingsOrder(st: AppState) = "${st.goal.sortable()}${st.newPerDay.sortable()}${st.hearts}${st.unlockAll}"
    private fun Int.sortable() = toString().padStart(10, '0')
    private fun AppState.levelOf(course: String) = courses[course]?.level ?: CourseProgress().level

    private fun course(a: CourseProgress, b: CourseProgress) = CourseProgress(
        placementDone = a.placementDone || b.placementDone,
        exams = joined(a.exams, b.exams, ExamRecord()) { x, y ->
            ExamRecord(maxOf(x.best, y.best), x.passed || y.passed, maxOf(x.tries, y.tries))
        },
        speedBest = maxOf(a.speedBest, b.speedBest),
    )

    /** The server keeps the log without what the learner wrote, so the same answer may come once with it and once without. */
    private fun answers(all: List<Ans>): List<Ans> = all
        .groupBy { it.copy(a = null) }
        .values
        .map { same -> same.maxBy { it.a.orEmpty() } }
        .sortedWith(compareBy({ it.t }, { it.toString() }))
        .takeLast(Journal.LOG_MAX)

    private fun check(a: UnitCheck, b: UnitCheck): UnitCheck {
        val last = maxOf(a, b, compareBy(UnitCheck::tries, UnitCheck::due))
        return UnitCheck(last.due, a.passed || b.passed, last.tries)
    }

    private fun memory(a: Mem, b: Mem): Mem {
        val last = maxOf(a, b, compareBy(Mem::last, Mem::b, Mem::due, { it.lastOk }))
        return last.copy(
            n = maxOf(a.n, b.n),
            bad = maxOf(a.bad, b.bad),
            f = if (a.f == 0L || b.f == 0L) maxOf(a.f, b.f) else minOf(a.f, b.f),
            s = joined(a.s, b.s, SkillMem()) { x, y -> maxOf(x, y, compareBy(SkillMem::last, SkillMem::b, SkillMem::ok)) },
        )
    }

    /** Walks back from the last day with XP through the days learned on either device; a day saved by a freeze is a bridge. */
    private fun withStreak(st: AppState, a: AppState, b: AppState, today: Long): AppState {
        fun learned(day: Long) = (st.days[day]?.xp ?: 0) > 0
        val lastDay = maxOf(a.lastDay, b.lastDay)
        val sides = listOf(a, b).filter { it.lastDay >= 0 }
        var first = lastDay
        while (learned(first - 1) || first - 1 in st.frozen || sides.any { it.streak > 0 && it.lastDay == first - 1 }) first--
        val run = first..lastDay
        fun count(days: Iterable<Long>) = days.count(::learned)
        return st.copy(
            lastDay = lastDay,
            // the days reach back only Journal.DAYS_MAX days, so a longer streak goes on from what its device counted
            streak = if (lastDay < 0) {
                0
            } else {
                maxOf(count(run), sides.filter { it.lastDay in run }.maxOfOrNull { it.streak + count(it.lastDay + 1..lastDay) } ?: 0)
            },
            freezes = sides.filter { it.lastDay == lastDay }.maxOfOrNull { it.freezes } ?: 0,
            dayIdx = today,
            dayXp = st.days[today]?.xp ?: 0,
        )
    }

    /** A copy of [st] without times later than [now]. A review keeps its distance from the answer. */
    private fun notLater(st: AppState, now: Long, today: Long): AppState {
        val lastDay = today + 1 // a device in an earlier time zone is already in the next day
        return st.copy(
            mem = st.mem.mapValues { (_, m) ->
                val ahead = (m.last - now).coerceAtLeast(0)
                m.copy(
                    due = m.due - ahead,
                    last = m.last - ahead,
                    f = minOf(m.f, now),
                    s = m.s.mapValues { (_, s) -> s.copy(last = minOf(s.last, now)) },
                )
            },
            log = st.log.map { if (it.t > now) it.copy(t = now) else it },
            achievements = st.achievements.mapValues { minOf(it.value, now) },
            changed = st.changed.mapValues { minOf(it.value, now) },
            lastDay = minOf(st.lastDay, lastDay),
            days = st.days.filterKeys { it <= lastDay },
            others = st.others.mapValues { (_, o) -> o.copy(days = o.days.filterKeys { it <= lastDay }) },
        )
    }

    /** [empty] stands for a missing value. */
    private fun <K, V> joined(a: Map<K, V>, b: Map<K, V>, empty: V, both: (V, V) -> V): Map<K, V> =
        (a.keys + b.keys).associateWith { both(a[it] ?: empty, b[it] ?: empty) }
}
