package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.MatchRound
import pl.lisio.app.logic.isSpeakableQuestion
import pl.lisio.app.logic.stripTags
import pl.lisio.app.model.Word
import pl.lisio.app.resources.*

/**
 * Picture exercise: the learner sees and hears the target-language word and picks a picture (EN → picture).
 * The options are pictures only, so the task cannot be solved without understanding the word.
 */
@Composable
internal fun PickEx(app: AppController, on: LessonActions, ex: Ex.Pick, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    if (ex.tag == null) Tag(stringResource(Res.string.tag_word))
    Title(stringResource(Res.string.ex_pick_title))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 18.dp)) {
        SayButton(app, ex.w.text)
        Spacer(Modifier.width(14.dp))
        Text(foreign(ex.w.text), autoSize = WholeWords(28.sp), fontSize = 28.sp, fontWeight = FontWeight.Black, color = C.Text)
    }
    // the size stays when the feedback sheet comes up and takes some of the room
    val room = LocalExerciseHeight.current
    var height by remember { mutableStateOf(room) }
    if (!locked && height != room) height = room
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        // two rows under the word have to fit on the screen; the smallest size still shows what is in the picture
        val side = minOf((maxWidth - 12.dp) / 2, (height - 170.dp) / 2, 260.dp).coerceAtLeast(116.dp)
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            ex.opts.chunked(2).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEachIndexed { c, w ->
                        val i = r * 2 + c
                        val state = optionState(locked, right = w == ex.w, selected = sel == i)
                        OptionCard(
                            Modifier.width(side),
                            selected = sel == i,
                            state = state,
                            radius = 22.dp,
                            line = if (sel == i || state == OptState.Right) 4.dp else 1.dp,
                            onClick = if (locked) null else ({ sel = i }),
                        ) {
                            WordPicture(
                                w.img,
                                Modifier.fillMaxWidth().padding(6.dp).semantics { contentDescription = w.translation },
                                corner = 16.dp,
                                debug = app.platform.debugBuild,
                            )
                            if (state != OptState.Normal || sel == i) OptionMark(state, Modifier.align(Alignment.TopEnd).padding(12.dp))
                            if (app.showKeyHints) {
                                KeyHint(
                                    i,
                                    sel == i,
                                    Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(7.dp)).background(C.Surface),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in ex.opts.indices) sel = i }
    footer.onCheck = {
        on.submit(
            ex.opts[sel] == ex.w,
            answer = ex.w.text + " – " + ex.w.translation,
            mnemonicWord = ex.w,
            given = ex.opts[sel].translation,
        )
    }
}

@Composable
internal fun ChoiceEx(
    app: AppController,
    title: String,
    text: String,
    opts: List<String>,
    right: Int,
    footer: FooterState,
    locked: Boolean,
    onResult: (Int) -> kotlin.Unit,
) {
    var sel by remember { mutableStateOf(-1) }
    Title(title)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 22.dp)) {
        SayButton(app, text)
        Spacer(Modifier.width(14.dp))
        Text(foreign(text), autoSize = WholeWords(24.sp), fontSize = 24.sp, fontWeight = FontWeight.Black, color = C.Text)
    }
    OptionList(opts, sel, locked, app.showKeyHints, right) { sel = it }
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in opts.indices) sel = i }
    footer.onCheck = { onResult(sel) }
}

@Composable
internal fun GqEx(app: AppController, on: LessonActions, ex: Ex.Gq, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    if (ex.tag == null) Tag(stringResource(Res.string.tag_check_yourself))
    val shown = if (sel >= 0 && "___" in ex.q) ex.q.replace("___", "[ ${ex.opts[sel]} ]") else ex.q
    val english = isSpeakableQuestion(ex.q, app.lang)
    Title(shown, spoken = if ("___" in ex.q) spokenGap(if (sel >= 0) ex.q.replace("___", ex.opts[sel]) else ex.q, english) else null)
    OptionList(ex.opts, sel, locked, app.showKeyHints, ex.opts.indexOf(ex.ans), foreign = "___" in ex.q) { sel = it }
    footer.ready = sel >= 0
    val full = if ("___" in ex.q) ex.q.replace("___", ex.ans) else ex.ans
    footer.onOption = { i -> if (!locked && i in ex.opts.indices) sel = i }
    footer.onCheck = {
        on.submit(ex.opts[sel] == ex.ans, answer = full, why = raw(ex.why), speakOnOk = if (english) full else null, given = ex.opts[sel])
    }
}

@Composable
internal fun PairExView(app: AppController, lesson: LessonUiState, on: LessonActions, ex: Ex.PairEx, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    Tag(stringResource(Res.string.tag_pronunciation, ex.group.sound), C.BlueText)
    Title(stringResource(Res.string.ex_pair_title))
    ListenButtons(app, ex.target)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(ex.pair.a to ex.pair.aTranslation, ex.pair.b to ex.pair.bTranslation).forEachIndexed { i, (text, translation) ->
            OptionCard(Modifier.weight(1f), selected = sel == i, onClick = if (locked) null else ({ sel = i })) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(foreign(text), autoSize = WholeWords(24.sp), fontSize = 24.sp, fontWeight = FontWeight.Black, color = C.Text)
                    Text(translation, fontSize = 14.sp, color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }
    }
    CantListen(lesson, on, locked)
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in 0..1) sel = i }
    footer.onCheck = {
        val ok = (sel == 0) == ex.targetIsA
        on.submit(
            ok,
            answer = "${ex.target} (${if (ex.targetIsA) ex.pair.aTranslation else ex.pair.bTranslation})",
            why = raw(stripTags(ex.group.tip)),
            markKey = false,
        )
    }
}

@Composable
internal fun MatchEx(app: AppController, lesson: LessonUiState, on: LessonActions, ex: Ex.Match, footer: FooterState) {
    val left = remember { ex.pairs.shuffled(app.rnd) }
    val right = remember { ex.pairs.shuffled(app.rnd) }
    val round = remember { MatchRound(ex.pairs.map { it.text }) }
    var version by remember { mutableStateOf(0) } // bumps after every pick, so the round's state is re-read
    var wrong by remember { mutableStateOf<Pair<String, String>?>(null) }
    var lastWrong by remember { mutableStateOf<Pair<Word, Word>?>(null) } // explained until the next correct pair
    footer.hidden = lesson.feedback == null
    val unit = app.known.units[ex.ui]
    fun keyOf(text: String) = unit.words.first { it.text == text }.id

    /** [missedBefore]: the left item had a wrong attempt before this pick (only its first attempt is recorded in memory). */
    fun after(l: String?, r: String?, missedBefore: Boolean, outcome: MatchRound.Outcome) {
        version++
        when (outcome) {
            MatchRound.Outcome.MATCH -> {
                if (!missedBefore) on.markMatch(keyOf(l!!), true)
                lastWrong = null
            }
            MatchRound.Outcome.MISS -> {
                val wl = l!!
                val wr = r!!
                if (!missedBefore) on.markMatch(keyOf(wl), false)
                on.matchMistake()
                wrong = wl to wr
                lastWrong = ex.pairs.first { it.text == l } to ex.pairs.first { it.text == r }
            }
            MatchRound.Outcome.NONE -> {}
        }
    }
    // timing lives in effects keyed on what they wait for, so a new pick never cancels them (#105)
    LaunchedEffect(round.done) {
        if (round.done && lesson.feedback == null) {
            delay(350)
            on.submit(true, markKey = false)
        }
    }
    LaunchedEffect(wrong) {
        if (wrong != null) {
            delay(600)
            wrong = null
        }
    }
    version // read so the cards recompose after a pick
    Row(verticalAlignment = Alignment.CenterVertically) {
        Tag(stringResource(Res.string.tag_match), C.OkText)
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(Res.string.ex_match_progress, round.matchedCount, ex.pairs.size),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = C.Muted,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
        )
    }
    Title(stringResource(Res.string.ex_match_title))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            left.forEach { w ->
                val st = when {
                    round.isMatched(w.text) -> OptState.Gone
                    wrong?.first == w.text -> OptState.Wrong
                    else -> OptState.Normal
                }
                OptionCard(Modifier.fillMaxWidth().heightIn(min = 56.dp), selected = round.left == w.text, state = st, onClick = {
                    app.sayTapped(w.text)
                    val r = round.right
                    val before = round.wasMissed(w.text)
                    after(w.text, r, before, round.pickLeft(w.text))
                }) {
                    Text(
                        foreign(w.text),
                        Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.ExtraBold,
                        autoSize = WholeWords(16.sp),
                        fontSize = 16.sp,
                        color = if (st == OptState.Gone) C.Muted.copy(alpha = 0.6f) else C.Text,
                    )
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            right.forEach { w ->
                val st = when {
                    round.isMatched(w.text) -> OptState.Gone
                    wrong?.second == w.text -> OptState.Wrong
                    else -> OptState.Normal
                }
                OptionCard(Modifier.fillMaxWidth().heightIn(min = 56.dp), selected = round.right == w.text, state = st, onClick = {
                    val l = round.left
                    val before = l != null && round.wasMissed(l)
                    after(l, w.text, before, round.pickRight(w.text))
                }) {
                    Text(
                        w.translation,
                        Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.ExtraBold,
                        autoSize = WholeWords(16.sp),
                        fontSize = 16.sp,
                        color = if (st == OptState.Gone) C.Muted.copy(alpha = 0.6f) else C.Text,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    val explained = lastWrong
    if (explained != null) {
        val (l, r) = explained
        HintLine(
            stringResource(Res.string.ex_match_wrong, l.text, l.translation, r.translation, r.text),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    } else {
        Text(
            stringResource(Res.string.ex_match_hint),
            color = C.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
