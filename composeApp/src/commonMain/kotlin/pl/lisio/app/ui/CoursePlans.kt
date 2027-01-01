package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.CoursePlan
import pl.lisio.app.model.PlannedLevel
import pl.lisio.app.platform.PlatformBackHandler
import pl.lisio.app.resources.*

// Courses that do not exist yet (ADR-0018): a list below the real ones, and the topics of each. Nothing here can be learned or chosen.

/** The planned courses for somebody who learns in the language of the app. */
@Composable
fun PlannedCourses(onOpen: (PlannedLevel) -> kotlin.Unit) {
    val language = stringResource(Res.string.app_language)
    val planned = CourseCatalog.planned.filter { it.from == language }
    if (planned.isEmpty()) return // the texts are still loading
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.plan_list_title), Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text(
            stringResource(Res.string.plan_list_sub),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            lineHeight = 17.sp,
        )
        planned.forEach { PlannedCard(it) { onOpen(it) } }
    }
}

@Composable
private fun PlannedCard(level: PlannedLevel, onClick: () -> kotlin.Unit) {
    OptionCard(Modifier.fillMaxWidth(), line = 1.dp, onClick = onClick) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            CourseFlag(level.language, level.from, 42.dp, C.Surface)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(planName(level), fontWeight = FontWeight.Black, autoSize = WholeWords(16.sp), fontSize = 16.sp)
                Text(planSize(level), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
        }
    }
}

/** At the end of the path: what the rest of [level] of the same course will teach, or nothing when there is no plan. */
@Composable
internal fun PlanButton(app: AppController, level: String?) {
    val plan = CourseCatalog.planned.firstOrNull { it.course == app.courseInfo.id && it.level == level } ?: return
    Btn3D(stringResource(Res.string.plan_open, plan.level), Modifier.fillMaxWidth()) { app.nav.open(Screen.Plan(plan)) }
}

/** "German A1". */
@Composable
internal fun planName(level: PlannedLevel) = "${LanguageNames.name(level.language)} ${level.level}"

@Composable
private fun planSize(level: PlannedLevel): String {
    val units = counted(Res.array.plan_units, PlannedLevel.UNITS, PlannedLevel.UNITS)
    return if (level.ready == 0) units else units + stringResource(Res.string.plan_units_ready, level.ready)
}

/** The path of a course that does not exist yet: its sections and topics, without lessons. */
@Composable
fun CoursePlanScreen(level: PlannedLevel, onBack: () -> kotlin.Unit) {
    PlatformBackHandler(enabled = true, onBack)
    val plan by produceState<CoursePlan?>(null, level) {
        value = Json.decodeFromString(CoursePlan.serializer(), Res.readBytes(level.file).decodeToString())
    }
    CoursePlanScreen(level, plan, onBack)
}

@Composable
internal fun CoursePlanScreen(level: PlannedLevel, plan: CoursePlan?, onBack: () -> kotlin.Unit) {
    Column(
        Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().wrapContentWidth().widthIn(max = 640.dp).fillMaxWidth(),
    ) {
        BackHeader(planName(level), planSize(level), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlanNote(level)
            var number = 0
            plan?.sections?.forEach { section ->
                MapSection(section.title, first = number == 0)
                section.units.forEach { PlannedUnit(++number, it, ready = number <= level.ready) }
            }
        }
    }
}

/** Says first of all that there is nothing to learn here yet. */
@Composable
private fun PlanNote(level: PlannedLevel) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.PrimaryLight).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LisIcon(LisIcons.Star, C.PrimaryDeep, 24.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            if (level.ready == 0) stringResource(Res.string.plan_note) else stringResource(Res.string.plan_note_started, level.ready),
            color = C.PrimaryDeep,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = 19.sp,
        )
    }
}

@Composable
private fun PlannedUnit(number: Int, unit: CoursePlan.Topic, ready: Boolean) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(C.Surface)
            .border(1.dp, C.Line, shape)
            .padding(start = 9.dp, top = 9.dp, bottom = 9.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopicCover(unit.cover, Modifier.size(84.dp, 58.dp), corner = 13.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("$number · ${unit.title}", fontWeight = FontWeight.Black, autoSize = WholeWords(16.sp), fontSize = 16.sp)
            Text(unit.topic, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp)
        }
        if (ready) {
            Spacer(Modifier.width(8.dp))
            Pill(stringResource(Res.string.plan_unit_ready), C.PrimaryLight, C.PrimaryDeep)
        }
    }
}
