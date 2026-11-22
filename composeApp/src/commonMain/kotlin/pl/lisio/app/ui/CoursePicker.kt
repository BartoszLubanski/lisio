package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
        Modifier.fillMaxSize().background(Color.White).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("🦊", fontSize = 80.sp)
        Title(stringResource(Res.string.course_pick_title))
        Text(stringResource(Res.string.course_pick_sub), color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 20.dp))
        CourseChoices(app)
    }
}

/** One card per available course; the current one is marked. Used by the first-run picker and Profile. */
@Composable
fun CourseChoices(app: AppController) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        app.availableCourses.forEach { info ->
            val current = info.id == app.courseInfo.id
            OptionCard(Modifier.fillMaxWidth(), selected = current && app.st.courseChosen, onClick = { app.switchCourse(info.id) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(info.flag, fontSize = 30.sp)
                    Spacer(Modifier.width(12.dp))
                    Text(LanguageNames.name(info.id), fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    if (!info.visible) Pill(stringResource(Res.string.course_beta), C.PrimaryLight, C.Primary)
                }
            }
        }
    }
}
