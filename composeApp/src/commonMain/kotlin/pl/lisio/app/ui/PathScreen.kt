package pl.lisio.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.model.Course
import pl.lisio.app.resources.*

// The Learn tab (#144): a road through a landscape. It fills the screen; the next step waits in a slim bar below it.

/** Pieces of the path from top to bottom. */
private sealed interface PathItem {
    /** The landscape and the name of a section. */
    data class SectionStart(val section: Int) : PathItem
    data object Placement : PathItem
    data class Topic(val unit: Int) : PathItem

    /** Conversation and test of a section. */
    data class SectionEnd(val section: Int) : PathItem
    data object LevelEnd : PathItem
}

private fun pathItems(course: Course, placement: Boolean): List<PathItem> = buildList {
    course.sections.forEachIndexed { s, units ->
        add(PathItem.SectionStart(s))
        if (s == 0 && placement) add(PathItem.Placement)
        units.forEach { add(PathItem.Topic(it)) }
        add(PathItem.SectionEnd(s))
    }
    add(PathItem.LevelEnd)
}

private val SIGN_WIDTH = 480.dp

/** Keeps the houses and trees of a landscape in a low strip instead of the ground in front of them. */
private val HOUSES = BiasAlignment(0f, .4f)
private val NODE = 64.dp
private val NODE_NOW = 78.dp

/** [topInset] is the space covered by the top bar; the first landscape reaches under it. */
@Composable
fun PathTab(app: AppController, listState: LazyListState = rememberLazyListState(), topInset: Dp = 0.dp) {
    val course = app.course
    if (course == null) {
        Column(Modifier.fillMaxSize().padding(top = topInset).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SoonBox(LisIcons.Lock, stringResource(Res.string.path_level_title, app.st.level), stringResource(Res.string.path_level_wip)) {
                Btn3D(stringResource(Res.string.path_back_to_a1), Modifier.fillMaxWidth()) { app.store.update { it.withLevel("A1") } }
            }
        }
        return
    }
    val placement = app.courseInfo.complete && !app.st.placementDone && app.st.done.none { it.startsWith("${app.courseInfo.id}.") }
    val items = remember(course, placement) { pathItems(course, placement) }
    val colors = landscape
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.hills[0])) {
        val width = maxWidth
        val height = maxHeight
        val density = LocalDensity.current
        suspend fun show(unit: Int, lesson: Int) {
            val start = course.sections.indexOfFirst { it.first == unit }
            if (start >= 0 && lesson <= 1) { // its landscape, the first one from the very top
                listState.scrollToItem(
                    items.indexOf(PathItem.SectionStart(start)),
                    if (start == 0) 0 else -with(density) { topInset.roundToPx() },
                )
                return
            }
            // the sign at the top, unless the lesson to do now would end up below the screen
            val below = topInset + 100.dp * maxOf(1f, density.fontScale) + Road.y(lesson) + 64.dp - height
            listState.scrollToItem(
                items.indexOf(PathItem.Topic(unit)),
                with(density) { (maxOf(below, 0.dp) - topInset - 8.dp).roundToPx() },
            )
        }
        LaunchedEffect(items) { if (app.pathFocus == null) app.firstOpen()?.let { (unit, lesson) -> show(unit, lesson) } }
        LaunchedEffect(app.pathFocus) {
            app.pathFocus?.let {
                show(it, 0)
                app.pathFocus = null
            }
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(items, key = { it.toString() }, contentType = { it::class }) { item ->
                when (item) {
                    is PathItem.SectionStart -> SectionStart(app, course, item.section, width, topInset)
                    PathItem.Placement -> Box(
                        Modifier.fillMaxWidth().hills(colors).padding(horizontal = 16.dp).padding(bottom = 12.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) { PlacementCard(app) }
                    is PathItem.Topic -> TopicStretch(app, course, item.unit, width)
                    is PathItem.SectionEnd -> RoadCards {
                        if (item.section < course.tasks.size) SituationCard(app, item.section)
                        ExamCard(app, item.section)
                    }
                    PathItem.LevelEnd -> RoadCards(last = true) {
                        if (course.exam != null) ExamCard(app, null)
                        val next = app.nextLevel
                        if (!app.courseInfo.complete) {
                            SoonBox(
                                LisIcons.Star,
                                stringResource(Res.string.path_beta_end_title),
                                stringResource(Res.string.path_beta_end_text),
                            ) { PlanButton(app, course.level) }
                        } else {
                            SoonBox(
                                LisIcons.Star,
                                stringResource(Res.string.path_level_end_title, course.level),
                                if (next != null) {
                                    stringResource(Res.string.path_level_end_next, next)
                                } else {
                                    stringResource(Res.string.path_level_end_text)
                                },
                            ) {
                                if (next != null) {
                                    Btn3D(stringResource(Res.string.moment_course_next, next), Modifier.fillMaxWidth()) {
                                        app.store.update {
                                            it
                                                .withLevel(next)
                                        }
                                    }
                                } else {
                                    PlanButton(app, LEVELS.getOrNull(LEVELS.indexOfFirst { it.id == course.level } + 1)?.id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Section name without its number: "A1.1 · Pierwsze kroki" → "A1.1" and "Pierwsze kroki". */
internal fun sectionName(sec: String): Pair<String, String> = sec.substringBefore(" · ", "") to sec.substringAfter(" · ")

@Composable
private fun SectionStart(app: AppController, course: Course, section: Int, width: Dp, topInset: Dp) {
    val units = course.sections[section]
    val first = course.units[units.first]
    val (number, name) = sectionName(first.sec ?: "")
    // the first landscape continues under the top bar, the next ones start like a new page
    val opening = section == 0
    val broad = width > 1000.dp // a big monitor: the strip is much lower than the picture
    val scene = if (opening) {
        (width * .5f).coerceIn(160.dp, if (broad) 380.dp else 300.dp) + topInset * .6f
    } else {
        (width * .44f).coerceIn(140.dp, if (broad) 340.dp else 260.dp)
    }
    val top = if (opening) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    Box(Modifier.fillMaxWidth().hills(landscape), contentAlignment = Alignment.BottomCenter) {
        SectionScene(
            first.scene ?: "town",
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(scene).clip(top),
            if (broad) HOUSES else Alignment.BottomCenter,
        )
        val done = units.sumOf { app.stepsDone(it) }
        val total = units.sumOf { app.steps(it).size }
        Row(
            Modifier
                .padding(start = 16.dp, end = 16.dp, top = scene - 34.dp, bottom = 12.dp)
                .widthIn(max = SIGN_WIDTH)
                .fillMaxWidth()
                .signCard()
                .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        number.isEmpty() -> stringResource(Res.string.path_section_plain)
                        else -> stringResource(Res.string.path_section, number)
                    },
                    color = C.Muted,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                )
                Text(
                    name,
                    Modifier.asHeading(),
                    fontWeight = FontWeight.Black,
                    autoSize = WholeWords(21.sp),
                    fontSize = 21.sp,
                    lineHeight = 25.sp,
                )
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProgressBar(done.toFloat() / total, Modifier.weight(1f), height = 7.dp)
                    Text(
                        stringResource(Res.string.session_header_count, done, total),
                        Modifier.padding(start = 8.dp),
                        color = C.Muted,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Row(
                Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(C.Soft)
                    .clickable(role = Role.Button) {
                        app.nav.open(Screen.CourseMap)
                    }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LisIcon(LisIcons.Map, C.Text, 20.dp)
                Text(stringResource(Res.string.map_open), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        }
    }
}

/** Look of everything that stands on the landscape. */
@Composable
private fun Modifier.signCard(): Modifier {
    val shape = RoundedCornerShape(22.dp)
    return clip(shape).background(C.Surface).border(1.dp, C.Line, shape)
}

@Composable
private fun PlacementCard(app: AppController) {
    Row(
        Modifier
            .widthIn(max = SIGN_WIDTH)
            .fillMaxWidth()
            .signCard()
            .clickable(role = Role.Button) { app.startSession(SessionKind.PLACEMENT) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LisIcon(LisIcons.Star, C.Gold, 26.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.path_placement_title, LanguageNames.genitive(app.courseInfo.language)),
                fontWeight = FontWeight.Black,
                fontSize = 16.sp,
                lineHeight = 20.sp,
            )
            Text(
                stringResource(Res.string.path_placement_sub),
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 17.sp,
            )
        }
        LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
    }
}

/** One topic: its sign and its steps along the road. */
@Composable
private fun TopicStretch(app: AppController, course: Course, ui: Int, width: Dp) {
    val colors = landscape
    val side = if (ui % 2 == 0) 1 else -1
    val sectionIndex = course.sections.indexOfFirst { ui in it }
    val startsSection = course.sections[sectionIndex].first == ui
    val scene = course.units[course.sections[sectionIndex].first].scene ?: "town"
    val now = app.firstOpen()
    val steps = app.steps(ui)
    val road = Road.height(steps.size)
    Column(
        Modifier.fillMaxWidth().hills(colors).drawBehind {
            val bottom = size.height
            val lessonsTop = bottom - road.toPx()
            val middle = size.width / 2
            val points = buildList {
                add(Offset(middle, if (startsSection) lessonsTop / 2 else 0f))
                add(Offset(middle, lessonsTop))
                for (i in steps.indices) add(Offset(middle + Road.x(i, side, width).toPx(), lessonsTop + Road.y(i).toPx()))
                add(Offset(middle, bottom))
            }
            road(points, colors)
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopicSign(app, course, ui)
        Box(Modifier.fillMaxWidth().height(road)) {
            decorations(ui, scene, side, width, steps.size).forEach { PathDecor(it.key, it.size, Modifier.offset(it.x, it.y)) }
            steps.forEachIndexed { i, l ->
                val size = if (now == ui to l) NODE_NOW else NODE
                Box(Modifier.align(Alignment.TopCenter).offset(Road.x(i, side, width), Road.y(i) - size / 2)) {
                    LessonNode(app, ui, l, current = now == ui to l, size)
                }
            }
        }
    }
}

@Composable
private fun TopicSign(app: AppController, course: Course, ui: Int) {
    val u = course.units[ui]
    val done = app.stepsDone(ui)
    val steps = app.steps(ui).size
    BoxWithConstraints(
        Modifier
            .padding(horizontal = 16.dp)
            .widthIn(max = SIGN_WIDTH)
            .fillMaxWidth()
            .signCard()
            .clickable(role = Role.Button) {
                app.topic =
                    ui to null
            }.asHeading(),
    ) {
        val cover = if (maxWidth < 320.dp) 88.dp else 112.dp
        Row(Modifier.padding(start = 9.dp, top = 9.dp, bottom = 9.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (LocalDensity.current.fontScale < LARGE_FONT) TopicCover(u.cover, Modifier.size(cover, 70.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    stringResource(Res.string.path_unit_label, ui + 1),
                    color = C.Muted,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                )
                Text(u.title, fontWeight = FontWeight.Black, autoSize = WholeWords(18.sp), fontSize = 18.sp, lineHeight = 22.sp)
                Text(
                    u.desc,
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (done == steps) {
                DoneMark()
            } else {
                Text(
                    stringResource(Res.string.count_short, done, steps),
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    color = if (done > 0) C.Text else C.Muted,
                )
            }
        }
    }
}

/** White check on a green circle. */
@Composable
internal fun DoneMark(size: Dp = 30.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(C.Ok), contentAlignment = Alignment.Center) {
        LisIcon(LisIcons.Check, Color.White, size * .58f, stringResource(Res.string.map_cd_done))
    }
}

/** A lesson on the road: done, to do now (larger, with a ring), open or locked. */
@Composable
private fun LessonNode(app: AppController, ui: Int, l: Int, current: Boolean, size: Dp) {
    val colors = landscape
    val done = app.isDone(ui, l)
    val open = app.available(ui, l)
    val (fill, shadow, icon) = when {
        done -> Triple(C.Ok, C.OkDark, LisIcons.Check)
        current -> Triple(C.Primary, C.PrimaryDark, LisIcons.Play)
        open -> Triple(C.Surface, colors.lockedShadow, LisIcons.Play)
        else -> Triple(colors.locked, colors.lockedShadow, LisIcons.Lock)
    }
    val name = stringResource(LESSON_NAMES[l])
    val state = stringResource(
        if (done) {
            Res.string.map_cd_done
        } else if (open) {
            Res.string.path_cd_open
        } else {
            Res.string.map_cd_locked
        },
    )
    Box(Modifier.size(size, size + 6.dp)) {
        Box(Modifier.size(size).offset(y = 6.dp).clip(CircleShape).background(shadow))
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(fill)
                .then(if (current) Modifier.border(5.dp, colors.ring, CircleShape) else Modifier)
                .clickable(role = Role.Button) {
                    if (done || open) {
                        app.topic = ui to l
                    } else {
                        app.showToast(text(Res.string.path_lesson_locked))
                    }
                }.semantics { contentDescription = "$name, $state" },
            contentAlignment = Alignment.Center,
        ) {
            LisIcon(
                icon,
                if (done || current) {
                    Color.White
                } else if (open) {
                    C.PrimaryText
                } else {
                    colors.lockedIcon
                },
                if (current) 32.dp else 27.dp,
            )
        }
    }
}

/** Cards standing across the road at the end of a section; the road ends behind the [last] ones. */
@Composable
private fun RoadCards(last: Boolean = false, content: @Composable ColumnScope.() -> kotlin.Unit) {
    val colors = landscape
    Column(
        Modifier
            .fillMaxWidth()
            .hills(colors)
            .drawBehind {
                road(listOf(Offset(size.width / 2, 0f), Offset(size.width / 2, if (last) size.height / 2 else size.height)), colors)
            }.padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { Column(Modifier.widthIn(max = SIGN_WIDTH), content = content) }
}

/** What to do next: texts of the daily planner. */
internal class NextStep(val title: String, val sub: String, val button: String)

@Composable
internal fun nextStep(app: AppController, course: Course, plan: Plan): NextStep {
    val (title, sub, button) = when (plan) {
        is Plan.Review -> Triple(
            stringResource(Res.string.next_review_title),
            if (Planner.backlog(plan.due)) {
                stringResource(Res.string.plan_review_backlog)
            } else {
                counted(Res.array.plan_review_sub, plan.due, plan.due)
            },
            Res.string.next_step_learn,
        )
        is Plan.Lesson -> Triple(
            stringResource(Res.string.next_lesson_title, course.units[plan.unit].title, stringResource(LESSON_NAMES[plan.lesson])),
            if (plan.warmUp > 0) {
                counted(Res.array.plan_lesson_warm_up, plan.warmUp, plan.warmUp)
            } else {
                stringResource(LESSON_DESC[plan.lesson])
            },
            Res.string.next_step_learn,
        )
        Plan.Rest -> Triple(
            stringResource(Res.string.plan_rest_title),
            counted(Res.array.plan_rest_text, app.newToday(), app.newToday()),
            Res.string.next_step_practice,
        )
        is Plan.Check -> Triple(
            stringResource(Res.string.check_title, app.known.units[plan.unit].title),
            stringResource(Res.string.check_text),
            Res.string.check_start,
        )
        is Plan.CatchUp -> Triple(
            stringResource(Res.string.catch_up_title),
            counted(Res.array.catch_up_left, plan.tasks, plan.tasks),
            Res.string.catch_up_start,
        )
        Plan.Exam -> Triple(
            stringResource(Res.string.exam_final_title, app.st.level),
            stringResource(Res.string.plan_exam_text),
            Res.string.exam_start,
        )
        Plan.LevelDone -> if (!app.courseInfo.complete) {
            Triple(
                stringResource(Res.string.path_beta_end_title),
                stringResource(Res.string.plan_level_done_text),
                Res.string.next_step_review,
            )
        } else {
            Triple(
                stringResource(Res.string.plan_level_done_title),
                stringResource(Res.string.plan_level_done_text),
                Res.string.next_step_review,
            )
        }
    }
    return NextStep(title, sub, stringResource(button))
}

/** The next step in one slim row above the bottom navigation, so the path keeps the screen. */
@Composable
internal fun NextStepBar(app: AppController) {
    val course = app.course ?: return
    val plan = app.plan()
    val step = nextStep(app, course, plan)
    val large = LocalDensity.current.fontScale >= LARGE_FONT
    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GoalRing(app.st.dayXp, app.st.goal)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    stringResource(Res.string.next_step_label),
                    color = C.PrimaryText,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    step.title,
                    fontWeight = FontWeight.Black,
                    autoSize = WholeWords(15.sp),
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    maxLines = if (large) 3 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!large) Btn3D(step.button, Modifier.width(IntrinsicSize.Max), compact = true) { app.startPlan(plan) }
        }
        if (large) Btn3D(step.button, Modifier.fillMaxWidth().padding(top = 6.dp), compact = true) { app.startPlan(plan) }
    }
}

/** Points of the day as a ring that fills up to the daily goal. */
@Composable
internal fun GoalRing(dayXp: Int, goal: Int, size: Dp = 46.dp) {
    val fraction = (dayXp.toFloat() / maxOf(goal, 1)).coerceIn(0f, 1f)
    val label = stringResource(Res.string.goal_cd, dayXp, goal)
    val gold = C.Gold
    val rest = C.Line
    Box(Modifier.size(size).clearAndSetSemantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(2.5.dp)) {
            drawArc(rest, 0f, 360f, false, style = Stroke(5.dp.toPx()))
            drawArc(gold, -90f, 360f * fraction, false, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
        }
        Text(
            stringResource(Res.string.count_short, dayXp, goal),
            fontWeight = FontWeight.Black,
            fontSize = fixedSp(if (dayXp > 99) 10f else 12f),
            lineHeight = fixedSp(13f),
            maxLines = 1,
        )
    }
}
