package pl.lisio.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Streak
import pl.lisio.app.resources.*

// Full-screen moments (#84): daily goal, streak saved, course complete, out of hearts, review result,
// plus the exit sheet, empty states and the loading skeleton.

/** Layout shared by the full-screen moments: illustration, title, text, extra content, buttons at the bottom. */
@Composable
private fun MomentLayout(
    title: String,
    text: String,
    titleColor: Color = C.Text,
    illustration: @Composable () -> kotlin.Unit,
    buttons: @Composable ColumnScope.() -> kotlin.Unit,
    content: @Composable ColumnScope.() -> kotlin.Unit = {},
) {
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            illustration()
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.Black, color = titleColor, textAlign = TextAlign.Center, lineHeight = 34.sp)
            Text(text, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
            content()
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
    }
}

/** Big tinted circle with a fox in front of a large icon. */
@Composable
private fun Badge(bg: Color, tint: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String? = null, happy: Boolean = true) {
    Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(190.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            LisIcon(icon, tint, 120.dp)
            if (label != null) Text(label, color = tint, fontWeight = FontWeight.Black, fontSize = 30.sp, modifier = Modifier.padding(top = 30.dp))
        }
        Fox(72.dp, happy = happy, modifier = Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun InfoCard(bg: Color, fg: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        LisIcon(icon, fg, 28.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, color = fg, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 19.sp)
    }
}

/** The last 7 days (today last): a filled circle for a day with answers. */
@Composable
fun WeekRow(app: AppController) {
    val today = app.store.today()
    val names = stringResource(Res.string.days_short).split(" ")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(20.dp)).padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        for (d in today - 6..today) {
            val done = (app.st.days[d]?.answers ?: 0) > 0
            val isToday = d == today
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(if (done) C.Primary else if (isToday) C.PrimaryLight else C.Line),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) LisIcon(if (isToday) LisIcons.Flame else LisIcons.Check, Color.White, 18.dp)
                }
                Text(names.getOrElse(Streak.weekday(d)) { "" }, fontSize = 12.sp, fontWeight = FontWeight.Black, color = if (isToday) C.Primary else C.Muted)
            }
        }
    }
}

@Composable
fun GoalReachedScreen(app: AppController, onContinue: () -> kotlin.Unit) {
    val st = app.st
    MomentLayout(
        title = pluralStringResource(Res.plurals.moment_streak_days, st.streak, st.streak),
        text = stringResource(Res.string.moment_goal_done, st.dayXp, st.goal),
        titleColor = C.Primary,
        illustration = { Badge(C.PrimaryLight, C.Primary, LisIcons.Flame) },
        buttons = {
            Btn3D(stringResource(Res.string.moment_keep_learning), Modifier.fillMaxWidth(), onClick = onContinue)
            GhostBtn(stringResource(Res.string.moment_enough_today), Modifier.fillMaxWidth()) { app.goHome() }
        },
    ) {
        WeekRow(app)
        InfoCard(Color(0xFFE8EFFB), Color(0xFF1F3A6E), LisIcons.Snow, stringResource(Res.string.moment_freezes_have, st.freezes, Streak.MAX_FREEZES))
    }
}

/** Shown on start when a streak freeze saved the streak (replaces the old toast). */
@Composable
fun StreakSavedScreen(app: AppController) {
    val st = app.st
    val toNext = Streak.FREEZE_EVERY - st.streak % Streak.FREEZE_EVERY
    MomentLayout(
        title = stringResource(Res.string.moment_streak_saved_title),
        text = pluralStringResource(Res.plurals.moment_streak_saved_text, st.streak, st.streak),
        titleColor = Color(0xFF1F4E9E),
        illustration = { Badge(Color(0xFFE8EFFB), C.Blue, LisIcons.Snow) },
        buttons = { Btn3D(stringResource(Res.string.moment_do_today), Modifier.fillMaxWidth()) { app.streakSaved = false } },
    ) {
        WeekRow(app)
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                repeat(Streak.MAX_FREEZES) { i -> LisIcon(LisIcons.Snow, if (i < st.freezes) C.Blue else C.Line, 28.dp); Spacer(Modifier.width(4.dp)) }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (st.freezes < Streak.MAX_FREEZES) pluralStringResource(Res.plurals.moment_freezes_left, toNext, st.freezes, Streak.MAX_FREEZES, toNext)
                    else stringResource(Res.string.moment_freezes_have, st.freezes, Streak.MAX_FREEZES),
                    color = C.Text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
fun CourseCompleteScreen(app: AppController, onContinue: () -> kotlin.Unit) {
    val c = app.course
    val st = app.st
    val levels = app.courseInfo.levels.map { it.level }
    val next = levels.getOrNull(levels.indexOf(st.level) + 1)
    val words = c?.let { course -> pl.lisio.app.logic.Memory.levelKeys(st, course).count { pl.lisio.app.logic.Memory.kindOf(it) == 'w' } } ?: 0
    MomentLayout(
        title = stringResource(Res.string.moment_course_title),
        text = stringResource(Res.string.moment_course_text, c?.units?.size ?: 0),
        titleColor = C.Primary,
        illustration = {
            Text(stringResource(Res.string.moment_course_tag, LanguageNames.name(app.courseInfo.id).uppercase(), st.level),
                color = C.Ok, fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 0.6.sp)
            Badge(Color(0xFFFFF4D6), C.GoldDark, LisIcons.Star)
        },
        buttons = {
            if (next != null) Btn3D(stringResource(Res.string.moment_course_next, next), Modifier.fillMaxWidth()) {
                app.store.update { level = next }; app.goHome()
            }
            GhostBtn(stringResource(Res.string.moment_course_review, st.level), Modifier.fillMaxWidth(), onClick = onContinue)
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            BigStat("$words", pluralStringResource(Res.plurals.moment_stat_words, words), C.Ok, Modifier.weight(1f))
            BigStat("${st.lessons}", pluralStringResource(Res.plurals.profile_stat_lessons, st.lessons), C.Blue, Modifier.weight(1f))
            BigStat("${st.streak}", pluralStringResource(Res.plurals.profile_stat_streak, st.streak), C.Primary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BigStat(value: String, label: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontWeight = FontWeight.Black, fontSize = 24.sp, color = color)
        Text(label, color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun OutOfHeartsScreen(app: AppController, lc: LessonController) {
    MomentLayout(
        title = stringResource(Res.string.lesson_no_hearts_title),
        text = stringResource(Res.string.lesson_no_hearts_text),
        illustration = { Badge(C.BadLight, C.Bad, LisIcons.Heart, happy = false) },
        buttons = { GhostBtn(stringResource(Res.string.lesson_quit_confirm), Modifier.fillMaxWidth()) { app.goHome() } },
    ) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(20.dp)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            repeat(5) { LisIcon(LisIcons.Heart, C.Line, 22.dp) }
            Spacer(Modifier.width(10.dp))
            Text(stringResource(Res.string.hearts_next_lesson), color = C.Text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        }
        HeartOption(LisIcons.Refresh, C.Ok, stringResource(Res.string.lesson_retry), stringResource(Res.string.hearts_retry_sub), highlighted = true) {
            lc.outOfHearts = false; lc.restart()
        }
        HeartOption(LisIcons.Heart, C.Muted, stringResource(Res.string.hearts_turn_off), stringResource(Res.string.hearts_turn_off_sub)) { lc.continueWithoutHearts() }
    }
}

@Composable
private fun HeartOption(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, sub: String, highlighted: Boolean = false, onClick: () -> kotlin.Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)
            .border(2.dp, if (highlighted) C.Ok else C.Line, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) { LisIcon(icon, tint, 24.dp) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

/** Bottom sheet asking whether to leave the lesson. */
@Composable
fun ExitSheet(remaining: Int, onStay: () -> kotlin.Unit, onQuit: () -> kotlin.Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color(0x8C1F1B2D)).clickable(MutableInteractionSource(), null, onClick = onStay))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color.White)
                .clickable(MutableInteractionSource(), null) {}.safeDrawingPadding().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.width(44.dp).height(5.dp).clip(CircleShape).background(C.Line))
            Box(Modifier.size(110.dp).clip(CircleShape).background(C.PrimaryLight), contentAlignment = Alignment.Center) { Fox(80.dp) }
            Text(stringResource(Res.string.lesson_quit_title), fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            val minutes = maxOf(1, (remaining * 15 + 59) / 60)
            Text(
                if (remaining > 0) pluralStringResource(Res.plurals.lesson_quit_left, remaining, remaining, minutes) else stringResource(Res.string.lesson_quit_text),
                color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
            Btn3D(stringResource(Res.string.lesson_quit_continue), Modifier.fillMaxWidth(), onClick = onStay)
            Text(stringResource(Res.string.lesson_quit_confirm), Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onQuit).padding(12.dp),
                color = C.BadDark, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
    }
}

/** Coloured header of the review and mistakes sessions (instead of the plain progress bar). */
@Composable
fun SessionHeader(kind: SessionKind, lc: LessonController, onClose: () -> kotlin.Unit) {
    val (bg, sub, label) = when (kind) {
        SessionKind.MISTAKES -> Triple(C.Bad, Color(0xFFF8D3DA), Res.string.session_header_mistakes)
        else -> Triple(C.Blue, Color(0xFFD3E0F6), Res.string.session_header_review)
    }
    Column(Modifier.fillMaxWidth().background(bg).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(LisIcons.Close, stringResource(Res.string.cd_close), tint = Color.White, onClick = onClose)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(label), color = sub, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                Text(stringResource(Res.string.session_header_count, minOf(lc.correct + 1, lc.total), lc.total), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
            }
            if (lc.heartsOn) {
                LisIcon(LisIcons.Heart, Color.White, 20.dp); Spacer(Modifier.width(4.dp))
                Text("${lc.hearts}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
            } else Text(stringResource(Res.string.session_header_no_hearts), Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 5.dp),
                color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(lc.progress.coerceIn(0f, 1f)).clip(CircleShape).background(Color.White))
        }
    }
}

/** Result of the review and mistakes sessions. */
@Composable
fun ReviewDoneScreen(app: AppController, r: LessonResult) {
    val mistakes = r.kind == ResultKind.MISTAKES
    val tomorrow = remember { app.dueByTomorrow() }
    MomentLayout(
        title = stringResource(if (mistakes) Res.string.review_done_mistakes else Res.string.review_done_title),
        text = pluralStringResource(Res.plurals.review_done_sub, r.tasks, r.tasks, r.firstTry),
        titleColor = if (mistakes) C.BadDark else Color(0xFF1F4E9E),
        illustration = { Badge(if (mistakes) C.BadLight else Color(0xFFE8EFFB), if (mistakes) C.Bad else C.Blue, LisIcons.Check) },
        buttons = { Btn3D(stringResource(Res.string.review_done_button), Modifier.fillMaxWidth()) { app.goHome(); app.tab = Tab.Train } },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            BigStat("+${r.xp}", "XP", C.Primary, Modifier.weight(1f))
            BigStat("${r.accuracy}%", stringResource(Res.string.done_stat_accuracy), C.Ok, Modifier.weight(1f))
        }
        InfoCard(
            Color(0xFFE8EFFB), Color(0xFF1F3A6E), LisIcons.Refresh,
            if (tomorrow > 0) pluralStringResource(Res.plurals.review_done_tomorrow, tomorrow, tomorrow) else stringResource(Res.string.review_done_tomorrow_none),
        )
    }
}

/** Empty state card: fox, title, text and an optional action. */
@Composable
fun EmptyState(title: String, text: String, action: String? = null, onAction: () -> kotlin.Unit = {}) {
    SectionCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(110.dp).clip(CircleShape).background(C.PrimaryLight), contentAlignment = Alignment.Center) { Fox(80.dp) }
            Text(title, fontWeight = FontWeight.Black, fontSize = 20.sp, textAlign = TextAlign.Center)
            Text(text, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
            if (action != null) Btn3D(action, Modifier.fillMaxWidth().padding(top = 6.dp), onClick = onAction)
        }
    }
}

/** Loading placeholder shaped like the Learn tab, so the start never shows an empty screen. */
@Composable
fun HomeSkeleton() {
    val pulse by rememberInfiniteTransition().animateFloat(0.45f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse))
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().padding(20.dp).alpha(pulse), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Bone(40.dp, 40.dp, CircleShape)
            Spacer(Modifier.weight(1f))
            Bone(70.dp, 32.dp); Spacer(Modifier.width(8.dp)); Bone(70.dp, 32.dp)
        }
        Bone(null, 150.dp, RoundedCornerShape(24.dp))
        Bone(180.dp, 24.dp)
        repeat(4) { i ->
            Row(Modifier.fillMaxWidth().padding(start = (if (i % 2 == 0) 40 else 140).dp)) { Bone(76.dp, 76.dp, CircleShape) }
        }
        Spacer(Modifier.weight(1f))
        Text(stringResource(Res.string.loading_progress), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Bone(width: Dp?, height: Dp, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp)) {
    Box((if (width == null) Modifier.fillMaxWidth() else Modifier.width(width)).height(height).clip(shape).background(C.Line))
}
