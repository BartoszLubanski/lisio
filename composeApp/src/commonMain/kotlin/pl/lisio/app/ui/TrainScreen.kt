package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.SpeedRound
import pl.lisio.app.model.Course
import pl.lisio.app.resources.*

/** Practice tab: today's review first, then the state of the memory, tasks put off and kinds of practice as pictures (#145). */
@Composable
internal fun TrainTab(app: AppController) {
    val course = app.course
    if (course == null) {
        Text(stringResource(Res.string.common_level_wip), color = C.Muted)
        return
    }
    val now = app.now()
    val words = Memory.levelKeys(app.st, app.known).filter { Memory.kindOf(it) == 'w' }
    Title(stringResource(Res.string.train_title))
    ReviewCard(app, started = words.isNotEmpty())
    CatchUpCard(app)
    if (words.isNotEmpty()) MemoryCard(app.wordStrengths())
    FrequentMistakeCard(app)
    PracticeTiles(practiceTiles(app, app.known))
    if (app.aiEnabled) AiCards(app, course)
    WhyItWorks()
}

/** How much waits for a review. */
@Composable
internal fun dueText(due: Int): String =
    if (Planner.backlog(due)) stringResource(Res.string.train_review_backlog, due) else counted(Res.array.train_review_due, due, due)

/** What waits for a review today, or why nothing does. */
@Composable
private fun ReviewCard(app: AppController, started: Boolean) {
    val due = app.dueCount()
    val tomorrow = app.dueByTomorrow()
    when {
        due > 0 -> PictureCard(
            ScreenArt.REVIEW,
            stringResource(Res.string.session_review),
            dueText(due),
            stringResource(Res.string.train_review_start),
        ) { app.startSession(SessionKind.REVIEW) }
        !started -> PictureCard(
            ScreenArt.REVIEW,
            stringResource(Res.string.empty_review_new_title),
            stringResource(Res.string.empty_review_new_text),
            stringResource(Res.string.empty_start_first),
        ) { app.startPlan(app.plan()) }
        else -> PictureCard(
            ScreenArt.REVIEW,
            stringResource(Res.string.empty_review_title),
            if (tomorrow > 0) {
                counted(Res.array.empty_review_tomorrow, tomorrow, tomorrow)
            } else {
                stringResource(Res.string.empty_review_text)
            },
        )
    }
}

private val STRENGTH_LABELS = listOf(
    4 to Res.string.memory_strong,
    3 to Res.string.memory_good,
    2 to Res.string.memory_fading,
    1 to Res.string.memory_due,
)

/** Known words split by how well they are remembered; [strengths] as in [AppController.wordStrengths]. */
@Composable
private fun MemoryCard(strengths: List<Int>) {
    val all = strengths.sum()
    SectionCard {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(Res.string.train_memory), Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 17.sp)
            Text(counted(Res.array.train_known, all, all), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        MemoryBar(strengths, Modifier.padding(vertical = 12.dp))
        MemoryLegend(STRENGTH_LABELS.map { (s, label) -> s to stringResource(label, "${strengths[s]}") })
    }
}

/** What a review changed (#96): the bar before and now, and the differences in numbers. */
@Composable
internal fun MemoryChange(before: List<Int>, after: List<Int>) {
    SectionCard {
        Text(stringResource(Res.string.train_memory), Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 17.sp)
        listOf(Res.string.memory_before to before, Res.string.memory_now to after).forEach { (label, strengths) ->
            Text(
                stringResource(label),
                Modifier.padding(top = 10.dp, bottom = 4.dp),
                color = C.Muted,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
            )
            MemoryBar(strengths)
        }
        Spacer(Modifier.height(12.dp))
        MemoryLegend(
            STRENGTH_LABELS.mapNotNull { (s, label) ->
                (after[s] - before[s]).takeIf { it != 0 }?.let { d -> s to stringResource(label, if (d > 0) "+$d" else "−${-d}") }
            },
        )
    }
}

@Composable
private fun MemoryBar(strengths: List<Int>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(C.Line), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        STRENGTH_LABELS.forEach { (s, _) ->
            if (strengths[s] > 0) {
                Box(Modifier.weight(strengths[s].toFloat()).fillMaxHeight().background(strengthColor(s)))
            }
        }
    }
}

@Composable
private fun MemoryLegend(items: List<Pair<Int, String>>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (s, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(strengthColor(s)))
                Text(label, Modifier.padding(start = 6.dp), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

/** Mistake type that keeps coming back: what it is about and a short practice (#115). */
@Composable
private fun FrequentMistakeCard(app: AppController) {
    val type = app.frequentMistake() ?: return
    SectionCard {
        Tag(stringResource(Res.string.frequent_mistake_label), C.BadText)
        Text(
            stringResource(type.title),
            fontWeight = FontWeight.Black,
            fontSize = 17.sp,
            modifier = Modifier.asHeading().padding(top = 2.dp),
        )
        Text(
            mistakeTip(type, app.lang).resolve(),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        GhostBtn(stringResource(Res.string.frequent_mistake_start), Modifier.fillMaxWidth()) {
            app.startSession(SessionKind.FREQUENT_MISTAKE)
        }
    }
}

/** Listening and speaking tasks put off in lessons: they have to be done before the level is finished (#113). */
@Composable
private fun CatchUpCard(app: AppController) {
    val listen = app.postponed(QuietSkill.LISTEN)
    val speak = app.postponed(QuietSkill.SPEAK)
    if (listen + speak == 0) return
    SectionCard {
        Text(stringResource(Res.string.catch_up_title), Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text(
            stringResource(Res.string.catch_up_text, app.st.level),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        if (listen > 0) {
            CatchUpRow(ScreenArt.LISTEN, stringResource(Res.string.catch_up_listen), listen) {
                app.startSession(SessionKind.CATCH_UP_LISTEN)
            }
        }
        if (speak > 0) {
            CatchUpRow(ScreenArt.SPEAK, stringResource(Res.string.catch_up_speak), speak) {
                app.startSession(SessionKind.CATCH_UP_SPEAK)
            }
        }
    }
}

@Composable
private fun CatchUpRow(art: String, label: String, count: Int, onClick: () -> kotlin.Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopicCover(art, Modifier.size(72.dp, 48.dp), corner = 12.dp)
        Text(
            label,
            Modifier.weight(1f).padding(horizontal = 12.dp),
            fontWeight = FontWeight.ExtraBold,
            autoSize = WholeWords(16.sp),
            fontSize = 16.sp,
        )
        Pill("$count", C.PrimaryLight, C.PrimaryDeep)
        Spacer(Modifier.width(8.dp))
        LisIcon(LisIcons.ChevronRight, C.Muted, 20.dp)
    }
}

private class PracticeTile(val art: String, val title: String, val sub: String, val onClick: () -> kotlin.Unit)

@Composable
private fun practiceTiles(app: AppController, course: Course): List<PracticeTile> {
    val mistakes = app.mistakeCount()
    // pronunciation pairs are optional per course (ADR-0012); examples come from the course content
    val pairs = course.pairs.flatMap { it.pairs }.take(2).joinToString(", ") { "${it.a}/${it.b}" }

    @Composable
    fun tile(kind: SessionKind, title: String, sub: String) = PracticeTile(ScreenArt.of(kind), title, sub) { app.startSession(kind) }
    return buildList {
        add(
            tile(
                SessionKind.MISTAKES,
                stringResource(Res.string.train_mistakes_title),
                if (mistakes > 0) {
                    stringResource(Res.string.train_mistakes_count, mistakes)
                } else {
                    stringResource(Res.string.train_mistakes_none)
                },
            ),
        )
        add(
            PracticeTile(
                ScreenArt.SPEED,
                stringResource(Res.string.session_speed),
                if (app.speedReady) {
                    stringResource(Res.string.train_speed_sub)
                } else {
                    stringResource(Res.string.train_speed_locked, SpeedRound.MIN_WORDS)
                },
            ) { app.startSpeedRound() },
        )
        if (app.audioOn) {
            add(tile(SessionKind.LISTEN, stringResource(Res.string.session_listen), stringResource(Res.string.train_listen_sub)))
        }
        if (app.st.speak) {
            add(
                tile(
                    SessionKind.SPEAK,
                    stringResource(Res.string.session_speak),
                    stringResource(if (app.micOn) Res.string.train_speak_mic else Res.string.train_speak_self),
                ),
            )
        }
        add(tile(SessionKind.GRAMMAR, stringResource(Res.string.session_grammar), stringResource(Res.string.train_grammar_sub)))
        if (app.audioOn && pairs.isNotEmpty()) {
            add(tile(SessionKind.PAIRS, stringResource(Res.string.session_pairs), stringResource(Res.string.train_pairs_sub, pairs)))
        }
    }
}

/** Two tiles in a row; one that is left alone, or every tile when the text needs more room, takes the whole width. */
@Composable
private fun PracticeTiles(tiles: List<PracticeTile>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth / LocalDensity.current.fontScale < 270.dp) 1 else 2
        Column {
            tiles.chunked(columns).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp).height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { t -> PracticeTileView(t, Modifier.weight(1f).fillMaxHeight(), wide = row.size == 1) }
                }
            }
        }
    }
}

@Composable
private fun PracticeTileView(t: PracticeTile, modifier: Modifier, wide: Boolean) {
    val shape = RoundedCornerShape(22.dp)
    val frame = modifier.clip(shape).background(C.Surface).border(1.dp, C.Line, shape).clickable(role = Role.Button, onClick = t.onClick)
    val texts: @Composable (Modifier) -> kotlin.Unit = { m ->
        Column(m.padding(horizontal = 13.dp, vertical = 11.dp)) {
            Text(t.title, fontWeight = FontWeight.Black, autoSize = WholeWords(16.sp), fontSize = 16.sp, lineHeight = 20.sp)
            Text(
                t.sub,
                color = C.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
    if (wide) {
        Row(frame, verticalAlignment = Alignment.CenterVertically) {
            TopicCover(t.art, Modifier.width(118.dp).heightIn(min = 92.dp).fillMaxHeight(), corner = 0.dp)
            texts(Modifier.weight(1f))
        }
    } else {
        Column(frame) {
            TopicCover(t.art, Modifier.fillMaxWidth().height(104.dp), corner = 0.dp)
            texts(Modifier.fillMaxWidth())
        }
    }
}

/** Practice that needs an API key; hidden until AI is part of the app. */
@Composable
private fun AiCards(app: AppController, course: Course) {
    val unit = app.firstOpen()?.first ?: 0
    Text(
        stringResource(Res.string.train_ai_header),
        fontWeight = FontWeight.Black,
        fontSize = 17.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
    )
    AiCard(
        LisIcons.Chat,
        stringResource(Res.string.train_chat_title),
        stringResource(Res.string.train_chat_sub, course.units[unit].role?.title ?: course.units[unit].title),
    ) { app.nav.open(Screen.Chat(unit)) }
    AiCard(
        LisIcons.Pencil,
        stringResource(Res.string.train_write_title),
        course.units[unit].write?.p ?: stringResource(Res.string.train_write_default),
    ) { app.nav.open(Screen.Write(unit)) }
    if (!app.ai.configured) {
        Text(
            stringResource(Res.string.train_ai_key_needed),
            color = C.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun AiCard(icon: ImageVector, title: String, sub: String, onClick: () -> kotlin.Unit) {
    SectionCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(C.PrimaryLight), contentAlignment = Alignment.Center) {
                LisIcon(icon, C.PrimaryDeep, 22.dp)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            LisIcon(LisIcons.ChevronRight, C.Muted)
        }
    }
}

@Composable
private fun WhyItWorks() {
    var open by remember { mutableStateOf(false) }
    SectionCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.why_title), fontWeight = FontWeight.Black, fontSize = 16.sp, modifier = Modifier.weight(1f))
            LisIcon(if (open) LisIcons.ChevronUp else LisIcons.ChevronDown, C.Muted, 20.dp)
        }
        if (open) {
            val items = listOf(
                Res.string.why_spacing_title to Res.string.why_spacing_text,
                Res.string.why_retrieval_title to Res.string.why_retrieval_text,
                Res.string.why_production_title to Res.string.why_production_text,
                Res.string.why_interleaving_title to Res.string.why_interleaving_text,
                Res.string.why_context_title to Res.string.why_context_text,
            )
            items.forEach { (h, t) ->
                Text(stringResource(h), fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 10.dp))
                Text(stringResource(t), fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = C.Text)
            }
        }
    }
}
