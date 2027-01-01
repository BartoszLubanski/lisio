package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.PlannedLevel
import pl.lisio.app.model.explainedIn
import pl.lisio.app.resources.*

/**
 * Choice of a course when none is chosen: after the first start of an old version, or in a language without a
 * course used before (ADR-0016).
 */
@Composable
fun CoursePickerScreen(app: AppController) {
    var plan by remember { mutableStateOf<PlannedLevel?>(null) }
    plan?.let { return CoursePlanScreen(it, onBack = { plan = null }) }
    PicturePage("countries", buttons = {}) {
        PageHeading(stringResource(Res.string.course_pick_title), stringResource(Res.string.course_pick_sub))
        SpokenLanguageChoice(app) { app.learnIn(it) }
        CourseChoices(app)
        PlannedCourses { plan = it }
    }
}

/**
 * "Mówię po polsku" or "I speak English". It changes the texts of the whole app and the courses below it (ADR-0016).
 * It does not ask for a "language to learn in": people read that as the language they want to learn (#286).
 */
@Composable
fun SpokenLanguageChoice(app: AppController, onPick: (String) -> kotlin.Unit) {
    val shown = stringResource(Res.string.app_language)
    val option = @Composable { language: String, modifier: Modifier ->
        OptionCard(modifier, selected = shown == language, radius = 14.dp, onClick = { onPick(language) }) {
            Row(
                Modifier.fillMaxHeight().heightIn(min = 48.dp).padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LanguageFlag(language, 24.dp)
                Spacer(Modifier.width(7.dp))
                Text(LanguageNames.iSpeak(language), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
    }
    if (LocalDensity.current.fontScale >= LARGE_FONT) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            app.learningLanguages.forEach { option(it, Modifier.fillMaxWidth().height(IntrinsicSize.Min)) }
        }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
            app.learningLanguages.forEach { option(it, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}

/** The courses in the language of the app; empty while the texts are still loading. */
@Composable
fun coursesToChoose(app: AppController): List<CourseInfo> = app.availableCourses.explainedIn(stringResource(Res.string.app_language))

/** One card per available course; the current one is marked. Used by the picker, Profile and the sheet of the top bar. */
@Composable
fun CourseChoices(app: AppController) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        coursesToChoose(app).forEach { info ->
            CourseCard(app, info, selected = info.id == app.courseInfo.id && app.st.courseChosen) {
                app
                    .switchCourse(info.id)
            }
        }
    }
}

/** A course: the flags of both its languages, what it teaches, in which language, and how much of it there is. */
@Composable
fun CourseCard(app: AppController, info: CourseInfo, selected: Boolean, onClick: () -> kotlin.Unit) {
    OptionCard(Modifier.fillMaxWidth(), selected = selected, onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CourseFlag(info.language, info.from, 54.dp, if (selected) C.PrimaryLight else C.Surface)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(LanguageNames.name(info.language), fontWeight = FontWeight.Black, autoSize = WholeWords(18.sp), fontSize = 18.sp)
                    if (info.beta || !info.visible) Pill(stringResource(Res.string.course_beta), C.PrimaryLight, C.PrimaryDeep)
                }
                Text(
                    stringResource(Res.string.course_taught, LanguageNames.adverb(info.from)),
                    color = C.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Text(
                    info.unitsSoFar?.let { counted(Res.array.course_beta_units, it, it) }
                        ?: stringResource(Res.string.course_levels, info.ready(app.platform.debugBuild).joinToString(", ") { it.level }),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                if (info.beta) {
                    Text(
                        stringResource(Res.string.course_beta_why),
                        color = C.Muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (selected) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(C.Primary), contentAlignment = Alignment.Center) {
                    LisIcon(LisIcons.Check, Color.White, 16.dp)
                }
            } else {
                Box(Modifier.size(28.dp).clip(CircleShape).border(2.dp, C.Line, CircleShape))
            }
        }
    }
}
