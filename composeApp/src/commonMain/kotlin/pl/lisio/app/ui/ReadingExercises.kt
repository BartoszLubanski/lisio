package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Assessment
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.FreeAnswer
import pl.lisio.app.model.ReadQuestion
import pl.lisio.app.model.Reading
import pl.lisio.app.resources.*

// The text of a unit in its complete form (#290): reading, questions about it and the culture corner.

/** The text in paragraphs. [marked] = number of the sentence with the answer, shown after the check. */
@Composable
private fun TextToRead(app: AppController, r: Reading, marked: Int = 0) {
    val starts = r.lines.indices.filter { it == 0 || r.lines[it].p }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(C.Surface)
            .border(1.dp, C.Line, RoundedCornerShape(18.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        starts.forEachIndexed { i, from -> Paragraph(app, r, from until (starts.getOrNull(i + 1) ?: r.lines.size), marked - 1) }
    }
}

/**
 * A tapped sentence is read aloud and its translation appears under the paragraph. A finger can point at a sentence; a screen reader
 * and the keyboard open the translation of the whole paragraph.
 */
@Composable
private fun Paragraph(app: AppController, r: Reading, sentences: IntRange, marked: Int) {
    val opened = remember(r.id, sentences) { mutableStateListOf<Int>() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val ranges = remember(r.id, sentences) {
        var at = 0
        sentences.associateWith { i -> (at until at + r.lines[i].text.length).also { at = it.last + 2 } }
    }
    val text = AnnotatedString
        .Builder(foreign(sentences.joinToString(" ") { r.lines[it].text }))
        .apply {
            ranges.forEach { (i, range) ->
                if (i == marked) {
                    addStyle(SpanStyle(background = C.OkLight, color = C.OkDeep), range.first, range.last + 1)
                } else if (i in opened) {
                    addStyle(SpanStyle(background = C.PrimaryLight, color = C.PrimaryDeep), range.first, range.last + 1)
                }
                r.words.forEach { w ->
                    val at = r.lines[i].text.indexOf(w.text)
                    if (at >= 0) {
                        addStyle(SpanStyle(textDecoration = TextDecoration.Underline), range.first + at, range.first + at + w.text.length)
                    }
                }
            }
        }.toAnnotatedString()
    val all = {
        if (opened.size == ranges.size) {
            opened.clear()
        } else {
            opened.clear()
            opened += sentences
        }
        true
    }
    val label = stringResource(Res.string.cd_show_translation)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .heightIn(min = 48.dp)
            .onKeyEvent { e -> e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.Spacebar) && all() }
            .focusable()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(label) { all() }
            }.padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text,
            fontSize = 17.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
            onTextLayout = { layout = it },
            modifier = Modifier.fillMaxWidth().pointerInput(r.id, sentences) {
                detectTapGestures { point ->
                    val at = layout?.getOffsetForPosition(point) ?: return@detectTapGestures
                    val i = ranges.entries.firstOrNull { at <= it.value.last + 1 }?.key ?: sentences.last
                    if (!opened.remove(i)) {
                        opened += i
                        app.sayTapped(r.lines[i].text)
                    }
                }
            },
        )
        opened.sorted().forEach {
            Text(
                r.lines[it].translation,
                Modifier.padding(top = 4.dp),
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                color = C.Muted,
            )
        }
    }
}

@Composable
internal fun TextEx(app: AppController, ex: Ex.Text, footer: FooterState) {
    val r = app.known.units[ex.ui].read ?: return
    footer.cardLabel = Res.string.reading_done
    Tag(stringResource(Res.string.tag_reading), C.OkText)
    Title(r.title, spoken = foreign(r.title))
    Text(r.intro, Modifier.padding(bottom = 10.dp), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp)
    TextToRead(app, r)
    Text(
        stringResource(Res.string.reading_hint),
        Modifier.padding(top = 10.dp, bottom = 14.dp),
        color = C.Muted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Bold,
    )
    if (r.words.isNotEmpty()) {
        SectionCard {
            Text(
                stringResource(Res.string.reading_new_words),
                Modifier.asHeading().padding(bottom = 4.dp),
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
            )
            r.words.forEach { w ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.cd_listen)) { app.sayTapped(w.text) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(foreign(w.text), Modifier.weight(1f), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text(w.translation, Modifier.weight(1f), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
internal fun TextQuestionEx(app: AppController, lc: LessonController, ex: Ex.TextQuestion, footer: FooterState, locked: Boolean) {
    val r = app.known.units[ex.ui].read ?: return
    val q = ex.q
    val asked = foreign(q.q).takeIf { r.foreignQuestions }
    if (q.kind == ReadQuestion.FIND) {
        // here the question comes first: the answer is in the text
        Tag(stringResource(Res.string.reading_find), C.OkText)
        Title(q.q, spoken = asked)
        FindSentence(lc, r, q, footer, locked)
        return
    }
    TextToRead(app, r, marked = if (locked) q.at else 0)
    Spacer(Modifier.height(18.dp))
    val view = remember { BringIntoViewRequester() }
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(view)) {
        if (q.kind == ReadQuestion.TRUE_FALSE) Tag(stringResource(Res.string.reading_true_or_false), C.OkText)
        Title(q.q, spoken = asked)
        when (q.kind) {
            ReadQuestion.PICK -> PickAnswer(app, lc, ex.opts, q.o[0], q, footer, locked, foreign = r.foreignQuestions)
            ReadQuestion.TRUE_FALSE -> {
                val options = listOf(stringResource(Res.string.reading_true), stringResource(Res.string.reading_false))
                PickAnswer(app, lc, options, options[if (q.o[0] == "yes") 0 else 1], q, footer, locked, foreign = false)
            }
            else -> WriteAnswer(app, lc, q, footer, locked)
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        view.bringIntoView()
    } // the text can be longer than the screen
}

@Composable
private fun PickAnswer(
    app: AppController,
    lc: LessonController,
    options: List<String>,
    right: String,
    q: ReadQuestion,
    footer: FooterState,
    locked: Boolean,
    foreign: Boolean,
) {
    var sel by remember { mutableStateOf(-1) }
    OptionList(options, sel, locked, app.showKeyHints, options.indexOf(right), foreign) { sel = it }
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in options.indices) sel = i }
    footer.onCheck = { lc.submit(options[sel] == right, answer = right, why = raw(q.why), soft = true) }
}

/** The text as separate sentences, large enough to be touched one by one. */
@Composable
private fun FindSentence(lc: LessonController, r: Reading, q: ReadQuestion, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        r.lines.forEachIndexed { i, line ->
            val state = optionState(locked, i + 1 == q.at, i + 1 == sel)
            OptionCard(
                Modifier.fillMaxWidth().semantics { selected = i + 1 == sel },
                selected = i + 1 == sel,
                state = state,
                radius = 12.dp,
                onClick = if (locked) null else ({ sel = i + 1 }),
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(foreign(line.text), Modifier.weight(1f), fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                    if (state == OptState.Right || state == OptState.Wrong) OptionMark(state)
                }
            }
        }
    }
    footer.ready = sel > 0
    footer.onCheck = { lc.submit(sel == q.at, answer = r.lines[q.at - 1].text, why = raw(q.why), soft = true) }
}

/** An answer in the learner's own words. A script cannot know every correct one, so the model answer always stands next to it. */
@Composable
private fun WriteAnswer(app: AppController, lc: LessonController, q: ReadQuestion, footer: FooterState, locked: Boolean) {
    var input by remember { mutableStateOf(TextFieldValue("")) }
    val judge = remember(app.known) { FreeAnswer(app.known) }
    val model = q.o[0]
    val check: () -> kotlin.Unit = {
        when (val a = judge.assess(q.turn, input.text)) {
            Assessment.Good -> lc.submit(true, note = text(Res.string.reading_model, model), soft = true)
            is Assessment.Almost -> lc.submit(true, note = almostNote(a.detail, model), soft = true)
            Assessment.Understood -> lc.submit(true, note = text(Res.string.reading_compare, model), soft = true)
            Assessment.Unknown -> lc.submit(false, answer = model, yours = input.text.trim(), why = raw(q.why), soft = true)
        }
    }
    AnswerField(
        app,
        input,
        { input = it },
        locked,
        onDone = check,
        placeholder = stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.language)),
        singleLine = false,
    )
    footer.ready = input.text.isNotBlank()
    footer.onCheck = check
}

/** A film, series, book or song that fits the topic. */
@Composable
internal fun CultureEx(ex: Ex.Tip, footer: FooterState) {
    val c = ex.culture
    footer.cardLabel = Res.string.common_next
    Tag(stringResource(Res.string.tag_culture), C.GoldDeep)
    Title(c.title, spoken = foreign(c.title))
    val kind = stringResource(
        when (c.kind) {
            "film" -> Res.string.culture_film;
            "series" -> Res.string.culture_series;
            "book" -> Res.string.culture_book;
            else -> Res.string.culture_song
        },
    )
    Text("$kind · ${c.by} · ${c.year}", color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 21.sp)
    if (c.local.isNotEmpty()) {
        Text(
            stringResource(Res.string.culture_local_title, c.local),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        )
    }
    Spacer(Modifier.height(14.dp))
    FunBox(c.body)
}
