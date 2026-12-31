package pl.lisio.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import org.jetbrains.compose.resources.StringResource
import pl.lisio.app.account.AuthRepository
import pl.lisio.app.ai.ClaudeClient
import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changed
import pl.lisio.app.data.LoadProblem
import pl.lisio.app.data.Store
import pl.lisio.app.logic.Achievements
import pl.lisio.app.logic.Exam
import pl.lisio.app.logic.ExerciseFactory
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.LanguageProfile
import pl.lisio.app.logic.LanguageProfiles
import pl.lisio.app.logic.Mastery
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.MistakeType
import pl.lisio.app.logic.Mistakes
import pl.lisio.app.logic.PlacementTest
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.Postponed
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.ScriptedPartner
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.SpeedRound
import pl.lisio.app.logic.Streak
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.explainedIn
import pl.lisio.app.platform.PlatformServices
import pl.lisio.app.resources.*
import pl.lisio.app.sync.Sync
import pl.lisio.app.sync.SyncStatus
import kotlin.random.Random

sealed class Screen {
    data object Home : Screen()
    data object Lesson : Screen()
    data class Done(val result: LessonResult) : Screen()
    data class Reader(val unit: Int) : Screen()
    data class Chat(val unit: Int) : Screen()
    data class Write(val unit: Int) : Screen()
    data class WordDetail(val unit: Int, val word: Int) : Screen()

    /** Section test or final exam, see [AppController.exam]. */
    data object Exam : Screen()

    /** Real-life situation, see [AppController.situation]. */
    data object RealLife : Screen()
    data object Speed : Screen()
    data object CourseMap : Screen()
    data object Stats : Screen()
    data object Achievements : Screen()

    /** Create an account or sign in. */
    data class SignIn(val create: Boolean) : Screen()

    /** A lesson, a test, a conversation or the result of one: leaving it ends it. The others are pages, and one leads to another. */
    val isTask: Boolean get() = this is Lesson || this is Exam || this is RealLife || this is Speed || this is Done
}

enum class Tab(val icon: ImageVector, val label: StringResource) {
    Learn(LisIcons.Home, Res.string.tab_learn),
    Train(LisIcons.Practice, Res.string.tab_train),
    Grammar(LisIcons.Grammar, Res.string.tab_grammar),
    Words(LisIcons.Words, Res.string.tab_words),
    Profile(LisIcons.Profile, Res.string.tab_profile),
}

/** Names and descriptions of the steps of a unit, by the numbers of [UnitSteps]. */
val LESSON_NAMES = listOf(
    Res.string.lesson_name_grammar, Res.string.lesson_name_words1, Res.string.lesson_name_words2,
    Res.string.lesson_name_sentences, Res.string.lesson_name_review, Res.string.lesson_name_story,
    Res.string.lesson_name_practice, Res.string.lesson_name_reading, Res.string.lesson_name_writing, Res.string.lesson_name_test,
)
val LESSON_DESC = listOf(
    Res.string.lesson_desc_grammar, Res.string.lesson_desc_words1, Res.string.lesson_desc_words2,
    Res.string.lesson_desc_sentences, Res.string.lesson_desc_review, Res.string.lesson_desc_story,
    Res.string.lesson_desc_practice, Res.string.lesson_desc_reading, Res.string.lesson_desc_writing, Res.string.lesson_desc_test,
)

/** The lessons every unit has; a unit in its complete form has more steps, see [UnitSteps]. */
const val LESSONS_PER_UNIT = UnitSteps.LESSONS

/** What a finished task brought. [achievements] = ids of the new ones. */
data class Rewards(val xp: Int, val goalHit: Boolean = false, val achievements: List<String> = emptyList()) {
    /** There is more to show than points. */
    val special: Boolean get() = goalHit || achievements.isNotEmpty()
}

data class LevelInfo(val id: String, val name: StringResource)
val LEVELS = listOf(
    LevelInfo("A1", Res.string.level_a1),
    LevelInfo("A2", Res.string.level_a2),
    LevelInfo("B1", Res.string.level_b1),
    LevelInfo("B2", Res.string.level_b2),
    LevelInfo("C1", Res.string.level_c1),
    LevelInfo("C2", Res.string.level_c2),
)

/** Display name of a practice session. */
val SessionKind.title: StringResource get() = when (this) {
    SessionKind.REVIEW -> Res.string.session_review
    SessionKind.MISTAKES -> Res.string.session_mistakes
    SessionKind.LISTEN -> Res.string.session_listen
    SessionKind.SPEAK -> Res.string.session_speak
    SessionKind.GRAMMAR -> Res.string.session_grammar
    SessionKind.PAIRS -> Res.string.session_pairs
    SessionKind.PLACEMENT -> Res.string.session_placement
    SessionKind.CATCH_UP_LISTEN -> Res.string.session_catch_up_listen
    SessionKind.CATCH_UP_SPEAK -> Res.string.session_catch_up_speak
    SessionKind.FREQUENT_MISTAKE -> Res.string.session_frequent_mistake
}

/**
 * Ties together course data, state, platform services and navigation.
 * [courseInfo] is the selected course (target language); [loaded] its content for the loaded level.
 */
class AppController(
    val platform: PlatformServices,
    val store: Store,
    val courseInfo: CourseInfo,
    private val loaded: Course,
    /** Null = the account is not offered in this build. */
    val auth: AuthRepository? = null,
    /** Exchanges the progress with the account; null together with [auth]. */
    val sync: Sync? = null,
    /** The levels below [loaded]. */
    earlier: List<Course> = emptyList(),
    /** Every choice made by chance; a test gives a fixed one and gets the same tasks each time. */
    val rnd: Random = Random.Default,
) {
    val ai = ClaudeClient { store.apiKey }

    val graph = AppGraph(platform, store)
    val nav = Navigator()
    val screen: Screen get() = nav.screen
    val tab: Tab get() = nav.tab
    var lesson by mutableStateOf<LessonController?>(null)
    var exam by mutableStateOf<ExamSession?>(null)
    var toast by mutableStateOf<UiText?>(null)

    /** A streak freeze saved the streak: shown as a full-screen moment, see [noticeSavedStreak]. */
    var streakSaved by mutableStateOf(false)

    /** Unit the Learn path should scroll to (set by the course map, cleared after scrolling). */
    var pathFocus by mutableStateOf<Int?>(null)

    /** Topic shown in the sheet over the path: unit and, when a lesson was tapped, its number. */
    var topic by mutableStateOf<Pair<Int, Int?>?>(null)

    /** The sheet that explains how to add a missing voice (#109). */
    var voiceHelp by mutableStateOf(false)

    init {
        applyCourseLanguage()
        store.rollDay()
        if (store.consumeLoadProblem() == LoadProblem.CORRUPTED) toast = text(Res.string.toast_state_corrupted)
        // achievements reached before they existed are added silently; new ones are celebrated after a lesson
        if (Achievements.reached(st).isNotEmpty()) store.change { Achievements.check(it, now()) }
        noticeSavedStreak()
        sync?.busy = { unfinished != null }
    }

    /** Call when the app comes to the front. The system keeps it in memory for days, so a new day often comes without a new start. */
    fun onResume() {
        store.rollDay()
        lesson?.resume()
        noticeSavedStreak()
        sync?.request()
    }

    /** Call when the app goes to the background. */
    fun onPause() {
        lesson?.pause()
    }

    /** Only on Home, never over an unfinished lesson, and only while there is still today's lesson to do. */
    private fun noticeSavedStreak() {
        if (st.freezeUsed == 0 || screen != Screen.Home || st.dayXp > 0) return
        streakSaved = true
        store.update { it.copy(freezeUsed = 0) }
    }

    val st get() = store.state

    /** Course for the current level (null = level not available yet). */
    val course: Course? get() = if (st.level == loaded.level) loaded else null

    /**
     * Everything taught up to this level, for reviews and practice. The units of this level come first, so a unit of [course] has the
     * same index here; the units of the levels below follow.
     */
    val known: Course = if (earlier.isEmpty()) {
        loaded
    } else {
        loaded.copy(units = loaded.units + earlier.flatMap { it.units }, pairs = loaded.pairs + earlier.flatMap { it.pairs })
    }

    /** Levels of this course the learner can choose, and the one after the current level (null = not ready yet). */
    val levels: List<String> get() = courseInfo.ready(hidden = platform.debugBuild).map { it.level }
    val nextLevel: String? get() = levels.getOrNull(levels.indexOf(st.level) + 1)
    fun now() = platform.nowMillis()
    val audioOn get() = platform.tts.available && st.audio
    val micOn get() = platform.stt.available && st.useMic

    /** Words are read out without being asked for. Never while a screen reader talks: it reads the same text itself. */
    val speaksAlone get() = audioOn && !platform.screenReader

    /** Says a word that was tapped; a screen reader has just said it. */
    fun sayTapped(text: String) {
        if (!platform.screenReader) platform.tts.speak(text)
    }

    /** Keyboard hints (1–4, Enter) are shown where a hardware keyboard is the norm. */
    val showKeyHints: Boolean get() = platform.hasKeyboard

    /** Language-specific rules of the selected course (ADR-0012). */
    val lang: LanguageProfile get() = LanguageProfiles.of(courseInfo.language)

    /** Courses the learner can pick: visible ones, plus hidden ones (in progress) in debug builds. */
    val availableCourses: List<CourseInfo> get() = CourseCatalog.all.filter { it.visible || platform.debugBuild }

    /** Languages somebody can learn in; every one of them has a course (ADR-0016). */
    val learningLanguages: List<String> get() = availableCourses.map { it.from }.distinct()

    /** No course is chosen: ask for the language to learn in and the course. */
    val needsCoursePick: Boolean get() = !st.courseChosen && availableCourses.size > 1

    /**
     * Learning in another language, so with other courses: goes to the one used last or to the only one, otherwise the learner picks.
     * The whole app changes its language; the progress of every course stays.
     */
    fun learnIn(language: String) {
        if (language == st.appLanguage) return
        val courses = availableCourses.explainedIn(language)
        val last = courses.map { it to lastAnswer(it) }.filter { it.second > 0 }.maxByOrNull { it.second }?.first ?: courses.singleOrNull()
        if (last != null) return switchCourse(last.id)
        platform.tts.stop()
        store.update { it.copy(language = language, courseChosen = false) }
    }

    private fun lastAnswer(info: CourseInfo): Long = st.mem.filterKeys { it.startsWith("${info.id}.") }.maxOfOrNull { it.value.last } ?: 0

    /** Switches the course; `App` then loads its content and creates a new controller. */
    fun switchCourse(id: String) {
        platform.tts.stop()
        store.update { it.copy(course = id, courseChosen = true) }
    }

    /** Sets the voice and speech recognition to the course language. */
    fun applyCourseLanguage() {
        platform.tts.setLanguage(lang.speechLocale)
        platform.stt.setLanguage(lang.speechLocale)
    }

    /** Opens the system screen with voices, or the written steps where there is none. */
    fun addVoice() {
        if (!platform.tts.openVoiceSettings()) voiceHelp = true
    }

    /** AI features are postponed (ADR-0006): visible only in debug builds, hidden in releases. */
    val aiEnabled get() = platform.debugBuild

    fun factory() = ExerciseFactory(known, st, audioOn, now(), rnd)

    // ---------- progress ----------
    // [st] is the state in the middle of a change, see [reward]
    fun isDone(ui: Int, l: Int, st: AppState = this.st) = course?.let { Memory.lessonKey(it, ui, l) in st.done } == true

    /** Numbers of the steps of a unit, in the order of the path. */
    fun steps(ui: Int): List<Int> = course?.units?.getOrNull(ui)?.let(UnitSteps::of).orEmpty()
    fun stepsDone(ui: Int): Int = steps(ui).count { isDone(ui, it) }

    /** Everything the unit has is done. */
    fun unitDone(ui: Int, st: AppState = this.st) = steps(ui).all { isDone(ui, it, st) }

    /** The six lessons are done: the next unit opens, and the mastery check of this one is planned. */
    fun lessonsDone(ui: Int, st: AppState = this.st) = (0 until LESSONS_PER_UNIT).all { isDone(ui, it, st) }

    /** A lesson waits for the lesson before it. The other steps wait for what stands before them, or for all the lessons. */
    fun available(ui: Int, l: Int): Boolean {
        if (st.unlockAll || isDone(ui, l)) return true
        if (l >= LESSONS_PER_UNIT) return lessonsDone(ui) || steps(ui).takeWhile { it != l }.all { isDone(ui, it) }
        val g = ui * LESSONS_PER_UNIT + l
        if (g == 0) return true
        return isDone((g - 1) / LESSONS_PER_UNIT, (g - 1) % LESSONS_PER_UNIT)
    }

    /**
     * The next thing on the path. Units left behind are asked only for their lessons: what they got later (a text, a test) waits there
     * and does not call anybody back. With everything unlocked it goes on from the lesson chosen last, wherever it is (#293).
     */
    fun firstOpen(): Pair<Int, Int>? {
        val c = course ?: return null
        if (st.unlockAll) {
            val path = c.units.indices.flatMap { ui -> steps(ui).map { ui to it } }
            val from = path.indexOf(lastLesson ?: lastDone(c)).coerceAtLeast(0)
            return path.drop(from).firstOrNull { (ui, l) -> !isDone(ui, l) }
                ?: path.take(from).firstOrNull { (ui, l) ->
                    l < LESSONS_PER_UNIT && !isDone(ui, l)
                }
        }
        val reached = c.units.indices.lastOrNull { ui -> (0 until LESSONS_PER_UNIT).any { isDone(ui, it) } } ?: 0
        for (ui in c.units.indices) for (l in steps(ui)) if (!isDone(ui, l) && (l < LESSONS_PER_UNIT || ui >= reached)) return ui to l
        return null
    }

    /** The lesson opened last in this level since the start of the app, also one that was left. */
    private var lastLesson: Pair<Int, Int>? = null

    /** The lesson finished last in this level: a set keeps the order in which its items came. */
    private fun lastDone(c: Course): Pair<Int, Int>? {
        val units = c.units.withIndex().associate { (ui, u) -> u.id to ui }
        return st.done.reversed().firstNotNullOfOrNull { key ->
            units[key.substringBeforeLast('#')]?.let { ui ->
                key
                    .substringAfterLast('#')
                    .toIntOrNull()
                    ?.let {
                        ui to it
                    }
            }
        }
    }

    fun dueCount(): Int = Memory.dueKeys(st, known, now()).size

    /** Known items due within the next 24 hours (for "next review tomorrow"). */
    fun dueByTomorrow(): Int = Memory.levelKeys(st, known).count { st.mem.getValue(it).due <= now() + 86_400_000L }

    /** Known words of the course counted by strength: index 0 = new … 4 = strong, see [Memory.strength]. */
    fun wordStrengths(): List<Int> {
        val all = Memory.levelKeys(st, known).filter { Memory.kindOf(it) == 'w' }.map { Memory.strength(st, it, now()) }
        return List(5) { s -> all.count { it == s } }
    }
    fun mistakeCount(): Int = Memory.mistakeKeys(st, known).size
    fun learnedCount(): Int = Memory.levelKeys(st, known).size
    fun newToday(): Int = Journal.newToday(st, store.today())
    fun overNewLimit(): Boolean = Planner.overNewLimit(newToday(), st.newPerDay)

    /**
     * Daily planner recommendation (the "Learn" button). With everything unlocked it only leads through the lessons: whoever picks them
     * freely gets no review instead of the next one. What is due waits in Practice (#293).
     */
    fun plan(): Plan {
        val next = firstOpen()
        if (st.unlockAll && next != null) return Plan.Lesson(next.first, next.second, warmUp = 0)
        return Planner.recommend(
            dueCount(),
            newToday(),
            st.newPerDay,
            next,
            examPending(),
            postponedCount(),
            waitingCheck(),
            st.days[store.today()]?.reviews ?: 0,
        )
    }

    /** Unit of [known] whose mastery check is waiting (#119): also the last units of the level before. */
    fun waitingCheck(): Int? = Mastery.waiting(st, known, now())

    /** Listening / speaking tasks put off in this level. */
    fun postponed(skill: QuietSkill): Int = course?.let { Postponed.keys(st, it, skill).size } ?: 0
    fun postponedCount(st: AppState = this.st): Int = course?.let { Postponed.count(st, it) } ?: 0

    /**
     * The exam is passed, or (without an exam) every lesson is done and nothing is put off. Never in a course
     * whose level is still being written.
     */
    fun levelFinished(st: AppState = this.st): Boolean {
        val c = course ?: return false
        if (!courseInfo.complete) return false
        return if (c.exam != null) !examPending(st) else c.units.indices.all { lessonsDone(it, st) } && postponedCount(st) == 0
    }

    /** The final exam opens only when nothing is put off; an exam passed before stays open for another try. */
    fun finalExamLocked(): Boolean = examPending() && postponedCount() > 0

    /** Mistake type that keeps coming back, if any (#115). */
    fun frequentMistake(): MistakeType? = if (course == null) null else Mistakes.frequent(st)

    fun startCatchUp() = startSession(if (postponed(QuietSkill.LISTEN) > 0) SessionKind.CATCH_UP_LISTEN else SessionKind.CATCH_UP_SPEAK)

    /** The level has a final exam and the learner has not passed it. */
    fun examPending(st: AppState = this.st): Boolean = course?.let { it.exam != null && !Exam.passed(st, Exam.key(it, null)) } == true

    fun startPlan(p: Plan = plan()) {
        when (p) {
            is Plan.Review -> startSession(SessionKind.REVIEW)
            is Plan.Lesson -> startLesson(p.unit, p.lesson, warmUp = p.warmUp > 0)
            Plan.Rest -> startSession(if (audioOn) SessionKind.LISTEN else SessionKind.GRAMMAR)
            is Plan.Check -> startUnitCheck(p.unit)
            is Plan.CatchUp -> startCatchUp()
            Plan.Exam -> startExam(null)
            Plan.LevelDone -> startSession(SessionKind.REVIEW)
        }
    }

    fun showToast(msg: UiText) {
        toast = msg
    }

    // ---------- starting lessons / sessions ----------

    /**
     * [warmUp] = a few due items from other units first. Only the planner asks for it, and says so; a chosen
     * lesson is just that lesson (#293).
     */
    fun startLesson(ui: Int, l: Int, warmUp: Boolean = false) {
        val c = course ?: return
        lastLesson = ui to l
        if (l == UnitSteps.TEST) return startTopicTest(ui)
        val f = factory()
        var steps = f.lesson(ui, l)
        val replaced = f.replaced.toList() // before the warm-up adds its own
        if (warmUp) steps = f.warmUp(ui) + steps
        lesson = LessonController(this, steps, LessonMode.Lesson(ui, l, replay = isDone(ui, l)), replaced)
        nav.start(Screen.Lesson)
    }

    /** Mastery check of a finished unit (#119); [ui] = index in [known]. */
    fun startUnitCheck(ui: Int) {
        store.update { Mastery.open(it, known.units[ui].id, now()) }
        lesson = LessonController(this, factory().unitCheck(ui), LessonMode.Check(ui))
        nav.start(Screen.Lesson)
    }

    /** Opens a section test ([section] = index) or the final exam of the level (null). */
    fun startExam(section: Int?) {
        val c = course ?: return
        if (section == null && finalExamLocked()) {
            showToast(text(Res.string.toast_exam_locked, postponedCount()))
            return
        }
        val questions = if (section == null) Exam.final(c, rnd) else Exam.section(c, section, audioOn, rnd)
        exam = ExamSession(this, section, questions)
        nav.start(Screen.Exam)
    }

    /** The test after a topic (#290). It counts as done whatever the result is: nothing waits for it. */
    private fun startTopicTest(ui: Int) {
        val c = course ?: return
        exam = ExamSession(this, null, Exam.topic(c, ui, audioOn, rnd), topic = ui)
        nav.start(Screen.Exam)
    }

    var situation: SituationSession? = null
        private set

    fun startSituation(index: Int) {
        val c = course ?: return
        situation = SituationSession(c.tasks[index], ScriptedPartner(c, c.tasks[index]))
        nav.start(Screen.RealLife)
    }

    /** The conversation reached its end; repeating it later gives less. A double tap is rewarded once. */
    fun finishSituation(s: SituationSession) {
        if (s.rewards != null) return
        val xp = if (s.situation.id in st.situations) XP_SITUATION_AGAIN else XP_SITUATION
        s.rewards = reward(xp) {
            it.copy(situations = it.situations + s.situation.id, sessions = it.sessions + 1)
        }
    }

    /** Leaves the conversation; when it brought more than points, that is shown first. */
    fun leaveSituation() {
        val s = situation
        if (s?.rewards?.special == true && !s.celebrating) s.celebrating = true else goHome()
    }

    /**
     * The end of a task: saves what it changed ([change]) together with its points and the achievements they unlock.
     * An earned freeze is told at once, the rest is shown by [Celebrate].
     */
    fun reward(xp: Int, change: (AppState) -> AppState = { it }): Rewards {
        val (r, unlocked) = store.change {
            val done = change(it)
            val points = if (xp > 0) Streak.addXp(done, store.today(), xp) else null // a task without points does not keep the streak
            val (next, new) = Achievements.check(points?.state ?: done, now())
            Changed(next, points?.result to new.map { it.id })
        }
        if (r?.freezeEarned == true) showToast(text(Res.string.toast_freeze_earned))
        sync?.request() // the lesson is over by the time the server answers
        return Rewards(xp, r?.goalHit == true, unlocked)
    }

    fun startSession(kind: SessionKind) {
        val c = course ?: return
        if (kind == SessionKind.CATCH_UP_LISTEN && !platform.tts.available) {
            voiceHelp = true
            return
        }
        // listening is the point of this session, even when it is switched off for lessons
        val f = if (kind == SessionKind.CATCH_UP_LISTEN) ExerciseFactory(known, st, audioOn = true, now = now(), rnd = rnd) else factory()
        if (kind == SessionKind.PLACEMENT) {
            val test = PlacementTest(c.units.size)
            val first = f.placementQuestion(test.currentUnit, test.step)
            lesson = LessonController(this, listOf(first), LessonMode.Placement(test))
            nav.start(Screen.Lesson)
            return
        }
        val steps = f.session(kind)
        if (steps.isEmpty()) {
            showToast(text(if (kind == SessionKind.MISTAKES) Res.string.toast_no_mistakes else Res.string.toast_no_reviews))
            return
        }
        lesson = LessonController(this, steps, LessonMode.Session(kind))
        nav.start(Screen.Lesson)
    }

    var speed by mutableStateOf<SpeedSession?>(null)
        private set

    val speedReady: Boolean get() = SpeedRound.known(st, known).size >= SpeedRound.MIN_WORDS

    fun startSpeedRound() {
        if (!speedReady) {
            showToast(text(Res.string.toast_speed_locked, SpeedRound.MIN_WORDS))
            return
        }
        speed = SpeedSession(known, SpeedRound.known(st, known), rnd)
        nav.start(Screen.Speed)
    }

    fun answerSpeedRound(s: SpeedSession, option: Int) {
        val key = s.question.word.id
        val ok = s.pick(option) ?: return
        store.update { SpeedRound.answer(it, key, ok, now(), store.today(), given = s.question.options[option]) }
        if (st.sound) platform.beep(ok)
    }

    /** The minute is over: points, the record and the result screen. Without an answer there is nothing to reward. */
    fun finishSpeedRound(s: SpeedSession) {
        if (s.answered == 0) {
            goHome()
            return
        }
        val before = st.progress.speedBest
        val rewards = reward(SpeedRound.xp(s.right)) {
            // guessing for a minute gives no points
            it
                .withProgress { copy(speedBest = maxOf(before, s.right)) }
                .withDay(store.today()) { copy(seconds = seconds + SpeedRound.SECONDS) }
                .copy(sessions = it.sessions + 1)
        }
        speed = null
        val result = LessonResult(
            text(Res.string.session_speed), text(Res.string.session_speed), rewards.xp, s.right * 100 / s.answered, SpeedRound.SECONDS,
            goalHit = rewards.goalHit, achievements = rewards.achievements, art = ScreenArt.SPEED,
            speed = SpeedResult(s.right, s.bestStreak, before, s.missed.toList()),
        )
        nav.start(Screen.Done(result))
    }

    /** The lesson, test or conversation on the screen whose answers would be lost by leaving it now. */
    private val unfinished: Any? get() = when (screen) {
        Screen.Lesson -> lesson
        Screen.Exam -> exam?.takeIf { it.started && it.score == null }
        Screen.RealLife -> situation?.takeIf { s -> !s.finished && s.lines.any { it.mine } }
        Screen.Speed -> speed?.takeIf { it.started && !it.finished }
        else -> null
    }

    /** The task the learner was asked about; compared with [unfinished], so an old question never shows up over the next task. */
    private var leaving by mutableStateOf<Any?>(null)

    /** The unfinished task the learner wants to leave: [LeaveSheet] asks whether to go on or to lose it. */
    val leaveQuestion: Any? get() = leaving?.takeIf { it === unfinished }

    val canGoBack: Boolean get() = voiceHelp || !nav.atStart

    /**
     * The system back button, Esc and the close button of a task: closes the sheet on top, asks before
     * answers are lost, otherwise goes back.
     */
    fun back() {
        when {
            voiceHelp -> voiceHelp = false
            leaveQuestion != null -> stay()
            unfinished != null -> leaving = unfinished
            screen == Screen.RealLife -> leaveSituation()
            screen.isTask -> goHome()
            else -> leavePage()
        }
    }

    /** Closes the question from [back] and goes on with the task. */
    fun stay() {
        leaving = null
    }

    /** Closes a page, like a word or the statistics; on the tabs goes to the path. */
    fun leavePage() {
        quiet()
        nav.back()
        noticeSavedStreak()
    }

    private fun quiet() {
        platform.tts.stop()
        platform.stt.cancel()
    }

    /** Ends the task on the screen and shows [tab]. */
    fun goHome(tab: Tab = this.tab) {
        quiet()
        leaving = null
        lesson = null
        exam = null
        nav.home(tab)
        noticeSavedStreak()
        if (sync?.status == SyncStatus.WAITING) sync.request() // a lesson that was left had held it up
    }

    /** Removes the progress, with an account also from the server and the other devices. */
    fun startAgain() {
        store.reset()
        sync?.startedAgain()
    }

    /**
     * Schedules or cancels the daily reminder. The UI passes the resolved notification texts. Without the permission the
     * switch goes back to off (#173).
     */
    fun applyReminder(title: String, body: String) {
        if (!st.reminder || !platform.reminders.available) {
            platform.reminders.cancel()
            return
        }
        platform.reminders.schedule(st.reminderHour, title, body) { allowed ->
            if (!allowed) {
                platform.reminders.cancel()
                store.update { it.copy(reminder = false) }
                showToast(text(Res.string.toast_reminder_not_allowed))
            }
        }
    }
}
