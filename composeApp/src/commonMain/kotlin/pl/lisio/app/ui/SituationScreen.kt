package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Assessment
import pl.lisio.app.logic.SentenceResult
import pl.lisio.app.logic.SituationPartner
import pl.lisio.app.model.Situation
import pl.lisio.app.resources.*

const val XP_SITUATION = 15
const val XP_SITUATION_AGAIN = 5

class SituationLine(val text: String, val mine: Boolean)

/** State of one real-life situation (#121): the partner's line, the learner's answer, the comparison, the next turn. */
class SituationSession(val situation: Situation, private val partner: SituationPartner) {
    val lines = mutableStateListOf<SituationLine>()
    var turn by mutableStateOf(-1)
        private set

    /** Result of the last answer; null = waiting for the learner. */
    var result by mutableStateOf<Assessment?>(null)
        private set
    var hintShown by mutableStateOf(false)

    /** What the finished conversation brought; null until then. */
    var rewards by mutableStateOf<Rewards?>(null)

    /** The learner has left the finished conversation and sees what it brought. */
    var celebrating by mutableStateOf(false)
    val finished: Boolean get() = turn >= situation.turns.size

    suspend fun start() {
        if (turn < 0) advance()
    }

    suspend fun answer(text: String) {
        if (finished || result != null || text.isBlank()) return
        lines += SituationLine(text.trim(), mine = true)
        result = partner.answer(turn, text)
    }

    /** Takes the last answer back to try again. */
    fun retry() {
        if (result == null) return
        lines.removeAt(lines.lastIndex)
        result = null
    }

    suspend fun advance() {
        if (finished || (turn >= 0 && result == null)) return
        turn++
        result = null
        hintShown = false
        lines += SituationLine(if (finished) situation.end else partner.line(turn), mine = false)
    }
}

/** Entry on the learning path, before the section test. */
@Composable
fun SituationCard(app: AppController, section: Int) {
    val s = app.course?.tasks?.getOrNull(section) ?: return
    val done = s.id in app.st.situations
    SectionCard(onClick = { app.startSituation(section) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(s.avatar, 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.situation_card, s.title), fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(
                    stringResource(if (done) Res.string.situation_card_done else Res.string.situation_card_new),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
            if (done) LisIcon(LisIcons.Check, C.Ok, 22.dp) else LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
        }
    }
}

@Composable
fun SituationScreen(app: AppController, session: SituationSession) {
    if (session.celebrating) {
        Celebrate(app, levelDone = false, session.rewards) { LaunchedEffect(Unit) { app.goHome() } }
        return
    }
    val s = session.situation
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var listening by remember { mutableStateOf(false) }
    fun say(text: String, pitch: Float = s.pitch) = app.platform.tts.speak(text, pitch = pitch)

    LaunchedEffect(Unit) { session.start() }
    LaunchedEffect(session.turn) {
        if (app.speaksAlone) session.lines.lastOrNull()?.takeIf { !it.mine }?.let { say(it.text) }
    }
    LaunchedEffect(session.lines.size, session.result, session.hintShown) {
        withFrameNanos { }
        scroll.animateScrollTo(scroll.maxValue)
    }

    val send = {
        val text = input.text
        scope.launch { session.answer(text) }
        Unit
    }
    val next = {
        input = TextFieldValue("")
        app.platform.tts.stop()
        scope.launch {
            session.advance()
            if (session.finished) app.finishSituation(session)
        }
        Unit
    }

    Column(Modifier.fillMaxSize().background(C.Ground).belowSystemBar()) {
        ScreenHeader(s.title) { app.back() }
        Column(Modifier.weight(1f).verticalScroll(scroll).pageWidth().padding(18.dp)) {
            Text(
                s.scene,
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(bottom = 14.dp),
            )
            session.lines.forEach { l -> Bubble(l, s.avatar) { say(l.text, if (l.mine) 1f else s.pitch) } }
            val turn = s.turns.getOrNull(session.turn)
            val result = session.result
            when {
                turn == null -> if (session.finished) {
                    Title(stringResource(Res.string.situation_done), Modifier.padding(top = 14.dp))
                    Text(
                        stringResource(Res.string.situation_done_text, LanguageNames.adverb(app.courseInfo.language)),
                        color = C.Muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
                result != null -> ResultCard(result, turn.model) { say(turn.model, 1f) }
                else -> {
                    Tag(stringResource(Res.string.situation_goal))
                    Text(
                        turn.goal,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        lineHeight = 25.sp,
                        color = C.Text,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                    if (session.hintShown) HintLine(turn.hint, Modifier.padding(bottom = 10.dp))
                    key(session.turn) {
                        AnswerField(
                            app,
                            input,
                            { input = it },
                            false,
                            onDone = send,
                            singleLine = false,
                            placeholder = stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.language)),
                        )
                    }
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (app.micOn) {
                            SpeakerButton(48.dp, if (listening) LisIcons.Stop else LisIcons.Mic, stringResource(Res.string.cd_speak)) {
                                if (!listening) {
                                    app.platform.tts.stop() // otherwise the microphone hears the phone
                                    listening = true
                                    app.platform.stt.listen { r ->
                                        listening = false
                                        r?.firstOrNull()?.let { input = TextFieldValue(it, TextRange(it.length)) }
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        if (!session.hintShown) {
                            Text(
                                stringResource(Res.string.situation_hint),
                                color = C.PrimaryText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Button) { session.hintShown = true }
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(C.Surface)
                .aboveSystemBar()
                .pageWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            when {
                session.finished -> Btn3D(
                    stringResource(Res.string.situation_finish, session.rewards?.xp ?: XP_SITUATION),
                    Modifier.fillMaxWidth(),
                ) { app.leaveSituation() }
                session.result == null -> Btn3D(
                    stringResource(Res.string.common_check),
                    Modifier.fillMaxWidth(),
                    enabled = input.text.isNotBlank(),
                    onClick = send,
                )
                else -> {
                    if (session.result is Assessment.Understood || session.result is Assessment.Unknown) {
                        GhostBtn(stringResource(Res.string.situation_again), Modifier.fillMaxWidth()) { session.retry() }
                        Spacer(Modifier.height(8.dp))
                    }
                    Btn3D(stringResource(Res.string.common_next), Modifier.fillMaxWidth(), color = C.Ok, shadow = C.OkDark, onClick = next)
                }
            }
        }
    }
}

@Composable
private fun Bubble(line: SituationLine, avatar: String, onClick: () -> kotlin.Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = if (line.mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!line.mine) {
            Avatar(avatar, 36.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            foreign(line.text),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 16.sp,
            color = C.Text,
            modifier = Modifier
                .widthIn(max = 270.dp)
                .clip(shape)
                .background(if (line.mine) C.PrimaryLight else C.Surface)
                .border(
                    1.dp,
                    C.Line,
                    shape,
                ).clickable(role = Role.Button, onClickLabel = stringResource(Res.string.cd_listen), onClick = onClick)
                .padding(horizontal = 13.dp, vertical = 10.dp),
        )
    }
}

/** What the partner understood, and for anything short of an accepted answer the model to compare with. */
@Composable
private fun ResultCard(result: Assessment, model: String, onListen: () -> kotlin.Unit) {
    val accepted = result is Assessment.Good || result is Assessment.Almost
    val message = when (result) {
        Assessment.Good -> Res.string.situation_good
        is Assessment.Almost -> if (result.detail == SentenceResult.Detail.ARTICLE) {
            Res.string.situation_almost_article
        } else {
            Res.string.situation_almost_typo
        }
        Assessment.Understood -> Res.string.situation_understood
        Assessment.Unknown -> Res.string.situation_unknown
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .clip(RoundedCornerShape(16.dp))
            .background(if (accepted) C.OkLight else C.GoldLight)
            .padding(14.dp),
    ) {
        Text(
            stringResource(message),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = if (accepted) C.OkDeep else C.GoldDeep,
        )
        if (result != Assessment.Good) {
            Text(
                stringResource(Res.string.situation_model),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                foreign(model),
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                color = C.Text,
                modifier = Modifier
                    .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.cd_listen), onClick = onListen)
                    .padding(vertical = 4.dp),
            )
        }
    }
}
