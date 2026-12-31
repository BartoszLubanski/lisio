package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.ai.ChatMsg
import pl.lisio.app.ai.Prompts
import pl.lisio.app.logic.Mastery
import pl.lisio.app.logic.Streak
import pl.lisio.app.resources.*

@Composable
internal fun ScreenHeader(title: String, onClose: () -> kotlin.Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(LisIcons.Close, stringResource(Res.string.cd_close), onClick = onClose)
        Spacer(Modifier.width(12.dp))
        Text(title, Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(C.Line))
}

// ============================ GRAMMAR CHEAT SHEET ============================
@Composable
fun ReaderScreen(app: AppController, ui: Int) {
    val u = app.course!!.units[ui]
    val g = u.gram
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding()) {
        ScreenHeader(g.topic) {
            app.platform.tts.stop()
            app.screen = Screen.Home
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
            Tag(stringResource(Res.string.common_unit_tag, ui + 1, u.title))
            Title(g.topic)
            g.cards.forEachIndexed { i, c ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                    Box(Modifier.size(26.dp).clip(RoundedCornerShape(13.dp)).background(C.Primary), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(pl.lisio.app.logic.stripTags(c.h), fontWeight = FontWeight.Black, fontSize = 19.sp)
                }
                RichText(c.body)
                Spacer(Modifier.height(12.dp))
                ExampleList(app, c.ex.map { it.text to it.translation })
                Spacer(Modifier.height(26.dp))
            }
            // common mistake box: red header, wrong form struck through, correct form in green
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, C.BadLight, RoundedCornerShape(16.dp))) {
                Text(
                    stringResource(Res.string.reader_mistake),
                    Modifier.fillMaxWidth().background(C.BadLight).padding(horizontal = 12.dp, vertical = 8.dp),
                    color = C.BadDeep,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    letterSpacing = 0.5.sp,
                )
                Column(Modifier.fillMaxWidth().background(C.Surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        g.mist.bad,
                        color = C.BadDeep,
                        fontWeight = FontWeight.ExtraBold,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
                    )
                    Text(g.mist.good, color = C.OkDeep, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(12.dp))
            RichText(g.mist.why)
            Spacer(Modifier.height(26.dp))
            Text(
                stringResource(Res.string.reader_fun_fact),
                fontWeight = FontWeight.Black,
                fontSize = 19.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            FunBox(g.funFact)
            if (u.cando.isNotEmpty()) {
                Spacer(Modifier.height(26.dp))
                Text(
                    stringResource(Res.string.reader_cando),
                    fontWeight = FontWeight.Black,
                    fontSize = 19.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                val confirmed = Mastery.passed(app.st, u.id)
                u.cando.forEach {
                    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        CanDoMark(confirmed)
                        Spacer(Modifier.width(8.dp))
                        Text(it, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    stringResource(if (confirmed) Res.string.check_confirmed else Res.string.check_waiting),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (!confirmed && app.unitDone(ui)) {
                    Spacer(Modifier.height(10.dp))
                    GhostBtn(stringResource(Res.string.check_start), Modifier.fillMaxWidth()) { app.startUnitCheck(ui) }
                }
            }
        }
        Column(Modifier.padding(18.dp)) {
            Btn3D(stringResource(Res.string.reader_practice), Modifier.fillMaxWidth(), color = C.Ok, shadow = C.OkDark) {
                app.startLesson(ui, 0)
            }
        }
    }
}

// ============================ AI CONVERSATION ============================
@Composable
fun ChatScreen(app: AppController, ui: Int) {
    val course = app.course!!
    var unitIdx by remember { mutableStateOf(ui) }
    val u = course.units[unitIdx]
    val messages = remember(unitIdx) { mutableStateListOf(ChatMsg("assistant", u.role?.start ?: "Hello! How are you?")) }
    var input by remember(unitIdx) { mutableStateOf("") }
    var busy by remember(unitIdx) { mutableStateOf(false) }
    var error by remember(unitIdx) { mutableStateOf<String?>(null) }
    var summary by remember(unitIdx) { mutableStateOf<String?>(null) }
    var listening by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val turns = messages.count { it.role == "user" }
    val maxTurns = 8

    LaunchedEffect(unitIdx) { if (app.audioOn) app.platform.tts.speak(messages.first().text) }
    LaunchedEffect(messages.size, summary) {
        if (messages.isNotEmpty()) {
            list.animateScrollToItem(maxOf(0, messages.size - 1 + if (summary != null) 1 else 0))
        }
    }

    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        messages += ChatMsg("user", t)
        input = ""
        busy = true
        error = null
        scope.launch {
            try {
                // the AI sees the conversation from the first user message (the API requires a user message first)
                val history = listOf(ChatMsg("user", "(start the role-play)")) + messages
                val reply = app.ai.send(Prompts.roleplay(u, app.st.level), history, 300)
                messages += ChatMsg("assistant", reply)
                val spoken = reply.lines().filterNot { it.startsWith(Prompts.FIX_MARK) }.joinToString(" ")
                if (app.audioOn) app.platform.tts.speak(spoken)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message
            }
            busy = false
        }
    }

    fun finish() {
        busy = true
        error = null
        scope.launch {
            try {
                val transcript = messages.joinToString("\n") { (if (it.role == "user") "Learner: " else "Partner: ") + it.text }
                summary = app.ai.send(Prompts.roleplaySummary(app.st.level), listOf(ChatMsg("user", transcript)), 400)
                app.store.update { Streak.addXp(it, app.store.today(), 15).state.copy(sessions = it.sessions + 1) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message
            }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().imePadding()) {
        ScreenHeader(u.role?.title ?: u.title) {
            app.platform.tts.stop()
            app.platform.stt.cancel()
            app.screen = Screen.Home
        }
        if (!app.ai.configured) {
            Column(Modifier.padding(24.dp)) {
                Fox(72.dp)
                Text(stringResource(Res.string.chat_key_title), fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text(
                    stringResource(Res.string.chat_key_text),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
                Btn3D(stringResource(Res.string.chat_go_to_profile), Modifier.fillMaxWidth()) {
                    app.tab = Tab.Profile
                    app.screen =
                        Screen.Home
                }
            }
            return@Column
        }
        // scenario picker
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${stringResource(Res.string.chat_scenario)} ", color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            IconAction(LisIcons.ChevronLeft, stringResource(Res.string.cd_previous), C.Primary, enabled = unitIdx > 0) { unitIdx-- }
            Text("${unitIdx + 1}. ${u.title}", fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            IconAction(LisIcons.ChevronRight, stringResource(Res.string.cd_next), C.Primary, enabled = unitIdx < course.units.size - 1) {
                unitIdx++
            }
        }
        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(messages) { m -> ChatBubble(app, m) }
            summary?.let { s ->
                item {
                    Text(
                        "${stringResource(Res.string.chat_summary)}\n\n$s",
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(C.FunBg)
                            .border(2.dp, C.FunBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        error?.let { Text(it, color = C.BadDeep, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp)) }
        if (busy) {
            Text(
                stringResource(Res.string.chat_thinking),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (summary == null) {
            Text(
                stringResource(Res.string.chat_counter, turns, maxTurns, LanguageNames.adverb(app.courseInfo.language)),
                color = C.Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    input,
                    { input = it },
                    Modifier.weight(1f),
                    placeholder = { Text(stringResource(Res.string.chat_placeholder, LanguageNames.adverb(app.courseInfo.language))) },
                    enabled = !busy && turns < maxTurns,
                    maxLines = 3,
                )
                if (app.micOn) {
                    Spacer(Modifier.width(8.dp))
                    SpeakerButton(52.dp, if (listening) LisIcons.Stop else LisIcons.Mic, stringResource(Res.string.cd_speak)) {
                        if (!listening) {
                            listening = true
                            app.platform.stt.listen { r ->
                                listening = false
                                r?.firstOrNull()?.let {
                                    input =
                                        it
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                SpeakerButton(52.dp, LisIcons.Send, stringResource(Res.string.cd_send)) { send(input) }
            }
            if (turns >= 3) {
                Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Btn3D(
                        stringResource(if (turns >= maxTurns) Res.string.chat_finish_and_rate else Res.string.chat_finish),
                        Modifier.fillMaxWidth(),
                        color = C.Ok,
                        shadow = C.OkDark,
                        enabled = !busy,
                    ) { finish() }
                }
            }
        } else {
            Box(Modifier.padding(12.dp)) {
                Btn3D(stringResource(Res.string.chat_done), Modifier.fillMaxWidth()) { app.screen = Screen.Home }
            }
        }
    }
}

@Composable
private fun ChatBubble(app: AppController, m: ChatMsg) {
    val mine = m.role == "user"
    val main = m.text.lines().filterNot { it.startsWith(Prompts.FIX_MARK) }.joinToString("\n").trim()
    val fix = m.text.lines().filter { it.startsWith(Prompts.FIX_MARK) }.joinToString("\n") { it.removePrefix(Prompts.FIX_MARK).trim() }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine) {
            Avatar("redhead", 34.dp)
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.widthIn(max = 280.dp)) {
            Text(
                main,
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (mine) C.PrimaryLight else C.Surface)
                    .border(2.dp, if (mine) C.Line else C.Line, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, enabled = !mine) { app.platform.tts.speak(main) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
            )
            if (fix.isNotBlank()) {
                Row(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(C.FunBg).padding(10.dp)) {
                    LisIcon(LisIcons.Pencil, C.GoldDeep, 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(fix, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// ============================ WRITE ABOUT YOURSELF ============================
@Composable
fun WriteScreen(app: AppController, ui: Int) {
    val course = app.course!!
    var unitIdx by remember { mutableStateOf(ui) }
    val u = course.units[unitIdx]
    val task = u.write
    val wkey = u.id
    var text by remember(unitIdx) { mutableStateOf(app.st.writes[wkey] ?: "") }
    var feedback by remember(unitIdx) { mutableStateOf<String?>(null) }
    var showExample by remember(unitIdx) { mutableStateOf(false) }
    var busy by remember(unitIdx) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().imePadding()) {
        ScreenHeader(stringResource(Res.string.write_title)) { app.screen = Screen.Home }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconAction(LisIcons.ChevronLeft, stringResource(Res.string.cd_previous), C.Primary, enabled = unitIdx > 0) { unitIdx-- }
                Box(Modifier.weight(1f)) { Tag(stringResource(Res.string.common_unit_tag, unitIdx + 1, u.title)) }
                IconAction(LisIcons.ChevronRight, stringResource(Res.string.cd_next), C.Primary, unitIdx < course.units.lastIndex) {
                    unitIdx++
                }
            }
            Spacer(Modifier.height(6.dp))
            Title(task?.p ?: stringResource(Res.string.write_default_prompt, u.title))
            Text(
                stringResource(Res.string.write_intro),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            OutlinedTextField(
                text,
                { text = it },
                Modifier.fillMaxWidth().heightIn(min = 140.dp),
                placeholder = { Text(stringResource(Res.string.write_placeholder)) },
            )
            Spacer(Modifier.height(12.dp))
            if (app.ai.configured) {
                Btn3D(
                    stringResource(if (busy) Res.string.write_checking else Res.string.write_check_ai),
                    Modifier.fillMaxWidth(),
                    enabled = text.isNotBlank() && !busy,
                ) {
                    busy = true
                    app.store.update { it.copy(writes = it.writes + (wkey to text)) }
                    scope.launch {
                        val result = runCatching {
                            app.ai.send(Prompts.writingFeedback(app.st.level, task?.p ?: u.title), listOf(ChatMsg("user", text)), 500)
                        }
                        feedback = result.getOrElse { it.message ?: "" }
                        if (result.isSuccess) {
                            app.store.update {
                                Streak.addXp(it, app.store.today(), 10).state.copy(sessions = it.sessions + 1)
                            }
                        }
                        busy = false
                    }
                }
            } else {
                Btn3D(stringResource(Res.string.write_compare), Modifier.fillMaxWidth(), enabled = text.isNotBlank()) {
                    app.store.update { it.copy(writes = it.writes + (wkey to text)) }
                    showExample = true
                }
                Text(
                    stringResource(Res.string.write_ai_hint),
                    color = C.Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            feedback?.let {
                Spacer(Modifier.height(16.dp))
                Text(
                    it,
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(C.FunBg)
                        .border(2.dp, C.FunBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (showExample && task != null) {
                Spacer(Modifier.height(16.dp))
                SectionCard {
                    Text(stringResource(Res.string.write_example), fontWeight = FontWeight.Black)
                    Text(
                        task.ex,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = C.OkDeep,
                        modifier = Modifier.padding(vertical = 8.dp).clickable(role = Role.Button) { app.platform.tts.speak(task.ex) },
                    )
                    Text(stringResource(Res.string.write_self_check), color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
