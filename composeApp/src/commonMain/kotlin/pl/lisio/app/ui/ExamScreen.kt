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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Achievements
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Exam
import pl.lisio.app.logic.ExamQuestion
import pl.lisio.app.logic.ExamScore
import pl.lisio.app.logic.ExamSkill
import pl.lisio.app.logic.SentenceChecker
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Skill
import pl.lisio.app.model.ExamTask
import pl.lisio.app.model.Speaker
import pl.lisio.app.platform.Tts
import pl.lisio.app.resources.*

/** A given answer with its result. */
data class ExamAnswer(val question: ExamQuestion, val given: String, val ok: Boolean)

/**
 * One attempt at a section test ([section] = index) or at the final exam ([section] = null).
 * Unlike a lesson there is no feedback, no hints and no second try until the end.
 */
class ExamSession(private val app: AppController, val section: Int?, val questions: List<ExamQuestion>) {
    var started by mutableStateOf(false)
    var idx by mutableIntStateOf(0)
        private set
    private val checker by lazy { SentenceChecker(app.course!!) }
    val answers = mutableListOf<ExamAnswer>()
    var score by mutableStateOf<ExamScore?>(null)
        private set
    var firstPass = false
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
        val st = app.st
        val course = app.course ?: return
        val result = Exam.score(answers.map { it.question to it.ok })
        val now = app.now()
        // mistakes go straight to the reviews; words the learner has not met in a lesson yet stay out of them
        answers.forEach { a ->
            val key = a.question.key?.takeIf { it in st.mem } ?: return@forEach
            val grade = if (a.ok) Grade.GOOD else Grade.AGAIN
            val typed = a.question.typed
            val skill = if (a.question.audio != null) Skill.HEAR else if (typed) Skill.WRITE else Skill.RECOGNISE
            val outcome = Memory.answer(st, key, grade, if (typed) Effort.RECALL else Effort.RECOGNITION, now, skill)
            Journal.record(st, key, "exam", grade, outcome, now, app.store.today())
        }
        firstPass = Exam.record(st, Exam.key(course, section), result)
        if (firstPass && section == null) st.levelsDone++
        app.store.addXp(result.ok)
        Achievements.check(st, now)
        app.store.save()
        if (st.sound) app.platform.beep(result.passed)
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
    return if (section == null) stringResource(Res.string.exam_final_title, c.level)
    else stringResource(Res.string.exam_section_title, c.units[c.sections[section].first].sec.orEmpty())
}

@Composable
fun ExamScreen(app: AppController, s: ExamSession) {
    val score = s.score
    var confirmClose by remember(s) { mutableStateOf(false) }
    var showLevelDone by remember(s) { mutableStateOf(true) }
    when {
        score != null && s.section == null && s.firstPass && showLevelDone -> CourseCompleteScreen(app) { showLevelDone = false }
        score != null -> ExamResult(app, s, score)
        !s.started -> ExamIntro(app, s)
        else -> Box(Modifier.fillMaxSize()) {
            ExamQuestionView(app, s) { confirmClose = true }
            if (confirmClose) ExitSheet(s.questions.size - s.idx, onStay = { confirmClose = false }, onQuit = { app.goHome() })
        }
    }
}

@Composable
private fun ExamIntro(app: AppController, s: ExamSession) {
    val final = s.section == null
    val blocked = final && !app.platform.tts.available
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().padding(24.dp)) {
        IconAction(LisIcons.Close, stringResource(Res.string.cd_close)) { app.goHome() }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Fox(110.dp, happy = true)
            Text(examTitle(app, s.section), fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Text(stringResource(if (final) Res.string.exam_final_intro else Res.string.exam_section_intro, s.questions.size, Exam.PASS_TOTAL, Exam.PASS_SKILL),
                color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
            SectionCard {
                s.questions.groupBy { it.skill }.forEach { (skill, qs) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Text(stringResource(skill.label), Modifier.weight(1f), fontWeight = FontWeight.ExtraBold)
                        Text("${qs.size}", color = C.Muted, fontWeight = FontWeight.Black)
                    }
                }
            }
            if (blocked) Text(stringResource(Res.string.exam_needs_voice), color = C.BadText, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        Btn3D(stringResource(Res.string.exam_start), Modifier.fillMaxWidth(), enabled = !blocked) { s.started = true }
    }
}

@Composable
private fun ExamQuestionView(app: AppController, s: ExamSession, onClose: () -> kotlin.Unit) {
    val q = s.questions[s.idx]
    var given by remember(s.idx) { mutableStateOf("") }
    fun submit() { if (given.isNotBlank()) { app.platform.tts.stop(); s.answer(given) } }
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(LisIcons.Close, stringResource(Res.string.cd_close), onClick = onClose)
            Spacer(Modifier.width(12.dp))
            ProgressBar(s.idx.toFloat() / s.questions.size, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text("${s.idx + 1}/${s.questions.size}", color = C.Muted, fontWeight = FontWeight.Black)
        }
        // each question starts at the top, but the text stays in place between questions about the same task
        val scroll = remember(q.task?.id ?: s.idx) { androidx.compose.foundation.ScrollState(0) }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 6.dp)) {
            Tag(stringResource(q.skill.label).uppercase())
            q.task?.let { t -> if (t.skill == Exam.LISTEN) DialoguePlayer(app, s, t) else ReadingText(t); Spacer(Modifier.height(18.dp)) }
            when {
                q.grammar != null -> {
                    Title(stringResource(grammarTitle(q.grammar.kind)))
                    BigPrompt(q.prompt)
                    if (q.grammar.pl.isNotEmpty()) Text(q.grammar.pl, Modifier.padding(bottom = 16.dp), color = C.Muted, fontWeight = FontWeight.Bold)
                }
                q.task != null || q.skill == ExamSkill.GRAMMAR -> Title(if (given.isNotEmpty()) q.prompt.replace("___", "[ $given ]") else q.prompt)
                q.typed -> { Title(stringResource(Res.string.ex_type_title, LanguageNames.adverb(app.courseInfo.id))); BigPrompt(q.prompt) }
                q.prompt.isEmpty() -> { Title(stringResource(Res.string.exam_listen_sentence)); ListenButtons(app, q.audio.orEmpty()) }
                else -> { Title(stringResource(Res.string.exam_choose_meaning)); BigPrompt(q.prompt) }
            }
            if (q.typed) OutlinedTextField(
                value = given, onValueChange = { given = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text(stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.id))) },
                textStyle = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            ) else OptionList(q.options, q.options.indexOf(given), locked = false) { given = q.options[it] }
            Spacer(Modifier.height(20.dp))
        }
        Row(Modifier.fillMaxWidth().background(C.Surface).padding(horizontal = 18.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostBtn(stringResource(Res.string.placement_dont_know), Modifier.weight(1f)) { app.platform.tts.stop(); s.answer("") }
            Btn3D(stringResource(Res.string.common_next), Modifier.weight(1.6f), enabled = given.isNotBlank()) { submit() }
        }
    }
    LaunchedEffect(s.idx) { if (q.audio != null && app.platform.tts.available) { delay(300); app.platform.tts.speak(q.audio) } }
}

@Composable
private fun BigPrompt(text: String) =
    Text(text, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 20.dp))

@Composable
private fun ReadingText(t: ExamTask) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Surface).border(1.dp, C.Line, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(t.title, color = C.Muted, fontWeight = FontWeight.Black, fontSize = 13.sp)
        t.lines.forEach { Text(it.en, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold) }
    }
}

private const val MAX_PLAYS = 3

/** Reads a dialogue line by line (at most [MAX_PLAYS] times) and shows who is speaking; the text stays hidden. */
/** Reads the lines (speaker id to text) one after another in the voices of their speakers; [onLine] gets the index of the line being read. */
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
        playLines(tts, t.lines.map { it.who to it.en }, t.who) { line = it }
        line = -1
    }
    DisposableEffect(t.id) { onDispose { tts.stop() } }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Surface).border(1.dp, C.Line, RoundedCornerShape(18.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(t.title, color = C.Muted, fontWeight = FontWeight.Black, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            t.who.forEach { w ->
                val talking = t.lines.getOrNull(line)?.who == w.id
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (talking) C.Primary else C.Line).padding(4.dp)) { Avatar(w.avatar, 60.dp) }
                    Text(w.name, fontWeight = FontWeight.Black, fontSize = 13.sp, color = if (talking) C.PrimaryText else C.Muted)
                }
            }
        }
        Btn3D(
            if (line >= 0) stringResource(Res.string.exam_playing) else stringResource(Res.string.exam_play, MAX_PLAYS - played),
            Modifier.fillMaxWidth(), color = C.Blue, shadow = C.BlueDark, enabled = line < 0 && played < MAX_PLAYS, upper = false,
        ) { s.plays[t.id] = played + 1 }
    }
}

@Composable
private fun ExamResult(app: AppController, s: ExamSession, score: ExamScore) {
    val final = s.section == null
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Fox(100.dp, happy = score.passed)
            Text(stringResource(if (score.passed) Res.string.exam_passed else Res.string.exam_failed), fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Text("${score.percent}%", fontSize = 44.sp, fontWeight = FontWeight.Black, color = if (score.passed) C.OkText else C.BadText)
            Text(
                stringResource(
                    when { score.passed && final -> Res.string.exam_final_passed_text; score.passed -> Res.string.exam_section_passed_text; else -> Res.string.exam_failed_text },
                    app.st.level,
                ),
                color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
            )
            SectionCard {
                score.skills.forEach { (skill, r) ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(stringResource(skill.label), Modifier.weight(1f), fontWeight = FontWeight.ExtraBold)
                        Text("${r.ok}/${r.total}", color = C.Muted, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(5.dp))
                    ProgressBar(r.percent / 100f, Modifier.fillMaxWidth(), color = if (r.percent >= Exam.PASS_TOTAL) C.Ok else if (r.percent >= Exam.PASS_SKILL) C.Gold else C.Bad, height = 8.dp)
                }
            }
            val wrong = s.answers.filter { !it.ok }
            if (wrong.isNotEmpty()) SectionCard {
                Text(stringResource(Res.string.exam_mistakes), fontWeight = FontWeight.Black, fontSize = 17.sp)
                wrong.forEach { a ->
                    val q = a.question
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        q.unit?.let { Text(app.course!!.units[it].title, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        Text(q.prompt.ifEmpty { q.audio.orEmpty() }, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        if (a.given.isNotBlank()) Text(stringResource(Res.string.feedback_yours, a.given), color = C.BadText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(q.answer, color = C.OkText, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!score.passed) { Btn3D(stringResource(Res.string.exam_again), Modifier.fillMaxWidth()) { app.startExam(s.section) }; Spacer(Modifier.height(10.dp)) }
        GhostBtn(stringResource(Res.string.done_back_to_path), Modifier.fillMaxWidth()) { app.goHome() }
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
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(if (rec?.passed == true) C.OkLight else C.GoldLight), contentAlignment = Alignment.Center) {
                LisIcon(if (rec?.passed == true) LisIcons.Check else LisIcons.Star, if (rec?.passed == true) C.Ok else C.GoldDark, 26.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(examTitle(app, section), fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(
                    when {
                        locked -> pluralStringResource(Res.plurals.exam_card_locked, left, left)
                        rec?.passed == true -> stringResource(Res.string.exam_card_passed, rec.best)
                        rec != null -> stringResource(Res.string.exam_card_failed, rec.best, Exam.PASS_TOTAL)
                        else -> stringResource(if (section == null) Res.string.exam_card_final else Res.string.exam_card_section)
                    },
                    color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                )
                if (section != null && left > 0) Text(pluralStringResource(Res.plurals.catch_up_left, left, left), color = C.PrimaryText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
        }
    }
}
