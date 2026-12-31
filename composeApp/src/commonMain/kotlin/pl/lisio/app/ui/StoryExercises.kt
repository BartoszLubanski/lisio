package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.resources.*

/** The first [n] lines of the story; lines after [shown] can only be heard. */
@Composable
private fun ChatBubbles(app: AppController, ui: Int, n: Int, dim: Boolean, shown: Int = n) {
    val story = app.known.units[ui].story
    val ids = story.who.map { it.id }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        story.lines.take(n).forEachIndexed { i, ln ->
            val sp = story.who.firstOrNull { it.id == ln.who } ?: story.who.first()
            val right = ids.indexOf(ln.who) % 2 == 1
            var tr by remember(i) { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = if (right) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.Bottom,
            ) {
                if (!right) {
                    Avatar(sp.avatar, 38.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Column(
                    Modifier
                        .widthIn(max = 270.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (right) C.PrimaryLight else C.Surface)
                        .border(1.dp, C.Line, RoundedCornerShape(16.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(if (i < shown) Res.string.a11y_story_line else Res.string.cd_listen),
                        ) {
                            if (i < shown) tr = !tr
                            app.platform.tts.speak(ln.text, pitch = sp.pitch)
                        }.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(sp.name, fontSize = 11.sp, color = C.Muted, fontWeight = FontWeight.Black)
                    if (i < shown) {
                        Text(foreign(ln.text), fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = if (dim) C.Muted else C.Text)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LisIcon(LisIcons.Speaker, C.OkText, 20.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(Res.string.ex_story_hidden),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = C.Muted,
                            )
                        }
                    }
                    if (tr && i < shown) Text(ln.translation, fontSize = 13.5.sp, color = C.Muted, fontWeight = FontWeight.Bold)
                }
                if (right) {
                    Spacer(Modifier.width(8.dp))
                    Avatar(sp.avatar, 38.dp)
                }
            }
        }
    }
}

@Composable
internal fun StoryLineEx(app: AppController, lesson: LessonUiState, on: LessonActions, ex: Ex.SLine, footer: FooterState) {
    val story = app.known.units[ex.ui].story
    footer.cardLabel = Res.string.common_next
    Tag(stringResource(Res.string.tag_story, story.title), C.OkText, Modifier.taskStart().asHeading())
    Spacer(Modifier.height(10.dp))
    val shown = if (lesson.storyText) ex.n else ex.shown
    ChatBubbles(app, ex.ui, ex.n, dim = false, shown = shown)
    Text(
        stringResource(if (shown < ex.n) Res.string.ex_story_listen_hint else Res.string.ex_story_tap_hint),
        color = C.Muted,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
    )
    if (shown < ex.n) SkipLink(Res.string.ex_story_show_text) { on.showStoryText() }
    LaunchedEffect(ex) {
        delay(250)
        val ln = story.lines[ex.n - 1]
        val pitch = story.who.firstOrNull { it.id == ln.who }?.pitch ?: 1f
        if (app.speaksAlone) app.platform.tts.speak(ln.text, pitch = pitch)
    }
}

@Composable
internal fun StoryQuestionEx(
    app: AppController,
    lesson: LessonUiState,
    on: LessonActions,
    ex: Ex.Sq,
    footer: FooterState,
    locked: Boolean,
) {
    var sel by remember { mutableStateOf(-1) }
    Tag(stringResource(Res.string.tag_story_question), C.OkText, Modifier.taskStart())
    Spacer(Modifier.height(10.dp))
    val shown = if (lesson.storyText || (locked && ex.reveal)) ex.n else ex.shown
    ChatBubbles(app, ex.ui, ex.n, dim = true, shown = shown)
    if (ex.byEar && !lesson.storyText) {
        val story = app.known.units[ex.ui].story
        // on its own (catching up) the question has not been preceded by the lines, so they play at once
        var plays by remember(ex) { mutableStateOf(if (lesson.mode is LessonMode.Session) 1 else 0) }
        LaunchedEffect(ex, plays) {
            if (plays > 0) {
                playLines(app.platform.tts, story.lines.subList(ex.shown, ex.n).map { it.who to it.text }, story.who)
            }
        }
        Spacer(Modifier.height(12.dp))
        GhostBtn(stringResource(Res.string.ex_story_play), Modifier.fillMaxWidth()) { plays++ }
        if (lesson.mode is LessonMode.Session) {
            CantListen(lesson, on, locked)
        } else if (!locked) {
            SkipLink(Res.string.ex_story_show_text) {
                on
                    .showStoryText()
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    Title(ex.q, start = false) // the story comes before the question
    OptionList(ex.opts, sel, locked, app.showKeyHints, ex.opts.indexOf(ex.ans)) { sel = it }
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in ex.opts.indices) sel = i }
    footer.onCheck = { on.submit(ex.opts[sel] == ex.ans, answer = ex.ans, soft = true) }
}
