package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.*

// Two-column layout for wide windows (#87): navigation rail + content + side panel.

/** Window width from which Home and the lesson switch to the two-column layout. */
val WIDE_BREAKPOINT = 1000.dp

/** True when the window is at least [WIDE_BREAKPOINT] wide (provided by [WindowFrame]). */
val LocalWide = staticCompositionLocalOf { false }

/** Biggest window the layouts are drawn for; a bigger one shows the same layout enlarged (#207). */
private val BIG_WINDOW = DpSize(1800.dp, 1000.dp)

/** How much bigger everything gets in a window of this size: texts made for a laptop are too small on a big monitor. */
internal fun windowScale(width: Dp, height: Dp): Float = minOf(width / BIG_WINDOW.width, height / BIG_WINDOW.height).coerceIn(1f, 2f)

/** The whole window: enlarges the content on a big monitor and tells it whether the window is wide. */
@Composable
fun WindowFrame(content: @Composable BoxScope.() -> kotlin.Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(C.Ground)) {
        val density = LocalDensity.current
        val scale = windowScale(maxWidth, maxHeight)
        CompositionLocalProvider(
            LocalWide provides (maxWidth / scale >= WIDE_BREAKPOINT),
            LocalDensity provides Density(density.density * scale, density.fontScale),
        ) {
            Box(Modifier.fillMaxSize().watchKeyboard(), contentAlignment = Alignment.TopCenter, content = content)
        }
    }
}

/** Navigation on the left instead of the bottom bar. */
@Composable
fun NavRail(app: AppController) {
    val due = app.dueCount()
    Column(
        Modifier.width(220.dp).fillMaxHeight().background(C.Surface).padding(horizontal = 14.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.padding(start = 6.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Fox(36.dp)
            Spacer(Modifier.width(10.dp))
            Text("Lisio", fontWeight = FontWeight.Black, fontSize = 22.sp)
        }
        Tab.entries.forEach { t ->
            val on = app.tab == t
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) C.PrimaryLight else C.Surface)
                    .selectable(on, role = Role.Tab) { app.nav.home(t) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LisIcon(t.icon, if (on) C.PrimaryDeep else C.Muted, 22.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(t.label),
                    Modifier.weight(1f),
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    color = if (on) C.PrimaryDeep else C.Text,
                )
                if (t == Tab.Train && due > 0) Pill(if (due > 99) "99+" else "$due", C.Bad)
            }
        }
        Spacer(Modifier.weight(1f))
        if (app.showKeyHints) ShortcutsCard()
    }
    Box(Modifier.width(1.dp).fillMaxHeight().background(C.Line))
}

/** Keyboard shortcuts that work in lessons (desktop). */
@Composable
fun ShortcutsCard() {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Soft).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(Res.string.wide_shortcuts), fontWeight = FontWeight.Black, fontSize = 14.sp)
        Shortcut("1–4", stringResource(Res.string.wide_key_options))
        Shortcut("Enter", stringResource(Res.string.wide_key_enter))
    }
}

@Composable
private fun Shortcut(key: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            key,
            Modifier.clip(RoundedCornerShape(7.dp)).border(1.dp, C.Line, RoundedCornerShape(7.dp)).background(C.Surface).padding(
                horizontal = 7.dp,
                vertical = 2.dp,
            ),
            fontWeight = FontWeight.Black,
            fontSize = 12.sp,
            color = C.Text,
        )
        Spacer(Modifier.width(8.dp))
        Text(label, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

/** Right column of the Learn tab: next step with the daily goal, reviews, level progress. */
@Composable
fun LearnSidePanel(app: AppController) {
    Column(
        Modifier.width(356.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(
            start = 16.dp,
            top = 16.dp,
            end = 24.dp,
            bottom = 16.dp,
        ),
    ) {
        VoiceBanner(app, Modifier.padding(bottom = 12.dp))
        PlanCards(app)
        val due = app.dueCount()
        if (due > 0) {
            SectionCard(onClick = { app.startSession(pl.lisio.app.logic.SessionKind.REVIEW) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(C.BlueLight), contentAlignment = Alignment.Center) {
                        LisIcon(LisIcons.Refresh, C.Blue, 24.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Res.string.session_review), fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text(dueText(due), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    LisIcon(LisIcons.ChevronRight, C.Muted)
                }
            }
        }
        app.course?.let { c ->
            val total = c.units.indices.sumOf { app.steps(it).size }
            val done = c.units.indices.sumOf { app.stepsDone(it) }
            SectionCard(onClick = { app.nav.open(Screen.CourseMap) }) {
                Row {
                    Text(
                        stringResource(Res.string.path_progress, app.st.level),
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text("$done/$total", color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
                ProgressBar(done.toFloat() / maxOf(1, total), Modifier.fillMaxWidth().padding(top = 10.dp), height = 10.dp)
            }
        }
    }
}

/** Widest lesson; in a wider window the task and the panel stay side by side in the middle. */
internal val LESSON_WIDTH = 1280.dp

/** Width of the panel next to a lesson. */
internal val SIDE_PANEL = 320.dp

/** Right column of a lesson: this lesson's numbers and the keyboard shortcuts. */
@Composable
fun LessonSidePanel(app: AppController, lesson: LessonUiState) {
    Column(
        Modifier.width(SIDE_PANEL).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 6.dp, end = 24.dp, bottom = 16.dp),
    ) {
        SectionCard {
            Text(
                stringResource(Res.string.wide_this_lesson),
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            StatLine(
                stringResource(Res.string.wide_task),
                stringResource(Res.string.session_header_count, minOf(lesson.correct + 1, lesson.total), lesson.total),
            )
            val answered = lesson.correct + lesson.mistakes
            if (answered > 0) {
                StatLine(
                    stringResource(Res.string.done_stat_accuracy).replaceFirstChar { it.uppercase() },
                    "${lesson.correct * 100 / answered}%",
                    C.OkDeep,
                )
            }
            if (lesson.heartsOn) StatLine(stringResource(Res.string.wide_hearts), "${lesson.hearts}", C.BadText)
        }
        if (app.showKeyHints) ShortcutsCard()
    }
}

@Composable
private fun StatLine(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = C.Text) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, fontWeight = FontWeight.Black, fontSize = 14.sp)
    }
}
