package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.*

/**
 * First-run flow (#81): welcome → course → daily goal → reminder. Settings are saved at the end;
 * the placement test is then offered on the Learn tab. Shown once (`AppState.onboarded`).
 */
@Composable
fun OnboardingScreen(app: AppController) {
    var step by remember { mutableStateOf(0) }
    var course by remember { mutableStateOf(app.courseInfo.id) }
    var goal by remember { mutableStateOf(20) }
    var hour by remember { mutableStateOf(18) }
    val reminderTitle = stringResource(Res.string.reminder_title)
    val reminderBody = stringResource(Res.string.reminder_body)
    val courses = app.availableCourses
    val steps = if (courses.size > 1) listOf(1, 2, 3) else listOf(2, 3) // step ids after the welcome screen

    fun finish(reminder: Boolean) {
        app.store.update {
            this.goal = goal
            this.reminder = reminder && app.platform.reminders.available
            reminderHour = hour
            onboarded = true
            courseChosen = true
        }
        app.applyReminder(reminderTitle, reminderBody)
        if (course != app.courseInfo.id) app.switchCourse(course)
    }

    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
        if (step > 0) {
            val index = steps.indexOf(step)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
                IconAction(LisIcons.ChevronLeft, stringResource(Res.string.cd_previous)) { step = steps.getOrNull(index - 1) ?: 0 }
                Spacer(Modifier.width(8.dp))
                ProgressBar((index + 1f) / steps.size, Modifier.weight(1f), color = C.Primary, height = 10.dp)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(Res.string.onb_step, index + 1, steps.size), color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
        when (step) {
            0 -> Welcome { step = steps.first() }
            1 -> StepPage(stringResource(Res.string.course_pick_title), stringResource(Res.string.course_pick_sub), Res.string.onb_next, { step = 2 }) {
                courses.forEach { info ->
                    Choice(selected = course == info.id, onClick = { course = info.id }) {
                        Text(LanguageNames.name(info.id), fontWeight = FontWeight.Black, fontSize = 18.sp)
                    }
                }
            }
            2 -> StepPage(stringResource(Res.string.onb_goal_title), stringResource(Res.string.onb_goal_hint), Res.string.onb_next, { step = 3 }) {
                listOf(
                    Triple(10, Res.string.onb_goal_casual, Res.string.onb_goal_casual_sub),
                    Triple(20, Res.string.onb_goal_regular, Res.string.onb_goal_regular_sub),
                    Triple(30, Res.string.onb_goal_serious, Res.string.onb_goal_serious_sub),
                    Triple(50, Res.string.onb_goal_intense, Res.string.onb_goal_intense_sub),
                ).forEach { (xp, title, sub) ->
                    Choice(selected = goal == xp, onClick = { goal = xp }) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(title), fontWeight = FontWeight.Black, fontSize = 17.sp)
                            Text(stringResource(sub), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Text("$xp XP", color = if (goal == xp) C.PrimaryDark else C.Muted, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
            }
            else -> StepPage(stringResource(Res.string.onb_reminder_title), stringResource(Res.string.onb_reminder_text), Res.string.onb_reminder_on, { finish(true) },
                secondary = Res.string.onb_not_now, onSecondary = { finish(false) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(8 to Res.string.onb_time_morning, 12 to Res.string.onb_time_noon, 18 to Res.string.onb_time_after_work, 21 to Res.string.onb_time_evening).forEach { (h, label) ->
                        val on = hour == h
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) C.PrimaryLight else Color.White)
                                .border(2.dp, if (on) C.Primary else C.Line, RoundedCornerShape(14.dp)).clickable { hour = h }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$h:00", fontWeight = FontWeight.Black, fontSize = 16.sp, color = if (on) C.PrimaryDark else C.Text)
                            Text(stringResource(label), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = if (on) C.PrimaryDark else C.Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Welcome(onStart: () -> Unit) {
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(260.dp).clip(CircleShape).background(C.PrimaryLight), contentAlignment = Alignment.Center) { Fox(150.dp) }
        Bubble("Hello", C.Blue, Color.White, Modifier.align(Alignment.TopStart).padding(top = 40.dp))
        Bubble("¡Hola!", C.Ok, Color.White, Modifier.align(Alignment.TopEnd).padding(top = 70.dp))
        Bubble("Cześć", C.Gold, C.Text, Modifier.align(Alignment.BottomEnd).padding(bottom = 60.dp))
    }
    Text(stringResource(Res.string.onb_welcome_title), fontWeight = FontWeight.Black, fontSize = 30.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(stringResource(Res.string.onb_welcome_text), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp))
    Btn3D(stringResource(Res.string.onb_start), Modifier.fillMaxWidth(), onClick = onStart)
}

@Composable
private fun Bubble(text: String, bg: Color, fg: Color, modifier: Modifier) {
    Text(text, modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 14.dp, vertical = 8.dp), color = fg, fontWeight = FontWeight.Black, fontSize = 18.sp)
}

@Composable
private fun ColumnScope.StepPage(
    title: String, sub: String, button: StringResource, onNext: () -> Unit,
    secondary: StringResource? = null, onSecondary: () -> Unit = {}, content: @Composable ColumnScope.() -> Unit,
) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(bottom = 20.dp)) {
        Fox(64.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).background(Color.White).border(1.dp, C.Line, RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).padding(12.dp)) {
            Text(title, fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    Btn3D(stringResource(button), Modifier.fillMaxWidth(), onClick = onNext)
    if (secondary != null) Text(stringResource(secondary), Modifier.fillMaxWidth().clickable(onClick = onSecondary).padding(14.dp),
        color = C.Muted, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
}

@Composable
private fun Choice(selected: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (selected) Color(0xFFFFF7F1) else Color.White)
            .border(2.dp, if (selected) C.Primary else C.Line, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, content = content,
    )
}
