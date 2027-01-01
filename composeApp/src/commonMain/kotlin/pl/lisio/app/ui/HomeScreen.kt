package pl.lisio.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.ViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Journal
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Streak
import pl.lisio.app.model.CourseUnit
import pl.lisio.app.model.Word
import pl.lisio.app.platform.PlatformBackHandler
import pl.lisio.app.resources.*

@Composable
fun HomeScreen(app: AppController) {
    var levels by remember { mutableStateOf(false) }
    val path = rememberLazyListState()
    if (LocalWide.current) {
        WideHome(app, path) { levels = true }
    } else {
        TabAboveBar({ TabWithTopBar(app, path, Modifier.fillMaxSize()) { levels = true } }) {
            Column(
                Modifier.fillMaxWidth().background(C.Surface).windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
                if (app.tab == Tab.Learn) {
                    VoiceBanner(app, Modifier.widthIn(max = 640.dp).padding(start = 12.dp, end = 12.dp, top = 10.dp))
                    NextStepBar(app)
                }
                BottomBar(app)
            }
        }
    }
    app.topic?.let { (unit, lesson) -> TopicSheet(app, unit, lesson) { app.topic = null } }
    if (levels) LevelSheet(app) { levels = false }
}

/**
 * The [tab] and below it the [bar]. The bar comes first on a keyboard: behind the path it would take hundreds of
 * lessons to get there with Tab (#238).
 */
@Composable
private fun TabAboveBar(tab: @Composable () -> kotlin.Unit, bar: @Composable () -> kotlin.Unit) = Layout(
    listOf(bar, tab),
    Modifier.fillMaxSize().background(C.Ground),
) { (bars, tabs), size ->
    val below = bars.single().measure(size.copy(minHeight = 0))
    val above = tabs.single().measure(size.copy(minHeight = 0, maxHeight = (size.maxHeight - below.height).coerceAtLeast(0)))
    layout(size.maxWidth, size.maxHeight) {
        below.place(0, above.height)
        above.place(0, 0)
    }
}

/** Wide windows (#87): navigation rail, the tab content in the middle and, on the Learn tab, a side panel. */
@Composable
private fun WideHome(app: AppController, path: LazyListState, onLevels: () -> kotlin.Unit) {
    Row(
        Modifier.fillMaxSize().background(C.Ground).windowInsetsPadding(
            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        ),
    ) {
        NavRail(app)
        TabWithTopBar(app, path, Modifier.weight(1f).fillMaxHeight(), onLevels)
        if (app.tab == Tab.Learn) LearnSidePanel(app)
    }
}

/**
 * The open tab below the top bar. The path goes under the bar: at its top the bar is see-through and the landscape
 * reaches the edge of the screen.
 */
@Composable
private fun TabWithTopBar(app: AppController, path: LazyListState, modifier: Modifier, onLevels: () -> kotlin.Unit) {
    val status = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    val learn = app.tab == Tab.Learn && app.course != null
    Box(modifier.fillMaxWidth()) {
        val atTop by remember { derivedStateOf { path.firstVisibleItemIndex == 0 && path.firstVisibleItemScrollOffset < 40 } }
        val cover by animateFloatAsState(if (learn && atTop) 0f else 1f)
        // drawn over the tab, but before it for the keyboard
        Box(Modifier.zIndex(1f).fillMaxWidth().background(C.Ground.copy(alpha = cover)).padding(top = status)) { TopBar(app, onLevels) }
        when (app.tab) {
            Tab.Learn -> PathTab(app, path, topInset = status + TOP_BAR)
            Tab.Train -> ScrollTab(status) { TrainTab(app) }
            Tab.Grammar -> GrammarTab(app, status)
            Tab.Words -> WordsTab(app, status)
            Tab.Profile -> ScrollTab(status, app.nav.model { ProfilePlace() }.scroll) { ProfileTab(app) }
        }
    }
}

private val TOP_BAR = 60.dp

/** How far the learner scrolled the profile: it is long, and its pages lead back to the row they were opened from. */
private class ProfilePlace : ViewModel() {
    val scroll = ScrollState(0)
}

@Composable
private fun ScrollTab(status: Dp, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> kotlin.Unit) {
    Box(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(top = status + TOP_BAR),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            content = content,
        )
    }
}

/**
 * A tab with a long list: only the rows near the screen are built, because every picture takes about 1 MB
 * (#216). Rows are added with [row].
 */
@Composable
private fun ListTab(status: Dp, content: LazyListScope.() -> kotlin.Unit) = LazyColumn(
    Modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = status + TOP_BAR + 4.dp, bottom = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    content = content,
)

private fun LazyListScope.row(key: String, content: @Composable ColumnScope.() -> kotlin.Unit) =
    item(key) { Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp), content = content) }

/** Course and level (opens the choice), streak and points. */
@Composable
private fun TopBar(app: AppController, onLevels: () -> kotlin.Unit) {
    val st = app.st
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val full = LanguageNames.name(app.courseInfo.language)
        val name = if (maxWidth < 400.dp || LocalDensity.current.fontScale > 1.05f) "" else "$full " // the flags say it on a small screen
        val change = stringResource(Res.string.cd_change_level)
        Row(
            Modifier.fillMaxWidth().height(TOP_BAR).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.weight(1f)) {
                Chip(Modifier.clickable(onClickLabel = change, role = Role.Button, onClick = onLevels)) {
                    CourseFlag(app.courseInfo.language, app.courseInfo.from, 34.dp, C.Surface)
                    Text(
                        "$name${st.level}",
                        Modifier.weight(1f, fill = false).says("$full ${st.level}"),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = fixedSp(15f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    LisIcon(LisIcons.ChevronDown, C.Muted, 18.dp)
                }
            }
            Chip {
                LisIcon(LisIcons.Flame, C.PrimaryText, 18.dp, stringResource(Res.string.cd_streak))
                Text("${st.streak}", fontWeight = FontWeight.Black, fontSize = fixedSp(15f), maxLines = 1)
            }
            Chip {
                LisIcon(LisIcons.Gem, C.BlueText, 18.dp, stringResource(Res.string.cd_xp))
                Text("${st.xp}", fontWeight = FontWeight.Black, fontSize = fixedSp(15f), maxLines = 1)
            }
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
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Tab) { app.nav.home(t) }
                        .semantics { selected = on }
                        .padding(top = 6.dp, bottom = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        Box(
                            Modifier.clip(CircleShape).background(if (on) C.PrimaryLight else Color.Transparent).padding(
                                horizontal = 14.dp,
                                vertical = 3.dp,
                            ),
                        ) {
                            LisIcon(t.icon, if (on) C.PrimaryText else C.Muted, 22.dp)
                        }
                        if (t == Tab.Train && due > 0) {
                            Box(Modifier.align(Alignment.TopCenter).offset(x = 19.dp, y = (-4).dp)) {
                                Pill(if (due > 99) "99+" else "$due", C.Bad, small = true)
                            }
                        }
                    }
                    Text(
                        stringResource(t.label),
                        fontSize = label,
                        lineHeight = fixedSp(16f),
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        color = if (on) C.PrimaryText else C.Muted,
                    )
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
                Text(step.title, Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 20.sp, lineHeight = 24.sp)
                Text(step.sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.width(12.dp))
            GoalRing(app.st.dayXp, app.st.goal, 58.dp)
        }
        Btn3D(step.button, Modifier.fillMaxWidth().padding(top = 14.dp)) { app.startPlan(plan) }
    }
    if (due in 1 until Planner.REVIEW_FIRST) {
        SectionCard(onClick = { app.startSession(SessionKind.REVIEW) }) {
            Text(counted(Res.array.plan_daily_review, due, due), fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
    }
}

/** White rounded chip of the top bar. */
@Composable
private fun Chip(modifier: Modifier = Modifier, content: @Composable RowScope.() -> kotlin.Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .height(44.dp)
            .semantics(mergeDescendants = true) { }
            .clip(shape)
            .background(C.Surface)
            .border(1.dp, C.Line, shape)
            .then(modifier)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        content = content,
    )
}

@Composable
fun SectionDivider(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(2.dp).background(C.Line))
        Text(text, Modifier.asHeading().padding(horizontal = 10.dp), color = C.Muted, fontWeight = FontWeight.Black, fontSize = 14.sp)
        Box(Modifier.weight(1f).height(2.dp).background(C.Line))
    }
}

@Composable
internal fun SoonBox(icon: ImageVector, title: String, text: String, extra: @Composable () -> kotlin.Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(C.Surface)
            .border(1.dp, C.Line, RoundedCornerShape(24.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LisIcon(icon, C.Muted, 48.dp)
        Text(title, fontWeight = FontWeight.Black, fontSize = 20.sp, textAlign = TextAlign.Center)
        Text(
            text,
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        extra()
    }
}

// ============================ GRAMMAR / WORDS ============================
// The lists are filtered before they are built. Leaving the loop early for a hidden unit crashed the app when the filter changed (#216).
@Composable
private fun GrammarTab(app: AppController, status: Dp) {
    val course = app.course ?: return LevelInProgress(status)
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val shown = course.units.withIndex().filter { (_, u) -> q.isEmpty() || q in u.gram.topic.lowercase() || q in u.title.lowercase() }
    ListTab(status) {
        row("top") {
            Title(stringResource(Res.string.grammar_title, app.st.level))
            Text(
                stringResource(Res.string.grammar_intro),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            OutlinedTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                singleLine = true,
                label = { Text(stringResource(Res.string.grammar_search)) },
                leadingIcon = { LisIcon(LisIcons.Search, C.Muted, 20.dp) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = C.Primary,
                    unfocusedBorderColor = C.Muted,
                    focusedLabelColor = C.PrimaryText,
                    focusedContainerColor = C.Surface,
                    unfocusedContainerColor = C.Surface,
                ),
            )
        }
        shown.forEach { (ui, u) ->
            row(u.id) {
                if (q.isEmpty()) u.sec?.let { SectionDivider(it) }
                GrammarTopic(ui, u, app.isDone(ui, 0)) { app.nav.open(Screen.Reader(ui)) }
            }
        }
    }
}

@Composable
private fun GrammarTopic(ui: Int, u: CourseUnit, done: Boolean, onClick: () -> kotlin.Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(shape)
            .background(C.Surface)
            .border(1.dp, C.Line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 9.dp, top = 9.dp, bottom = 9.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (LocalDensity.current.fontScale < LARGE_FONT) {
            TopicCover(u.cover, Modifier.size(84.dp, 60.dp), corner = 13.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.grammar_unit_label, ui + 1, u.title),
                color = C.Muted,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
            )
            Text(u.gram.topic, fontWeight = FontWeight.Black, autoSize = WholeWords(17.sp), fontSize = 17.sp)
        }
        Spacer(Modifier.width(8.dp))
        if (done) {
            DoneMark(26.dp)
        } else {
            LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
        }
    }
}

@Composable
private fun LevelInProgress(status: Dp) = ScrollTab(status) { Text(stringResource(Res.string.common_level_wip), color = C.Muted) }

private enum class WordFilter(val label: StringResource) {
    ALL(Res.string.words_filter_all),
    FADING(Res.string.words_filter_fading),
    NEW(Res.string.words_filter_new),
    ;

    /** [strength] as in [Memory.strength]. */
    fun shows(strength: Int) = when (this) {
        ALL -> true
        FADING -> strength in 1..2
        NEW -> strength == 0
    }
}

@Composable
private fun WordsTab(app: AppController, status: Dp) {
    val course = app.course ?: return LevelInProgress(status)
    val st = app.st
    val now = app.now()
    var filter by remember { mutableStateOf(WordFilter.ALL) }
    val open = remember { mutableStateMapOf<String, Boolean>() } // here and not in the rows, which are forgotten far from the screen
    val strengths = course.units.mapIndexed { ui, u -> u.words.indices.map { Memory.strength(st, Memory.keyWord(course, ui, it), now) } }
    ListTab(status) {
        row("top") {
            Title(stringResource(Res.string.words_title, st.level))
            Text(
                stringResource(Res.string.words_intro),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            if (strengths.all { unit -> unit.all { it == 0 } }) {
                PictureCard(
                    "in-class",
                    stringResource(Res.string.empty_words_title),
                    stringResource(Res.string.empty_words_text),
                    stringResource(Res.string.empty_start_first),
                ) {
                    app.startPlan(app.plan())
                }
                Spacer(Modifier.height(12.dp))
            }
            FlowRow(
                Modifier.padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WordFilter.entries.forEach { f ->
                    val on = filter == f
                    Text(
                        stringResource(f.label),
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) C.Ink else C.Surface)
                            .border(
                                1.dp,
                                if (on) C.Ink else C.Line,
                                RoundedCornerShape(14.dp),
                            ).clickable(role = Role.RadioButton) { filter = f }
                            .semantics { selected = on }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        color = if (on) Color.White else C.Text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        course.units.forEachIndexed { ui, u ->
            val shown = u.words.indices.filter { filter.shows(strengths[ui][it]) }
            if (shown.isNotEmpty()) {
                row(u.id) {
                    UnitWords(app, ui, u, strengths[ui], shown, expanded = open[u.id] == true || filter != WordFilter.ALL) {
                        open[u.id] =
                            open[u.id] != true
                    }
                }
            }
        }
    }
}

/** A unit in the list of words: its cover, how many words are known and, when [expanded], the words [shown] by the filter. */
@Composable
private fun UnitWords(
    app: AppController,
    ui: Int,
    u: CourseUnit,
    strengths: List<Int>,
    shown: List<Int>,
    expanded: Boolean,
    onClick: () -> kotlin.Unit,
) {
    val known = strengths.count { it > 0 }
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TopicCover(u.cover, Modifier.size(84.dp, 56.dp), corner = 13.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(u.title, fontWeight = FontWeight.Black, autoSize = WholeWords(17.sp), fontSize = 17.sp, lineHeight = 21.sp)
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProgressBar(known.toFloat() / u.words.size, Modifier.weight(1f), height = 7.dp)
                    Text(
                        stringResource(Res.string.session_header_count, known, u.words.size),
                        Modifier.padding(start = 8.dp),
                        color = C.Muted,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                    )
                }
            }
            LisIcon(if (expanded) LisIcons.ChevronUp else LisIcons.ChevronDown, C.Muted, 20.dp)
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            shown.forEach { wi -> key(wi) { WordRow(app, u.words[wi], strengths[wi]) { app.nav.open(Screen.WordDetail(ui, wi)) } } }
        }
    }
}

@Composable
private fun WordRow(app: AppController, w: Word, strength: Int, onClick: () -> kotlin.Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WordPicture(w.img, Modifier.size(60.dp), corner = 14.dp, debug = app.platform.debugBuild)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(foreign(w.text), fontWeight = FontWeight.Black, autoSize = WholeWords(17.sp), fontSize = 17.sp)
            Text(w.translation, color = C.Muted, fontSize = 14.sp)
        }
        if (strength > 0) StrengthBars(strength) else Pill(stringResource(Res.string.words_new), C.PrimaryLight, C.PrimaryDeep)
        if (app.platform.tts.available) {
            Spacer(Modifier.width(10.dp))
            SpeakerButton(44.dp) { app.platform.tts.speak(w.text) }
        }
    }
}

// ============================ PROFILE ============================
@Composable
private fun ProfileTab(app: AppController) {
    val st = app.st
    var confirmReset by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf(app.store.apiKey) }
    val reminderTitle = stringResource(Res.string.reminder_title)
    val reminderBody = stringResource(Res.string.reminder_body)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Fox(48.dp)
        Spacer(Modifier.width(12.dp))
        Title(stringResource(Res.string.profile_title))
    }
    val words = st.mem.keys.count { Memory.kindOf(it) == 'w' }
    val grammar = st.done.count { it.endsWith("#0") }
    StatGrid(
        listOf(
            Stat("${st.streak}", counted(Res.array.profile_stat_streak, st.streak), C.PrimaryText),
            Stat("${st.xp}", counted(Res.array.profile_stat_xp, st.xp), C.BlueText),
            Stat("$words", counted(Res.array.profile_stat_words, words), C.OkText),
            Stat("${st.lessons}", counted(Res.array.profile_stat_lessons, st.lessons), C.Text),
            Stat("${st.sessions}", counted(Res.array.profile_stat_sessions, st.sessions), C.Text),
            Stat("$grammar", counted(Res.array.profile_stat_grammar, grammar), C.Text),
        ),
    )
    Spacer(Modifier.height(12.dp))
    if (st.lessons == 0 && st.streak == 0) {
        SectionCard {
            Text(
                stringResource(Res.string.empty_profile_week),
                fontWeight = FontWeight.Black,
                fontSize = 17.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            WeekRow(app)
            Text(
                stringResource(Res.string.empty_profile_text),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
    ProfileLinks(app)
    app.auth?.let { AccountCard(app, it) }
    LearningStats(app)
    SectionCard {
        Text(stringResource(Res.string.profile_course_language), fontWeight = FontWeight.Black)
        Text(
            stringResource(Res.string.profile_course_language_sub),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        SpokenLanguageChoice(app) { app.learnIn(it) }
        Spacer(Modifier.height(10.dp))
        CourseChoices(app)
        PlannedCourses { app.nav.open(Screen.Plan(it)) }
    }
    SectionCard {
        ChoiceRow(stringResource(Res.string.profile_goal), null, listOf(10, 20, 30, 50), st.goal) { g ->
            app.store.update {
                it.copy(goal = g)
            }
        }
        ChoiceRow(
            stringResource(Res.string.profile_new_per_day),
            stringResource(Res.string.profile_new_per_day_sub),
            listOf(15, 30, 50),
            st.newPerDay,
        ) { n ->
            app.store.update { it.copy(newPerDay = n) }
        }
        SettingRow(stringResource(Res.string.profile_hearts), stringResource(Res.string.profile_hearts_sub), st.hearts) { v ->
            app.store
                .update {
                    it.copy(hearts = v)
                }
        }
        ThemeRow(st.theme) { t -> app.store.update { it.copy(theme = t) } }
        SettingRow(stringResource(Res.string.profile_sounds), null, st.sound) { v -> app.store.update { it.copy(sound = v) } }
        SettingRow(
            stringResource(Res.string.profile_audio),
            if (app.platform.tts.available) {
                stringResource(Res.string.profile_audio_sub)
            } else {
                stringResource(Res.string.profile_audio_unavailable)
            },
            st.audio && app.platform.tts.available,
        ) { v -> app.store.update { it.copy(audio = v) } }
        VoiceRow(app)
        SettingRow(stringResource(Res.string.profile_speak), stringResource(Res.string.profile_speak_sub), st.speak) { v ->
            app.store
                .update {
                    it.copy(speak = v)
                }
        }
        SettingRow(
            stringResource(Res.string.profile_mic),
            stringResource(if (app.platform.stt.available) Res.string.profile_mic_sub else Res.string.profile_mic_unavailable),
            st.useMic && app.platform.stt.available,
        ) { v -> app.store.update { it.copy(useMic = v) } }
        SettingRow(
            stringResource(Res.string.profile_reminder),
            if (app.platform.reminders.available) {
                stringResource(Res.string.profile_reminder_at, st.reminderHour)
            } else {
                stringResource(Res.string.profile_reminder_unavailable)
            },
            st.reminder,
        ) { v ->
            app.store.update { it.copy(reminder = v) }
            app.applyReminder(reminderTitle, reminderBody)
        }
        if (st.reminder) {
            FlowRow(
                Modifier.padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(8, 12, 16, 17, 18, 19, 20).forEach { h ->
                    ChoiceChip("$h:00", st.reminderHour == h) {
                        app.store.update { it.copy(reminderHour = h) }
                        app.applyReminder(reminderTitle, reminderBody)
                    }
                }
            }
        }
        SettingRow(stringResource(Res.string.profile_test_mode), stringResource(Res.string.profile_test_mode_sub), st.unlockAll) { v ->
            app.store
                .update {
                    it.copy(unlockAll = v)
                }
        }
    }
    if (app.aiEnabled) {
        SectionCard {
            Text(stringResource(Res.string.profile_api_key_title), fontWeight = FontWeight.Black)
            Text(
                stringResource(Res.string.profile_api_key_info),
                color = C.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 6.dp),
            )
            OutlinedTextField(
                keyDraft,
                { keyDraft = it },
                Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("sk-ant-…") },
                visualTransformation = PasswordVisualTransformation(),
            )
            Spacer(Modifier.height(8.dp))
            Btn3D(
                stringResource(if (app.store.apiKey.isBlank()) Res.string.profile_api_key_save else Res.string.profile_api_key_update),
                Modifier.fillMaxWidth(),
            ) {
                app.store.changeApiKey(keyDraft.trim())
                app.showToast(text(Res.string.toast_saved))
            }
        }
    }
    if (app.courseInfo.complete) {
        GhostBtn(stringResource(Res.string.profile_placement), Modifier.fillMaxWidth()) { app.startSession(SessionKind.PLACEMENT) }
        Spacer(Modifier.height(10.dp))
    }
    GhostBtn(stringResource(Res.string.profile_reset), Modifier.fillMaxWidth()) { confirmReset = true }
    PlatformBackHandler(enabled = confirmReset) { confirmReset = false }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(Res.string.profile_reset_title)) },
            text = {
                Text(
                    stringResource(if (app.auth?.account == null) Res.string.profile_reset_text else Res.string.profile_reset_text_account),
                )
            },
            confirmButton = {
                TextButton({
                    confirmReset = false
                    app.startAgain()
                }) {
                    Text(stringResource(Res.string.profile_reset_confirm), color = C.BadText)
                }
            },
            dismissButton = { TextButton({ confirmReset = false }) { Text(stringResource(Res.string.common_cancel)) } },
        )
    }
}

/** Learning effectiveness from the answer log: accuracy on due reviews (target 80–90%), new material, streak freezes. */
@Composable
private fun LearningStats(app: AppController) {
    val st = app.st
    val today = app.store.today()
    val rev = Journal.reviewAccuracy(st, today)
    val pct = rev.percent
    SectionCard {
        Text(
            stringResource(Res.string.stats_title),
            fontWeight = FontWeight.Black,
            fontSize = 17.sp,
            modifier = Modifier.asHeading().padding(bottom = 6.dp),
        )
        if (pct == null || rev.total < 10) {
            Text(
                stringResource(Res.string.stats_not_enough),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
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
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            )
        }
        FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(Res.string.stats_new_today, app.newToday(), st.newPerDay),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
            )
            Text(
                stringResource(Res.string.stats_freezes, st.freezes, Streak.MAX_FREEZES),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
            )
        }
        Text(
            stringResource(Res.string.stats_freeze_info, Streak.FREEZE_EVERY),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ChoiceRow(title: String, sub: String?, options: List<Int>, value: Int, onPick: (Int) -> kotlin.Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, fontWeight = FontWeight.ExtraBold)
        sub?.let { Text(it, color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { o -> ChoiceChip("$o", value == o) { onPick(o) } }
        }
    }
}

/** Theme: follow the system, or always light / dark (#86). */
@Composable
private fun ThemeRow(value: String, onPick: (String) -> kotlin.Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(stringResource(Res.string.profile_theme), fontWeight = FontWeight.ExtraBold)
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                ThemeMode.SYSTEM to Res.string.profile_theme_system,
                ThemeMode.LIGHT to Res.string.profile_theme_light,
                ThemeMode.DARK to Res.string.profile_theme_dark,
            ).forEach { (mode, label) -> ChoiceChip(stringResource(label), value == mode) { onPick(mode) } }
        }
    }
}

@Composable
private fun SettingRow(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> kotlin.Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).toggleable(value, role = Role.Switch, onValueChange = onChange).padding(
            vertical = 8.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold)
            sub?.let { Text(it, color = C.Muted, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold) }
        }
        // the whole row is the switch
        Switch(
            value,
            null,
            colors = SwitchDefaults.colors(checkedTrackColor = C.Ok, uncheckedThumbColor = C.Muted, uncheckedBorderColor = C.Muted),
        )
    }
}
