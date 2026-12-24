package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Streak
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.*

@Composable
fun HomeScreen(app: AppController) {
    app.store.version // subscribe to state changes
    var levels by remember { mutableStateOf(false) }
    val path = rememberLazyListState()
    if (LocalWide.current) WideHome(app, path) { levels = true }
    else Column(Modifier.fillMaxSize().background(C.Ground)) {
        TabWithTopBar(app, path, Modifier.weight(1f)) { levels = true }
        Column(
            Modifier.fillMaxWidth().background(C.Surface).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
            if (app.tab == Tab.Learn) NextStepBar(app)
            BottomBar(app)
        }
    }
    app.topic?.let { (unit, lesson) -> TopicSheet(app, unit, lesson) { app.topic = null } }
    if (levels) LevelSheet(app) { levels = false }
}

/** Wide windows (#87): navigation rail, the tab content in the middle and, on the Learn tab, a side panel. */
@Composable
private fun WideHome(app: AppController, path: LazyListState, onLevels: () -> kotlin.Unit) {
    Row(Modifier.fillMaxSize().background(C.Ground).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
        NavRail(app)
        TabWithTopBar(app, path, Modifier.weight(1f).fillMaxHeight(), onLevels)
        if (app.tab == Tab.Learn) LearnSidePanel(app)
    }
}

/** The open tab below the top bar. The path goes under the bar: at its top the bar is see-through and the landscape reaches the edge of the screen. */
@Composable
private fun TabWithTopBar(app: AppController, path: LazyListState, modifier: Modifier, onLevels: () -> kotlin.Unit) {
    val status = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    val learn = app.tab == Tab.Learn && app.course != null
    Box(modifier.fillMaxWidth()) {
        when (app.tab) {
            Tab.Learn -> PathTab(app, path, topInset = status + TOP_BAR)
            Tab.Train -> ScrollTab(status) { TrainTab(app) }
            Tab.Grammar -> ScrollTab(status) { GrammarTab(app) }
            Tab.Words -> ScrollTab(status) { WordsTab(app) }
            Tab.Profile -> ScrollTab(status) { ProfileTab(app) }
        }
        val atTop by remember { derivedStateOf { path.firstVisibleItemIndex == 0 && path.firstVisibleItemScrollOffset < 40 } }
        val cover by animateFloatAsState(if (learn && atTop) 0f else 1f)
        Box(Modifier.fillMaxWidth().background(C.Ground.copy(alpha = cover)).padding(top = status)) { TopBar(app, onLevels) }
    }
}

private val TOP_BAR = 60.dp

@Composable
private fun ScrollTab(status: Dp, content: @Composable ColumnScope.() -> kotlin.Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = status + TOP_BAR), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp), content = content)
    }
}

/** Course and level (opens the choice), streak and points. */
@Composable
private fun TopBar(app: AppController, onLevels: () -> kotlin.Unit) {
    val st = app.st
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val name = if (maxWidth < 350.dp) app.courseInfo.id.uppercase() else LanguageNames.name(app.courseInfo.id)
        val change = stringResource(Res.string.cd_change_level)
        Row(Modifier.fillMaxWidth().height(TOP_BAR).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                Chip(Modifier.clickable(onClickLabel = change, role = Role.Button, onClick = onLevels)) {
                    Text("$name ${st.level}", Modifier.weight(1f, fill = false), fontWeight = FontWeight.ExtraBold, fontSize = fixedSp(15f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LisIcon(LisIcons.ChevronDown, C.Muted, 18.dp)
                }
            }
            Chip { LisIcon(LisIcons.Flame, C.PrimaryText, 18.dp, stringResource(Res.string.cd_streak)); Text("${st.streak}", fontWeight = FontWeight.Black, fontSize = fixedSp(15f), maxLines = 1) }
            Chip { LisIcon(LisIcons.Gem, C.BlueText, 18.dp, stringResource(Res.string.cd_xp)); Text("${st.xp}", fontWeight = FontWeight.Black, fontSize = fixedSp(15f), maxLines = 1) }
        }
    }
}

@Composable
private fun BottomBar(app: AppController) {
    val due = app.dueCount()
    BoxWithConstraints(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 2.dp)) {
    val label = if (maxWidth < 350.dp) fixedSp(11f, max = 1.03f) else fixedSp(12f)
    Row {
        Tab.entries.forEach { t ->
            val on = app.tab == t
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Tab) { app.tab = t }.semantics { selected = on }.padding(top = 6.dp, bottom = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box {
                    Box(Modifier.clip(CircleShape).background(if (on) C.PrimaryLight else Color.Transparent).padding(horizontal = 14.dp, vertical = 3.dp)) {
                        LisIcon(t.icon, if (on) C.PrimaryText else C.Muted, 22.dp)
                    }
                    if (t == Tab.Train && due > 0) Box(Modifier.align(Alignment.TopCenter).offset(x = 19.dp, y = (-4).dp)) { Pill(if (due > 99) "99+" else "$due", C.Bad, small = true) }
                }
                Text(stringResource(t.label), fontSize = label, lineHeight = fixedSp(16f), fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false, color = if (on) C.PrimaryText else C.Muted)
            }
        }
    }
    }
}

/** Next step with the daily goal, and reviews that are due; for the side panel of wide windows. */
@Composable
internal fun PlanCards(app: AppController) {
    val course = app.course ?: return
    val due = app.dueCount()
    val plan = app.plan()
    val step = nextStep(app, course, plan)
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.next_step_label), color = C.PrimaryText, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                Text(step.title, fontWeight = FontWeight.Black, fontSize = 20.sp, lineHeight = 24.sp)
                Text(step.sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.width(12.dp))
            GoalRing(app.st.dayXp, app.st.goal, 58.dp)
        }
        Btn3D(step.button, Modifier.fillMaxWidth().padding(top = 14.dp)) { app.startPlan(plan) }
    }
    if (due in 1 until Planner.REVIEW_FIRST) SectionCard(onClick = { app.startSession(SessionKind.REVIEW) }) {
        Text(pluralStringResource(Res.plurals.plan_daily_review, due, due), fontWeight = FontWeight.Black, fontSize = 15.sp)
    }
}

/** White rounded chip of the top bar. */
@Composable
private fun Chip(modifier: Modifier = Modifier, content: @Composable RowScope.() -> kotlin.Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.height(44.dp).clip(shape).background(C.Surface).border(1.dp, C.Line, shape).then(modifier).padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp), content = content,
    )
}

@Composable
fun SectionDivider(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(2.dp).background(C.Line))
        Text(text, Modifier.padding(horizontal = 10.dp), color = C.Muted, fontWeight = FontWeight.Black, fontSize = 14.sp)
        Box(Modifier.weight(1f).height(2.dp).background(C.Line))
    }
}

@Composable
internal fun SoonBox(icon: ImageVector, title: String, text: String, extra: @Composable () -> kotlin.Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(24.dp)).background(C.Surface).border(1.dp, C.Line, RoundedCornerShape(24.dp)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LisIcon(icon, C.Muted, 48.dp)
        Text(title, fontWeight = FontWeight.Black, fontSize = 20.sp, textAlign = TextAlign.Center)
        Text(text, color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        extra()
    }
}

// ============================ PRACTICE ============================
@Composable
private fun TrainTab(app: AppController) {
    val course = app.course
    if (course == null) { Text(stringResource(Res.string.common_level_wip), color = C.Muted); return }
    val st = app.st
    val now = app.now()
    val wordKeys = Memory.levelKeys(st, course).filter { Memory.kindOf(it) == 'w' }
    val cnt = IntArray(5)
    wordKeys.forEach { cnt[Memory.strength(st, it, now)]++ }
    val tot = maxOf(1, wordKeys.size)
    Title(stringResource(Res.string.train_title))
    SectionCard {
        Row { Text(stringResource(Res.string.train_memory), fontWeight = FontWeight.Black); Spacer(Modifier.weight(1f)); Text(pluralStringResource(Res.plurals.train_known, wordKeys.size, wordKeys.size), color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
        Spacer(Modifier.height(10.dp))
        val colors = mapOf(4 to C.Ok, 3 to C.Teal, 2 to C.Orange, 1 to C.Bad)
        Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(99.dp)).background(C.Line)) {
            listOf(4, 3, 2, 1).forEach { s -> if (cnt[s] > 0) Box(Modifier.weight(cnt[s].toFloat() / tot).fillMaxHeight().background(colors.getValue(s))) }
            val rest = tot - (1..4).sumOf { cnt[it] }
            if (rest > 0 || wordKeys.isEmpty()) Box(Modifier.weight(maxOf(rest, 1).toFloat() / tot).fillMaxHeight())
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(Res.string.train_strength_legend, cnt[4], cnt[3], cnt[2], cnt[1]), fontSize = 12.5.sp, color = C.Muted, fontWeight = FontWeight.ExtraBold)
    }
    val due = app.dueCount()
    val mis = app.mistakeCount()
    when {
        due > 0 -> ReviewCard(stringResource(Res.string.session_review), stringResource(Res.string.train_review_due, due), due) { app.startSession(SessionKind.REVIEW) }
        wordKeys.isEmpty() -> {
            EmptyState(stringResource(Res.string.empty_review_new_title), stringResource(Res.string.empty_review_new_text),
                stringResource(Res.string.empty_start_first)) { app.startPlan(app.plan()) }
            Spacer(Modifier.height(12.dp))
        }
        else -> {
            val tomorrow = app.dueByTomorrow()
            EmptyState(stringResource(Res.string.empty_review_title),
                if (tomorrow > 0) pluralStringResource(Res.plurals.empty_review_tomorrow, tomorrow, tomorrow) else stringResource(Res.string.empty_review_text))
            Spacer(Modifier.height(12.dp))
        }
    }
    CatchUpCard(app)
    FrequentMistakeCard(app)
    val tiles = buildList {
        add(PracticeTile(LisIcons.Close, C.Bad, C.BadLight, stringResource(Res.string.train_mistakes_title), if (mis > 0) stringResource(Res.string.train_mistakes_count, mis) else stringResource(Res.string.train_mistakes_none)) { app.startSession(SessionKind.MISTAKES) })
        if (app.audioOn) add(PracticeTile(LisIcons.Headphones, C.Blue, C.BlueLight, stringResource(Res.string.session_listen), stringResource(Res.string.train_listen_sub)) { app.startSession(SessionKind.LISTEN) })
        if (st.speak) add(PracticeTile(LisIcons.Mic, C.Ok, C.OkLight, stringResource(Res.string.session_speak), stringResource(if (app.micOn) Res.string.train_speak_mic else Res.string.train_speak_self)) { app.startSession(SessionKind.SPEAK) })
        add(PracticeTile(LisIcons.Shuffle, C.GoldDark, C.GoldLight, stringResource(Res.string.session_grammar), stringResource(Res.string.train_grammar_sub)) { app.startSession(SessionKind.GRAMMAR) })
    }
    tiles.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { t -> PracticeTileView(t, Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    // pronunciation pairs are optional per course (ADR-0012); examples come from the course content
    val pairExamples = course.pairs.flatMap { it.pairs }.take(2).joinToString(", ") { "${it.a}/${it.b}" }
    if (app.audioOn && pairExamples.isNotEmpty()) TrainCard(LisIcons.Eye, Color(0xFF6A4FD8), stringResource(Res.string.session_pairs), stringResource(Res.string.train_pairs_sub, pairExamples), 0) { app.startSession(SessionKind.PAIRS) }
    if (app.aiEnabled) {
        Spacer(Modifier.height(8.dp))
        Text(stringResource(Res.string.train_ai_header), fontWeight = FontWeight.Black, fontSize = 13.sp, color = C.Muted, modifier = Modifier.padding(bottom = 8.dp))
        val fo = app.firstOpen()?.first ?: 0
        TrainCard(LisIcons.Chat, C.Primary, stringResource(Res.string.train_chat_title), stringResource(Res.string.train_chat_sub, course.units[fo].role?.pl ?: course.units[fo].title), 0) { app.screen = Screen.Chat(fo) }
        TrainCard(LisIcons.Pencil, C.Primary, stringResource(Res.string.train_write_title), course.units[fo].write?.p ?: stringResource(Res.string.train_write_default), 0) { app.screen = Screen.Write(fo) }
        if (!app.ai.configured) Text(stringResource(Res.string.train_ai_key_needed), color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(12.dp))
    WhyItWorks()
}

/** Mistake type that keeps coming back: what it is about and a short practice (#115). */
@Composable
private fun FrequentMistakeCard(app: AppController) {
    val type = app.frequentMistake() ?: return
    SectionCard {
        Text(stringResource(Res.string.frequent_mistake_label), color = C.BadText, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 0.8.sp)
        Text(stringResource(type.title), fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.padding(top = 2.dp))
        Text(mistakeTip(type, app.lang).resolve(), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        GhostBtn(stringResource(Res.string.frequent_mistake_start), Modifier.fillMaxWidth()) { app.startSession(SessionKind.FREQUENT_MISTAKE) }
    }
}

/** Listening and speaking tasks put off in lessons: they have to be done before the level is finished (#113). */
@Composable
private fun CatchUpCard(app: AppController) {
    val listen = app.postponed(QuietSkill.LISTEN)
    val speak = app.postponed(QuietSkill.SPEAK)
    if (listen + speak == 0) return
    SectionCard {
        Text(stringResource(Res.string.catch_up_title), fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text(stringResource(Res.string.catch_up_text, app.st.level), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
        if (listen > 0) CatchUpRow(LisIcons.Headphones, C.Blue, stringResource(Res.string.catch_up_listen), listen) { app.startSession(SessionKind.CATCH_UP_LISTEN) }
        if (speak > 0) CatchUpRow(LisIcons.Mic, C.Ok, stringResource(Res.string.catch_up_speak), speak) { app.startSession(SessionKind.CATCH_UP_SPEAK) }
    }
}

@Composable
private fun CatchUpRow(icon: ImageVector, tint: Color, label: String, count: Int, onClick: () -> kotlin.Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        LisIcon(icon, tint, 24.dp)
        Spacer(Modifier.width(12.dp))
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        Pill("$count", C.PrimaryLight, C.PrimaryDeep)
        Spacer(Modifier.width(8.dp))
        LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
    }
}

@Composable
private fun TrainCard(icon: ImageVector, tint: Color, title: String, sub: String, badge: Int, onClick: () -> kotlin.Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBox(icon, tint, tint.copy(alpha = 0.12f))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            if (badge > 0) Pill(if (badge > 99) "99+" else "$badge", C.Bad) else LisIcon(LisIcons.ChevronRight, C.Muted)
        }
    }
}

private class PracticeTile(val icon: ImageVector, val tint: Color, val bg: Color, val title: String, val sub: String, val onClick: () -> kotlin.Unit)

@Composable
private fun IconBox(icon: ImageVector, tint: Color, bg: Color) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) { LisIcon(icon, tint, 22.dp) }
}

@Composable
private fun PracticeTileView(t: PracticeTile, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(C.Surface).border(1.dp, C.Line, RoundedCornerShape(18.dp)).clickable(onClick = t.onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconBox(t.icon, t.tint, t.bg)
        Text(t.title, fontWeight = FontWeight.Black, fontSize = 15.sp)
        Text(t.sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

/** The main practice action: daily review in the primary colour. */
@Composable
private fun ReviewCard(title: String, sub: String, due: Int, onClick: () -> kotlin.Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(20.dp)).background(C.Primary).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBox(LisIcons.Refresh, Color.White, Color.White.copy(alpha = 0.18f))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text(sub, color = Color.White.copy(alpha = 0.92f), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        if (due > 0) Pill(if (due > 99) "99+" else "$due", Color.White, C.Primary)
    }
}

@Composable
private fun WhyItWorks() {
    var open by remember { mutableStateOf(false) }
    SectionCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.why_title), fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.weight(1f))
            LisIcon(if (open) LisIcons.ChevronUp else LisIcons.ChevronDown, C.Muted, 20.dp)
        }
        if (open) {
            val items = listOf(
                Res.string.why_spacing_title to Res.string.why_spacing_text,
                Res.string.why_retrieval_title to Res.string.why_retrieval_text,
                Res.string.why_production_title to Res.string.why_production_text,
                Res.string.why_interleaving_title to Res.string.why_interleaving_text,
                Res.string.why_context_title to Res.string.why_context_text,
            )
            items.forEach { (h, t) ->
                Text(stringResource(h), fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 10.dp))
                Text(stringResource(t), fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = C.Text)
            }
        }
    }
}

// ============================ GRAMMAR / WORDS ============================
@Composable
private fun GrammarTab(app: AppController) {
    val course = app.course ?: run { Text(stringResource(Res.string.common_level_wip), color = C.Muted); return }
    Title(stringResource(Res.string.grammar_title, app.st.level))
    Text(stringResource(Res.string.grammar_intro), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
    var query by remember { mutableStateOf("") }
    OutlinedTextField(
        query, { query = it }, Modifier.fillMaxWidth().padding(bottom = 8.dp), singleLine = true,
        placeholder = { Text(stringResource(Res.string.grammar_search)) },
        leadingIcon = { LisIcon(LisIcons.Search, C.Muted, 20.dp) },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = C.Primary, unfocusedBorderColor = C.Line, focusedContainerColor = C.Surface, unfocusedContainerColor = C.Surface),
    )
    val q = query.trim().lowercase()
    course.units.forEachIndexed { ui, u ->
        val matches = q.isEmpty() || q in u.gram.topic.lowercase() || q in u.title.lowercase()
        if (q.isEmpty()) u.sec?.let { SectionDivider(it) }
        if (!matches) return@forEachIndexed
        val shape = RoundedCornerShape(20.dp)
        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(shape).background(C.Surface).border(1.dp, C.Line, shape)
                .clickable { app.screen = Screen.Reader(ui) }.padding(start = 9.dp, top = 9.dp, bottom = 9.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopicCover(u.cover, Modifier.size(84.dp, 60.dp), corner = 13.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.grammar_unit_label, ui + 1, u.title), color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                Text(u.gram.topic, fontWeight = FontWeight.Black, fontSize = 17.sp)
            }
            Spacer(Modifier.width(8.dp))
            if (app.isDone(ui, 0)) DoneMark(26.dp)
            else LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
        }
    }
}

@Composable
private fun WordsTab(app: AppController) {
    val course = app.course ?: run { Text(stringResource(Res.string.common_level_wip), color = C.Muted); return }
    val st = app.st
    val now = app.now()
    Title(stringResource(Res.string.words_title, st.level))
    Text(stringResource(Res.string.words_intro), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
    if (course.units.indices.none { ui -> course.units[ui].words.indices.any { st.mem[Memory.keyWord(course, ui, it)] != null } }) {
        EmptyState(stringResource(Res.string.empty_words_title), stringResource(Res.string.empty_words_text), stringResource(Res.string.empty_start_first)) {
            app.startPlan(app.plan())
        }
        Spacer(Modifier.height(12.dp))
    }
    var filter by remember { mutableStateOf(0) } // 0 = all, 1 = fading (strength 1–2), 2 = new
    FlowRow(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Res.string.words_filter_all, Res.string.words_filter_fading, Res.string.words_filter_new).forEachIndexed { i, label ->
            val on = filter == i
            Text(
                stringResource(label),
                Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) C.Ink else C.Surface).border(1.dp, if (on) C.Ink else C.Line, RoundedCornerShape(14.dp))
                    .clickable(role = Role.RadioButton) { filter = i }.semantics { selected = on }.padding(horizontal = 16.dp, vertical = 11.dp),
                color = if (on) Color.White else C.Text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1,
            )
        }
    }
    course.units.forEachIndexed { ui, u ->
        var open by remember(ui) { mutableStateOf(false) }
        val known = u.words.indices.count { st.mem[Memory.keyWord(course, ui, it)] != null }
        val shown = u.words.indices.filter { wi ->
            val s = Memory.strength(st, Memory.keyWord(course, ui, wi), now)
            when (filter) { 1 -> s in 1..2; 2 -> s == 0; else -> true }
        }
        if (shown.isEmpty()) return@forEachIndexed
        val expanded = open || filter != 0
        SectionCard(onClick = { open = !open }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TopicCover(u.cover, Modifier.size(84.dp, 56.dp), corner = 13.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(u.title, fontWeight = FontWeight.Black, fontSize = 17.sp, lineHeight = 21.sp)
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProgressBar(known.toFloat() / u.words.size, Modifier.weight(1f), height = 7.dp)
                        Text(stringResource(Res.string.session_header_count, known, u.words.size), Modifier.padding(start = 8.dp), color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
                LisIcon(if (expanded) LisIcons.ChevronUp else LisIcons.ChevronDown, C.Muted, 20.dp)
            }
            if (expanded) Spacer(Modifier.height(6.dp))
            if (expanded) shown.forEach { wi ->
                val w = u.words[wi]
                val s = Memory.strength(st, Memory.keyWord(course, ui, wi), now)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { app.screen = Screen.WordDetail(ui, wi) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    WordPicture(w.img, Modifier.size(60.dp), corner = 14.dp, debug = app.platform.debugBuild)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.en, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        Text(w.pl, color = C.Muted, fontSize = 14.sp)
                    }
                    if (s > 0) StrengthBars(s) else Pill(stringResource(Res.string.words_new), C.PrimaryLight, C.Primary)
                    if (app.platform.tts.available) { Spacer(Modifier.width(10.dp)); SpeakerButton(44.dp) { app.platform.tts.speak(w.en) } }
                }
            }
        }
    }
}

// ============================ PROFILE ============================
@Composable
private fun ProfileTab(app: AppController) {
    val st = app.st
    var confirmReset by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf(st.apiKey) }
    val reminderTitle = stringResource(Res.string.reminder_title)
    val reminderBody = stringResource(Res.string.reminder_body)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Fox(48.dp)
        Spacer(Modifier.width(12.dp))
        Title(stringResource(Res.string.profile_title))
    }
    val stats = listOf(
        Triple(C.Primary, st.streak, Res.plurals.profile_stat_streak), Triple(C.Blue, st.xp, Res.plurals.profile_stat_xp),
        Triple(C.Text, st.lessons, Res.plurals.profile_stat_lessons), Triple(C.Text, st.sessions, Res.plurals.profile_stat_sessions),
        Triple(C.Ok, st.mem.keys.count { Memory.kindOf(it) == 'w' }, Res.plurals.profile_stat_words),
        Triple(C.Text, st.done.count { it.endsWith("#0") }, Res.plurals.profile_stat_grammar),
    )
    stats.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            row.forEach { (color, value, label) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(C.Surface).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text("$value", fontWeight = FontWeight.Black, fontSize = 20.sp, color = color)
                    Text(pluralStringResource(label, value), color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    if (st.lessons == 0 && st.streak == 0) {
        SectionCard {
            Text(stringResource(Res.string.empty_profile_week), fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.padding(bottom = 10.dp))
            WeekRow(app)
            Text(stringResource(Res.string.empty_profile_text), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
    ProfileLinks(app)
    LearningStats(app)
    if (app.availableCourses.size > 1) SectionCard {
        Text(stringResource(Res.string.profile_course), fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 8.dp))
        CourseChoices(app)
    }
    SectionCard {
        ChoiceRow(stringResource(Res.string.profile_goal), null, listOf(10, 20, 30, 50), st.goal) { g -> app.store.update { goal = g } }
        ChoiceRow(stringResource(Res.string.profile_new_per_day), stringResource(Res.string.profile_new_per_day_sub), listOf(15, 30, 50), st.newPerDay) { n ->
            app.store.update { newPerDay = n }
        }
        SettingRow(stringResource(Res.string.profile_hearts), stringResource(Res.string.profile_hearts_sub), st.hearts) { v -> app.store.update { hearts = v } }
        ThemeRow(st.theme) { t -> app.store.update { theme = t } }
        SettingRow(stringResource(Res.string.profile_sounds), null, st.sound) { v -> app.store.update { sound = v } }
        SettingRow(stringResource(Res.string.profile_audio), if (app.platform.tts.available) stringResource(Res.string.profile_audio_sub) else stringResource(Res.string.profile_audio_unavailable), st.audio && app.platform.tts.available) { v -> app.store.update { audio = v } }
        SettingRow(stringResource(Res.string.profile_speak), stringResource(Res.string.profile_speak_sub), st.speak) { v -> app.store.update { speak = v } }
        SettingRow(stringResource(Res.string.profile_mic), stringResource(if (app.platform.stt.available) Res.string.profile_mic_sub else Res.string.profile_mic_unavailable), st.useMic && app.platform.stt.available) { v -> app.store.update { useMic = v } }
        SettingRow(stringResource(Res.string.profile_reminder), if (app.platform.reminders.available) stringResource(Res.string.profile_reminder_at, st.reminderHour) else stringResource(Res.string.profile_reminder_unavailable), st.reminder) { v ->
            app.store.update { reminder = v }; app.applyReminder(reminderTitle, reminderBody)
        }
        if (st.reminder) Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(8, 12, 16, 17, 18, 19, 20).forEach { h ->
                val on = st.reminderHour == h
                Text("$h:00", Modifier.clip(RoundedCornerShape(10.dp)).border(2.dp, if (on) C.Primary else C.Line, RoundedCornerShape(10.dp))
                    .clickable { app.store.update { reminderHour = h }; app.applyReminder(reminderTitle, reminderBody) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    fontWeight = FontWeight.ExtraBold, color = if (on) C.PrimaryText else C.Text)
            }
        }
        SettingRow(stringResource(Res.string.profile_test_mode), stringResource(Res.string.profile_test_mode_sub), st.unlockAll) { v -> app.store.update { unlockAll = v } }
    }
    if (app.aiEnabled) SectionCard {
        Text(stringResource(Res.string.profile_api_key_title), fontWeight = FontWeight.Black)
        Text(stringResource(Res.string.profile_api_key_info), color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
        OutlinedTextField(keyDraft, { keyDraft = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("sk-ant-…") }, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(8.dp))
        Btn3D(stringResource(if (st.apiKey.isBlank()) Res.string.profile_api_key_save else Res.string.profile_api_key_update), Modifier.fillMaxWidth()) {
            app.store.update { apiKey = keyDraft.trim() }; app.showToast(text(Res.string.toast_saved))
        }
    }
    GhostBtn(stringResource(Res.string.profile_placement), Modifier.fillMaxWidth()) { app.startSession(SessionKind.PLACEMENT) }
    Spacer(Modifier.height(10.dp))
    GhostBtn(stringResource(Res.string.profile_reset), Modifier.fillMaxWidth()) { confirmReset = true }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text(stringResource(Res.string.profile_reset_title)) },
        text = { Text(stringResource(Res.string.profile_reset_text)) },
        confirmButton = { TextButton({ confirmReset = false; app.store.reset() }) { Text(stringResource(Res.string.profile_reset_confirm), color = C.BadText) } },
        dismissButton = { TextButton({ confirmReset = false }) { Text(stringResource(Res.string.common_cancel)) } },
    )
}

/** Learning effectiveness from the answer log: accuracy on due reviews (target 80–90%), new material, streak freezes. */
@Composable
private fun LearningStats(app: AppController) {
    val st = app.st
    val today = app.store.today()
    val rev = Journal.reviewAccuracy(st, today)
    val pct = rev.percent
    SectionCard {
        Text(stringResource(Res.string.stats_title), fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.padding(bottom = 6.dp))
        if (pct == null || rev.total < 10) {
            Text(stringResource(Res.string.stats_not_enough),
                color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        } else {
            val lo = (Journal.TARGET_REVIEW_ACCURACY.start * 100).toInt()
            val hi = (Journal.TARGET_REVIEW_ACCURACY.endInclusive * 100).toInt()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.stats_accuracy), fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Text("$pct%", fontWeight = FontWeight.Black, fontSize = 20.sp, color = if (pct in lo..hi) C.OkDeep else C.GoldDeep)
            }
            Text(
                when {
                    pct < lo -> stringResource(Res.string.stats_too_hard)
                    pct > hi -> stringResource(Res.string.stats_too_easy)
                    else -> stringResource(Res.string.stats_ideal, lo, hi)
                },
                color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            )
        }
        Row(Modifier.padding(top = 4.dp)) {
            Text(stringResource(Res.string.stats_new_today, app.newToday(), st.newPerDay), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(stringResource(Res.string.stats_freezes, st.freezes, Streak.MAX_FREEZES), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        }
        Text(stringResource(Res.string.stats_freeze_info, Streak.FREEZE_EVERY),
            color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ChoiceRow(title: String, sub: String?, options: List<Int>, value: Int, onPick: (Int) -> kotlin.Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.ExtraBold)
            sub?.let { Text(it, color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        options.forEach { o ->
            val on = value == o
            Text("$o", Modifier.padding(start = 6.dp).clip(RoundedCornerShape(10.dp)).border(2.dp, if (on) C.Primary else C.Line, RoundedCornerShape(10.dp))
                .background(if (on) C.PrimaryLight else C.Surface).clickable { onPick(o) }.padding(horizontal = 10.dp, vertical = 6.dp),
                fontWeight = FontWeight.ExtraBold, color = if (on) C.PrimaryText else C.Text)
        }
    }
}

/** Theme: follow the system, or always light / dark (#86). */
@Composable
private fun ThemeRow(value: String, onPick: (String) -> kotlin.Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(stringResource(Res.string.profile_theme), fontWeight = FontWeight.ExtraBold)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(ThemeMode.SYSTEM to Res.string.profile_theme_system, ThemeMode.LIGHT to Res.string.profile_theme_light, ThemeMode.DARK to Res.string.profile_theme_dark)
                .forEach { (mode, label) ->
                    val on = value == mode
                    Text(stringResource(label), Modifier.clip(RoundedCornerShape(10.dp)).border(2.dp, if (on) C.Primary else C.Line, RoundedCornerShape(10.dp))
                        .background(if (on) C.PrimaryLight else C.Surface).clickable { onPick(mode) }.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontWeight = FontWeight.ExtraBold, color = if (on) C.PrimaryDeep else C.Text)
                }
        }
    }
}

@Composable
private fun SettingRow(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> kotlin.Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.ExtraBold)
            sub?.let { Text(it, color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = C.Ok))
    }
}
