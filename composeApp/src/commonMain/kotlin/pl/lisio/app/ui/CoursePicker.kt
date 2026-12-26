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
import pl.lisio.app.model.explainedFirst
import pl.lisio.app.resources.*

/** First-run choice of the target language (shown only when more than one course is available, ADR-0012). */
@Composable
fun CoursePickerScreen(app: AppController) {
    PicturePage("countries", buttons = {}) {
        PageHeading(stringResource(Res.string.course_pick_title), stringResource(Res.string.course_pick_sub))
        CourseChoices(app)
    }
}

/** Badge colour per language (white text passes contrast). */
@Composable
private fun badgeColor(id: String) = when (id) {
    "en" -> C.Blue
    "es" -> C.Primary
    else -> C.Ink
}

/** The courses to choose from, those explained in the language of the interface first. */
@Composable
fun coursesToChoose(app: AppController): List<CourseInfo> = app.availableCourses.explainedFirst(stringResource(Res.string.app_language))

/** "Explained in Polish": said before the learner starts, when the course is explained in another language than the interface (ADR-0015). */
@Composable
fun ExplainedIn(info: CourseInfo) {
    val shown = stringResource(Res.string.app_language)
    if (shown.isEmpty() || shown == info.from) return // empty = the texts are still loading
    Text(stringResource(Res.string.course_explained, LanguageNames.adverb(info.from)), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
                        Text(stringResource(Res.string.course_levels, info.ready(app.platform.debugBuild).joinToString(", ") { it.level }), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        ExplainedIn(info)
                    }
                    if (!info.visible) { Pill(stringResource(Res.string.course_beta), C.PrimaryLight, C.PrimaryDeep); Spacer(Modifier.width(8.dp)) }
                    if (current && app.st.courseChosen) Box(Modifier.size(28.dp).clip(CircleShape).background(C.Primary), contentAlignment = Alignment.Center) { LisIcon(LisIcons.Check, Color.White, 16.dp) }
                    else Box(Modifier.size(28.dp).clip(CircleShape).border(2.dp, C.Line, CircleShape))
                }
            }
        }
    }
}
