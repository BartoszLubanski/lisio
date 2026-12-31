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
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Achievements
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Stats
import pl.lisio.app.logic.Streak
import pl.lisio.app.resources.*

// Statistics, achievements and the "new badge" moment (#85).

@Composable
private fun Header(title: String, sub: String? = null, onBack: () -> kotlin.Unit, trailing: @Composable () -> kotlin.Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(LisIcons.ChevronLeft, stringResource(Res.string.common_back), onClick = onBack)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 22.sp)
            if (sub != null) Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        trailing()
    }
}

@Composable
fun StatsScreen(app: AppController) {
    val st = app.st
    val today = app.store.today()
    var month by remember { mutableStateOf(false) }
    val days = if (month) 30 else 7
    val series = Stats.xpSeries(st, today, days)
    val (xp, prevXp) = Stats.xpTotals(st, today, days)
    val change = Stats.change(xp, prevXp)
    val secs = Stats.seconds(st, today, days)
    val since = app.now() - days * 86_400_000L
    val rates = Stats.accuracyByCategory(st, since)
    val acc = pl.lisio.app.logic.Journal.accuracy(st, today, days).percent
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding()) {
        Header(stringResource(Res.string.stats_screen_title), onBack = { app.screen = Screen.Home })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).pageWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(C.Soft).padding(4.dp)) {
                listOf(false to Res.string.stats_week, true to Res.string.stats_month).forEach { (m, label) ->
                    val on = month == m
                    Text(
                        stringResource(label),
                        Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (on) C.Surface else Color.Transparent)
                            .selectable(on, role = Role.Tab) { month = m }
                            .padding(vertical = 10.dp),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = if (on) C.Text else C.Muted,
                    )
                }
            }
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (month) Res.string.stats_xp_month else Res.string.stats_xp_week),
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f).asHeading(),
                    )
                    if (change != null) {
                        Text(
                            stringResource(Res.string.stats_vs_previous, (if (change > 0) "+" else "") + change + "%"),
                            color = if (change >= 0) C.OkDeep else C.BadDeep,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                        )
                    }
                }
                Text(
                    "$xp XP",
                    color = C.PrimaryText,
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                XpChart(series, st.goal, today, showLabels = !month)
            }
            val words = st.mem.keys.count { pl.lisio.app.logic.Memory.kindOf(it) == 'w' }
            StatGrid(
                listOf(
                    Stat(formatTime(secs), stringResource(Res.string.stats_time), C.BlueText),
                    Stat("$words", counted(Res.array.moment_stat_words, words), C.OkText),
                    Stat(acc?.let { "$it%" } ?: "–", stringResource(Res.string.done_stat_accuracy), C.PrimaryText),
                ),
            )
            if (rates.isNotEmpty()) {
                SectionCard {
                    Text(
                        stringResource(Res.string.stats_by_exercise),
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        modifier = Modifier.asHeading().padding(bottom = 8.dp),
                    )
                    rates.forEach { (cat, rate) ->
                        val pct = rate.percent ?: 0
                        val color = when {
                            pct >= 85 -> C.OkText;
                            pct >= 70 -> C.BlueText;
                            else -> C.GoldDeep
                        }
                        Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(CATEGORY_NAMES.getValue(cat)),
                                Modifier.width(96.dp),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                            )
                            ProgressBar(pct / 100f, Modifier.weight(1f), color = color, height = 10.dp)
                            Text(
                                "$pct%",
                                Modifier.width(44.dp),
                                textAlign = TextAlign.End,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
            Stats.weakest(rates)?.let { weak ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.GoldLight).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Fox(40.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(Res.string.stats_weakest, stringResource(CATEGORY_NAMES.getValue(weak)).lowercase()),
                        Modifier.weight(1f),
                        color = C.GoldDeep,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                    )
                    val kind = when (weak) {
                        Stats.Category.LISTENING -> SessionKind.LISTEN;
                        Stats.Category.SPEAKING -> SessionKind.SPEAK;
                        else -> SessionKind.REVIEW
                    }
                    Text(
                        stringResource(Res.string.stats_practice),
                        Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { app.startSession(kind) }.padding(8.dp),
                        color = C.PrimaryDeep,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                    )
                }
            }
            SectionCard {
                Text(
                    stringResource(Res.string.stats_calendar),
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    modifier = Modifier.asHeading().padding(bottom = 4.dp),
                )
                Text(
                    counted(Res.array.moment_streak_days, st.streak, st.streak),
                    color = C.PrimaryText,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                StreakCalendar(Stats.activeDays(st, today, 35), today)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private val CATEGORY_NAMES = mapOf(
    Stats.Category.CHOICE to Res.string.stats_cat_choice,
    Stats.Category.LISTENING to Res.string.stats_cat_listening,
    Stats.Category.TYPING to Res.string.stats_cat_typing,
    Stats.Category.SPEAKING to Res.string.stats_cat_speaking,
)

private fun formatTime(secs: Int): String {
    val m = secs / 60
    return if (m >= 60) "${m / 60} h ${(m % 60).toString().padStart(2, '0')}" else "$m min"
}

/** Bar chart of XP per day with a dashed-looking goal line; today in the primary colour. */
@Composable
private fun XpChart(series: List<Int>, goal: Int, today: Long, showLabels: Boolean) {
    val max = maxOf(series.maxOrNull() ?: 0, goal, 1)
    val height = 120.dp
    val names = stringResource(Res.string.days_short).split(" ")
    val days = stringResource(Res.string.a11y_days_long).split(" ")
    val spoken = if (showLabels) {
        stringResource(
            Res.string.a11y_xp_days,
            series.mapIndexed { i, v -> "${days.getOrElse(Streak.weekday(today - series.lastIndex + i)) { "" }} $v" }.joinToString(", "),
            goal,
        )
    } else {
        stringResource(Res.string.a11y_xp_goal_days, series.count { it >= goal }, series.size)
    }
    Box(Modifier.fillMaxWidth().height(height + if (showLabels) 20.dp else 0.dp).says(spoken)) {
        // goal line
        Box(Modifier.fillMaxWidth().padding(top = height * (1f - goal.toFloat() / max)).height(2.dp).background(C.Line))
        Text(
            stringResource(Res.string.stats_goal_line, goal),
            Modifier.align(Alignment.TopEnd).padding(top = (height * (1f - goal.toFloat() / max) - 16.dp).coerceAtLeast(0.dp)),
            color = C.Muted,
            fontWeight = FontWeight.Black,
            fontSize = 11.sp,
        )
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(if (showLabels) 10.dp else 3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            series.forEachIndexed { i, v ->
                val isToday = i == series.lastIndex
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((height * (v.toFloat() / max)).coerceAtLeast(3.dp))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(if (isToday) C.Primary else C.PrimarySoft),
                    )
                    if (showLabels) {
                        val day = today - series.lastIndex + i
                        Text(
                            names.getOrElse(Streak.weekday(day)) { "" },
                            fontSize = fixedSp(11f, max = 1.3f),
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = FontWeight.Black,
                            color = if (isToday) C.PrimaryText else C.Muted,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 5 weeks of activity as a grid of dots, weeks in rows (Monday first). */
@Composable
private fun StreakCalendar(active: List<Boolean>, today: Long) {
    val first = today - active.size + 1
    val start = first - Streak.weekday(first) // Monday of the first week
    val names = stringResource(Res.string.days_short).split(" ")
    Column(
        Modifier.says(stringResource(Res.string.a11y_calendar, active.count { it }, active.size)),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row {
            names.forEach {
                Text(
                    it,
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = C.Muted,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                )
            }
        }
        var weekStart = start
        while (weekStart <= today) {
            Row {
                for (d in weekStart until weekStart + 7) {
                    val idx = (d - first).toInt()
                    val on = idx in active.indices && active[idx]
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (d <= today) {
                            Box(
                                Modifier.size(22.dp).clip(CircleShape).background(
                                    when {
                                        on -> C.Primary;
                                        d == today -> C.PrimaryLight;
                                        else -> C.Line
                                    },
                                ),
                            )
                        }
                    }
                }
            }
            weekStart += 7
        }
    }
}

/** Name, description and look of each achievement (ids from Achievements.all). */
class BadgeLook(val name: StringResource, val desc: StringResource, val icon: ImageVector, val tone: (LisColors) -> Color) {
    val color: Color
        @Composable @ReadOnlyComposable
        get() = tone(LocalLisColors.current)
}

val BADGES = mapOf(
    "first_lesson" to BadgeLook(Res.string.ach_first_lesson, Res.string.ach_first_lesson_desc, LisIcons.Check, { it.ok }),
    "words_25" to BadgeLook(Res.string.ach_words_25, Res.string.ach_words_25_desc, LisIcons.Words, { it.blue }),
    "streak_7" to BadgeLook(Res.string.ach_streak_7, Res.string.ach_streak_7_desc, LisIcons.Flame, { it.primary }),
    "perfect_lesson" to BadgeLook(Res.string.ach_perfect, Res.string.ach_perfect_desc, LisIcons.Star, { it.goldDark }),
    "first_unit" to BadgeLook(Res.string.ach_first_unit, Res.string.ach_first_unit_desc, LisIcons.Home, { it.pink }),
    "words_100" to BadgeLook(Res.string.ach_words_100, Res.string.ach_words_100_desc, LisIcons.Words, { it.blueDark }),
    "xp_1000" to BadgeLook(Res.string.ach_xp_1000, Res.string.ach_xp_1000_desc, LisIcons.Gem, { it.blue }),
    "streak_30" to BadgeLook(Res.string.ach_streak_30, Res.string.ach_streak_30_desc, LisIcons.Flame, { it.primaryDark }),
    "second_course" to BadgeLook(Res.string.ach_second_course, Res.string.ach_second_course_desc, LisIcons.Chat, { it.ok }),
    "level_done" to BadgeLook(Res.string.ach_level_done, Res.string.ach_level_done_desc, LisIcons.Star, { it.primary }),
)

@Composable
fun BadgeIcon(look: BadgeLook, unlocked: Boolean, size: androidx.compose.ui.unit.Dp = 56.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(if (unlocked) look.color else C.Line), contentAlignment = Alignment.Center) {
        LisIcon(look.icon, if (unlocked) Color.White else C.Muted, size * 0.5f)
    }
}

@Composable
fun AchievementsScreen(app: AppController) {
    val st = app.st
    val got = Achievements.all.count { it.id in st.achievements }
    val newest = st.achievements.maxByOrNull { it.value }?.key
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding()) {
        Header(
            stringResource(Res.string.ach_title),
            stringResource(Res.string.ach_count, got, Achievements.all.size),
            onBack = { app.screen = Screen.Home },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).pageWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            newest?.let { id ->
                BADGES[id]?.let { look ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(C.GoldLight).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BadgeIcon(look, true, 60.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Tag(stringResource(Res.string.ach_latest), C.GoldDeep)
                            Text(stringResource(look.name), color = C.Text, fontWeight = FontWeight.Black, fontSize = 19.sp)
                            Text(stringResource(look.desc), color = C.GoldDeep, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
            BoxWithConstraints {
                val columns = (maxWidth / LocalDensity.current.fontScale / 104.dp).toInt().coerceIn(2, 5)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Achievements.all.chunked(columns).forEach { row ->
                        BadgeRow(app, row, columns)
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeRow(app: AppController, row: List<Achievements.Def>, columns: Int) {
    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        row.forEach { d ->
            val look = BADGES.getValue(d.id)
            val unlocked = d.id in app.st.achievements
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (unlocked) C.Surface else C.Soft)
                    .border(1.dp, C.Line, shape)
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                BadgeIcon(look, unlocked)
                Text(
                    stringResource(look.name),
                    fontWeight = FontWeight.Black,
                    fontSize = fixedSp(14f, 1.3f),
                    lineHeight = fixedSp(18f, 1.3f),
                    textAlign = TextAlign.Center,
                    color = if (unlocked) C.Text else C.Muted,
                )
                Text(
                    stringResource(look.desc),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center,
                )
                if (!unlocked) {
                    Spacer(Modifier.weight(1f))
                    ProgressBar(Achievements.progress(app.st, d), Modifier.fillMaxWidth(0.8f), height = 6.dp)
                }
            }
        }
        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Full-screen "new badge" moment after a lesson. */
@Composable
fun AchievementUnlockedScreen(app: AppController, id: String, onContinue: () -> kotlin.Unit) {
    val look = BADGES[id] ?: run {
        LaunchedEffect(id) { onContinue() }
        return
    }
    val next = Achievements.all.firstOrNull { it.id !in app.st.achievements }?.let { BADGES[it.id] }
    PicturePage(
        ScreenArt.PASSED,
        share = .45f,
        mark = { Box(Modifier.clip(CircleShape).background(C.Ground).padding(5.dp)) { BadgeIcon(look, true, 72.dp) } },
        buttons = { Btn3D(stringResource(Res.string.ach_great), Modifier.fillMaxWidth(), onClick = onContinue) },
    ) {
        Tag(stringResource(Res.string.ach_new), C.GoldDeep)
        PageHeading(
            stringResource(look.name),
            stringResource(look.desc) + (next?.let { " " + stringResource(Res.string.ach_next, stringResource(it.name)) } ?: ""),
        )
    }
}

/** Profile links to statistics and achievements, with the latest badges. */
@Composable
fun ProfileLinks(app: AppController) {
    val st = app.st
    val got = Achievements.all.filter { it.id in st.achievements }
    SectionCard(onClick = { app.screen = Screen.Achievements }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.ach_title), fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(
                    stringResource(Res.string.ach_count, got.size, Achievements.all.size),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
            got.sortedByDescending { st.achievements[it.id] }.take(3).forEach { d ->
                BADGES[d.id]?.let {
                    BadgeIcon(it, true, 36.dp)
                    Spacer(Modifier.width(6.dp))
                }
            }
            LisIcon(LisIcons.ChevronRight, C.Muted)
        }
    }
    SectionCard(onClick = { app.screen = Screen.Stats }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.stats_screen_title), fontWeight = FontWeight.Black, fontSize = 17.sp)
                val (xp, _) = Stats.xpTotals(st, app.store.today(), 7)
                Text(stringResource(Res.string.stats_link_sub, xp), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            LisIcon(LisIcons.ChevronRight, C.Muted)
        }
    }
}
