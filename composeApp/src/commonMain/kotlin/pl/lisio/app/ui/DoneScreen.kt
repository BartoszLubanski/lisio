package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.Planner
import pl.lisio.app.model.Word
import pl.lisio.app.resources.*

@Composable
fun DoneScreen(app: AppController, r: LessonResult) {
    r.placement?.let { (start, units) ->
        PlacementResultScreen(app, r, start, units)
        return
    }
    Celebrate(app, r.courseDone, Rewards(r.xp, r.goalHit, r.achievements)) { TaskResult(app, r) }
}

@Composable
private fun TaskResult(app: AppController, r: LessonResult) {
    r.speed?.let {
        SpeedRoundDone(app, r, it)
        return
    }
    if (r.kind != ResultKind.LESSON) {
        ReviewDoneScreen(app, r)
        return
    }
    val plan = remember { app.plan() } // daily planner: suggest the next best step right away
    val next = nextStepLabel(app, plan)
    PicturePage(
        r.art,
        buttons = {
            if (next != null) {
                Btn3D(next, Modifier.fillMaxWidth()) { app.startPlan(plan) }
                GhostBtn(stringResource(Res.string.done_back_to_path), Modifier.fillMaxWidth()) { app.goHome() }
            } else {
                Btn3D(stringResource(Res.string.common_next), Modifier.fillMaxWidth()) { app.goHome() }
            }
        },
    ) {
        PageHeading(r.title.resolve(), r.sub.resolve())
        ResultStats(r)
        if (r.cando.isNotEmpty()) {
            SectionCard {
                Text(
                    stringResource(if (r.candoConfirmed) Res.string.done_cando else Res.string.done_cando_later),
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                r.cando.forEach {
                    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        CanDoMark(r.candoConfirmed)
                        Spacer(Modifier.width(8.dp))
                        Text(it, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
        if (r.words.isNotEmpty()) NewWords(app, r.words)
        if (next == null) {
            Text(stringResource(Res.string.done_rest), color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun nextStepLabel(app: AppController, p: Plan): String? {
    val units = app.known.units
    return when (p) {
        is Plan.Review -> if (Planner.backlog(p.due)) {
            stringResource(Res.string.done_next_review_backlog)
        } else {
            stringResource(Res.string.done_next_review_count, p.due)
        }
        is Plan.Lesson -> stringResource(
            Res.string.done_next_lesson,
            units.getOrNull(p.unit)?.title ?: stringResource(Res.string.done_next_lesson_fallback),
            stringResource(LESSON_NAMES[p.lesson]),
        )
        Plan.Rest -> null
        is Plan.Check -> stringResource(Res.string.check_title, units.getOrNull(p.unit)?.title.orEmpty())
        is Plan.CatchUp -> stringResource(Res.string.catch_up_title)
        Plan.Exam -> stringResource(Res.string.exam_final_title, app.st.level)
        Plan.LevelDone -> stringResource(Res.string.done_next_review)
    }
}

/** Points, accuracy and time of a finished lesson or practice. */
@Composable
internal fun ResultStats(r: LessonResult) = StatGrid(
    listOf(
        Stat("+${r.xp}", stringResource(Res.string.done_stat_xp), C.PrimaryText),
        Stat("${r.accuracy}%", stringResource(Res.string.done_stat_accuracy), C.OkText),
        Stat("${r.seconds / 60}:${(r.seconds % 60).toString().padStart(2, '0')}", stringResource(Res.string.done_stat_time), C.BlueText),
    ),
)

/** Words met for the first time in the lesson; a tap says the word. */
@Composable
private fun NewWords(app: AppController, words: List<Word>) {
    SectionCard {
        Text(
            stringResource(Res.string.done_new_words),
            fontWeight = FontWeight.Black,
            fontSize = 17.sp,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        WordStrip(words, app.platform.debugBuild) { app.platform.tts.speak(words[it].text) }
    }
}

/** A green tick for a confirmed "I can…", a dot for one that still waits for its check. */
@Composable
internal fun CanDoMark(confirmed: Boolean) {
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        if (confirmed) LisIcon(LisIcons.Check, C.Ok, 20.dp) else Box(Modifier.size(7.dp).clip(CircleShape).background(C.Muted))
    }
}

/** Placement test result (#82): where the learner starts and what happened to the skipped units. */
@Composable
private fun PlacementResultScreen(app: AppController, r: LessonResult, start: Int, units: Int) {
    val c = app.course
    val art = c?.units?.getOrNull(start)?.cover ?: ScreenArt.PASSED
    PicturePage(
        art,
        buttons = {
            if (start in 1 until units) {
                Btn3D(stringResource(Res.string.placement_start_at, start + 1), Modifier.fillMaxWidth()) { app.startLesson(start, 0) }
                GhostBtn(stringResource(Res.string.placement_from_beginning), Modifier.fillMaxWidth()) { app.startLesson(0, 0) }
            } else {
                Btn3D(stringResource(Res.string.common_next), Modifier.fillMaxWidth()) { app.goHome() }
            }
        },
    ) {
        Tag(stringResource(Res.string.placement_result_label))
        PageHeading(r.title.resolve(), r.sub.resolve())
        if (start > 0) {
            SectionCard {
                listOf(Res.string.placement_point_passed, Res.string.placement_point_reviews, Res.string.placement_point_back).forEach {
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        LisIcon(LisIcons.Check, C.OkText, 20.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(it), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}
