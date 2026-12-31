package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.LanguageProfile
import pl.lisio.app.logic.MistakeType
import pl.lisio.app.logic.SentenceChecker
import pl.lisio.app.logic.SentenceResult
import pl.lisio.app.logic.WordInfo
import pl.lisio.app.logic.isSpeakableQuestion
import pl.lisio.app.logic.isTypo
import pl.lisio.app.logic.levenshtein
import pl.lisio.app.logic.matchesWithoutAccents
import pl.lisio.app.logic.normAnswer
import pl.lisio.app.model.TypedGrammar
import pl.lisio.app.resources.*

@Composable
internal fun TypeEx(app: AppController, lesson: LessonUiState, on: LessonActions, ex: Ex.Type, footer: FooterState, locked: Boolean) {
    var input by remember { mutableStateOf(TextFieldValue("")) }
    val text = input.text
    var hint by remember { mutableStateOf<UiText?>(null) } // second chance: hint for an almost correct answer
    val context = ex.context
    if (ex.dictation) {
        Tag(stringResource(Res.string.tag_listening), C.BlueText)
        Title(stringResource(Res.string.ex_dictation_title))
        ListenButtons(app, ex.w.text)
    } else if (context != null) {
        Title(stringResource(Res.string.ex_context_title))
        FoxBubble(context.translation)
        val sentence = gapped(context.text, ex.w.text)
        Text(
            sentence,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 30.sp,
            color = C.Text,
            modifier = Modifier.padding(top = 8.dp).says(spokenGap(sentence, foreign = true)),
        )
        Text(
            stringResource(Res.string.ex_context_word, ex.w.translation),
            color = C.Muted,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
        )
    } else {
        Title(stringResource(Res.string.ex_type_title, LanguageNames.adverb(app.courseInfo.language)))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 22.dp)) {
            if (ex.w.img.isNotEmpty()) {
                WordPicture(ex.w.img, Modifier.size(96.dp), debug = app.platform.debugBuild)
                Spacer(Modifier.width(14.dp))
            }
            Text(ex.w.translation, autoSize = WholeWords(26.sp), fontSize = 26.sp, fontWeight = FontWeight.Black, color = C.Text)
        }
    }
    val check: () -> kotlin.Unit = {
        val v = normAnswer(text, app.lang)
        val goods = (listOf(ex.w.text) + ex.w.alts).map { normAnswer(it, app.lang) }
        val ans = ex.context?.text ?: (ex.w.text + " – " + ex.w.translation)
        val aloud = ex.context?.text ?: ex.w.text
        val retry = hint != null
        when {
            v in goods -> on.submit(
                true,
                speakOnOk = aloud,
                mnemonicWord = ex.w,
                grade = if (retry) Grade.HARD else Grade.GOOD,
                note = if (retry) text(Res.string.feedback_second_try) else null,
            )
            matchesWithoutAccents(v, goods, app.lang) ->
                on.submit(true, note = text(Res.string.feedback_accent, ex.w.text), speakOnOk = aloud, grade = Grade.HARD)
            isTypo(v, goods, app.known, app.lang) ->
                on.submit(true, note = text(Res.string.feedback_typo, ex.w.text), speakOnOk = aloud, grade = Grade.HARD)
            !retry && v.isNotEmpty() && goods.any { it.length >= 3 && levenshtein(v, it) <= 2 } ->
                hint = text(Res.string.ex_type_hint, maskHint(ex.w.text))
            else -> on.submit(false, answer = ans, yours = text.trim(), mnemonicWord = ex.w)
        }
    }
    hint?.let { HintLine(it.resolve(), Modifier.padding(bottom = 10.dp)) }
    AnswerField(
        app,
        input,
        { input = it },
        locked,
        onDone = check,
        placeholder = if (ex.dictation) {
            stringResource(Res.string.ex_answer_placeholder)
        } else {
            stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.language))
        },
    )
    if (ex.dictation) CantListen(lesson, on, locked)
    footer.ready = text.isNotBlank()
    footer.onCheck = { check() }
}

/** The sentence with a gap in place of [form]. */
private fun gapped(sentence: String, form: String): String =
    WordInfo.findWord(sentence, form.lowercase())?.let { sentence.replaceRange(it, "_____") } ?: sentence

/** Hint: the first letter of each word, the rest as underscores ("t____ y__"). */
private fun maskHint(text: String): String =
    text.split(" ").joinToString("  ") { w -> w.mapIndexed { i, c -> if (i == 0 || !c.isLetter()) c else '_' }.joinToString(" ") }

/**
 * Type the whole sentence. Other correct translations count as correct, and a mistake costs no heart:
 * no list of translations is complete, so the feedback compares instead of punishing.
 */
@Composable
internal fun WriteEx(app: AppController, on: LessonActions, ex: Ex.Write, footer: FooterState, locked: Boolean) {
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var hint by remember { mutableStateOf<UiText?>(null) }
    var type by remember { mutableStateOf<MistakeType?>(null) } // recognised in the first wrong try
    val checker = remember(app.known) { SentenceChecker(app.known) }
    Title(stringResource(Res.string.ex_write_title, LanguageNames.adverb(app.courseInfo.language)))
    FoxBubble(ex.s.translation)
    val check: () -> kotlin.Unit = {
        val retry = hint != null
        val found = checker.diagnose(input.text, ex.s) ?: type
        when (val r = checker.check(input.text, ex.s)) {
            is SentenceResult.Correct -> on.submit(
                true,
                speakOnOk = ex.s.text,
                grade = if (retry) Grade.HARD else Grade.GOOD,
                mistake = type,
                note = when {
                    !r.same -> text(Res.string.feedback_other_version, ex.s.text)
                    retry -> text(Res.string.feedback_second_try)
                    else -> null
                },
            )
            is SentenceResult.Almost -> on.submit(true, speakOnOk = ex.s.text, grade = Grade.HARD, note = almostNote(r, ex.s.text))
            is SentenceResult.Close if !retry -> {
                type = found
                hint = closeHint(r, app.lang)
            }
            else -> on.submit(
                false,
                answer = ex.s.text,
                yours = input.text.trim(),
                soft = true,
                mistake = found,
                why = found?.let { mistakeTip(it, app.lang) },
            )
        }
    }
    hint?.let { HintLine(it.resolve(), Modifier.padding(bottom = 10.dp)) }
    Spacer(Modifier.height(10.dp))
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
    footer.onCheck = { check() }
}

private fun almostNote(r: SentenceResult.Almost, model: String): UiText = almostNote(r.detail, model)

internal fun almostNote(detail: SentenceResult.Detail, model: String): UiText = text(
    when (detail) {
        SentenceResult.Detail.TYPO -> Res.string.feedback_typo
        SentenceResult.Detail.ACCENT -> Res.string.feedback_accent
        SentenceResult.Detail.ARTICLE -> Res.string.feedback_article
    },
    model,
)

private fun closeHint(r: SentenceResult.Close, lang: LanguageProfile): UiText = when (r.problem) {
    SentenceResult.Problem.ORDER -> orderHint(lang)
    SentenceResult.Problem.MISSING -> text(Res.string.ex_write_hint_missing)
    SentenceResult.Problem.EXTRA -> text(Res.string.ex_write_hint_extra)
    SentenceResult.Problem.WORD -> r.word?.let { text(Res.string.ex_write_hint_word, it) } ?: text(Res.string.ex_write_hint_one)
}

/** Where the order is free, another one is not simply wrong. */
private fun orderHint(lang: LanguageProfile): UiText = text(
    if (lang.freeWordOrder) Res.string.ex_build_hint_free else Res.string.ex_build_hint,
)

/** Instruction of a typed grammar task. */
internal fun grammarTitle(kind: String): StringResource = when (kind) {
    "fix" -> Res.string.ex_grammar_fix
    "ask" -> Res.string.ex_grammar_ask
    "neg" -> Res.string.ex_grammar_neg
    else -> Res.string.ex_grammar_gap
}

/** Grammar written instead of chosen. The first wrong try gives a hint, so a slip is not a mistake yet. */
@Composable
internal fun GwEx(app: AppController, on: LessonActions, ex: Ex.Gw, footer: FooterState, locked: Boolean) {
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var hint by remember { mutableStateOf<UiText?>(null) }
    var type by remember { mutableStateOf<MistakeType?>(null) }
    val checker = remember(app.known) { SentenceChecker(app.known) }
    val gap = ex.g.kind == TypedGrammar.GAP
    Title(stringResource(grammarTitle(ex.g.kind)))
    SectionCard {
        Text(
            ex.g.q,
            if ("__" in ex.g.q) Modifier.says(spokenGap(ex.g.q, isSpeakableQuestion(ex.g.q, app.lang))) else Modifier,
            fontSize = 20.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Black,
        )
        if (ex.g.translation.isNotEmpty()) {
            Text(ex.g.translation, color = C.Muted, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        }
    }
    val speak = ex.g.full.takeIf { isSpeakableQuestion("___$it", app.lang) }
    val check: () -> kotlin.Unit = {
        val retry = hint != null
        val found = checker.diagnose(input.text, ex.g) ?: type
        when (val r = checker.check(input.text, ex.g)) {
            is SentenceResult.Correct -> on.submit(
                true,
                speakOnOk = speak,
                grade = if (retry) Grade.HARD else Grade.GOOD,
                mistake = type,
                note = when {
                    !r.same -> text(Res.string.feedback_other_version, ex.g.full)
                    retry -> text(Res.string.feedback_second_try)
                    else -> null
                },
            )
            is SentenceResult.Almost -> on.submit(true, speakOnOk = speak, grade = Grade.HARD, note = almostNote(r, ex.g.full))
            is SentenceResult.Close if !retry -> {
                type = found
                hint = closeHint(r, app.lang)
            }
            SentenceResult.Wrong if !retry -> {
                type = found
                hint = text(Res.string.ex_grammar_hint)
            }
            else -> on.submit(false, answer = ex.g.full, yours = input.text.trim(), why = raw(ex.why), soft = !gap, mistake = found)
        }
    }
    hint?.let { HintLine(it.resolve(), Modifier.padding(bottom = 10.dp)) }
    Spacer(Modifier.height(10.dp))
    AnswerField(
        app,
        input,
        { input = it },
        locked,
        onDone = check,
        placeholder = stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.language)),
        singleLine = gap,
    )
    footer.ready = input.text.isNotBlank()
    footer.onCheck = { check() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FillEx(app: AppController, on: LessonActions, ex: Ex.Fill, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    Title(stringResource(Res.string.ex_fill_title))
    FoxBubble(ex.s.translation)
    val punct = ex.s.text.lastOrNull()?.takeIf { it in ".!?" }?.toString() ?: ""
    val sentence = ex.toks
        .mapIndexed { i, t ->
            if (i != ex.blank) {
                t
            } else if (sel >= 0) {
                ex.opts[sel]
            } else {
                "___"
            }
        }.joinToString(" ") + punct
    FlowRow(
        Modifier.padding(vertical = 8.dp).says(spokenGap(sentence, foreign = true)), // the words one by one would not tell where the gap is
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ex.toks.forEachIndexed { i, t ->
            val last = i == ex.toks.lastIndex
            if (i == ex.blank) {
                Box(Modifier.widthIn(min = 84.dp).border(width = 0.dp, color = Color.Transparent).padding(bottom = 2.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (sel >= 0) ex.opts[sel] else " ",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = C.PrimaryText,
                        )
                        Box(Modifier.width(84.dp).height(3.dp).background(C.Primary))
                    }
                }
                if (last && punct.isNotEmpty()) Text(punct, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            } else {
                Text(t + if (last) punct else "", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = C.Text)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        ex.opts.forEachIndexed { i, o ->
            OptionCard(
                selected = sel == i,
                radius = 14.dp,
                onClick = if (locked) {
                    null
                } else {
                    (
                        {
                            sel = i
                            app.sayTapped(o)
                        }
                        )
                },
            ) {
                Text(
                    foreign(o),
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                )
            }
        }
    }
    footer.ready = sel >= 0
    footer.onOption = { i ->
        if (!locked && i in ex.opts.indices) {
            sel = i
            app.platform.tts.speak(ex.opts[i])
        }
    }
    footer.onCheck = {
        // an extra sentence trains a word, so only the word is remembered
        val given = if (ex.extraSentence != null) {
            ex.opts[sel]
        } else {
            ex.toks.mapIndexed { i, t -> if (i == ex.blank) ex.opts[sel] else t }.joinToString(" ")
        }
        on.submit(ex.opts[sel].equals(ex.ans, ignoreCase = true), answer = ex.s.text, speakOnOk = ex.s.text, given = given)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BuildEx(app: AppController, lesson: LessonUiState, on: LessonActions, ex: Ex.Build, footer: FooterState, locked: Boolean) {
    val chosen = remember { mutableStateListOf<Int>() }
    var hint by remember { mutableStateOf<UiText?>(null) } // second chance: right words, wrong order
    val checker = remember(app.known) { SentenceChecker(app.known) }
    if (ex.listen) {
        Tag(stringResource(Res.string.tag_listening), C.BlueText)
        Title(stringResource(Res.string.ex_build_listen_title))
        ListenButtons(app, ex.s.text)
    } else {
        Title(stringResource(Res.string.ex_build_translate_title))
        FoxBubble(ex.s.translation)
    }
    hint?.let { HintLine(it.resolve(), Modifier.padding(top = 4.dp)) }
    // tiles that move are not enough for a screen reader: it says the whole sentence after every change
    val mineSoFar = buildAnnotatedString {
        if (chosen.isEmpty()) {
            append(stringResource(Res.string.a11y_empty_sentence))
        } else {
            append(stringResource(Res.string.a11y_your_sentence))
            append(" ")
            append(foreign(chosen.joinToString(" ") { ex.tiles[it] }))
        }
    }
    Box(
        Modifier.fillMaxWidth().height(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            this.text = mineSoFar
        },
    )
    // answer area: two rows, so the tiles stay in place; one next to an earlier mistake on a small phone, or they would not fit
    val rows = if (lesson.earlierMistake != null && LocalExerciseHeight.current < 460.dp) 60.dp else 112.dp
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = rows).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chosen.forEachIndexed { k, i ->
            OptionCard(
                radius = 14.dp,
                action = stringResource(Res.string.a11y_remove_word),
                onClick = if (locked) {
                    null
                } else {
                    (
                        {
                            chosen.removeAt(k)
                            kotlin.Unit
                        }
                        )
                },
            ) {
                Text(
                    foreign(ex.tiles[i]),
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                )
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(C.Line))
    Spacer(Modifier.height(20.dp))
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ex.tiles.forEachIndexed { i, w ->
            val used = i in chosen
            OptionCard(
                radius = 14.dp,
                state = if (used) OptState.Gone else OptState.Normal,
                action = stringResource(Res.string.a11y_add_word),
                onClick = if (locked || used) {
                    null
                } else {
                    (
                        {
                            chosen.add(i)
                            app.sayTapped(w)
                        }
                        )
                },
            ) {
                Text(
                    foreign(w),
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = if (used) Color.Transparent else C.Text,
                )
            }
        }
    }
    if (ex.listen) CantListen(lesson, on, locked)
    footer.ready = chosen.isNotEmpty()
    footer.onCheck = {
        val mine = chosen.joinToString(" ") { ex.tiles[it] }
        val same = mine.equals(ex.toks.joinToString(" "), ignoreCase = true)
        val retry = hint != null
        val sameWords = chosen.map { ex.tiles[it].lowercase() }.sorted() == ex.toks.map { it.lowercase() }.sorted()
        // what was heard has one order, a translation may have more
        val ok = same || (!ex.listen && sameWords && checker.check(mine, ex.s) is SentenceResult.Correct)
        when {
            ok -> on.submit(
                true,
                speakOnOk = ex.s.text,
                grade = if (retry) Grade.HARD else Grade.GOOD,
                mistake = if (retry) MistakeType.ORDER else null,
                note = when {
                    !same -> text(Res.string.feedback_other_version, ex.s.text)
                    retry -> text(Res.string.feedback_second_try)
                    else -> null
                },
            )
            !retry && sameWords -> hint = if (ex.listen) text(Res.string.ex_build_hint) else orderHint(app.lang)
            else -> {
                // what was misheard says nothing about grammar
                val found = if (ex.listen) null else checker.diagnose(mine, ex.s)
                on.submit(
                    false,
                    answer = ex.s.text + if (ex.listen) " – " + ex.s.translation else "",
                    yours = mine,
                    speakOnOk = ex.s.text,
                    soft = sameWords && !ex.listen && app.lang.freeWordOrder,
                    mistake = found,
                    why = found?.let { mistakeTip(it, app.lang) },
                )
            }
        }
    }
}
