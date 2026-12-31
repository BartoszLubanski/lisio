package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.PlannedLevel
import pl.lisio.app.platform.PlatformBackHandler
import pl.lisio.app.resources.*

// Sheets that slide up over the path (#144): a topic with its lessons, and the course and level.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Sheet(onClose: () -> kotlin.Unit, content: @Composable ColumnScope.() -> kotlin.Unit) {
    PlatformBackHandler(enabled = true, onClose) // Android closes a sheet on its own, a browser does not (#199)
    ModalBottomSheet(
        onDismissRequest = onClose,
        modifier = Modifier.statusBarsPadding(),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = C.Surface,
        contentColor = C.Text,
        dragHandle = null,
        sheetMaxWidth = 560.dp,
    ) { Column(Modifier.watchKeyboard(), content = content) }
}

/** A topic: cover, lessons and a button that starts the chosen one. [chosen] = a lesson tapped on the path. */
@Composable
fun TopicSheet(app: AppController, ui: Int, chosen: Int?, onClose: () -> kotlin.Unit) = Sheet(onClose) {
    TopicCard(app, ui, chosen, onClose)
}

@Composable
internal fun ColumnScope.TopicCard(app: AppController, ui: Int, chosen: Int?, onClose: () -> kotlin.Unit) {
    val u = app.course?.units?.getOrNull(ui) ?: return
    val next = app.steps(ui).firstOrNull { !app.isDone(ui, it) } ?: 0
    var picked by remember(ui, chosen) { mutableStateOf(chosen ?: next) }
    val open = app.available(ui, picked)
    val done = app.isDone(ui, picked)
    val large = LocalDensity.current.fontScale >= LARGE_FONT
    val grammar = @Composable { m: Modifier ->
        GhostBtn(stringResource(Res.string.sheet_grammar), m) {
            onClose()
            app.nav.open(Screen.Reader(ui))
        }
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        BoxWithConstraints {
            TopicCover(u.cover, Modifier.fillMaxWidth().height(minOf(maxWidth / COVER_RATIO, if (large) 120.dp else 230.dp)), corner = 0.dp)
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)) {
            Text(stringResource(Res.string.path_unit_label, ui + 1), color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Text(
                u.title,
                Modifier.asHeading(),
                fontWeight = FontWeight.Black,
                autoSize = WholeWords(24.sp),
                fontSize = 24.sp,
                lineHeight = 29.sp,
            )
            Text(u.desc, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            for (l in app.steps(ui)) LessonRow(app, ui, l, next, picked == l) { picked = l }
        }
        if (large) grammar(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp))
    }
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
        val newLimit = !done && picked in 1..2 && app.overNewLimit() // warn, but do not block
        Text(
            when {
                !open -> stringResource(Res.string.path_lesson_locked)
                newLimit -> counted(Res.array.sheet_new_limit, app.newToday(), app.newToday(), app.st.newPerDay)
                else -> stringResource(if (done) Res.string.sheet_xp_replay else Res.string.sheet_xp_new)
            },
            color = if (newLimit) C.GoldDeep else C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        val learn = @Composable { m: Modifier ->
            Btn3D(stringResource(if (done) Res.string.sheet_repeat else Res.string.next_step_learn), m, enabled = open) {
                onClose()
                app.startLesson(ui, picked)
            }
        }
        if (large) {
            learn(Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                grammar(Modifier.weight(1f))
                learn(Modifier.weight(1f))
            }
        }
        if (app.aiEnabled && u.role != null) {
            GhostBtn(stringResource(Res.string.path_chat_chip), Modifier.fillMaxWidth().padding(top = 8.dp)) {
                onClose()
                app.nav.open(Screen.Chat(ui))
            }
        }
    }
}

@Composable
private fun LessonRow(app: AppController, ui: Int, l: Int, next: Int, picked: Boolean, onPick: () -> kotlin.Unit) {
    val done = app.isDone(ui, l)
    val open = app.available(ui, l)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (picked && open) C.PrimaryLight else Color.Transparent,
            ).clickable(enabled = open, role = Role.RadioButton, onClick = onPick)
            .semantics { selected = picked }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (done) {
            DoneMark()
        } else {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(
                    if (open && l == next) {
                        C.Primary
                    } else if (open) {
                        C.PrimaryLight
                    } else {
                        C.Soft
                    },
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (open) {
                    LisIcon(LisIcons.Play, if (l == next) Color.White else C.PrimaryDeep, 15.dp)
                } else {
                    LisIcon(LisIcons.Lock, C.Muted, 16.dp, stringResource(Res.string.map_cd_locked))
                }
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                stringResource(LESSON_NAMES[l]),
                color = if (open) C.Text else C.Muted,
                fontWeight = if (picked) FontWeight.Black else FontWeight.Bold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
            )
            if (picked && open) {
                Text(
                    stringResource(LESSON_DESC[l]),
                    color = C.PrimaryDeep,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

/** The course (when there is more than one) and its levels. */
@Composable
fun LevelSheet(app: AppController, onClose: () -> kotlin.Unit) = Sheet(onClose) { LevelCard(app, onClose) }

@Composable
internal fun ColumnScope.LevelCard(app: AppController, onClose: () -> kotlin.Unit) {
    fun openPlan(plan: PlannedLevel) {
        onClose()
        app.nav.open(Screen.Plan(plan))
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(20.dp)) {
        if (app.availableCourses.size > 1) {
            Text(
                stringResource(Res.string.profile_course),
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                modifier = Modifier.asHeading().padding(bottom = 10.dp),
            )
            CourseChoices(app)
            PlannedCourses { openPlan(it) }
            Spacer(Modifier.height(18.dp))
        }
        Text(
            stringResource(Res.string.level_title),
            fontWeight = FontWeight.Black,
            fontSize = 20.sp,
            modifier = Modifier.asHeading().padding(bottom = 6.dp),
        )
        LEVELS.forEach { level ->
            val on = level.id == app.st.level
            val ready = level.id in app.levels
            val plan = CourseCatalog.planned.firstOrNull { !ready && it.course == app.courseInfo.id && it.level == level.id }
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) C.PrimaryLight else Color.Transparent)
                    .clickable(enabled = ready || plan != null, role = if (plan == null) Role.RadioButton else Role.Button) {
                        if (plan != null) return@clickable openPlan(plan)
                        app.store.update { it.withLevel(level.id) }
                        onClose()
                    }.semantics {
                        selected =
                            on
                    }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    level.id,
                    Modifier.width(40.dp),
                    color = if (on) {
                        C.PrimaryDeep
                    } else if (ready) {
                        C.Text
                    } else {
                        C.Muted
                    },
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                )
                Text(
                    stringResource(level.name),
                    Modifier.weight(1f),
                    color = if (ready) C.Text else C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                if (on) {
                    LisIcon(LisIcons.Check, C.OkText, 22.dp)
                } else if (!ready) {
                    Text(stringResource(Res.string.level_soon), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (plan != null) LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
                }
            }
        }
    }
}
