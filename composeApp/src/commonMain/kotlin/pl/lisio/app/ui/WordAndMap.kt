package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Skill
import pl.lisio.app.logic.WordInfo
import pl.lisio.app.model.Word
import pl.lisio.app.resources.*

/** Back arrow, title and optional subtitle at the top of a secondary screen. */
@Composable
internal fun BackHeader(title: String, sub: String? = null, onBack: () -> kotlin.Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(LisIcons.ChevronLeft, stringResource(Res.string.common_back), onClick = onBack)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                Modifier.asHeading(),
                fontWeight = FontWeight.Black,
                fontSize = if (sub == null) 16.sp else 22.sp,
                color = if (sub == null) C.Muted else C.Text,
            )
            if (sub != null) Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, Modifier.asHeading(), fontWeight = FontWeight.Black, fontSize = 17.sp)
}

/** Picture next to the word; under each other when the word would not fit in one piece. */
@Composable
private fun WordHeading(w: Word, debug: Boolean) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val longest = w.text.split(' ').maxOf { it.length }
    val letter = with(LocalDensity.current) { 30.sp.toDp() } * .62f
    val beside = maxWidth - 160.dp >= letter * longest
    val size = 30.sp * minOf(1f, maxWidth / (letter * longest))
    val align = if (beside) TextAlign.Start else TextAlign.Center
    val texts: @Composable (Modifier) -> kotlin.Unit = { modifier ->
        Column(modifier) {
            Text(
                foreign(w.text),
                Modifier.asHeading().fillMaxWidth(),
                fontWeight = FontWeight.Black,
                fontSize = size,
                lineHeight = size * 1.13f,
                textAlign = align,
            )
            if (w.alts.isNotEmpty()) {
                Text(
                    foreign(w.alts.joinToString(" · ")),
                    Modifier.fillMaxWidth(),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    textAlign = align,
                )
            }
            Text(
                w.translation,
                Modifier.fillMaxWidth().padding(top = 4.dp),
                color = C.PrimaryDeep,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                textAlign = align,
            )
        }
    }
    if (beside) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WordPicture(w.img, Modifier.size(144.dp), corner = 26.dp, debug = debug)
            Spacer(Modifier.width(16.dp))
            texts(Modifier.weight(1f))
        }
    } else {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WordPicture(w.img, Modifier.size(168.dp), corner = 26.dp, debug = debug)
            texts(Modifier)
        }
    }
}

/** One skill of the word: name, strength in words and as a short bar (#118). */
@Composable
private fun SkillRow(label: String, strength: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
                stringResource(if (strength == 0) Res.string.word_skill_none else STRENGTH_NAMES[strength]),
                color = strengthText(strength),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
            )
        }
        Row(Modifier.width(72.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(4) { i ->
                Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(if (i < strength) strengthColor(strength) else C.Line))
            }
        }
    }
}

/** Word detail (#88): the word with audio, memory strength and next review, examples from the course, words from the same unit. */
@Composable
fun WordDetailScreen(app: AppController, ui: Int, wi: Int) {
    val course = app.course ?: run {
        app.goHome()
        return
    }
    val model = app.nav.model("$ui-$wi") { app.graph.word(course, ui, wi) }
    val state by model.state.collectAsStateWithLifecycle()
    WordDetailScreen(
        state,
        audio = app.platform.tts.available,
        debug = app.platform.debugBuild,
        onBack = app::leavePage,
        onSay = model::say,
        onWord = { app.nav.open(Screen.WordDetail(ui, it)) },
    )
}

/** [debug] shows on a placeholder which picture is missing. [onSay] gets the text and whether to say it slowly. */
@Composable
fun WordDetailScreen(
    state: WordUiState,
    audio: Boolean,
    debug: Boolean,
    onBack: () -> kotlin.Unit,
    onSay: (String, Boolean) -> kotlin.Unit,
    onWord: (Int) -> kotlin.Unit,
) {
    val w = state.word
    val strength = state.strength
    val memory = state.memory
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding()) {
        BackHeader(state.unit, onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).pageWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WordHeading(w, debug)
            if (audio) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn3D(stringResource(Res.string.word_listen), Modifier.weight(1f), color = C.Ok, shadow = C.OkDark) {
                        onSay(w.text, false)
                    }
                    Btn3D(
                        stringResource(Res.string.listen_slow),
                        Modifier.width(96.dp),
                        color = C.OkLight,
                        shadow = C.Line,
                        textColor = C.OkDeep,
                    ) {
                        onSay(w.text, true)
                    }
                }
            }
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(Res.string.word_memory))
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(STRENGTH_NAMES[strength]),
                        color = strengthText(strength),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                    )
                }
                Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(4) { i ->
                        Box(
                            Modifier.weight(1f).height(10.dp).clip(CircleShape).background(
                                if (i < strength) strengthColor(strength) else C.Line,
                            ),
                        )
                    }
                }
                Text(
                    if (memory == null) {
                        stringResource(Res.string.word_memory_new)
                    } else {
                        val next = when (memory.days) {
                            0 -> stringResource(Res.string.word_next_today)
                            1 -> stringResource(Res.string.word_next_tomorrow)
                            else -> counted(Res.array.word_next_days, memory.days, memory.days)
                        }
                        stringResource(Res.string.word_memory_line, next, memory.right, memory.answers)
                    },
                    color = C.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                if (memory != null) {
                    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Skill.RECOGNISE to Res.string.word_skill_recognise,
                            Skill.WRITE to Res.string.word_skill_write,
                            Skill.HEAR to Res.string.word_skill_hear,
                        ).forEach { (skill, label) -> SkillRow(stringResource(label), memory.skills.getValue(skill)) }
                    }
                }
            }
            if (state.examples.isNotEmpty()) {
                SectionCard {
                    Label(stringResource(Res.string.word_examples))
                    state.examples.forEachIndexed { i, s ->
                        if (i > 0) Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(C.Line))
                        Row(
                            Modifier.fillMaxWidth().padding(top = if (i == 0) 8.dp else 0.dp).clip(RoundedCornerShape(10.dp)).clickable(
                                role = Role.Button,
                                enabled = audio,
                            ) { onSay(s.text, false) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(highlight(s.text, w.text), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                Text(s.translation, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            if (audio) LisIcon(LisIcons.Speaker, C.OkText, 20.dp, stringResource(Res.string.cd_listen))
                        }
                    }
                }
            }
            if (state.others.isNotEmpty()) {
                SectionCard {
                    Label(stringResource(Res.string.word_same_unit))
                    Spacer(Modifier.height(10.dp))
                    WordStrip(state.others.map { it.value }, debug) { onWord(state.others[it].index) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private val STRENGTH_NAMES = listOf(
    Res.string.strength_new,
    Res.string.strength_review,
    Res.string.strength_fading,
    Res.string.strength_good,
    Res.string.strength_strong,
)

@Composable
private fun strengthText(s: Int) = when (s) {
    1 -> C.PrimaryText
    2 -> C.GoldDeep
    3 -> C.OkText
    4 -> C.OkText
    else -> C.Muted
}

/** The sentence with the word in bold. */
@Composable
private fun highlight(sentence: String, word: String): androidx.compose.ui.text.AnnotatedString {
    val deep = C.PrimaryDeep
    val whole = foreign(sentence)
    return buildAnnotatedString {
        val r = WordInfo.findWord(sentence, word.trim().lowercase())
        if (r == null) {
            append(whole)
            return@buildAnnotatedString
        }
        append(whole)
        addStyle(SpanStyle(color = deep, fontWeight = FontWeight.Black), r.first, r.last + 1)
    }
}

/** Course map (#88): all sections and units with progress; a tap jumps to the unit on the path. */
@Composable
fun CourseMapScreen(app: AppController) {
    val course = app.course ?: run {
        app.goHome()
        return
    }
    val state by app.nav.model { app.graph.courseMap(course, app::lastLesson) }.state.collectAsStateWithLifecycle()
    CourseMapScreen(
        state,
        language = LanguageNames.name(app.courseInfo.language),
        onBack = app::leavePage,
        onUnit = {
            app.pathFocus = it
            app.nav.home(Tab.Learn)
        },
    )
}

/** Name of a section above its units. */
@Composable
internal fun MapSection(title: String, first: Boolean) {
    Row(Modifier.padding(top = if (first) 0.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(title)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).height(1.dp).background(C.Line))
    }
}

@Composable
fun CourseMapScreen(state: CourseMapUiState, language: String, onBack: () -> kotlin.Unit, onUnit: (Int) -> kotlin.Unit) {
    val n = state.units.size
    val unitsDone = state.unitsDone
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding()) {
        BackHeader(
            stringResource(Res.string.map_title),
            counted(Res.array.map_sub, n, language, state.level, n),
            onBack = onBack,
        )
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ProgressBar(unitsDone.toFloat() / maxOf(1, n), Modifier.weight(1f), height = 10.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(Res.string.session_header_count, unitsDone, n),
                color = C.Muted,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
            )
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.units.forEachIndexed { ui, u ->
                u.section?.let { sec ->
                    MapSection(sec, first = ui == 0)
                }
                val current = u.now != null
                val shape = RoundedCornerShape(20.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(C.Surface)
                        .border(
                            if (current) 2.dp else 1.dp,
                            if (current) C.Primary else C.Line,
                            shape,
                        ).clickable(role = Role.Button, enabled = !u.locked) { onUnit(ui) }
                        .padding(start = 9.dp, top = 9.dp, bottom = 9.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopicCover(u.cover, Modifier.size(84.dp, 58.dp).alpha(if (u.locked) 0.6f else 1f), corner = 13.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${ui + 1} · ${u.title}", fontWeight = FontWeight.Black, autoSize = WholeWords(16.sp), fontSize = 16.sp)
                        Text(
                            when {
                                u.done -> stringResource(Res.string.map_unit_done, u.steps)
                                u.now != null -> stringResource(Res.string.map_unit_now, u.now, u.steps)
                                else -> stringResource(Res.string.map_unit_lessons, u.steps)
                            },
                            color = C.Muted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                    when {
                        u.done -> DoneMark(28.dp)
                        u.locked -> LisIcon(LisIcons.Lock, C.Muted, 20.dp, stringResource(Res.string.map_cd_locked))
                        current || u.stepsDone > 0 -> Pill("${u.stepsDone * 100 / u.steps}%", C.PrimaryLight, C.PrimaryDeep)
                    }
                }
            }
        }
    }
}
