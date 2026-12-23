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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Skill
import pl.lisio.app.logic.WordInfo
import pl.lisio.app.resources.*

/** Back arrow, title and optional subtitle at the top of a secondary screen. */
@Composable
private fun BackHeader(title: String, sub: String? = null, onBack: () -> kotlin.Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(LisIcons.ChevronLeft, stringResource(Res.string.common_back), onClick = onBack)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Black, fontSize = if (sub == null) 16.sp else 22.sp, color = if (sub == null) C.Muted else C.Text)
            if (sub != null) Text(sub, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, color = C.Muted, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 0.6.sp)
}

/** One skill of the word: name, strength in words and as a short bar (#118). */
@Composable
private fun SkillRow(label: String, strength: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(stringResource(if (strength == 0) Res.string.word_skill_none else STRENGTH_NAMES[strength]),
            color = strengthColor(strength), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
        Spacer(Modifier.width(10.dp))
        Row(Modifier.width(72.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(4) { i -> Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(if (i < strength) strengthColor(strength) else C.Line)) }
        }
    }
}

/** Word detail (#88): the word with audio, memory strength and next review, examples from the course, words from the same unit. */
@Composable
fun WordDetailScreen(app: AppController, ui: Int, wi: Int) {
    val course = app.course ?: run { app.goHome(); return }
    val unit = course.units[ui]
    val w = unit.words[wi]
    val key = Memory.keyWord(course, ui, wi)
    val now = app.now()
    val mem = app.st.mem[key]
    val strength = Memory.strength(app.st, key, now)
    val examples = remember(ui, wi) { WordInfo.examples(course, ui, w.en) }
    val tts = app.platform.tts.available
    val back = { app.screen = Screen.Home }
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding()) {
        BackHeader(unit.title, onBack = back)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WordPicture(w.img, Modifier.size(132.dp), corner = 24.dp, debug = app.platform.debugBuild)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(w.en, fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 34.sp)
                    if (w.alts.isNotEmpty()) Text(w.alts.joinToString(" · "), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(w.pl, color = C.PrimaryDeep, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            if (tts) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn3D(stringResource(Res.string.word_listen), Modifier.weight(1f), color = C.Blue, shadow = C.BlueDark, upper = false) { app.platform.tts.speak(w.en) }
                Btn3D("0,5×", Modifier.width(96.dp), color = C.BlueLight, shadow = C.BlueLine, textColor = C.BlueDeep, upper = false) {
                    app.platform.tts.speak(w.en, slow = true)
                }
            }
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(Res.string.word_memory))
                    Spacer(Modifier.weight(1f))
                    Text(stringResource(STRENGTH_NAMES[strength]), color = strengthColor(strength), fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
                Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(4) { i -> Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(if (i < strength) strengthColor(strength) else C.Line)) }
                }
                Text(
                    if (mem == null) stringResource(Res.string.word_memory_new)
                    else {
                        val days = WordInfo.daysUntil(mem.due, now)
                        val next = when (days) {
                            0 -> stringResource(Res.string.word_next_today)
                            1 -> stringResource(Res.string.word_next_tomorrow)
                            else -> pluralStringResource(Res.plurals.word_next_days, days, days)
                        }
                        stringResource(Res.string.word_memory_line, next, (mem.n - mem.bad).coerceAtLeast(0), mem.n)
                    },
                    color = C.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                )
                if (mem != null) Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Skill.RECOGNISE to Res.string.word_skill_recognise, Skill.WRITE to Res.string.word_skill_write, Skill.HEAR to Res.string.word_skill_hear)
                        .forEach { (skill, label) -> SkillRow(stringResource(label), Memory.strength(app.st, key, skill, now)) }
                }
            }
            if (examples.isNotEmpty()) SectionCard {
                Label(stringResource(Res.string.word_examples))
                examples.forEachIndexed { i, s ->
                    if (i > 0) Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(C.Line))
                    Row(Modifier.fillMaxWidth().padding(top = if (i == 0) 8.dp else 0.dp).clip(RoundedCornerShape(10.dp)).clickable(enabled = tts) { app.platform.tts.speak(s.en) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(highlight(s.en, w.en), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text(s.pl, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        if (tts) LisIcon(LisIcons.Speaker, C.Blue, 20.dp, stringResource(Res.string.cd_listen))
                    }
                }
            }
            val others = unit.words.indices.filter { it != wi }.take(4)
            if (others.isNotEmpty()) {
                Label(stringResource(Res.string.word_same_unit))
                others.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { oi ->
                            val o = unit.words[oi]
                            Text("${o.en} · ${o.pl}", Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(C.Surface).border(1.dp, C.Line, RoundedCornerShape(12.dp))
                                .clickable { app.screen = Screen.WordDetail(ui, oi) }.padding(horizontal = 12.dp, vertical = 9.dp),
                                fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private val STRENGTH_NAMES = listOf(Res.string.strength_new, Res.string.strength_review, Res.string.strength_fading, Res.string.strength_good, Res.string.strength_strong)
@Composable
private fun strengthColor(s: Int) = when (s) { 1 -> C.BadText; 2 -> C.GoldDeep; 3 -> C.BlueText; 4 -> C.OkText; else -> C.Muted }

/** The sentence with the word in bold. */
@Composable
private fun highlight(sentence: String, word: String): androidx.compose.ui.text.AnnotatedString {
    val deep = C.PrimaryDeep
    return buildAnnotatedString {
    val r = WordInfo.findWord(sentence, word.trim().lowercase())
    if (r == null) { append(sentence); return@buildAnnotatedString }
    append(sentence.substring(0, r.first))
    withStyle(SpanStyle(color = deep, fontWeight = FontWeight.Black)) { append(sentence.substring(r)) }
    append(sentence.substring(r.last + 1))
    }
}

/** Course map (#88): all sections and units with progress; a tap jumps to the unit on the path. */
@Composable
fun CourseMapScreen(app: AppController) {
    val course = app.course ?: run { app.goHome(); return }
    val n = course.units.size
    val unitsDone = course.units.indices.count { app.unitDone(it) }
    val fo = app.firstOpen()
    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding()) {
        BackHeader(
            stringResource(Res.string.map_title),
            pluralStringResource(Res.plurals.map_sub, n, LanguageNames.name(app.courseInfo.id), app.st.level, n),
        ) { app.screen = Screen.Home }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            ProgressBar(unitsDone.toFloat() / maxOf(1, n), Modifier.weight(1f), height = 10.dp)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(Res.string.session_header_count, unitsDone, n), color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            course.units.forEachIndexed { ui, u ->
                u.sec?.let { sec ->
                    Row(Modifier.padding(top = if (ui == 0) 0.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label(sec.uppercase())
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f).height(1.dp).background(C.Line))
                    }
                }
                val done = app.unitDone(ui)
                val current = fo?.first == ui
                val locked = !app.available(ui, 0)
                val lessonsDone = (0 until LESSONS_PER_UNIT).count { app.isDone(ui, it) }
                val accent = C.UnitColors[ui % C.UnitColors.size]
                Row(
                    Modifier.fillMaxWidth().alpha(if (locked) 0.55f else 1f).clip(RoundedCornerShape(18.dp)).background(C.Surface)
                        .border(if (current) 2.dp else 1.dp, if (current) accent else C.Line, RoundedCornerShape(18.dp))
                        .clickable(enabled = !locked) { app.pathFocus = ui; app.tab = Tab.Learn; app.screen = Screen.Home }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(if (current) accent else if (done) C.OkLight else C.Soft), contentAlignment = Alignment.Center) {
                        UnitIcon(u.icon, if (current) Color.White else C.Text, 24.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${ui + 1} · ${u.title}", fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text(
                            when {
                                done -> stringResource(Res.string.map_unit_done, LESSONS_PER_UNIT)
                                current -> stringResource(Res.string.map_unit_now, (fo?.second ?: 0) + 1, LESSONS_PER_UNIT)
                                else -> stringResource(Res.string.map_unit_lessons, LESSONS_PER_UNIT)
                            },
                            color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        )
                    }
                    when {
                        done -> LisIcon(LisIcons.Check, C.Ok, 22.dp, stringResource(Res.string.map_cd_done))
                        locked -> LisIcon(LisIcons.Lock, C.Muted, 20.dp, stringResource(Res.string.map_cd_locked))
                        current || lessonsDone > 0 -> Pill("${lessonsDone * 100 / LESSONS_PER_UNIT}%", accent.copy(alpha = 0.15f), C.Text)
                    }
                }
            }
        }
    }
}
