package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.needsSpeaking
import pl.lisio.app.logic.recognisedWords
import pl.lisio.app.logic.speechScore
import pl.lisio.app.model.Sentence
import pl.lisio.app.resources.*

/**
 * "Say it out loud": with speech recognition (if available) or self-assessment.
 * Stages: mic → listening → (retry with what was heard | nothing heard) → self → revealed.
 */
@Composable
internal fun SpeakEx(app: AppController, lesson: LessonUiState, on: LessonActions, ex: Ex.Speak, footer: FooterState) {
    var stage by remember { mutableStateOf(if (app.micOn) "mic" else "self") } // mic | listening | nothing | self | revealed
    var heard by remember { mutableStateOf<String?>(null) }
    val alive = remember { booleanArrayOf(true) } // a late recognition result must not answer the next step
    DisposableEffect(Unit) {
        onDispose {
            alive[0] = false
            app.platform.stt.cancel()
        }
    }
    footer.hidden = true
    Tag(stringResource(Res.string.tag_speak))
    if (ex.shadow) {
        Title(stringResource(Res.string.ex_shadow_title))
        ListenButtons(app, ex.s.text)
        ShadowText(app, ex.s, heard, open = stage == "revealed" || lesson.feedback != null)
    } else {
        Title(stringResource(Res.string.ex_speak_title, LanguageNames.adverb(app.courseInfo.language)))
        FoxBubble(ex.s.translation)
    }
    fun listen() {
        app.platform.tts.stop() // otherwise the microphone hears the phone
        stage = "listening"
        app.platform.stt.listen { results ->
            if (!alive[0]) return@listen
            if (results.isNullOrEmpty()) {
                stage = "nothing"
                return@listen
            }
            val best = results.maxBy { speechScore(ex.s.text, it, app.lang) }
            val again = heard != null
            heard = best
            when {
                speechScore(ex.s.text, best, app.lang) >= 0.8 -> on.submit(
                    true,
                    note = text(Res.string.feedback_heard, best),
                    speakOnOk = null,
                )
                // second failed attempt: show the model answer and record a mistake
                again -> on.submit(false, answer = ex.s.text, yours = best, soft = true)
                else -> stage = "mic"
            }
        }
    }
    when (stage) {
        "mic", "listening" -> {
            val listening = stage == "listening" && lesson.feedback == null
            Text(
                stringResource(if (listening) Res.string.ex_speak_listening else Res.string.ex_speak_press_mic),
                color = if (listening) C.PrimaryText else C.Muted,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            MicButton(listening) { listen() }
            heard?.takeIf { lesson.feedback == null }?.let {
                HintLine(stringResource(Res.string.ex_speak_heard_retry, it), Modifier.padding(bottom = 12.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (!ex.shadow) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { app.platform.tts.speak(ex.s.text) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LisIcon(LisIcons.Speaker, C.OkText, 20.dp, null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(Res.string.ex_speak_listen_model), color = C.OkText, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(Res.string.ex_speak_self_assess),
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) {
                            app.platform.stt.cancel()
                            stage = "self"
                        }.padding(8.dp),
                    color = C.Muted,
                    fontWeight = FontWeight.Black,
                )
            }
        }
        "nothing" -> SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(C.PrimaryLight), contentAlignment = Alignment.Center) {
                    LisIcon(LisIcons.Mic, C.PrimaryDeep, 24.dp, null)
                }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(Res.string.ex_speak_nothing_title), fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
            Text(
                stringResource(Res.string.ex_speak_nothing_text),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostBtn(stringResource(Res.string.ex_speak_self_assess), Modifier.weight(1f)) { stage = "self" }
                Btn3D(stringResource(Res.string.ex_speak_retry), Modifier.weight(1f)) { listen() }
            }
        }
        "self" -> {
            Text(
                stringResource(if (ex.shadow) Res.string.ex_shadow_self_text else Res.string.ex_speak_self_text),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 14.dp),
            )
            GhostBtn(
                stringResource(if (ex.shadow) Res.string.ex_shadow_compare else Res.string.ex_speak_show_answer),
                Modifier.fillMaxWidth(),
            ) {
                app.platform.tts.speak(ex.s.text)
                stage = "revealed"
            }
        }
        "revealed" -> {
            if (!ex.shadow) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.OkLight).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SayButton(app, ex.s.text)
                    Spacer(Modifier.width(12.dp))
                    Text(foreign(ex.s.text), fontSize = 18.sp, fontWeight = FontWeight.Black, color = C.Text)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn3D(stringResource(Res.string.ex_speak_wrong), Modifier.weight(1f), color = C.Bad, shadow = C.BadDark) {
                    footer.hidden = false
                    on.submit(false, answer = ex.s.text, soft = true, why = text(Res.string.feedback_say_again))
                }
                Btn3D(stringResource(Res.string.ex_speak_right), Modifier.weight(1f), color = C.Ok, shadow = C.OkDark) {
                    footer.hidden = false
                    on.submit(true)
                }
            }
        }
    }
    if (lesson.feedback == null && stage != "revealed" && !lesson.isPlacementTest) {
        SkipLink(Res.string.ex_cant_speak) {
            app.platform.stt.cancel()
            on.skipSteps { it.needsSpeaking() }
        }
    }
    if (lesson.feedback != null) footer.hidden = false
}

/**
 * Text of a sentence repeated after the speaker (#120): hidden at first, so the ear works; shown on request or after
 * the first try, with the words the recognition did not catch marked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShadowText(app: AppController, s: Sentence, heard: String?, open: Boolean) {
    var asked by remember { mutableStateOf(false) }
    if (!open && !asked && heard == null) {
        Text(
            stringResource(Res.string.ex_shadow_show_text),
            Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { asked = true }
                .padding(8.dp),
            color = C.BlueText,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        return
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val words = if (heard == null) s.text.split(" ").map { it to true } else recognisedWords(s.text, heard, app.lang)
        FlowRow(Modifier.says(foreign(s.text)), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            words.forEach { (w, ok) ->
                Text(
                    w,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    color = if (ok) C.Text else C.BadText,
                    textDecoration = if (ok) null else TextDecoration.Underline,
                )
            }
        }
        Text(
            s.translation,
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (words.any { !it.second }) {
            Text(
                stringResource(Res.string.ex_shadow_missed),
                color = C.BadText,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** Large microphone button; pulses while listening. */
@Composable
private fun MicButton(listening: Boolean, onClick: () -> kotlin.Unit) {
    val description = stringResource(Res.string.cd_mic)
    Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
        if (listening) PulseRing()
        Box(
            Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(if (listening) C.Bad else C.Primary)
                .clickable(role = Role.Button, enabled = !listening, onClickLabel = description, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { LisIcon(if (listening) LisIcons.Stop else LisIcons.Mic, Color.White, 52.dp, description) }
    }
}

@Composable
private fun PulseRing() {
    val scale by pulse(1f, 1.35f)
    Box(
        Modifier
            .size(112.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.clip(CircleShape)
            .background(C.Bad.copy(alpha = 0.18f)),
    )
}
