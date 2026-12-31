package pl.lisio.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.ActiveTime
import pl.lisio.app.logic.EarlierMistake
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExTag
import pl.lisio.app.logic.ExerciseKind
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.LessonState
import pl.lisio.app.logic.Mastery
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.MistakeType
import pl.lisio.app.logic.PlacementTest
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.Postponed
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Skill
import pl.lisio.app.logic.quietKey
import pl.lisio.app.logic.quietSkill
import pl.lisio.app.model.Word
import pl.lisio.app.resources.*

sealed class LessonMode {
    data class Lesson(val unit: Int, val lesson: Int, val replay: Boolean) : LessonMode()
    data class Session(val kind: SessionKind) : LessonMode()

    /** Mastery check of a unit (#119): no hearts, every task once. */
    data class Check(val unit: Int) : LessonMode()
    data class Placement(val test: PlacementTest) : LessonMode()
}

/** Which result screen a finished lesson shows. */
enum class ResultKind { LESSON, REVIEW, MISTAKES }

data class LessonResult(
    val title: UiText,
    val sub: UiText,
    val xp: Int,
    val accuracy: Int,
    val seconds: Int,
    val cando: List<String> = emptyList(),
    /** The list is confirmed by a passed mastery check; otherwise it says what the check will ask about. */
    val candoConfirmed: Boolean = false,
    /** Placement test only: the unit the learner starts from (0-based) and the number of units. */
    val placement: Pair<Int, Int>? = null,
    val kind: ResultKind = ResultKind.LESSON,
    /** Number of tasks and how many of them were right on the first try. */
    val tasks: Int = 0,
    val firstTry: Int = 0,
    /** Moments shown before the result: the daily goal was just reached, the whole level was finished. */
    val goalHit: Boolean = false,
    val courseDone: Boolean = false,
    /** Achievements unlocked by this lesson (ids), shown one by one after the moments. */
    val achievements: List<String> = emptyList(),
    /** Picture of the result screen: the topic cover or the kind of practice. */
    val art: String = ScreenArt.PASSED,
    /** Words met for the first time in this lesson. */
    val words: List<Word> = emptyList(),
    /** Known words by strength (0–4) before and after a review; null when nothing changed (#96). */
    val memory: Pair<List<Int>, List<Int>>? = null,
    /** Set after a speed round, which has its own result screen (#90). */
    val speed: SpeedResult? = null,
)

data class Feedback(
    val ok: Boolean,
    val title: UiText,
    val answer: String? = null,
    val yours: String? = null,
    val why: UiText? = null,
    val note: UiText? = null,
    val mnemonicWord: Word? = null,
    /** First encounter with a word: a mistake is a guess, and the feedback teaches. */
    val firstTime: Boolean = false,
)

private val PRAISE = listOf(
    Res.string.feedback_praise_1,
    Res.string.feedback_praise_2,
    Res.string.feedback_praise_3,
    Res.string.feedback_praise_4,
    Res.string.feedback_praise_5,
    Res.string.feedback_praise_6,
    Res.string.feedback_praise_7,
)

/**
 * Connects the rules of a lesson ([LessonState]) with memory, the answer log, sounds and screens.
 * Grading rules: see the learning engine chapter of the wiki (engine v2, ADR-0009).
 */
class LessonController(
    private val app: AppController,
    steps: List<Ex>,
    val mode: LessonMode,
    /** Listening / speaking tasks replaced by quiet ones; postponed when the lesson is finished (#113). */
    private val replaced: List<Pair<QuietSkill, String>> = emptyList(),
) {
    private val postponedBefore = app.postponedCount()
    private val placement: PlacementTest? get() = (mode as? LessonMode.Placement)?.test
    private val isPlacement get() = placement != null
    private val isCheck get() = mode is LessonMode.Check

    private var state by mutableStateOf(asksOnce().let { LessonState(steps, repeats = !it, heartsOn = !it && app.st.hearts) })
    val queue: List<Ex> get() = state.queue
    val total: Int get() = state.total

    /** Number of the current task from 0; a new one means a new task. */
    val stepId: Int get() = state.index
    val correct: Int get() = state.done
    val hearts: Int get() = state.hearts
    val mistakes: Int get() = state.mistakes

    /** Whether hearts apply in this lesson (the no-hearts setting turns them off). */
    val heartsOn: Boolean get() = state.heartsOn
    val current: Ex get() = state.current
    val progress: Float get() = correct.toFloat() / maxOf(total, placement?.expectedQuestions ?: 0, 1)

    var feedback by mutableStateOf<Feedback?>(null)
        private set
    var outOfHearts by mutableStateOf(false)
    private val time = ActiveTime(app.now())

    /** Mistakes session (#96): the earlier wrong answer to the current task; not shown again when the task comes back at the end. */
    private val earlier: Map<Ex, EarlierMistake> = app.known
        .takeIf { (mode as? LessonMode.Session)?.kind == SessionKind.MISTAKES }
        ?.let { c -> steps.mapNotNull { ex -> EarlierMistake.of(app.st, ex, c)?.let { ex to it } }.toMap() }
        .orEmpty()
    val earlierMistake: EarlierMistake? get() = earlier[current]?.takeIf { stepId < firstRound }
    private val firstRound = steps.size
    private val memoryBefore = app.wordStrengths()

    /** New lessons and reviews postpone skipped tasks; voluntary training, replays and finished levels do not. */
    private val postpones = !app.levelFinished() &&
        ((mode as? LessonMode.Lesson)?.replay == false || (mode as? LessonMode.Session)?.kind == SessionKind.REVIEW)

    /** The placement test and the mastery check: no hearts, every task once. */
    private fun asksOnce() = isPlacement || isCheck

    /** Saves an answer to the item's memory and the answer log. */
    fun mark(key: String?, grade: Grade, effort: Effort, kind: ExerciseKind, mistake: MistakeType? = null, given: String? = null) {
        if (key != null) app.store.update { answered(it, key, grade, effort, kind, mistake, given) }
    }

    private fun answered(
        st: AppState,
        key: String,
        grade: Grade,
        effort: Effort,
        kind: ExerciseKind,
        mistake: MistakeType?,
        given: String?,
    ): AppState {
        val now = app.now()
        val (next, outcome) = Memory.answer(st, key, grade, effort, now, kind.skill)
        return Journal.record(next, key, kind, grade, outcome, now, app.store.today(), mistake, given)
    }

    /** The current flashcard shows its answer. */
    var turned by mutableStateOf(false)
        private set

    fun turnCard() {
        val ex = current as? Ex.Flash ?: return
        turned = true
        if (app.speaksAlone) app.platform.tts.speak(ex.w.text)
    }

    /**
     * Flashcard (#96): the learner has seen the answer and rated themself. An honest "no" costs no heart, the card only
     * comes back at the end of the session.
     */
    fun rate(grade: Grade) {
        val ex = (current as? Ex.Flash)?.takeIf { turned } ?: return
        mark(ex.key, grade, ex.effort, ex.kind)
        state = if (grade == Grade.AGAIN) state.wrong(guess = true) else state.right()
        advance()
    }

    /** A single pair in the matching exercise (recognition). */
    fun markMatch(key: String, ok: Boolean) = mark(key, if (ok) Grade.GOOD else Grade.AGAIN, Effort.RECOGNITION, ExerciseKind.MATCH)

    /** Read-only step (grammar card, story line). */
    fun cardNext() {
        state = state.read()
        advance()
    }

    /**
     * Submits an answer.
     * soft = a mistake costs no heart and the task does not come back (stories, speaking self-assessment).
     * mistake = recognised type of the mistake; it goes to the answer log.
     * given = the learner's answer for the log; differs from yours when the feedback does not repeat it (choices).
     * grade = grade for memory; defaults to GOOD when correct and AGAIN when wrong. HARD = correct with effort.
     */
    fun submit(
        ok: Boolean,
        answer: String? = null,
        yours: String? = null,
        why: UiText? = null,
        note: UiText? = null,
        soft: Boolean = false,
        speakOnOk: String? = null,
        mnemonicWord: Word? = null,
        markKey: Boolean = true,
        grade: Grade? = null,
        mistake: MistakeType? = null,
        given: String? = yours,
    ) {
        val ex = current
        val g = grade ?: if (ok) Grade.GOOD else Grade.AGAIN
        // first encounter with a word = a guess (pretest): no penalty for a mistake, the feedback teaches.
        // Sentences and grammar questions come after the words / rule were introduced, so mistakes there are a real signal.
        val firstTime = ex.key?.let { Memory.kindOf(it) == 'w' && it !in app.st.mem } == true
        app.store.update { st ->
            val key = ex.key.takeIf { markKey && !isPlacement }
            val answered = if (key != null) answered(st, key, g, ex.effort, ex.kind, mistake, given) else st
            val seen = answered.copy(met = st.met + listOfNotNull(ex.extraSentence))
            if (ok && !storyText) Postponed.settle(seen, ex) else seen
        }
        if (app.st.sound) app.platform.beep(ok)
        if (ok) {
            state = state.right()
            val combo = state.combo
            if (speakOnOk != null && app.speaksAlone) app.platform.tts.speak(speakOnOk)
            if (combo == 5 || combo == 8 || combo == 12) app.showToast(text(Res.string.toast_combo, combo))
            feedback = Feedback(true, text(PRAISE.random(app.rnd)), note = note, why = why, mnemonicWord = mnemonicWord)
        } else {
            state = state.wrong(soft, guess = firstTime)
            val title = when {
                soft -> text(Res.string.feedback_soft)
                firstTime && !isPlacement -> text(Res.string.feedback_new)
                else -> text(Res.string.feedback_wrong)
            }
            feedback = Feedback(false, title, answer = answer, yours = yours, why = why, mnemonicWord = mnemonicWord, firstTime = firstTime)
        }
        placement?.let { onPlacementAnswer(it, ok) }
    }

    /** The placement test generates the next question based on the answer. */
    private fun onPlacementAnswer(test: PlacementTest, ok: Boolean) {
        test.answer(ok)
        if (!test.finished) state = state.ask(app.factory().placementQuestion(test.currentUnit, test.step))
    }

    /** Placement test: "I don't know" counts as a wrong answer and moves on without feedback. */
    fun dontKnow() {
        if (!isPlacement || feedback != null) return
        submit(false, markKey = false)
        next()
    }

    val isPlacementTest: Boolean get() = isPlacement

    /**
     * "I can't listen / speak now": skips the current step and the remaining steps that need audio or the
     * microphone, with no penalty and nothing saved to memory. In a new lesson or a review they are postponed: they wait in
     * Practice and have to be done before the level is finished (#113).
     */
    fun skipSteps(needs: (Ex) -> Boolean) {
        if (feedback != null) return
        if (postpones) {
            postponeRemaining(needs)
        }
        state = state.skip(needs)
        if (total <= 0) {
            app.goHome()
            return
        } // nothing was done, so there is nothing to reward
        advance()
    }

    private fun postponeRemaining(needs: (Ex) -> Boolean) {
        app.store.update { before ->
            queue.drop(stepId).filter(needs).fold(before) { st, ex ->
                val skill = ex.quietSkill
                val key = ex.quietKey
                if (skill != null && key != null) Postponed.add(st, skill, key) else st
            }
        }
        app.showToast(text(Res.string.toast_postponed))
    }

    /** The learner asked for the text of a story, so its remaining questions no longer test listening. */
    var storyText by mutableStateOf(false)
        private set

    /** "Show text" in a story: the lesson goes on by reading and the listening is postponed. */
    fun showStoryText() {
        storyText = true
        if (postpones) postponeRemaining { it is Ex.Sq && it.byEar }
    }

    /** For the matching exercise: a mistake does not end the task. */
    fun matchMistake() {
        state = state.slip()
        if (app.st.sound) app.platform.beep(false)
    }

    /** Out of hearts: turns hearts off (setting) and continues the lesson. */
    fun continueWithoutHearts() {
        app.store.update { it.copy(hearts = false) }
        state = state.withoutHearts()
        outOfHearts = false
        advance()
    }

    fun next() {
        feedback = null
        if (state.outOfHearts) {
            outOfHearts = true
            return
        }
        advance()
    }

    /** The app goes to the background: the clock stands still until [resume]. */
    fun pause() = time.pause(app.now())
    fun resume() = time.resume(app.now())

    private fun advance() {
        time.step(app.now())
        state = state.next()
        if (state.finished) finish() else turned = false
    }

    fun restart() {
        when (val m = mode) {
            is LessonMode.Lesson -> app.startLesson(m.unit, m.lesson)
            is LessonMode.Session -> app.startSession(m.kind)
            is LessonMode.Check -> app.startUnitCheck(m.unit)
            is LessonMode.Placement -> app.startSession(SessionKind.PLACEMENT)
        }
    }

    /** The level ends here only without a final exam; otherwise passing the exam completes it. */
    private fun levelComplete(st: AppState) = app.course?.exam == null && app.levelFinished(st)

    private fun finish() {
        val m = mode
        val perfect = mistakes == 0 && queue.any { !it.isCard } // a text in own words has no mistakes to avoid
        val secs = time.seconds(app.now())
        val xp = when {
            isPlacement -> 10
            m is LessonMode.Lesson && m.replay -> 5
            else -> 10
        } + if (perfect && !isPlacement) 5 else 0
        var unitDone = false
        var courseDone = false
        var candoConfirmed = false
        val rewards = app.reward(xp) { st ->
            val next = when (m) {
                is LessonMode.Session -> st.copy(sessions = st.sessions + 1).also { courseDone = postponedBefore > 0 && levelComplete(it) }
                is LessonMode.Check -> {
                    val (checked, passed) = Mastery.finish(st, app.known.units[m.unit].id, state.firstTry, total, app.now())
                    candoConfirmed = passed
                    checked.copy(sessions = st.sessions + 1)
                }
                is LessonMode.Placement -> placementDone(st, m)
                is LessonMode.Lesson -> lessonDone(st, m, perfect).also {
                    unitDone = !app.unitDone(m.unit, st) && app.unitDone(m.unit, it)
                    courseDone = unitDone && levelComplete(it)
                }
            }
            next.withDay(app.store.today()) { copy(seconds = seconds + secs) }.copy(levelsDone = st.levelsDone + if (courseDone) 1 else 0)
        }
        show(m, rewards, secs, perfect, unitDone, courseDone, candoConfirmed)
    }

    private fun placementDone(st: AppState, m: LessonMode.Placement): AppState {
        val c = app.course ?: return st
        val known = (0 until m.test.result).flatMap { ui -> app.steps(ui).map { Memory.lessonKey(c, ui, it) } }
        return PlacementTest
            .seedKnown(st, c, m.test.result, app.now())
            .copy(done = st.done + known)
            .withProgress { copy(placementDone = true) }
    }

    private fun lessonDone(st: AppState, m: LessonMode.Lesson, perfect: Boolean): AppState {
        val c = app.course ?: return st
        val next = st.copy(
            done = st.done + Memory.lessonKey(c, m.unit, m.lesson),
            lessons = st.lessons + 1,
            perfectLessons = st.perfectLessons + if (perfect) 1 else 0,
        )
        val waiting = if (postpones) replaced.fold(next) { s, (skill, key) -> Postponed.add(s, skill, key) } else next
        return if (app.lessonsDone(m.unit, next) && !app.lessonsDone(m.unit, st)) {
            Mastery.schedule(waiting, c.units[m.unit].id, app.now())
        } else {
            waiting
        }
    }

    /** What the learner sees at the end; everything is saved already. */
    private fun show(
        mode: LessonMode,
        rewards: Rewards,
        secs: Int,
        perfect: Boolean,
        unitDone: Boolean,
        courseDone: Boolean,
        candoConfirmed: Boolean,
    ) {
        val st = app.st
        val c = app.course
        val title: UiText
        var sub: UiText? = null
        var cando = emptyList<String>()
        var placement: Pair<Int, Int>? = null
        var kind = ResultKind.LESSON
        when (mode) {
            is LessonMode.Session -> {
                title = text(Res.string.done_session_title, text(mode.kind.title))
                kind =
                    when (mode.kind) {
                        SessionKind.REVIEW -> ResultKind.REVIEW
                        SessionKind.MISTAKES -> ResultKind.MISTAKES
                        else -> ResultKind.LESSON
                    }
                val due = app.dueCount()
                sub = when {
                    Planner.backlog(due) -> text(Res.string.done_due_backlog)
                    due > 0 -> text(Res.string.done_due_left, due)
                    else -> text(Res.string.done_all_reviewed)
                }
            }
            is LessonMode.Check -> {
                val ok = state.firstTry
                if (candoConfirmed) cando = app.known.units[mode.unit].cando
                title = text(if (candoConfirmed) Res.string.check_passed_title else Res.string.check_failed_title)
                sub = if (candoConfirmed) {
                    text(Res.string.check_passed_text, ok, total)
                } else {
                    text(Res.string.check_failed_text, ok, total, Mastery.RETRY_DAYS)
                }
            }
            is LessonMode.Placement -> {
                val startUnit = mode.test.result
                val n = c?.units?.size ?: 0
                title = text(Res.string.done_placement_title)
                placement = startUnit to n
                sub = when {
                    startUnit == 0 -> text(Res.string.done_placement_from_start)
                    startUnit >= n -> text(Res.string.done_placement_all_known, st.level)
                    else -> text(Res.string.done_placement_from_unit, startUnit + 1, c?.units?.get(startUnit)?.title ?: "")
                }
            }
            is LessonMode.Lesson -> {
                title = when {
                    unitDone -> text(Res.string.path_unit_done)
                    perfect -> text(Res.string.done_perfect)
                    else -> text(Res.string.done_lesson)
                }
                if (unitDone && c != null) {
                    cando = c.units[mode.unit].cando
                    if (mode.unit < c.units.size - 1) sub = text(Res.string.done_next_unit, c.units[mode.unit + 1].title)
                } else {
                    val due = app.dueCount()
                    if (due >= 8 && !Planner.backlog(due)) sub = plural(Res.array.done_due_waiting, due)
                }
            }
        }
        if (rewards.goalHit && !isCheck) sub = text(Res.string.done_goal_hit)
        val subtitle = sub ?: plural(Res.array.done_streak, st.streak)
        val acc = if (isCheck) state.firstTry * 100 / maxOf(1, total) else state.accuracy
        if (st.sound) app.platform.beep(true)
        app.screen = Screen.Done(
            LessonResult(
                title, subtitle, rewards.xp, acc, secs, cando, candoConfirmed, placement, kind,
                tasks = total, firstTry = state.firstTry, goalHit = rewards.goalHit, courseDone = courseDone,
                achievements = rewards.achievements,
                memory = (memoryBefore to app.wordStrengths()).takeIf { (a, b) -> kind != ResultKind.LESSON && a != b },
                art = ScreenArt.of(app, mode), words = queue.mapNotNull { newWord(it) }.distinct(),
            ),
        )
    }
}

/** The word a step introduces, if it is a new one. */
private fun newWord(ex: Ex): Word? = when {
    ex is Ex.Pick && ex.tag == ExTag.NewWord -> ex.w
    ex is Ex.Mc && ex.tag == ExTag.NewWord -> ex.w
    else -> null
}
