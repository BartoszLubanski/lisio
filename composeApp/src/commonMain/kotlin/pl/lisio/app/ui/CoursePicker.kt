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
import pl.lisio.app.resources.*

/** First-run choice of the target language (shown only when more than one course is available, ADR-0012). */
@Composable
fun CoursePickerScreen(app: AppController) {
    Column(
        Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Fox(96.dp)
        Title(stringResource(Res.string.course_pick_title))
        Text(stringResource(Res.string.course_pick_sub), color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 20.dp))
        CourseChoices(app)
    }
}

/** Badge colour per language (flag-inspired, white text passes contrast). */
@Composable
private fun badgeColor(id: String) = when (id) {
    "en" -> Color(0xFF1F3A8A)
    "es" -> Color(0xFFB4232F)
    else -> C.Ink
}

/** One card per available course; the current one is marked. Used by the first-run picker and Profile. */
@Composable
fun CourseChoices(app: AppController) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        app.availableCourses.forEach { info ->
            val current = info.id == app.courseInfo.id
            OptionCard(Modifier.fillMaxWidth(), selected = current && app.st.courseChosen, onClick = { app.switchCourse(info.id) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(badgeColor(info.id)), contentAlignment = Alignment.Center) {
                        Text(info.id.uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(LanguageNames.name(info.id), fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text(stringResource(Res.string.course_levels, info.levels.joinToString(", ") { it.level }), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    if (!info.visible) { Pill(stringResource(Res.string.course_beta), C.PrimaryLight, C.Primary); Spacer(Modifier.width(8.dp)) }
                    if (current && app.st.courseChosen) Box(Modifier.size(28.dp).clip(CircleShape).background(C.Primary), contentAlignment = Alignment.Center) { LisIcon(LisIcons.Check, Color.White, 16.dp) }
                    else Box(Modifier.size(28.dp).clip(CircleShape).border(2.dp, C.Line, CircleShape))
                }
            }
        }
    }
}
