package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Exam
import pl.lisio.app.logic.ExamQuestion
import pl.lisio.app.logic.ExamScore
import pl.lisio.app.logic.ExamSkill
import pl.lisio.app.logic.ExerciseKind
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.SentenceChecker
import pl.lisio.app.logic.Skill
import pl.lisio.app.logic.UnitSteps
import pl.lisio.app.logic.isSpeakableQuestion
import pl.lisio.app.model.ExamTask
import pl.lisio.app.model.Speaker
import pl.lisio.app.platform.Tts
import pl.lisio.app.resources.*

/** A given answer with its result. */
data class ExamAnswer(val question: ExamQuestion, val given: String, val ok: Boolean)

/**
 * One attempt at a section test ([section] = index), at the test of one topic ([topic] = index of the unit) or at the final exam (both
 * null). Unlike a lesson there is no feedback, no hints and no second try until the end.
 */
class ExamSession(private val app: AppController, val section: Int?, val questions: List<ExamQuestion>, val topic: Int? = null) {
    val final: Boolean get() = section == null && topic == null

    var started by mutableStateOf(false)
    var idx by mutableIntStateOf(0)
        private set
    private val checker by lazy { SentenceChecker(app.known) }
    val answers = mutableListOf<ExamAnswer>()
    var score by mutableStateOf<ExamScore?>(null)
        private set
    var firstPass = false
        private set
    var rewards: Rewards? = null
        private set

    /** How many times each listening task was played. */
    val plays = mutableStateMapOf<String, Int>()

    fun answer(given: String) {
        if (score != null) return
        val q = questions[idx]
        answers += ExamAnswer(q, given, Exam.isCorrect(q, given, app.lang, checker))
        if (idx + 1 < questions.size) idx++ else finish()
    }

    private fun finish() {
        val course = app.course ?: return
        val result = Exam.score(answers.map { it.question to it.ok }, topic = topic != null)
        val now = app.now()
        rewards = app.reward(result.ok) { before ->
            // mistakes go straight to the reviews; words the learner has not met in a lesson yet stay out of them
            val learned = answers.fold(before) { st, a ->
                val key = a.question.key?.takeIf { it in st.mem } ?: return@fold st
                val grade = if (a.ok) Grade.GOOD else Grade.AGAIN
                val typed = a.question.typed
                val skill = if (a.question.byEar) {
                    Skill.HEAR
                } else if (typed) {
                    Skill.WRITE
                } else {
                    Skill.RECOGNISE
                }
                val (next, outcome) = Memory.answer(st, key, grade, if (typed) Effort.RECALL else Effort.RECOGNITION, now, skill)
                Journal.record(next, key, ExerciseKind.EXAM, grade, outcome, now, app.store.today())
            }
            val (next, first) = Exam.record(learned, if (topic != null) course.units[topic].id else Exam.key(course, section), result)
            firstPass = first
            when {
                topic != null -> next.copy(done = next.done + Memory.lessonKey(course, topic, UnitSteps.TEST))
                first && final -> next.copy(levelsDone = next.levelsDone + 1)
                else -> next
            }
        }
        if (app.st.sound) app.platform.beep(result.passed)
        score = result
    }
}

private val ExamSkill.label: StringResource get() = when (this) {
    ExamSkill.VOCABULARY -> Res.string.exam_skill_vocabulary
    ExamSkill.GRAMMAR -> Res.string.exam_skill_grammar
    ExamSkill.LISTENING -> Res.string.exam_skill_listening
    ExamSkill.READING -> Res.string.exam_skill_reading
}

/** "A1.2 · Mój świat" for a section, the exam name for the final exam. */
@Composable
fun examTitle(app: AppController, section: Int?): String {
    val c = app.course ?: return ""
    return if (section == null) {
        stringResource(Res.string.exam_final_title, c.level)
    } else {
        stringResource(Res.string.exam_section_title, c.units[c.sections[section].first].sec.orEmpty())
    }
}

@Composable
fun ExamScreen(app: AppController, s: ExamSession) {
    val title = if (s.topic != null) {
        stringResource(Res.string.topic_test_title, app.course?.units?.get(s.topic)?.title.orEmpty())
    } else {
        examTitle(app, s.section)
    }
    val score = s.score
    when {
        score != null -> key(s) {
            Celebrate(app, levelDone = s.final && s.firstPass, s.rewards) { ExamResult(app, s, score) }
        }
        !s.started -> ExamIntro(app, s, title)
        else -> ExamQuestionView(app, s) { app.back() }
    }
}

@Composable
private fun ExamIntro(app: AppController, s: ExamSession, title: String) {
    val final = s.final
    val blocked = final && !app.platform.tts.available
    PicturePage(
        ScreenArt.EXAM,
        onClose = { app.goHome() },
        buttons = { Btn3D(stringResource(Res.string.exam_start), Modifier.fillMaxWidth(), enabled = !blocked) { s.started = true } },
    ) {
        PageHeading(
            title,
            if (s.topic != null) {
                stringResource(Res.string.topic_test_intro, s.questions.size, Exam.PASS_TOPIC)
            } else {
                stringResource(
                    if (final) Res.string.exam_final_intro else Res.string.exam_section_intro,
                    s.questions.size,
                    Exam.PASS_TOTAL,
                    Exam.PASS_SKILL,
                )
            },
        )
        SectionCard {
            s.questions.groupBy { it.skill }.forEach { (skill, qs) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Text(stringResource(skill.label), Modifier.weight(1f), fontWeight = FontWeight.ExtraBold)
                    Text("${qs.size}", color = C.Muted, fontWeight = FontWeight.Black)
                }
            }
        }
        if (blocked) {
            Text(stringResource(Res.string.exam_needs_voice), color = C.BadText, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            GhostBtn(stringResource(Res.string.voice_add), Modifier.fillMaxWidth()) { app.voiceHelp = true }
        }
    }
}

@Composable
private fun ExamQuestionView(app: AppController, s: ExamSession, onClose: () -> kotlin.Unit) {
    val q = s.questions[s.idx]
    var given by remember(s.idx) { mutableStateOf("") }
    fun submit() {
        if (given.isNotBlank()) {
            app.platform.tts.stop()
            s.answer(given)
        }
    }
    Column(Modifier.fillMaxSize().background(C.Ground).belowSystemBar()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(LisIcons.Close, stringResource(Res.string.cd_close), onClick = onClose)
            Spacer(Modifier.width(12.dp))
            ProgressBar(s.idx.toFloat() / s.questions.size, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text("${s.idx + 1}/${s.questions.size}", color = C.Muted, fontWeight = FontWeight.Black)
        }
        // each question starts at the top, but the text stays in place between questions about the same task
        val scroll = remember(q.task?.id ?: s.idx) { androidx.compose.foundation.ScrollState(0) }
        Column(Modifier.weight(1f).verticalScroll(scroll).pageWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
            Tag(stringResource(q.skill.label))
            Spacer(Modifier.height(4.dp))
            q.task?.let { t ->
                if (t.skill == Exam.LISTEN) DialoguePlayer(app, s, t) else ReadingText(t)
                Spacer(Modifier.height(18.dp))
            }
            when {
                q.grammar != null -> {
                    Title(
                        stringResource(if (q.skill == ExamSkill.VOCABULARY) Res.string.exam_missing_word else grammarTitle(q.grammar.kind)),
                    )
                    BigPrompt(q.prompt, isSpeakableQuestion(q.prompt, app.lang))
                    if (q.grammar.translation.isNotEmpty()) {
                        Text(q.grammar.translation, Modifier.padding(bottom = 16.dp), color = C.Muted, fontWeight = FontWeight.Bold)
                    }
                }
                q.task != null || q.skill == ExamSkill.GRAMMAR -> Title(
                    if (given.isNotEmpty()) q.prompt.replace("___", "[ $given ]") else q.prompt,
                    spoken = if ("___" in q.prompt) {
                        spokenGap(
                            if (given.isNotEmpty()) q.prompt.replace("___", given) else q.prompt,
                            isSpeakableQuestion(q.prompt, app.lang),
                        )
                    } else {
                        null
                    },
                )
                q.typed -> {
                    Title(stringResource(Res.string.ex_type_title, LanguageNames.adverb(app.courseInfo.language)))
                    BigPrompt(q.prompt)
                }
                q.prompt.isEmpty() -> {
                    Title(stringResource(Res.string.exam_listen_sentence))
                    ListenButtons(app, q.audio.orEmpty())
                }
                else -> {
                    Title(stringResource(Res.string.exam_choose_meaning))
                    BigPrompt(q.prompt, foreign = true)
                }
            }
            if (q.typed) {
                OutlinedTextField(
                    value = given, onValueChange = { given = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(Res.string.a11y_answer)) }, placeholder = {
                        Text(stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.language)))
                    },
                    textStyle = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold), shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = C.Primary,
                        unfocusedBorderColor = C.Muted,
                        focusedLabelColor = C.PrimaryText,
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
            } else {
                OptionList(q.options, q.options.indexOf(given), locked = false, foreign = "___" in q.prompt) { given = q.options[it] }
            }
            Spacer(Modifier.height(20.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(C.Surface)
                .aboveSystemBar()
                .pageWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GhostBtn(stringResource(Res.string.placement_dont_know), Modifier.weight(1f)) {
                app.platform.tts.stop()
                s.answer("")
            }
            Btn3D(stringResource(Res.string.common_next), Modifier.weight(1.6f), enabled = given.isNotBlank()) { submit() }
        }
    }
    LaunchedEffect(s.idx) {
        // reading aloud can be switched off, a question that can only be heard still plays
        if (q.audio != null && !app.platform.screenReader && (app.audioOn || (q.byEar && app.platform.tts.available))) {
            delay(300)
            app.platform.tts.speak(q.audio)
        }
    }
}

@Composable
private fun BigPrompt(text: String, foreign: Boolean = false) = Text(
    if (foreign) foreign(text) else AnnotatedString(text),
    Modifier.padding(bottom = 20.dp).then(if ("__" in text) Modifier.says(spokenGap(text, foreign)) else Modifier),
    autoSize = WholeWords(26.sp),
    fontSize = 26.sp,
    lineHeight = 32.sp,
    fontWeight = FontWeight.Black,
)

@Composable
private fun ReadingText(t: ExamTask) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(C.Surface)
            .border(1.dp, C.Line, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(t.title, color = C.Muted, fontWeight = FontWeight.Black, fontSize = 13.sp)
        t.lines.forEach { Text(foreign(it.text), fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold) }
    }
}

private const val MAX_PLAYS = 3

/** Reads a dialogue line by line (at most [MAX_PLAYS] times) and shows who is speaking; the text stays hidden. */

/**
 * Reads the lines (speaker id to text) one after another in the voices of their speakers; [onLine] gets the index of the line being read.
 */
internal suspend fun playLines(tts: Tts, lines: List<Pair<String, String>>, who: List<Speaker>, onLine: (Int) -> kotlin.Unit = {}) {
    lines.forEachIndexed { i, (speaker, text) ->
        onLine(i)
        tts.speak(text, pitch = who.firstOrNull { it.id == speaker }?.pitch ?: 1f)
        delay(500) // the engine needs a moment before it reports that it speaks
        while (tts.speaking) delay(100)
        delay(350)
    }
}

@Composable
private fun DialoguePlayer(app: AppController, s: ExamSession, t: ExamTask) {
    val tts = app.platform.tts
    val played = s.plays[t.id] ?: 0
    var line by remember(t.id) { mutableIntStateOf(-1) }
    LaunchedEffect(t.id, played) {
        if (played == 0) return@LaunchedEffect
        playLines(tts, t.lines.map { it.who to it.text }, t.who) { line = it }
        line = -1
    }
    DisposableEffect(t.id) { onDispose { tts.stop() } }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(C.Surface)
            .border(1.dp, C.Line, RoundedCornerShape(18.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(t.title, color = C.Muted, fontWeight = FontWeight.Black, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            t.who.forEach { w ->
                val talking = t.lines.getOrNull(line)?.who == w.id
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (talking) C.Primary else C.Line).padding(4.dp)) {
                        Avatar(w.avatar, 60.dp)
                    }
                    Text(w.name, fontWeight = FontWeight.Black, fontSize = 13.sp, color = if (talking) C.PrimaryText else C.Muted)
                }
            }
        }
        Btn3D(
            if (line >= 0) stringResource(Res.string.exam_playing) else stringResource(Res.string.exam_play, MAX_PLAYS - played),
            Modifier.fillMaxWidth(),
            color = C.Ok,
            shadow = C.OkDark,
            enabled = line < 0 && played < MAX_PLAYS,
        ) { s.plays[t.id] = played + 1 }
    }
}

@Composable
private fun ExamResult(app: AppController, s: ExamSession, score: ExamScore) {
    val final = s.final
    val topic = s.topic
    PicturePage(
        if (score.passed) ScreenArt.PASSED else ScreenArt.EXAM,
        buttons = {
            if (!score.passed) {
                Btn3D(stringResource(Res.string.exam_again), Modifier.fillMaxWidth()) {
                    if (topic != null) {
                        app.startLesson(topic, UnitSteps.TEST)
                    } else {
                        app.startExam(s.section)
                    }
                }
            }
            GhostBtn(stringResource(Res.string.done_back_to_path), Modifier.fillMaxWidth()) { app.goHome() }
        },
    ) {
        Text(
            "${score.percent}%",
            fontSize = 48.sp,
            lineHeight = 52.sp,
            fontWeight = FontWeight.Black,
            color = if (score.passed) C.OkText else C.BadText,
        )
        PageHeading(
            stringResource(if (score.passed) Res.string.exam_passed else Res.string.exam_failed),
            stringResource(
                when {
                    topic != null -> if (score.passed) Res.string.topic_test_passed_text else Res.string.topic_test_failed_text
                    score.passed && final -> Res.string.exam_final_passed_text
                    score.passed -> Res.string.exam_section_passed_text
                    else -> Res.string.exam_failed_text
                },
                app.st.level,
            ),
        )
        SectionCard {
            score.skills.forEach { (skill, r) ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Text(stringResource(skill.label), Modifier.weight(1f), fontWeight = FontWeight.ExtraBold)
                    Text("${r.ok}/${r.total}", color = C.Muted, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(5.dp))
                ProgressBar(
                    r.percent / 100f,
                    Modifier.fillMaxWidth(),
                    color = if (r.percent >= Exam.PASS_TOTAL) {
                        C.Ok
                    } else if (r.percent >= Exam.PASS_SKILL) {
                        C.Gold
                    } else {
                        C.Bad
                    },
                    height = 8.dp,
                )
            }
        }
        val wrong = s.answers.filter { !it.ok }
        if (wrong.isNotEmpty()) {
            SectionCard {
                Text(stringResource(Res.string.exam_mistakes), fontWeight = FontWeight.Black, fontSize = 17.sp)
                wrong.forEach { a ->
                    val q = a.question
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        q.unit?.let { Text(app.course!!.units[it].title, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                        Text(q.prompt.ifEmpty { q.audio.orEmpty() }, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        if (a.given.isNotBlank()) {
                            Text(
                                stringResource(Res.string.feedback_yours, a.given),
                                color = C.BadText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                        Text(q.answer, color = C.OkText, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

/** Entry to a section test or to the final exam on the learning path. */
@Composable
fun ExamCard(app: AppController, section: Int?) {
    val c = app.course ?: return
    val rec = app.st.progress.exams[Exam.key(c, section)]
    val left = app.postponedCount()
    val locked = section == null && app.finalExamLocked()
    SectionCard(onClick = { if (locked) app.startCatchUp() else app.startExam(section) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(if (rec?.passed == true) C.OkLight else C.GoldLight),
                contentAlignment = Alignment.Center,
            ) {
                LisIcon(if (rec?.passed == true) LisIcons.Check else LisIcons.Star, if (rec?.passed == true) C.Ok else C.GoldDark, 26.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(examTitle(app, section), fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(
                    when {
                        locked -> counted(Res.array.exam_card_locked, left, left)
                        rec?.passed == true -> stringResource(Res.string.exam_card_passed, rec.best)
                        rec != null -> stringResource(Res.string.exam_card_failed, rec.best, Exam.PASS_TOTAL)
                        else -> stringResource(if (section == null) Res.string.exam_card_final else Res.string.exam_card_section)
                    },
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                if (section != null && left > 0) {
                    Text(
                        counted(Res.array.catch_up_left, left, left),
                        color = C.PrimaryText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                }
            }
            LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
        }
    }
}
