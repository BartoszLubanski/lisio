package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.PlannedLevel
import pl.lisio.app.resources.*

/**
 * First-run flow (#81): welcome → own language and course → daily goal → reminder. Only the language is saved at once, because everything
 * after it is written in it (ADR-0016); the rest at the end. The placement test is then offered on the Learn tab. Shown once
 * (`AppState.onboarded`).
 */
@Composable
fun OnboardingScreen(app: AppController) {
    var index by remember { mutableStateOf(-1) } // -1 = the welcome screen
    var picked by remember { mutableStateOf(app.courseInfo.id) }
    var plan by remember { mutableStateOf<PlannedLevel?>(null) } // opened to look at, over the choice of a course
    var goal by remember { mutableStateOf(20) }
    var hour by remember { mutableStateOf(18) }
    val reminderTitle = stringResource(Res.string.reminder_title)
    val reminderBody = stringResource(Res.string.reminder_body)
    val courses = coursesToChoose(app)
    val course = courses.firstOrNull { it.id == picked } ?: courses.firstOrNull() // another language has other courses
    // desktop and web have no reminders, so there is nothing to ask about (#198)
    val steps = listOfNotNull(Step.COURSE, Step.GOAL, Step.REMINDER.takeIf { app.platform.reminders.available })

    fun finish(reminder: Boolean) {
        app.store.update {
            it.copy(
                goal = goal,
                reminder = reminder && app.platform.reminders.available,
                reminderHour = hour,
                onboarded = true,
                courseChosen = true,
                course = course?.id ?: it.course,
            )
        }
        app.applyReminder(reminderTitle, reminderBody)
    }
    fun next() {
        if (index < steps.lastIndex) index++ else finish(false)
    }

    plan?.let { return CoursePlanScreen(it, onBack = { plan = null }) }
    val step = steps.getOrNull(index)
    if (step == null) {
        Welcome(courses) { index = 0 }
        return
    }
    Column(
        Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth().padding(
            horizontal = 20.dp,
            vertical = 16.dp,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
            IconAction(LisIcons.ChevronLeft, stringResource(Res.string.cd_previous)) { index-- }
            Spacer(Modifier.width(8.dp))
            ProgressBar((index + 1f) / steps.size, Modifier.weight(1f), height = 10.dp, name = stringResource(Res.string.a11y_progress))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(Res.string.onb_step, index + 1, steps.size),
                color = C.Muted,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
            )
        }
        when (step) {
            Step.COURSE -> StepPage(
                stringResource(Res.string.course_pick_title),
                stringResource(Res.string.course_pick_sub),
                Res.string.onb_next,
                ::next,
            ) {
                SpokenLanguageChoice(app) { language -> app.store.update { it.copy(language = language) } }
                courses.forEach { info -> CourseCard(app, info, selected = info == course) { picked = info.id } }
                PlannedCourses { plan = it }
            }
            Step.GOAL -> StepPage(
                stringResource(Res.string.onb_goal_title),
                stringResource(Res.string.onb_goal_hint),
                Res.string.onb_next,
                ::next,
            ) {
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
                        Text("$xp XP", color = if (goal == xp) C.PrimaryDeep else C.Muted, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
            }
            Step.REMINDER -> StepPage(
                stringResource(Res.string.onb_reminder_title),
                stringResource(Res.string.onb_reminder_text),
                Res.string.onb_reminder_on,
                { finish(true) },
                secondary = Res.string.onb_not_now,
                onSecondary = { finish(false) },
            ) {
                listOf(
                    8 to Res.string.onb_time_morning,
                    12 to Res.string.onb_time_noon,
                    18 to Res.string.onb_time_after_work,
                    21 to Res.string.onb_time_evening,
                ).forEach { (h, label) ->
                    Choice(selected = hour == h, onClick = { hour = h }) {
                        Text(stringResource(label), Modifier.weight(1f), fontWeight = FontWeight.Black, fontSize = 17.sp)
                        Text("$h:00", color = if (hour == h) C.PrimaryDeep else C.Muted, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

private enum class Step { COURSE, GOAL, REMINDER }

/** "Hello" in the languages the learner can choose. */
private val GREETINGS = mapOf("en" to "Hello", "es" to "¡Hola!", "pl" to "Cześć!")

@Composable
private fun Welcome(courses: List<CourseInfo>, onStart: () -> Unit) {
    PicturePage(
        "scene-town",
        share = .5f,
        mark = {
            Box(
                Modifier.size(92.dp).clip(CircleShape).background(C.Ground).padding(5.dp).clip(CircleShape).background(C.PrimaryLight),
                contentAlignment = Alignment.Center,
            ) { Fox(62.dp) }
        },
        overlay = {
            val greetings = courses.mapNotNull { GREETINGS[it.language] }
            greetings.getOrNull(0)?.let {
                Bubble(it, C.Blue, Color.White, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 24.dp, top = 20.dp))
            }
            greetings.getOrNull(1)?.let {
                Bubble(it, C.Ok, Color.White, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 24.dp, top = 44.dp))
            }
        },
        buttons = { Btn3D(stringResource(Res.string.onb_start), Modifier.fillMaxWidth(), onClick = onStart) },
    ) {
        Spacer(Modifier.height(4.dp))
        PageHeading(stringResource(Res.string.onb_welcome_title), stringResource(Res.string.onb_welcome_text))
    }
}

@Composable
private fun Bubble(text: String, bg: Color, fg: Color, modifier: Modifier) {
    Text(
        text,
        modifier.clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 14.dp, vertical = 8.dp),
        color = fg,
        fontWeight = FontWeight.Black,
        fontSize = 18.sp,
    )
}

@Composable
private fun ColumnScope.StepPage(
    title: String,
    sub: String,
    button: StringResource,
    onNext: () -> Unit,
    secondary: StringResource? = null,
    onSecondary: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(bottom = 20.dp)) {
        Fox(64.dp)
        Spacer(Modifier.width(10.dp))
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                .background(C.Surface)
                .border(1.dp, C.Line, RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                .padding(12.dp),
        ) {
            Text(title, fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
    Btn3D(stringResource(button), Modifier.fillMaxWidth(), onClick = onNext)
    if (secondary != null) {
        Text(
            stringResource(secondary),
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onSecondary).padding(14.dp),
            color = C.Muted,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Choice(selected: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) C.PrimaryLight else C.Surface)
            .border(2.dp, if (selected) C.Primary else C.Line, RoundedCornerShape(18.dp))
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
