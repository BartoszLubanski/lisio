package pl.lisio.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Streak
import pl.lisio.app.resources.*

// Full-screen moments (#84): daily goal, streak saved, course complete, out of hearts, review result,
// plus the sheet asking before leaving, empty states and the loading skeleton.

@Composable
internal fun InfoCard(bg: Color, fg: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(bg).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
    val days = stringResource(Res.string.a11y_days_long).split(" ")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(C.Surface)
            .border(1.dp, C.Line, RoundedCornerShape(20.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        for (d in today - 6..today) {
            val done = (app.st.days[d]?.answers ?: 0) > 0
            val isToday = d == today
            val name = days.getOrElse(Streak.weekday(d)) { "" }
            val spoken = stringResource(if (done) Res.string.a11y_day_done else Res.string.a11y_day_empty, name)
            Column(
                Modifier.says(spoken),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(
                        if (done) {
                            C.Primary
                        } else if (isToday) {
                            C.PrimaryLight
                        } else {
                            C.Line
                        },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) LisIcon(if (isToday) LisIcons.Flame else LisIcons.Check, Color.White, 18.dp)
                }
                Text(
                    names.getOrElse(Streak.weekday(d)) { "" },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isToday) C.PrimaryText else C.Muted,
                )
            }
        }
    }
}

/**
 * Full-screen moments before the [result] of a task, one after another: the level is finished, the daily goal is reached, new achievements.
 */
@Composable
fun Celebrate(app: AppController, levelDone: Boolean, rewards: Rewards?, result: @Composable () -> kotlin.Unit) {
    val moments = remember {
        buildList<@Composable (onContinue: () -> kotlin.Unit) -> kotlin.Unit> {
            if (levelDone) add { CourseCompleteScreen(app, it) }
            if (rewards?.goalHit == true) add { GoalReachedScreen(app, it) }
            rewards?.achievements?.forEach { id -> add { AchievementUnlockedScreen(app, id, it) } }
        }
    }
    var shown by remember { mutableStateOf(0) }
    val moment = moments.getOrNull(shown)
    if (moment == null) result() else key(shown) { moment { shown++ } }
}

@Composable
fun GoalReachedScreen(app: AppController, onContinue: () -> kotlin.Unit) {
    val st = app.st
    PicturePage(
        ScreenArt.place(app),
        mark = { PageMark(LisIcons.Flame, C.Primary) },
        buttons = {
            Btn3D(stringResource(Res.string.moment_keep_learning), Modifier.fillMaxWidth(), onClick = onContinue)
            GhostBtn(stringResource(Res.string.moment_enough_today), Modifier.fillMaxWidth()) { app.goHome() }
        },
    ) {
        PageHeading(
            counted(Res.array.moment_streak_days, st.streak, st.streak),
            stringResource(Res.string.moment_goal_done, st.dayXp, st.goal),
            C.PrimaryText,
        )
        WeekRow(app)
        InfoCard(C.BlueLight, C.BlueDeep, LisIcons.Snow, stringResource(Res.string.moment_freezes_have, st.freezes, Streak.MAX_FREEZES))
    }
}

/** Shown on start when a streak freeze saved the streak (replaces the old toast). */
@Composable
fun StreakSavedScreen(app: AppController) {
    val st = app.st
    val toNext = Streak.FREEZE_EVERY - st.streak % Streak.FREEZE_EVERY
    PicturePage(
        ScreenArt.place(app),
        mark = { PageMark(LisIcons.Snow, C.Blue) },
        buttons = { Btn3D(stringResource(Res.string.moment_do_today), Modifier.fillMaxWidth()) { app.streakSaved = false } },
    ) {
        PageHeading(
            stringResource(Res.string.moment_streak_saved_title),
            counted(Res.array.moment_streak_saved_text, st.streak, st.streak),
            C.BlueText,
        )
        WeekRow(app)
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                repeat(Streak.MAX_FREEZES) { i ->
                    LisIcon(LisIcons.Snow, if (i < st.freezes) C.BlueText else C.Line, 28.dp)
                    Spacer(Modifier.width(4.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (st.freezes < Streak.MAX_FREEZES) {
                        counted(Res.array.moment_freezes_left, toNext, st.freezes, Streak.MAX_FREEZES, toNext)
                    } else {
                        stringResource(Res.string.moment_freezes_have, st.freezes, Streak.MAX_FREEZES)
                    },
                    color = C.Text,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

/** Shown instead of the app when a newer version saved the progress: an empty course would look like lost progress (#170). */
@Composable
fun UpdateAppScreen() {
    PicturePage(ScreenArt.REVIEW, mark = { PageMark(LisIcons.Refresh, C.Primary) }, buttons = {}) {
        PageHeading(stringResource(Res.string.update_title), stringResource(Res.string.update_text))
    }
}

@Composable
fun CourseCompleteScreen(app: AppController, onContinue: () -> kotlin.Unit) {
    val c = app.course
    val st = app.st
    val next = app.nextLevel
    val words = c?.let { course -> Memory.levelKeys(st, course).count { Memory.kindOf(it) == 'w' } } ?: 0
    PicturePage(
        ScreenArt.PASSED,
        buttons = {
            if (next != null) {
                Btn3D(stringResource(Res.string.moment_course_next, next), Modifier.fillMaxWidth()) {
                    app.store.update { it.withLevel(next) }
                    app.goHome()
                }
            }
            GhostBtn(stringResource(Res.string.moment_course_review, st.level), Modifier.fillMaxWidth(), onClick = onContinue)
        },
    ) {
        Tag(stringResource(Res.string.moment_course_tag, LanguageNames.name(app.courseInfo.language), st.level), C.OkText)
        PageHeading(
            stringResource(Res.string.moment_course_title),
            stringResource(Res.string.moment_course_text, c?.units?.size ?: 0),
            C.PrimaryText,
        )
        StatGrid(
            listOf(
                Stat("$words", counted(Res.array.moment_stat_words, words), C.OkText),
                Stat("${st.lessons}", counted(Res.array.profile_stat_lessons, st.lessons), C.BlueText),
                Stat("${st.streak}", counted(Res.array.profile_stat_streak, st.streak), C.PrimaryText),
            ),
        )
    }
}

@Composable
fun OutOfHeartsScreen(app: AppController, lc: LessonController) {
    PicturePage(
        ScreenArt.of(app, lc.mode),
        mark = { PageMark(LisIcons.Heart, C.Bad) },
        buttons = { GhostBtn(stringResource(Res.string.lesson_quit_confirm), Modifier.fillMaxWidth()) { app.goHome() } },
    ) {
        PageHeading(stringResource(Res.string.lesson_no_hearts_title), stringResource(Res.string.lesson_no_hearts_text))
        HeartOption(
            LisIcons.Refresh,
            stringResource(Res.string.lesson_retry),
            stringResource(Res.string.hearts_retry_sub),
            highlighted = true,
        ) {
            lc.outOfHearts = false
            lc.restart()
        }
        HeartOption(LisIcons.Heart, stringResource(Res.string.hearts_turn_off), stringResource(Res.string.hearts_turn_off_sub)) {
            lc
                .continueWithoutHearts()
        }
        Text(
            stringResource(Res.string.hearts_next_lesson),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HeartOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    sub: String,
    highlighted: Boolean = false,
    onClick: () -> kotlin.Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(C.Surface)
            .border(2.dp, if (highlighted) C.Ok else C.Line, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(if (highlighted) C.OkLight else C.Soft),
            contentAlignment = Alignment.Center,
        ) {
            LisIcon(icon, if (highlighted) C.OkDeep else C.Muted, 24.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

/** Bottom sheet that asks before an unfinished lesson, test or conversation is lost ([AppController.leaveQuestion]). */
@Composable
fun LeaveSheet(app: AppController) {
    val task = app.leaveQuestion ?: return
    val text: String
    val goOn: StringResource
    val leave: StringResource
    when (task) {
        is LessonController -> {
            val remaining = task.total - task.correct
            val minutes = maxOf(1, (remaining * 15 + 59) / 60)
            text = if (remaining > 0) {
                counted(Res.array.lesson_quit_left, remaining, remaining, minutes)
            } else {
                stringResource(Res.string.lesson_quit_text)
            }
            goOn = Res.string.lesson_quit_continue
            leave = Res.string.lesson_quit_confirm
        }
        is SpeedSession -> {
            text = stringResource(Res.string.speed_quit_text)
            goOn = Res.string.speed_quit_continue
            leave =
                Res.string.speed_quit_confirm
        }
        is ExamSession -> {
            text = stringResource(Res.string.exam_quit_text)
            goOn = Res.string.exam_quit_continue
            leave =
                Res.string.exam_quit_confirm
        }
        else -> {
            text = stringResource(Res.string.situation_quit_text)
            goOn = Res.string.situation_quit_continue
            leave =
                Res.string.situation_quit_confirm
        }
    }
    Sheet({ app.stay() }) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(
                start = 24.dp,
                end = 24.dp,
                top = 22.dp,
                bottom = 10.dp,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(92.dp).clip(CircleShape).background(C.PrimaryLight), contentAlignment = Alignment.Center) { Fox(66.dp) }
            Text(
                stringResource(Res.string.lesson_quit_title),
                Modifier.asHeading(),
                fontSize = 24.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Text(text, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Btn3D(stringResource(goOn), Modifier.fillMaxWidth()) { app.stay() }
            Text(
                stringResource(leave),
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { app.goHome() }.padding(12.dp),
                color = C.BadDeep,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Header of the review and mistakes sessions: the name of the session and how far it is. */
@Composable
fun SessionHeader(kind: SessionKind, lc: LessonController, onClose: () -> kotlin.Unit) {
    val mistakes = kind == SessionKind.MISTAKES
    Column(
        Modifier.inTheMiddle(LESSON_WIDTH).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(LisIcons.Close, stringResource(Res.string.cd_close), onClick = onClose)
            Text(
                stringResource(if (mistakes) Res.string.session_header_mistakes else Res.string.session_header_review),
                Modifier.weight(1f).padding(horizontal = 8.dp),
                color = if (mistakes) C.BadText else C.BlueText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                stringResource(Res.string.session_header_count, minOf(lc.correct + 1, lc.total), lc.total),
                color = C.Muted,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            if (lc.heartsOn) {
                Spacer(Modifier.width(12.dp))
                Hearts(lc.hearts)
            }
        }
        ProgressBar(
            lc.progress,
            Modifier.fillMaxWidth(),
            color = if (mistakes) C.BadText else C.OkText,
            name = stringResource(Res.string.a11y_progress),
            height = 10.dp,
        )
    }
}

/** Result of the review and mistakes sessions. */
@Composable
fun ReviewDoneScreen(app: AppController, r: LessonResult) {
    val mistakes = r.kind == ResultKind.MISTAKES
    val due = remember { app.dueCount() }
    val tomorrow = remember { app.dueByTomorrow() }
    PicturePage(
        r.art,
        mark = { PageMark(LisIcons.Check, C.Ok) },
        buttons = {
            Btn3D(stringResource(Res.string.review_done_button), Modifier.fillMaxWidth()) {
                app.goHome()
                app.tab = Tab.Train
            }
        },
    ) {
        PageHeading(
            stringResource(if (mistakes) Res.string.review_done_mistakes else Res.string.review_done_title),
            counted(Res.array.review_done_sub, r.tasks, r.tasks, r.firstTry),
        )
        ResultStats(r)
        r.memory?.let { (before, after) -> MemoryChange(before, after) }
        InfoCard(
            C.BlueLight,
            C.BlueDeep,
            LisIcons.Refresh,
            when {
                Planner.backlog(due) -> stringResource(Res.string.done_due_backlog)
                due > 0 -> stringResource(Res.string.done_due_left, due) // these wait today, not tomorrow
                tomorrow > 0 -> counted(Res.array.review_done_tomorrow, tomorrow, tomorrow)
                else -> stringResource(Res.string.review_done_tomorrow_none)
            },
        )
    }
}

/** Loading placeholder shaped like the Learn tab, so the start never shows an empty screen. */
@Composable
fun HomeSkeleton() {
    val shade by pulse(0.45f, 1f)
    Column(
        Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().padding(20.dp).alpha(shade),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Bone(40.dp, 40.dp, CircleShape)
            Spacer(Modifier.weight(1f))
            Bone(70.dp, 32.dp)
            Spacer(Modifier.width(8.dp))
            Bone(70.dp, 32.dp)
        }
        Bone(null, 150.dp, RoundedCornerShape(24.dp))
        Bone(180.dp, 24.dp)
        repeat(4) { i ->
            Row(Modifier.fillMaxWidth().padding(start = (if (i % 2 == 0) 40 else 140).dp)) { Bone(76.dp, 76.dp, CircleShape) }
        }
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(Res.string.loading_progress),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Bone(width: Dp?, height: Dp, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp)) {
    Box((if (width == null) Modifier.fillMaxWidth() else Modifier.width(width)).height(height).clip(shape).background(C.Line))
}
