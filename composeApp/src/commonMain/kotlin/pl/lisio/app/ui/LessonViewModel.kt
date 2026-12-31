package pl.lisio.app.ui

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import pl.lisio.app.data.AppState
import pl.lisio.app.data.LevelProgress
import pl.lisio.app.data.Store
import pl.lisio.app.logic.ActiveTime
import pl.lisio.app.logic.EarlierMistake
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExTag
import pl.lisio.app.logic.ExerciseKind
import pl.lisio.app.logic.FinishedLesson
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.LessonOutcome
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
import kotlin.random.Random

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

/** Right answers in a row that get a word of praise. */
private val COMBOS = setOf(5, 8, 12)

/** From this many due words on a lesson ends with a word about them. */
private const val DUE_WORTH_TELLING = 8

/** The tasks of a lesson that is about to begin. */
data class LessonStart(
    val steps: List<Ex>,
    val mode: LessonMode,
    /** Listening / speaking tasks replaced by quiet ones; postponed when the lesson is finished (#113). */
    val replaced: List<Pair<QuietSkill, String>> = emptyList(),
)

/** What the screen of a lesson shows. */
data class LessonUiState(
    val mode: LessonMode,
    val lesson: LessonState,
    /** The answer to the current task; null = the learner is still working on it. */
    val feedback: Feedback? = null,
    /** The lesson stands still until the learner decides how to go on without hearts. */
    val outOfHearts: Boolean = false,
    /** The current flashcard shows its answer. */
    val turned: Boolean = false,
    /** The learner asked for the text of a story, so its remaining questions no longer test listening. */
    val storyText: Boolean = false,
    /** Mistakes session (#96): the earlier wrong answer to the current task. */
    val earlierMistake: EarlierMistake? = null,
) {
    /** Number of the current task from 0; a new one means a new task. */
    val stepId: Int get() = lesson.index
    val current: Ex get() = lesson.current
    val total: Int get() = lesson.total
    val correct: Int get() = lesson.done
    val mistakes: Int get() = lesson.mistakes
    val hearts: Int get() = lesson.hearts

    /** Whether hearts apply in this lesson (the no-hearts setting turns them off). */
    val heartsOn: Boolean get() = lesson.heartsOn
    val isPlacementTest: Boolean get() = mode is LessonMode.Placement
    val progress: Float get() = correct.toFloat() / maxOf(total, (mode as? LessonMode.Placement)?.test?.expectedQuestions ?: 0, 1)
}

/** What the learner can do in a lesson. */
interface LessonActions {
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
    )

    /** Goes on after the feedback. */
    fun next()

    /** Read-only step (grammar card, story line). */
    fun cardNext()

    /** Placement test: "I don't know" counts as a wrong answer and moves on without feedback. */
    fun dontKnow()

    /** Shows the answer of the flashcard. */
    fun turnCard()

    /**
     * Flashcard (#96): the learner has seen the answer and rated themself. An honest "no" costs no heart, the card only
     * comes back at the end of the session.
     */
    fun rate(grade: Grade)

    /** A single pair in the matching exercise (recognition). */
    fun markMatch(key: String, ok: Boolean)

    /** For the matching exercise: a mistake does not end the task. */
    fun matchMistake()

    /**
     * "I can't listen / speak now": skips the current step and the remaining steps that need audio or the
     * microphone, with no penalty and nothing saved to memory. In a new lesson or a review they are postponed: they wait in
     * Practice and have to be done before the level is finished (#113).
     */
    fun skipSteps(needs: (Ex) -> Boolean)

    /** "Show text" in a story: the lesson goes on by reading and the listening is postponed. */
    fun showStoryText()

    /** Out of hearts: turns hearts off (setting) and continues the lesson. */
    fun continueWithoutHearts()

    /** Out of hearts: the same lesson from the start. */
    fun restart()
}

/** What a lesson asks of the app around it. */
interface LessonHost {
    /** Saves what a finished task changed together with its points, see [AppController.reward]. */
    fun reward(xp: Int, change: (AppState) -> AppState = { it }): Rewards
    fun showToast(msg: UiText)
    fun placementQuestion(test: PlacementTest): Ex
    fun showResult(result: LessonResult)
    fun repeatLesson(mode: LessonMode)

    /** Every task was skipped: nothing was done, so there is nothing to show. */
    fun leaveEmptyLesson()
}

/**
 * Connects the rules of a lesson ([LessonState]) with memory, the answer log and sounds.
 * Grading rules: see the learning engine chapter of the wiki (engine v2, ADR-0009).
 */
class LessonViewModel(
    private val start: LessonStart,
    private val store: Store,
    private val level: LevelProgress,
    private val sounds: Sounds,
    private val host: LessonHost,
    private val now: () -> Long,
    private val rnd: Random,
) : ViewModel(),
    LessonActions {
    private val mode = start.mode
    private val placement: PlacementTest? = (mode as? LessonMode.Placement)?.test
    private val isPlacement = placement != null
    private val isCheck = mode is LessonMode.Check

    /** The placement test and the mastery check: no hearts, every task once. */
    private val asksOnce = isPlacement || isCheck

    /** Mistakes session (#96): the earlier wrong answers by task; not shown again when the task comes back at the end. */
    private val earlier: Map<Ex, EarlierMistake> = level.known
        .takeIf { (mode as? LessonMode.Session)?.kind == SessionKind.MISTAKES }
        ?.let { c -> start.steps.mapNotNull { ex -> EarlierMistake.of(store.state, ex, c)?.let { ex to it } }.toMap() }
        .orEmpty()

    private val shown = MutableStateFlow(
        LessonState(start.steps, repeats = !asksOnce, heartsOn = !asksOnce && store.state.hearts)
            .let { LessonUiState(mode, it, earlierMistake = earlierMistake(it)) },
    )
    val state: StateFlow<LessonUiState> = shown.asStateFlow()

    private var lesson: LessonState
        get() = shown.value.lesson
        set(value) = shown.update { it.copy(lesson = value, earlierMistake = earlierMistake(value)) }

    private fun earlierMistake(l: LessonState) = earlier[l.current]?.takeIf { l.index < start.steps.size }

    private val time = ActiveTime(now())
    private val postponedBefore = level.postponed
    private val memoryBefore = level.wordStrengths()

    /** New lessons and reviews postpone skipped tasks; voluntary training, replays and finished levels do not. */
    private val postpones = !level.finished &&
        ((mode as? LessonMode.Lesson)?.replay == false || (mode as? LessonMode.Session)?.kind == SessionKind.REVIEW)

    /** Saves an answer to the item's memory and the answer log. */
    private fun mark(key: String?, grade: Grade, effort: Effort, kind: ExerciseKind) {
        if (key != null) store.update { answered(it, key, grade, effort, kind, mistake = null, given = null) }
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
        val now = now()
        val (next, outcome) = Memory.answer(st, key, grade, effort, now, kind.skill)
        return Journal.record(next, key, kind, grade, outcome, now, store.today(), mistake, given)
    }

    override fun turnCard() {
        val ex = lesson.current as? Ex.Flash ?: return
        shown.update { it.copy(turned = true) }
        sounds.say(ex.w.text)
    }

    override fun rate(grade: Grade) {
        val ex = (lesson.current as? Ex.Flash)?.takeIf { shown.value.turned } ?: return
        mark(ex.key, grade, ex.effort, ex.kind)
        lesson = if (grade == Grade.AGAIN) lesson.wrong(guess = true) else lesson.right()
        advance()
    }

    override fun markMatch(key: String, ok: Boolean) = mark(
        key,
        if (ok) Grade.GOOD else Grade.AGAIN,
        Effort.RECOGNITION,
        ExerciseKind.MATCH,
    )

    override fun cardNext() {
        lesson = lesson.read()
        advance()
    }

    override fun submit(
        ok: Boolean,
        answer: String?,
        yours: String?,
        why: UiText?,
        note: UiText?,
        soft: Boolean,
        speakOnOk: String?,
        mnemonicWord: Word?,
        markKey: Boolean,
        grade: Grade?,
        mistake: MistakeType?,
        given: String?,
    ) {
        if (shown.value.feedback != null) return // a second tap before the screen has changed
        val ex = lesson.current
        // first encounter with a word = a guess (pretest): no penalty for a mistake, the feedback teaches.
        // Sentences and grammar questions come after the words / rule were introduced, so mistakes there are a real signal.
        val firstTime = ex.key?.let { Memory.kindOf(it) == 'w' && it !in store.state.mem } == true
        val saved = Answer(ok, grade ?: if (ok) Grade.GOOD else Grade.AGAIN, mistake, given)
        store.update { save(it, ex, saved, key = ex.key.takeIf { markKey && !isPlacement }) }
        sounds.answer(ok)
        if (ok) {
            val after = lesson.right()
            if (speakOnOk != null) sounds.say(speakOnOk)
            if (after.combo in COMBOS) host.showToast(text(Res.string.toast_combo, after.combo))
            show(after, Feedback(true, text(PRAISE.random(rnd)), note = note, why = why, mnemonicWord = mnemonicWord))
        } else {
            val title = when {
                soft -> Res.string.feedback_soft
                firstTime && !isPlacement -> Res.string.feedback_new
                else -> Res.string.feedback_wrong
            }
            show(
                lesson.wrong(soft, guess = firstTime),
                Feedback(false, text(title), answer = answer, yours = yours, why = why, mnemonicWord = mnemonicWord, firstTime = firstTime),
            )
        }
        placement?.let { onPlacementAnswer(it, ok) }
    }

    private class Answer(val ok: Boolean, val grade: Grade, val mistake: MistakeType?, val given: String?)

    /** [key] = the item in memory the answer is about, null when it does not count for memory. */
    private fun save(st: AppState, ex: Ex, a: Answer, key: String?): AppState {
        val answered = if (key != null) answered(st, key, a.grade, ex.effort, ex.kind, a.mistake, a.given) else st
        val seen = answered.copy(met = st.met + listOfNotNull(ex.extraSentence))
        return if (a.ok && !shown.value.storyText) Postponed.settle(seen, ex) else seen
    }

    private fun show(after: LessonState, feedback: Feedback) = shown.update { it.copy(lesson = after, feedback = feedback) }

    /** The placement test generates the next question based on the answer. */
    private fun onPlacementAnswer(test: PlacementTest, ok: Boolean) {
        test.answer(ok)
        if (!test.finished) lesson = lesson.ask(host.placementQuestion(test))
    }

    override fun dontKnow() {
        if (!isPlacement || shown.value.feedback != null) return
        submit(false, markKey = false)
        next()
    }

    override fun skipSteps(needs: (Ex) -> Boolean) {
        if (shown.value.feedback != null) return
        if (postpones) postponeRemaining(needs)
        lesson = lesson.skip(needs)
        if (lesson.total > 0) advance() else host.leaveEmptyLesson()
    }

    private fun postponeRemaining(needs: (Ex) -> Boolean) {
        store.update { before ->
            lesson.queue.drop(lesson.index).filter(needs).fold(before) { st, ex ->
                val skill = ex.quietSkill
                val key = ex.quietKey
                if (skill != null && key != null) Postponed.add(st, skill, key) else st
            }
        }
        host.showToast(text(Res.string.toast_postponed))
    }

    override fun showStoryText() {
        shown.update { it.copy(storyText = true) }
        if (postpones) postponeRemaining { it is Ex.Sq && it.byEar }
    }

    override fun matchMistake() {
        lesson = lesson.slip()
        sounds.answer(false)
    }

    override fun continueWithoutHearts() {
        store.update { it.copy(hearts = false) }
        shown.update { it.copy(lesson = it.lesson.withoutHearts(), outOfHearts = false) }
        advance()
    }

    override fun next() {
        if (shown.value.feedback == null) return
        shown.update { it.copy(feedback = null, outOfHearts = it.lesson.outOfHearts) }
        if (!shown.value.outOfHearts) advance()
    }

    /** The app goes to the background: the clock stands still until [resume]. */
    fun pause() = time.pause(now())
    fun resume() = time.resume(now())

    private fun advance() {
        time.step(now())
        lesson = lesson.next()
        if (lesson.finished) finish() else shown.update { it.copy(turned = false) }
    }

    override fun restart() {
        shown.update { it.copy(outOfHearts = false) }
        host.repeatLesson(mode)
    }

    private fun finish() {
        val finished = FinishedLesson(
            mode = mode,
            state = lesson,
            seconds = time.seconds(now()),
            putOff = if (postpones) start.replaced else emptyList(),
            hadPostponed = postponedBefore > 0,
        )
        var outcome = LessonOutcome()
        val end = level.lessonEnd()
        val rewards = host.reward(finished.xp) { st ->
            val (next, reached) = end.save(st, finished)
            outcome = reached
            next
        }
        sounds.answer(true)
        host.showResult(result(finished, rewards, outcome))
    }

    /** What the learner sees at the end; everything is saved already. */
    private fun result(finished: FinishedLesson, rewards: Rewards, outcome: LessonOutcome): LessonResult {
        val end = finished.state
        val told = when (mode) {
            is LessonMode.Session -> aboutSession(mode)
            is LessonMode.Check -> aboutCheck(mode, end, outcome.confirmed)
            is LessonMode.Placement -> aboutPlacement(mode)
            is LessonMode.Lesson -> aboutLesson(mode, finished.perfect, outcome.unitDone)
        }
        return LessonResult(
            title = told.title,
            sub = text(Res.string.done_goal_hit).takeIf { rewards.goalHit && !isCheck }
                ?: told.sub
                ?: plural(Res.array.done_streak, store.state.streak),
            xp = rewards.xp,
            accuracy = if (isCheck) end.firstTry * 100 / maxOf(1, end.total) else end.accuracy,
            seconds = finished.seconds,
            cando = told.cando,
            candoConfirmed = outcome.confirmed,
            placement = told.placement,
            kind = told.kind,
            tasks = end.total,
            firstTry = end.firstTry,
            goalHit = rewards.goalHit,
            courseDone = outcome.levelDone,
            achievements = rewards.achievements,
            memory = (memoryBefore to level.wordStrengths()).takeIf { (a, b) -> told.kind != ResultKind.LESSON && a != b },
            art = ScreenArt.of(level.known, mode),
            words = end.queue.mapNotNull { newWord(it) }.distinct(),
        )
    }

    /** The part of the result that depends on the kind of the lesson. */
    private class Told(
        val title: UiText,
        val sub: UiText? = null,
        val cando: List<String> = emptyList(),
        val placement: Pair<Int, Int>? = null,
        val kind: ResultKind = ResultKind.LESSON,
    )

    private fun aboutSession(mode: LessonMode.Session): Told {
        val due = level.dueCount()
        return Told(
            text(Res.string.done_session_title, text(mode.kind.title)),
            when {
                Planner.backlog(due) -> text(Res.string.done_due_backlog)
                due > 0 -> text(Res.string.done_due_left, due)
                else -> text(Res.string.done_all_reviewed)
            },
            kind = when (mode.kind) {
                SessionKind.REVIEW -> ResultKind.REVIEW
                SessionKind.MISTAKES -> ResultKind.MISTAKES
                else -> ResultKind.LESSON
            },
        )
    }

    private fun aboutCheck(mode: LessonMode.Check, end: LessonState, passed: Boolean) = if (passed) {
        Told(
            text(Res.string.check_passed_title),
            text(Res.string.check_passed_text, end.firstTry, end.total),
            cando = level.known.units[mode.unit].cando,
        )
    } else {
        Told(text(Res.string.check_failed_title), text(Res.string.check_failed_text, end.firstTry, end.total, Mastery.RETRY_DAYS))
    }

    private fun aboutPlacement(mode: LessonMode.Placement): Told {
        val from = mode.test.result
        val units = level.course?.units.orEmpty()
        return Told(
            text(Res.string.done_placement_title),
            when {
                from == 0 -> text(Res.string.done_placement_from_start)
                from >= units.size -> text(Res.string.done_placement_all_known, store.state.level)
                else -> text(Res.string.done_placement_from_unit, from + 1, units[from].title)
            },
            placement = from to units.size,
        )
    }

    private fun aboutLesson(mode: LessonMode.Lesson, perfect: Boolean, unitDone: Boolean): Told {
        val units = level.course?.units.orEmpty()
        if (unitDone) {
            val next = units.getOrNull(mode.unit + 1)
            return Told(
                text(Res.string.path_unit_done),
                next?.let { text(Res.string.done_next_unit, it.title) },
                cando = units[mode.unit].cando,
            )
        }
        val due = level.dueCount()
        return Told(
            text(if (perfect) Res.string.done_perfect else Res.string.done_lesson),
            plural(Res.array.done_due_waiting, due).takeIf { due >= DUE_WORTH_TELLING && !Planner.backlog(due) },
        )
    }
}

/** The word a step introduces, if it is a new one. */
private fun newWord(ex: Ex): Word? = when {
    ex is Ex.Pick && ex.tag == ExTag.NewWord -> ex.w
    ex is Ex.Mc && ex.tag == ExTag.NewWord -> ex.w
    else -> null
}
