package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.explainedIn
import pl.lisio.app.resources.*

/** Choice of a course when none is chosen: after the first start of an old version, or in a language without a course used before (ADR-0016). */
@Composable
fun CoursePickerScreen(app: AppController) {
    PicturePage("countries", buttons = {}) {
        PageHeading(stringResource(Res.string.course_pick_title), stringResource(Res.string.course_pick_sub))
        LearningLanguageChoice(app)
        CourseChoices(app)
    }
}

/** The language to learn in. It changes the texts of the whole app and the courses below it (ADR-0016). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearningLanguageChoice(app: AppController) {
    val shown = stringResource(Res.string.app_language)
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(Res.string.learning_language), fontWeight = FontWeight.Black)
        Text(stringResource(Res.string.learning_language_sub), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            app.learningLanguages.forEach { language -> ChoiceChip(LanguageNames.own(language), shown == language) { app.learnIn(language) } }
        }
    }
}

/** Badge colour per language (white text passes contrast). */
@Composable
private fun badgeColor(id: String) = when (id) {
    "en" -> C.Blue
    "es" -> C.Primary
    else -> C.Ink
}

/** The courses in the language of the app; empty while the texts are still loading. */
@Composable
fun coursesToChoose(app: AppController): List<CourseInfo> = app.availableCourses.explainedIn(stringResource(Res.string.app_language))

/** What a course has: its levels, or the number of units while the first level is being written. */
@Composable
fun CourseSize(app: AppController, info: CourseInfo) {
    Text(
        info.betaUnits?.let { counted(Res.array.course_beta_units, it, it) }
            ?: stringResource(Res.string.course_levels, info.ready(app.platform.debugBuild).joinToString(", ") { it.level }),
        color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp,
    )
}

/** One card per available course; the current one is marked. Used by the first-run picker and Profile. */
@Composable
fun CourseChoices(app: AppController) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        coursesToChoose(app).forEach { info ->
            val current = info.id == app.courseInfo.id
            OptionCard(Modifier.fillMaxWidth(), selected = current && app.st.courseChosen, onClick = { app.switchCourse(info.id) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(badgeColor(info.language)), contentAlignment = Alignment.Center) {
                        Text(info.language.uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(LanguageNames.name(info.language), fontWeight = FontWeight.Black, fontSize = 18.sp)
                        CourseSize(app, info)
                    }
                    if (info.beta || !info.visible) { Pill(stringResource(Res.string.course_beta), C.PrimaryLight, C.PrimaryDeep); Spacer(Modifier.width(8.dp)) }
                    if (current && app.st.courseChosen) Box(Modifier.size(28.dp).clip(CircleShape).background(C.Primary), contentAlignment = Alignment.Center) { LisIcon(LisIcons.Check, Color.White, 16.dp) }
                    else Box(Modifier.size(28.dp).clip(CircleShape).border(2.dp, C.Line, CircleShape))
                }
            }
        }
    }
}
