package pl.lisio.app.ui

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.graphicsLayer
import pl.lisio.app.model.Word
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import org.jetbrains.compose.resources.StringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.lisio.app.ai.ChatMsg
import pl.lisio.app.ai.Prompts
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.MatchRound
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Plan
import pl.lisio.app.logic.Planner
import pl.lisio.app.logic.SentenceChecker
import pl.lisio.app.logic.SentenceResult
import pl.lisio.app.logic.isTypo
import pl.lisio.app.logic.MistakeType
import pl.lisio.app.model.TypedGrammar
import pl.lisio.app.logic.needsListening
import pl.lisio.app.logic.needsSpeaking
import pl.lisio.app.logic.levenshtein
import pl.lisio.app.logic.normAnswer
import pl.lisio.app.logic.recognisedWords
import pl.lisio.app.logic.WordInfo
import pl.lisio.app.logic.speechScore
import pl.lisio.app.model.Sentence
import pl.lisio.app.logic.isSpeakableQuestion
import pl.lisio.app.logic.matchesWithoutAccents
import pl.lisio.app.logic.stripTags
import pl.lisio.app.logic.ExTag
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.*

/** Footer state set by the current exercise. */
class FooterState {
    var ready by mutableStateOf(false)
    var hidden by mutableStateOf(false)
    var cardLabel by mutableStateOf<StringResource?>(null)
    var checkLabel by mutableStateOf(Res.string.common_check)
    /** Replaces the footer button (flashcard ratings). */
    var content by mutableStateOf<(@Composable () -> kotlin.Unit)?>(null)
    var onCheck: (() -> kotlin.Unit)? = null
    /** Choice exercises: selects option n (keys 1–4). */
    var onOption: ((Int) -> kotlin.Unit)? = null
}

/** Height of the exercise area between the progress bar and the footer. */
internal val LocalExerciseHeight = staticCompositionLocalOf { Dp.Infinity }

@Composable
fun LessonScreen(app: AppController, lc: LessonController) {
    if (lc.outOfHearts) { OutOfHeartsScreen(app, lc); return }
    val session = (lc.mode as? LessonMode.Session)?.kind?.takeIf { it == SessionKind.REVIEW || it == SessionKind.MISTAKES }
    Box(Modifier.fillMaxSize()) {
    val footer = remember(lc.stepId) { FooterState() }
    // The focus starts at the title of each task. When what had it goes away (an answer that can no longer be changed), it goes back there, or the keys would stop working.
    // Not while a screen reader reads the result: moving the focus would interrupt it.
    val start = remember(lc.stepId) { TaskStart() }
    val byKeyboard = LocalKeyboardUse.current
    var inside by remember { mutableStateOf(false) }
    LaunchedEffect(lc.stepId) {
        // a screen reader first goes through the new screen and would move its own focus to the first element, which is the progress bar
        if (app.platform.screenReader) delay(READER_LOOKS_AROUND)
        runCatching { start.focus.requestFocus() }
    }
    LaunchedEffect(lc.stepId, lc.feedback) { withFrameNanos { }; if (!inside && !app.platform.screenReader) runCatching { start.focus.requestFocus() } }
    CompositionLocalProvider(LocalTaskStart provides start) {
    Column(
        Modifier.fillMaxSize().background(C.Ground).belowSystemBar()
            .onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && app.leaveQuestion == null && handleLessonKey(e.key, lc, footer, enter = start.waiting || !byKeyboard.value) }
            .onFocusChanged { inside = it.hasFocus },
    ) {
        if (session != null) SessionHeader(session, lc) { app.back() }
        else Row(Modifier.inTheMiddle(LESSON_WIDTH).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(LisIcons.Close, stringResource(Res.string.cd_close)) { app.back() }
            Spacer(Modifier.width(12.dp))
            ProgressBar(lc.progress, Modifier.weight(1f), name = stringResource(Res.string.a11y_progress))
            Spacer(Modifier.width(12.dp))
            if (lc.heartsOn) Hearts(lc.hearts)
        }
        val wide = LocalWide.current
        Row(Modifier.weight(1f).inTheMiddle(LESSON_WIDTH)) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                val room = maxHeight
                key(lc.stepId) {
                    Column(Modifier.widthIn(max = PAGE_WIDTH).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (wide) 32.dp else 18.dp, vertical = 6.dp)) {
                        lc.current.tag?.let { Tag(it.label()); Spacer(Modifier.height(4.dp)) }
                        lc.earlierMistake?.let { EarlierMistakeNote(app, it) }
                        CompositionLocalProvider(LocalExerciseHeight provides room) { ExerciseView(app, lc, lc.current, footer, locked = lc.feedback != null) }
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
            if (wide) LessonSidePanel(app, lc)
        }
        Footer(app, lc, footer)
    }
    }
    }
}

/** Time a screen reader needs to find its way on a new screen, measured with TalkBack 16. */
private const val READER_LOOKS_AROUND = 900L

/** How many hearts are left. */
@Composable
internal fun Hearts(count: Int) = Row(Modifier.says(stringResource(Res.string.a11y_hearts, count)), verticalAlignment = Alignment.CenterVertically) {
    LisIcon(LisIcons.Heart, C.BadText, 22.dp)
    Spacer(Modifier.width(4.dp))
    Text("$count", fontWeight = FontWeight.Black, color = C.BadText, fontSize = 17.sp)
}

/**
 * Keyboard shortcuts (hardware keyboard, desktop): Enter = the footer button (check / continue / next),
 * 1–4 = pick an option in choice exercises. Returns true when the key was used.
 * [enter] = false when Enter belongs to a button or an answer that has the focus.
 */
private fun handleLessonKey(key: Key, lc: LessonController, footer: FooterState, enter: Boolean): Boolean {
    if (key == Key.Enter || key == Key.NumPadEnter) {
        if (!enter) return false
        when {
            lc.feedback != null -> lc.next()
            footer.cardLabel != null -> lc.cardNext()
            footer.ready && !footer.hidden && footer.content == null -> footer.onCheck?.invoke()
            else -> return false
        }
        return true
    }
    val option = optionOf(key)
    val select = footer.onOption
    if (option == null || select == null || lc.feedback != null) return false
    select(option)
    return true
}

/** Option chosen with the keys 1–4, or null for any other key. */
internal fun optionOf(key: Key): Int? = listOf(Key.One, Key.Two, Key.Three, Key.Four).indexOf(key).takeIf { it >= 0 }
    ?: listOf(Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4).indexOf(key).takeIf { it >= 0 }

@Composable
private fun Footer(app: AppController, lc: LessonController, footer: FooterState) {
    val fb = lc.feedback
    // first encounter with an item: a mistake is a guess, so the feedback is neutral (not red)
    val learnNew = fb != null && !fb.ok && fb.firstTime
    val bg by animateColorAsState(when { fb == null -> C.Surface; fb.ok -> C.OkLight; learnNew -> C.PrimaryLight; else -> C.BadLight })
    val scope = rememberCoroutineScope()
    var mnemonic by remember(lc.stepId, fb) { mutableStateOf<String?>(null) }
    var loading by remember(lc.stepId, fb) { mutableStateOf(false) }
    if (fb == null && footer.hidden) { Spacer(Modifier.aboveSystemBar()); return }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(bg).aboveSystemBar()
            .inTheMiddle(LESSON_WIDTH).padding(end = if (LocalWide.current) SIDE_PANEL else 0.dp).pageWidth()
            .padding(horizontal = if (LocalWide.current) 32.dp else 18.dp).padding(top = if (fb == null) 14.dp else 18.dp, bottom = 14.dp),
    ) {
        // always there, also without a result: a screen reader reads out what changes inside it
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) { if (fb != null) {
            val accent = when { fb.ok -> C.OkDeep; learnNew -> C.PrimaryDeep; else -> C.BadDeep }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LisIcon(when { fb.ok -> LisIcons.Check; learnNew -> LisIcons.Star; else -> LisIcons.Close }, accent, 22.dp)
                Spacer(Modifier.width(8.dp))
                Text(fb.title.resolve(), fontSize = 20.sp, fontWeight = FontWeight.Black, color = accent)
            }
            fb.answer?.let { Text(it, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = if (learnNew) C.PrimaryDeep else C.BadDeep) }
            fb.yours?.takeIf { it.isNotBlank() }?.let {
                Text(stringResource(Res.string.feedback_yours, it), fontSize = 14.sp, color = C.Text, textDecoration = TextDecoration.LineThrough)
            }
            fb.note?.let { Text(it.resolve(), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.Text) }
            fb.why?.resolve()?.takeIf { it.isNotBlank() }?.let {
                Row(Modifier.padding(top = 4.dp)) {
                    LisIcon(LisIcons.Eye, C.Muted, 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(it, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.Text)
                }
            }
        } }
        if (fb != null) {
            val w = fb.mnemonicWord
            // the picture again; a word that needs context comes with the sentence its picture shows
            if (w != null && w.img.isNotEmpty()) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                WordPicture(w.img, Modifier.size(80.dp), corner = 16.dp, debug = app.platform.debugBuild)
                Spacer(Modifier.width(12.dp))
                // without an example the text would only repeat the answer line above
                if (w.ex != null || fb.answer == null) Column(Modifier.weight(1f)) {
                    Text(foreign(w.ex?.en ?: w.en), fontWeight = FontWeight.Black, fontSize = 16.sp, color = C.Text)
                    Text(w.ex?.pl ?: w.pl, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Text)
                }
            }
            if (w != null && !fb.ok && app.aiEnabled && app.ai.configured) {
                if (mnemonic == null) Text(
                    if (loading) stringResource(Res.string.feedback_mnemonic_loading) else stringResource(Res.string.feedback_mnemonic_ask, w.en),
                    color = C.PrimaryText, fontWeight = FontWeight.Black, fontSize = 15.sp,
                    modifier = Modifier.padding(top = 8.dp).clickable(role = Role.Button, enabled = !loading) {
                        loading = true
                        scope.launch {
                            mnemonic = try { app.ai.send(Prompts.TEACHER, listOf(ChatMsg("user", Prompts.mnemonic(w.en, w.pl))), 200) } catch (e: Exception) { e.message ?: "" }
                            loading = false
                        }
                    },
                ) else Row(Modifier.padding(top = 8.dp)) {
                    LisIcon(LisIcons.Star, C.GoldDeep, 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(mnemonic ?: "", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.Text)
                }
            }
            Spacer(Modifier.height(12.dp))
            Btn3D(
                stringResource(when { fb.ok -> Res.string.common_next; learnNew -> Res.string.common_remember; else -> Res.string.common_understood }), Modifier.fillMaxWidth(),
                color = when { fb.ok -> C.Ok; learnNew -> C.Primary; else -> C.Bad },
                shadow = when { fb.ok -> C.OkDark; learnNew -> C.PrimaryDark; else -> C.BadDark },
            ) { lc.next() }
        } else if (footer.cardLabel != null) {
            Btn3D(stringResource(footer.cardLabel!!), Modifier.fillMaxWidth()) { lc.cardNext() }
        } else {
            if (lc.isPlacementTest) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostBtn(stringResource(Res.string.placement_dont_know), Modifier.weight(1f)) { lc.dontKnow() }
                Btn3D(stringResource(Res.string.common_check), Modifier.weight(1.6f), enabled = footer.ready) { footer.onCheck?.invoke() }
            } else footer.content?.invoke() ?: Btn3D(stringResource(footer.checkLabel), Modifier.fillMaxWidth(), enabled = footer.ready) { footer.onCheck?.invoke() }
        }
    }
}

@Composable
private fun ExerciseView(app: AppController, lc: LessonController, ex: Ex, footer: FooterState, locked: Boolean) {
    val tts = app.platform.tts
    when (ex) {
        is Ex.Pick -> PickEx(app, lc, ex, footer, locked)
        is Ex.Mc -> ChoiceEx(app, lc, stringResource(Res.string.ex_mc_title), ex.w.en, ex.opts.map { it.pl }, ex.opts.indexOf(ex.w), footer, locked,
            onResult = { i -> lc.submit(ex.opts[i] == ex.w, answer = ex.w.en + " – " + ex.w.pl, mnemonicWord = ex.w, given = ex.opts[i].pl) })
        is Ex.Mcs -> ChoiceEx(app, lc, stringResource(Res.string.ex_mcs_title), ex.s.en, ex.opts.map { it.pl }, ex.opts.indexOf(ex.s), footer, locked,
            onResult = { i -> lc.submit(ex.opts[i] == ex.s, answer = ex.s.pl, given = ex.opts[i].pl) })
        is Ex.Type -> TypeEx(app, lc, ex, footer, locked)
        is Ex.Fill -> FillEx(app, lc, ex, footer, locked)
        is Ex.Build -> BuildEx(app, lc, ex, footer, locked)
        is Ex.Write -> WriteEx(app, lc, ex, footer, locked)
        is Ex.Speak -> SpeakEx(app, lc, ex, footer)
        is Ex.Flash -> FlashEx(app, lc, ex, footer)
        is Ex.Match -> MatchEx(app, lc, ex, footer)
        is Ex.Gq -> GqEx(app, lc, ex, footer, locked)
        is Ex.Gw -> GwEx(app, lc, ex, footer, locked)
        is Ex.GCard -> {
            footer.cardLabel = Res.string.common_next
            Tag("${ex.topic} · ${ex.n}/${ex.of}")
            Title(stripTags(ex.card.h))
            RichText(ex.card.body)
            Spacer(Modifier.height(14.dp))
            ExampleList(app, ex.card.ex.map { it.en to it.pl })
        }
        is Ex.GMist -> {
            Tag(stringResource(Res.string.tag_common_mistake), C.BadText)
            var sel by remember { mutableStateOf(-1) }
            footer.ready = sel >= 0
            footer.onOption = { i -> if (!locked && i in ex.opts.indices) sel = i }
            footer.onCheck = { (ex.opts[sel] == ex.m.good).let { ok -> lc.submit(ok, answer = ex.m.good, soft = true) } }
            Title(stringResource(if (locked) Res.string.ex_mistake_title else Res.string.ex_mistake_pick))
            if (!locked) {
                OptionList(ex.opts, sel, locked, app.showKeyHints) { sel = it }
                return
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.BadLight).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LisIcon(LisIcons.Close, C.BadDeep, 20.dp); Spacer(Modifier.width(8.dp))
                Text(ex.m.bad, color = C.BadDeep, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, textDecoration = TextDecoration.LineThrough)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.OkLight).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LisIcon(LisIcons.Check, C.OkDeep, 20.dp); Spacer(Modifier.width(8.dp))
                Text(ex.m.good, color = C.OkDeep, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
            Spacer(Modifier.height(14.dp))
            RichText(ex.m.why)
        }
        is Ex.GFun -> {
            footer.cardLabel = Res.string.common_super
            Tag(stringResource(Res.string.tag_fun_fact), C.GoldDeep)
            Title(stringResource(Res.string.ex_fun_title))
            FunBox(ex.text)
        }
        is Ex.SLine -> StoryLineEx(app, lc, ex, footer)
        is Ex.Sq -> StoryQuestionEx(app, lc, ex, footer, locked)
        is Ex.PairEx -> PairExView(app, lc, ex, footer, locked)
    }
    // autoplay for tasks with target-language text
    LaunchedEffect(lc.stepId) {
        delay(300)
        if (!app.speaksAlone) return@LaunchedEffect
        when (ex) {
            is Ex.Pick -> tts.speak(ex.w.en)
            is Ex.Mc -> tts.speak(ex.w.en)
            is Ex.Mcs -> tts.speak(ex.s.en)
            is Ex.Type -> if (ex.dictation) tts.speak(ex.w.en)
            is Ex.Build -> if (ex.listen) tts.speak(ex.s.en)
            is Ex.Speak -> if (ex.shadow) tts.speak(ex.s.en)
            is Ex.PairEx -> tts.speak(ex.target)
            else -> {}
        }
    }
}

@Composable
fun FunBox(html: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.FunBg).border(2.dp, C.FunBorder, RoundedCornerShape(18.dp)).padding(16.dp)) {
        if (LocalDensity.current.fontScale < LARGE_FONT) {
            Fox(40.dp)
            Spacer(Modifier.width(12.dp))
        }
        RichText(html, boldColor = C.GoldDeep)
    }
}

@Composable
fun ExampleList(app: AppController, items: List<Pair<String, String>>) {
    val voice = app.platform.tts.available
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (en, pl) ->
            OptionCard(Modifier.fillMaxWidth(), onClick = { if (voice) app.platform.tts.speak(en) else app.voiceHelp = true }) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(if (voice) C.OkLight else C.Soft), contentAlignment = Alignment.Center) {
                        LisIcon(if (voice) LisIcons.Speaker else LisIcons.SpeakerOff, if (voice) C.OkDeep else C.Muted, 19.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(foreign(en), fontWeight = FontWeight.Black, fontSize = 16.sp, color = C.Text)
                        Text(pl, color = C.Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Picture exercise: the learner sees and hears the target-language word and picks a picture (EN → picture).
 * The options are pictures only, so the task cannot be solved without understanding the word.
 */
@Composable
private fun PickEx(app: AppController, lc: LessonController, ex: Ex.Pick, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    if (ex.tag == null) Tag(stringResource(Res.string.tag_word))
    Title(stringResource(Res.string.ex_pick_title))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 18.dp)) {
        SayButton(app, ex.w.en)
        Spacer(Modifier.width(14.dp))
        Text(foreign(ex.w.en), autoSize = WholeWords(28.sp), fontSize = 28.sp, fontWeight = FontWeight.Black, color = C.Text)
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
                        OptionCard(Modifier.width(side), selected = sel == i, state = state, radius = 22.dp, line = if (sel == i || state == OptState.Right) 4.dp else 1.dp, onClick = if (locked) null else ({ sel = i })) {
                            WordPicture(w.img, Modifier.fillMaxWidth().padding(6.dp).semantics { contentDescription = w.pl }, corner = 16.dp, debug = app.platform.debugBuild)
                            if (state != OptState.Normal || sel == i) OptionMark(state, Modifier.align(Alignment.TopEnd).padding(12.dp))
                            if (app.showKeyHints) KeyHint(i, sel == i, Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(7.dp)).background(C.Surface))
                        }
                    }
                }
            }
        }
    }
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in ex.opts.indices) sel = i }
    footer.onCheck = { lc.submit(ex.opts[sel] == ex.w, answer = ex.w.en + " – " + ex.w.pl, mnemonicWord = ex.w, given = ex.opts[sel].pl) }
}

@Composable
private fun ChoiceEx(
    app: AppController, lc: LessonController, title: String, en: String, opts: List<String>, right: Int,
    footer: FooterState, locked: Boolean, onResult: (Int) -> kotlin.Unit,
) {
    var sel by remember { mutableStateOf(-1) }
    Title(title)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 22.dp)) {
        SayButton(app, en)
        Spacer(Modifier.width(14.dp))
        Text(foreign(en), autoSize = WholeWords(24.sp), fontSize = 24.sp, fontWeight = FontWeight.Black, color = C.Text)
    }
    OptionList(opts, sel, locked, app.showKeyHints, right) { sel = it }
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in opts.indices) sel = i }
    footer.onCheck = { onResult(sel) }
}

/** After the check the right option is marked, and a wrong choice next to it. */
internal fun optionState(locked: Boolean, right: Boolean, selected: Boolean) = when {
    !locked -> OptState.Normal
    right -> OptState.Right
    selected -> OptState.Wrong
    else -> OptState.Normal
}

/** Sign on a chosen or checked option, so the state does not depend on colour alone. */
@Composable
internal fun OptionMark(state: OptState, modifier: Modifier = Modifier) {
    val fill = when (state) { OptState.Right -> C.Ok; OptState.Wrong -> C.Bad; else -> C.Primary }
    Box(modifier.size(26.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
        val description = when (state) { OptState.Right -> stringResource(Res.string.cd_right); OptState.Wrong -> stringResource(Res.string.cd_wrong); else -> null }
        LisIcon(if (state == OptState.Wrong) LisIcons.Close else LisIcons.Check, Color.White, 17.dp, description)
    }
}

/** Options below each other. [right] = index of the correct one, marked once the answer is [locked]; -1 = never marked. [foreign] = they are in the language of the course. */
@Composable
fun OptionList(opts: List<String>, sel: Int, locked: Boolean, keyHints: Boolean = false, right: Int = -1, foreign: Boolean = false, onSelect: (Int) -> kotlin.Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.forEachIndexed { i, o ->
            val state = if (right >= 0) optionState(locked, i == right, sel == i) else OptState.Normal
            OptionCard(Modifier.fillMaxWidth(), selected = sel == i, state = state, onClick = if (locked) null else ({ onSelect(i) })) {
                Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (keyHints && i < 4) { KeyHint(i, sel == i); Spacer(Modifier.width(12.dp)) }
                    Text(
                        if (foreign) foreign(o) else AnnotatedString(o), Modifier.weight(1f), fontWeight = FontWeight.ExtraBold, autoSize = WholeWords(17.sp), fontSize = 17.sp,
                        color = when { state == OptState.Right -> C.OkDeep; state == OptState.Wrong -> C.BadDeep; sel == i -> C.PrimaryDeep; else -> C.Text },
                    )
                    if (state == OptState.Right || state == OptState.Wrong) OptionMark(state)
                }
            }
        }
    }
}

/** Small keyboard key label (1–4) on an option. */
@Composable
internal fun KeyHint(index: Int, selected: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).border(1.dp, if (selected) C.Primary else C.Line, RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center,
    ) { Text("${index + 1}", Modifier.clearAndSetSemantics { }, fontSize = 12.sp, fontWeight = FontWeight.Black, color = if (selected) C.PrimaryDeep else C.Muted) }
}

@Composable
private fun TypeEx(app: AppController, lc: LessonController, ex: Ex.Type, footer: FooterState, locked: Boolean) {
    var input by remember { mutableStateOf(TextFieldValue("")) }
    val text = input.text
    var hint by remember { mutableStateOf<UiText?>(null) } // second chance: hint for an almost correct answer
    if (ex.dictation) {
        Tag(stringResource(Res.string.tag_listening), C.BlueText)
        Title(stringResource(Res.string.ex_dictation_title))
        ListenButtons(app, ex.w.en)
    } else if (ex.context != null) {
        Title(stringResource(Res.string.ex_context_title))
        FoxBubble(ex.context.pl)
        val sentence = gapped(ex.context.en, ex.w.en)
        Text(sentence, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp, color = C.Text, modifier = Modifier.padding(top = 8.dp).says(spokenGap(sentence, foreign = true)))
        Text(stringResource(Res.string.ex_context_word, ex.w.pl), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
    } else {
        Title(stringResource(Res.string.ex_type_title, LanguageNames.adverb(app.courseInfo.id)))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 22.dp)) {
            if (ex.w.img.isNotEmpty()) { WordPicture(ex.w.img, Modifier.size(96.dp), debug = app.platform.debugBuild); Spacer(Modifier.width(14.dp)) }
            Text(ex.w.pl, autoSize = WholeWords(26.sp), fontSize = 26.sp, fontWeight = FontWeight.Black, color = C.Text)
        }
    }
    val check: () -> kotlin.Unit = {
        val v = normAnswer(text, app.lang)
        val goods = (listOf(ex.w.en) + ex.w.alts).map { normAnswer(it, app.lang) }
        val ans = ex.context?.en ?: (ex.w.en + " – " + ex.w.pl)
        val aloud = ex.context?.en ?: ex.w.en
        val retry = hint != null
        when {
            v in goods -> lc.submit(
                true, speakOnOk = aloud, mnemonicWord = ex.w,
                grade = if (retry) Grade.HARD else Grade.GOOD, note = if (retry) text(Res.string.feedback_second_try) else null,
            )
            matchesWithoutAccents(v, goods, app.lang) ->
                lc.submit(true, note = text(Res.string.feedback_accent, ex.w.en), speakOnOk = aloud, grade = Grade.HARD)
            isTypo(v, goods, app.known, app.lang) ->
                lc.submit(true, note = text(Res.string.feedback_typo, ex.w.en), speakOnOk = aloud, grade = Grade.HARD)
            !retry && v.isNotEmpty() && goods.any { it.length >= 3 && levenshtein(v, it) <= 2 } ->
                hint = text(Res.string.ex_type_hint, maskHint(ex.w.en))
            else -> lc.submit(false, answer = ans, yours = text.trim(), mnemonicWord = ex.w)
        }
    }
    hint?.let { HintLine(it.resolve(), Modifier.padding(bottom = 10.dp)) }
    AnswerField(
        app, input, { input = it }, locked, onDone = check,
        placeholder = if (ex.dictation) stringResource(Res.string.ex_answer_placeholder)
        else stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.id)),
    )
    if (ex.dictation) CantListen(lc, locked)
    footer.ready = text.isNotBlank()
    footer.onCheck = { check() }
}

/** The sentence with a gap in place of [form]. */
private fun gapped(sentence: String, form: String): String =
    WordInfo.findWord(sentence, form.lowercase())?.let { sentence.replaceRange(it, "_____") } ?: sentence

/** Text field for a typed answer, with the typing bar for letters missing on a Polish keyboard (Spanish á é í ó ú ü ñ ¿ ¡). */
@Composable
internal fun AnswerField(
    app: AppController, input: TextFieldValue, onChange: (TextFieldValue) -> kotlin.Unit, locked: Boolean, onDone: () -> kotlin.Unit,
    placeholder: String, singleLine: Boolean = true,
) {
    val field = remember { FocusRequester() }
    // type right away (after the title took the focus); with a screen reader the task is read first
    LaunchedEffect(Unit) { if (!app.platform.screenReader) { delay(100); runCatching { field.requestFocus() } } }
    val start = LocalTaskStart.current
    OutlinedTextField(
        value = input, onValueChange = { if (!locked) onChange(it.copy(text = it.text.replace("\n", ""))) },
        modifier = Modifier.fillMaxWidth().focusRequester(field).onFocusChanged { start?.inField = it.isFocused },
        label = { Text(stringResource(Res.string.a11y_answer)) }, placeholder = { Text(placeholder) },
        singleLine = singleLine, minLines = if (singleLine) 1 else 2, maxLines = if (singleLine) 1 else 4,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = C.Primary, unfocusedBorderColor = C.Muted, focusedLabelColor = C.PrimaryText),
        keyboardOptions = KeyboardOptions(
            capitalization = if (singleLine) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            autoCorrectEnabled = false, imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (input.text.isNotBlank() && !locked) onDone() }),
    )
    val extras = app.lang.typingExtras
    if (extras.isNotEmpty() && !locked) Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        extras.forEach { ch ->
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(C.Surface).border(1.dp, C.Line, RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onChange(insertAtCursor(input, ch)) },
                contentAlignment = Alignment.Center,
            ) { Text("$ch", fontSize = 18.sp, fontWeight = FontWeight.Black, color = C.Text) }
        }
    }
}

/**
 * Type the whole sentence. Other correct translations count as correct, and a mistake costs no heart:
 * no list of translations is complete, so the feedback compares instead of punishing.
 */
@Composable
private fun WriteEx(app: AppController, lc: LessonController, ex: Ex.Write, footer: FooterState, locked: Boolean) {
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var hint by remember { mutableStateOf<UiText?>(null) }
    var type by remember { mutableStateOf<MistakeType?>(null) } // recognised in the first wrong try
    val checker = remember(app.known) { SentenceChecker(app.known) }
    Title(stringResource(Res.string.ex_write_title, LanguageNames.adverb(app.courseInfo.id)))
    FoxBubble(ex.s.pl)
    val check: () -> kotlin.Unit = {
        val retry = hint != null
        val found = checker.diagnose(input.text, ex.s) ?: type
        when (val r = checker.check(input.text, ex.s)) {
            is SentenceResult.Correct -> lc.submit(
                true, speakOnOk = ex.s.en, grade = if (retry) Grade.HARD else Grade.GOOD, mistake = type,
                note = when { !r.same -> text(Res.string.feedback_other_version, ex.s.en); retry -> text(Res.string.feedback_second_try); else -> null },
            )
            is SentenceResult.Almost -> lc.submit(true, speakOnOk = ex.s.en, grade = Grade.HARD, note = almostNote(r, ex.s.en))
            is SentenceResult.Close if !retry -> { type = found; hint = closeHint(r) }
            else -> lc.submit(false, answer = ex.s.en, yours = input.text.trim(), soft = true, mistake = found, why = found?.let { mistakeTip(it, app.lang) })
        }
    }
    hint?.let { HintLine(it.resolve(), Modifier.padding(bottom = 10.dp)) }
    Spacer(Modifier.height(10.dp))
    AnswerField(
        app, input, { input = it }, locked, onDone = check,
        placeholder = stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.id)), singleLine = false,
    )
    footer.ready = input.text.isNotBlank()
    footer.onCheck = { check() }
}

private fun almostNote(r: SentenceResult.Almost, model: String): UiText = text(
    when (r.detail) {
        SentenceResult.Detail.TYPO -> Res.string.feedback_typo
        SentenceResult.Detail.ACCENT -> Res.string.feedback_accent
        SentenceResult.Detail.ARTICLE -> Res.string.feedback_article
    }, model,
)

private fun closeHint(r: SentenceResult.Close): UiText = when (r.problem) {
    SentenceResult.Problem.ORDER -> text(Res.string.ex_build_hint)
    SentenceResult.Problem.MISSING -> text(Res.string.ex_write_hint_missing)
    SentenceResult.Problem.EXTRA -> text(Res.string.ex_write_hint_extra)
    SentenceResult.Problem.WORD -> r.word?.let { text(Res.string.ex_write_hint_word, it) } ?: text(Res.string.ex_write_hint_one)
}

/** Instruction of a typed grammar task. */
internal fun grammarTitle(kind: String): StringResource = when (kind) {
    "fix" -> Res.string.ex_grammar_fix
    "ask" -> Res.string.ex_grammar_ask
    "neg" -> Res.string.ex_grammar_neg
    else -> Res.string.ex_grammar_gap
}

/** Grammar written instead of chosen. The first wrong try gives a hint, so a slip is not a mistake yet. */
@Composable
private fun GwEx(app: AppController, lc: LessonController, ex: Ex.Gw, footer: FooterState, locked: Boolean) {
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var hint by remember { mutableStateOf<UiText?>(null) }
    var type by remember { mutableStateOf<MistakeType?>(null) }
    val checker = remember(app.known) { SentenceChecker(app.known) }
    val gap = ex.g.kind == TypedGrammar.GAP
    Title(stringResource(grammarTitle(ex.g.kind)))
    SectionCard {
        Text(ex.g.q, if ("__" in ex.g.q) Modifier.says(spokenGap(ex.g.q, isSpeakableQuestion(ex.g.q, app.lang))) else Modifier, fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black)
        if (ex.g.pl.isNotEmpty()) Text(ex.g.pl, color = C.Muted, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
    }
    val speak = ex.g.full.takeIf { isSpeakableQuestion("___$it", app.lang) }
    val check: () -> kotlin.Unit = {
        val retry = hint != null
        val found = checker.diagnose(input.text, ex.g) ?: type
        when (val r = checker.check(input.text, ex.g)) {
            is SentenceResult.Correct -> lc.submit(
                true, speakOnOk = speak, grade = if (retry) Grade.HARD else Grade.GOOD, mistake = type,
                note = when { !r.same -> text(Res.string.feedback_other_version, ex.g.full); retry -> text(Res.string.feedback_second_try); else -> null },
            )
            is SentenceResult.Almost -> lc.submit(true, speakOnOk = speak, grade = Grade.HARD, note = almostNote(r, ex.g.full))
            is SentenceResult.Close if !retry -> { type = found; hint = closeHint(r) }
            SentenceResult.Wrong if !retry -> { type = found; hint = text(Res.string.ex_grammar_hint) }
            else -> lc.submit(false, answer = ex.g.full, yours = input.text.trim(), why = raw(ex.why), soft = !gap, mistake = found)
        }
    }
    hint?.let { HintLine(it.resolve(), Modifier.padding(bottom = 10.dp)) }
    Spacer(Modifier.height(10.dp))
    AnswerField(
        app, input, { input = it }, locked, onDone = check,
        placeholder = stringResource(Res.string.ex_type_placeholder, LanguageNames.adverb(app.courseInfo.id)), singleLine = gap,
    )
    footer.ready = input.text.isNotBlank()
    footer.onCheck = { check() }
}

/** Tip shown under an exercise (second chance, how to use it). */
@Composable
internal fun HintLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.GoldLight).padding(horizontal = 14.dp, vertical = 10.dp),
        color = C.GoldDeep, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp,
    )
}

/** "I can't listen / speak now" under an exercise: skips this and the remaining steps of that kind. */
@Composable
private fun SkipLink(label: StringResource, onClick: () -> kotlin.Unit) {
    Text(
        stringResource(label), Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(12.dp),
        color = C.Muted, fontWeight = FontWeight.Black, fontSize = 14.sp, textAlign = TextAlign.Center,
    )
}

@Composable
private fun CantListen(lc: LessonController, locked: Boolean) {
    if (!locked && !lc.isPlacementTest) SkipLink(Res.string.ex_cant_listen) { lc.skipSteps { it.needsListening() } }
}

/** Replaces the selection (or inserts at the cursor) with [ch] and puts the cursor after it. */
private fun insertAtCursor(value: TextFieldValue, ch: Char): TextFieldValue {
    val start = value.selection.min
    val text = value.text.replaceRange(start, value.selection.max, ch.toString())
    return TextFieldValue(text, TextRange(start + 1))
}

/** Hint: the first letter of each word, the rest as underscores ("t____ y__"). */
private fun maskHint(en: String): String =
    en.split(" ").joinToString("  ") { w -> w.mapIndexed { i, c -> if (i == 0 || !c.isLetter()) c else '_' }.joinToString(" ") }

@Composable
fun ListenButtons(app: AppController, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 0.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
        SpeakerButton(110.dp) { app.platform.tts.speak(text) }
        Spacer(Modifier.width(14.dp))
        SlowButton { app.platform.tts.speak(text, slow = true) }
    }
    Spacer(Modifier.height(16.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FillEx(app: AppController, lc: LessonController, ex: Ex.Fill, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    Title(stringResource(Res.string.ex_fill_title))
    FoxBubble(ex.s.pl)
    val punct = ex.s.en.lastOrNull()?.takeIf { it in ".!?" }?.toString() ?: ""
    val sentence = ex.toks.mapIndexed { i, t -> if (i != ex.blank) t else if (sel >= 0) ex.opts[sel] else "___" }.joinToString(" ") + punct
    FlowRow(
        Modifier.padding(vertical = 8.dp).says(spokenGap(sentence, foreign = true)), // the words one by one would not tell where the gap is
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ex.toks.forEachIndexed { i, t ->
            val last = i == ex.toks.lastIndex
            if (i == ex.blank) {
                Box(Modifier.widthIn(min = 84.dp).border(width = 0.dp, color = Color.Transparent).padding(bottom = 2.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (sel >= 0) ex.opts[sel] else " ", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = C.PrimaryText)
                        Box(Modifier.width(84.dp).height(3.dp).background(C.Primary))
                    }
                }
                if (last && punct.isNotEmpty()) Text(punct, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            } else Text(t + if (last) punct else "", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = C.Text)
        }
    }
    Spacer(Modifier.height(16.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ex.opts.forEachIndexed { i, o ->
            OptionCard(selected = sel == i, radius = 14.dp, onClick = if (locked) null else ({ sel = i; app.sayTapped(o) })) {
                Text(foreign(o), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
    }
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in ex.opts.indices) { sel = i; app.platform.tts.speak(ex.opts[i]) } }
    footer.onCheck = {
        // an extra sentence trains a word, so only the word is remembered
        val given = if (ex.extraSentence != null) ex.opts[sel] else ex.toks.mapIndexed { i, t -> if (i == ex.blank) ex.opts[sel] else t }.joinToString(" ")
        lc.submit(ex.opts[sel].equals(ex.ans, ignoreCase = true), answer = ex.s.en, speakOnOk = ex.s.en, given = given)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildEx(app: AppController, lc: LessonController, ex: Ex.Build, footer: FooterState, locked: Boolean) {
    val chosen = remember { mutableStateListOf<Int>() }
    var hint by remember { mutableStateOf<UiText?>(null) } // second chance: right words, wrong order
    val checker = remember(app.known) { SentenceChecker(app.known) }
    if (ex.listen) {
        Tag(stringResource(Res.string.tag_listening), C.BlueText)
        Title(stringResource(Res.string.ex_build_listen_title))
        ListenButtons(app, ex.s.en)
    } else {
        Title(stringResource(Res.string.ex_build_translate_title))
        FoxBubble(ex.s.pl)
    }
    hint?.let { HintLine(it.resolve(), Modifier.padding(top = 4.dp)) }
    // tiles that move are not enough for a screen reader: it says the whole sentence after every change
    val mineSoFar = buildAnnotatedString {
        if (chosen.isEmpty()) append(stringResource(Res.string.a11y_empty_sentence))
        else { append(stringResource(Res.string.a11y_your_sentence)); append(" "); append(foreign(chosen.joinToString(" ") { ex.tiles[it] })) }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).semantics { liveRegion = LiveRegionMode.Polite; this.text = mineSoFar })
    // answer area: two rows, so the tiles stay in place; one next to an earlier mistake on a small phone, or they would not fit
    val rows = if (lc.earlierMistake != null && LocalExerciseHeight.current < 460.dp) 60.dp else 112.dp
    FlowRow(
        Modifier.fillMaxWidth().heightIn(min = rows).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chosen.forEachIndexed { k, i ->
            OptionCard(radius = 14.dp, action = stringResource(Res.string.a11y_remove_word), onClick = if (locked) null else ({ chosen.removeAt(k); kotlin.Unit })) {
                Text(foreign(ex.tiles[i]), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(C.Line))
    Spacer(Modifier.height(20.dp))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ex.tiles.forEachIndexed { i, w ->
            val used = i in chosen
            OptionCard(radius = 14.dp, state = if (used) OptState.Gone else OptState.Normal, action = stringResource(Res.string.a11y_add_word),
                onClick = if (locked || used) null else ({ chosen.add(i); app.sayTapped(w) })) {
                Text(foreign(w), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp,
                    color = if (used) Color.Transparent else C.Text)
            }
        }
    }
    if (ex.listen) CantListen(lc, locked)
    footer.ready = chosen.isNotEmpty()
    footer.onCheck = {
        val mine = chosen.joinToString(" ") { ex.tiles[it] }
        val ok = mine.equals(ex.toks.joinToString(" "), ignoreCase = true)
        val retry = hint != null
        val sameWords = chosen.map { ex.tiles[it].lowercase() }.sorted() == ex.toks.map { it.lowercase() }.sorted()
        when {
            ok -> lc.submit(
                true, speakOnOk = ex.s.en,
                grade = if (retry) Grade.HARD else Grade.GOOD, mistake = if (retry) MistakeType.ORDER else null, note = if (retry) text(Res.string.feedback_second_try) else null,
            )
            !retry && sameWords -> hint = text(Res.string.ex_build_hint)
            else -> {
                // what was misheard says nothing about grammar
                val found = if (ex.listen) null else checker.diagnose(mine, ex.s)
                lc.submit(false, answer = ex.s.en + if (ex.listen) " – " + ex.s.pl else "", yours = mine, speakOnOk = ex.s.en, mistake = found, why = found?.let { mistakeTip(it, app.lang) })
            }
        }
    }
}

/**
 * "Say it out loud": with speech recognition (if available) or self-assessment.
 * Stages: mic → listening → (retry with what was heard | nothing heard) → self → revealed.
 */
@Composable
private fun SpeakEx(app: AppController, lc: LessonController, ex: Ex.Speak, footer: FooterState) {
    var stage by remember { mutableStateOf(if (app.micOn) "mic" else "self") } // mic | listening | nothing | self | revealed
    var heard by remember { mutableStateOf<String?>(null) }
    val alive = remember { booleanArrayOf(true) } // a late recognition result must not answer the next step
    DisposableEffect(Unit) { onDispose { alive[0] = false; app.platform.stt.cancel() } }
    footer.hidden = true
    Tag(stringResource(Res.string.tag_speak))
    if (ex.shadow) {
        Title(stringResource(Res.string.ex_shadow_title))
        ListenButtons(app, ex.s.en)
        ShadowText(app, ex.s, heard, open = stage == "revealed" || lc.feedback != null)
    } else {
        Title(stringResource(Res.string.ex_speak_title, LanguageNames.adverb(app.courseInfo.id)))
        FoxBubble(ex.s.pl)
    }
    fun listen() {
        app.platform.tts.stop() // otherwise the microphone hears the phone
        stage = "listening"
        app.platform.stt.listen { results ->
            if (!alive[0]) return@listen
            if (results.isNullOrEmpty()) { stage = "nothing"; return@listen }
            val best = results.maxBy { speechScore(ex.s.en, it, app.lang) }
            val again = heard != null
            heard = best
            when {
                speechScore(ex.s.en, best, app.lang) >= 0.8 -> lc.submit(true, note = text(Res.string.feedback_heard, best), speakOnOk = null)
                // second failed attempt: show the model answer and record a mistake
                again -> lc.submit(false, answer = ex.s.en, yours = best, soft = true)
                else -> stage = "mic"
            }
        }
    }
    when (stage) {
        "mic", "listening" -> {
            val listening = stage == "listening" && lc.feedback == null
            Text(stringResource(if (listening) Res.string.ex_speak_listening else Res.string.ex_speak_press_mic),
                color = if (listening) C.PrimaryText else C.Muted, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            MicButton(listening) { listen() }
            heard?.takeIf { lc.feedback == null }?.let { HintLine(stringResource(Res.string.ex_speak_heard_retry, it), Modifier.padding(bottom = 12.dp)) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (!ex.shadow) Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { app.platform.tts.speak(ex.s.en) }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LisIcon(LisIcons.Speaker, C.OkText, 20.dp, null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(Res.string.ex_speak_listen_model), color = C.OkText, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.weight(1f))
                Text(stringResource(Res.string.ex_speak_self_assess), Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { app.platform.stt.cancel(); stage = "self" }.padding(8.dp),
                    color = C.Muted, fontWeight = FontWeight.Black)
            }
        }
        "nothing" -> SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(C.PrimaryLight), contentAlignment = Alignment.Center) {
                    LisIcon(LisIcons.Mic, C.PrimaryDeep, 24.dp, null)
                }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(Res.string.ex_speak_nothing_title), fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
            Text(stringResource(Res.string.ex_speak_nothing_text), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostBtn(stringResource(Res.string.ex_speak_self_assess), Modifier.weight(1f)) { stage = "self" }
                Btn3D(stringResource(Res.string.ex_speak_retry), Modifier.weight(1f)) { listen() }
            }
        }
        "self" -> {
            Text(stringResource(if (ex.shadow) Res.string.ex_shadow_self_text else Res.string.ex_speak_self_text), color = C.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 14.dp))
            GhostBtn(stringResource(if (ex.shadow) Res.string.ex_shadow_compare else Res.string.ex_speak_show_answer), Modifier.fillMaxWidth()) { app.platform.tts.speak(ex.s.en); stage = "revealed" }
        }
        "revealed" -> {
            if (!ex.shadow) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.OkLight).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                SayButton(app, ex.s.en)
                Spacer(Modifier.width(12.dp))
                Text(foreign(ex.s.en), fontSize = 18.sp, fontWeight = FontWeight.Black, color = C.Text)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn3D(stringResource(Res.string.ex_speak_wrong), Modifier.weight(1f), color = C.Bad, shadow = C.BadDark) {
                    footer.hidden = false; lc.submit(false, answer = ex.s.en, soft = true, why = text(Res.string.feedback_say_again))
                }
                Btn3D(stringResource(Res.string.ex_speak_right), Modifier.weight(1f), color = C.Ok, shadow = C.OkDark) {
                    footer.hidden = false; lc.submit(true)
                }
            }
        }
    }
    if (lc.feedback == null && stage != "revealed" && !lc.isPlacementTest) SkipLink(Res.string.ex_cant_speak) {
        app.platform.stt.cancel(); lc.skipSteps { it.needsSpeaking() }
    }
    if (lc.feedback != null) footer.hidden = false
}

/**
 * Text of a sentence repeated after the speaker (#120): hidden at first, so the ear works; shown on request or after
 * the first try, with the words the recognition did not catch marked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShadowText(app: AppController, s: Sentence, heard: String?, open: Boolean) {
    var asked by remember { mutableStateOf(false) }
    if (!open && !asked && heard == null) {
        Text(stringResource(Res.string.ex_shadow_show_text), Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { asked = true }.padding(8.dp),
            color = C.BlueText, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        return
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val words = if (heard == null) s.en.split(" ").map { it to true } else recognisedWords(s.en, heard, app.lang)
        FlowRow(Modifier.says(foreign(s.en)), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            words.forEach { (w, ok) ->
                Text(w, fontSize = 21.sp, fontWeight = FontWeight.Black, color = if (ok) C.Text else C.BadText,
                    textDecoration = if (ok) null else TextDecoration.Underline)
            }
        }
        Text(s.pl, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        if (words.any { !it.second }) Text(stringResource(Res.string.ex_shadow_missed), color = C.BadText, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Large microphone button; pulses while listening. */
@Composable
private fun MicButton(listening: Boolean, onClick: () -> kotlin.Unit) {
    val description = stringResource(Res.string.cd_mic)
    Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
        if (listening) PulseRing()
        Box(
            Modifier.size(112.dp).clip(CircleShape).background(if (listening) C.Bad else C.Primary)
                .clickable(role = Role.Button, enabled = !listening, onClickLabel = description, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { LisIcon(if (listening) LisIcons.Stop else LisIcons.Mic, Color.White, 52.dp, description) }
    }
}

@Composable
private fun PulseRing() {
    val scale by pulse(1f, 1.35f)
    Box(Modifier.size(112.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(C.Bad.copy(alpha = 0.18f)))
}

@Composable
private fun MatchEx(app: AppController, lc: LessonController, ex: Ex.Match, footer: FooterState) {
    val left = remember { ex.pairs.shuffled() }
    val right = remember { ex.pairs.shuffled() }
    val round = remember { MatchRound(ex.pairs.map { it.en }) }
    var version by remember { mutableStateOf(0) } // bumps after every pick, so the round's state is re-read
    var wrong by remember { mutableStateOf<Pair<String, String>?>(null) }
    var lastWrong by remember { mutableStateOf<Pair<Word, Word>?>(null) } // explained until the next correct pair
    footer.hidden = lc.feedback == null
    val unit = app.known.units[ex.ui]
    fun keyOf(en: String) = unit.words.first { it.en == en }.id
    /** [missedBefore]: the left item had a wrong attempt before this pick (only its first attempt is recorded in memory). */
    fun after(l: String?, r: String?, missedBefore: Boolean, outcome: MatchRound.Outcome) {
        version++
        when (outcome) {
            MatchRound.Outcome.MATCH -> { if (!missedBefore) lc.markMatch(keyOf(l!!), true); lastWrong = null }
            MatchRound.Outcome.MISS -> {
                val wl = l!!; val wr = r!!
                if (!missedBefore) lc.markMatch(keyOf(wl), false)
                lc.matchMistake()
                wrong = wl to wr
                lastWrong = ex.pairs.first { it.en == l } to ex.pairs.first { it.en == r }
            }
            MatchRound.Outcome.NONE -> {}
        }
    }
    // timing lives in effects keyed on what they wait for, so a new pick never cancels them (#105)
    LaunchedEffect(round.done) { if (round.done && lc.feedback == null) { delay(350); lc.submit(true, markKey = false) } }
    LaunchedEffect(wrong) { if (wrong != null) { delay(600); wrong = null } }
    version // read so the cards recompose after a pick
    Row(verticalAlignment = Alignment.CenterVertically) {
        Tag(stringResource(Res.string.tag_match), C.OkText)
        Spacer(Modifier.weight(1f))
        Text(stringResource(Res.string.ex_match_progress, round.matchedCount, ex.pairs.size), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
    }
    Title(stringResource(Res.string.ex_match_title))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            left.forEach { w ->
                val st = when { round.isMatched(w.en) -> OptState.Gone; wrong?.first == w.en -> OptState.Wrong; else -> OptState.Normal }
                OptionCard(Modifier.fillMaxWidth().heightIn(min = 56.dp), selected = round.left == w.en, state = st, onClick = {
                    app.sayTapped(w.en)
                    val r = round.right
                    val before = round.wasMissed(w.en)
                    after(w.en, r, before, round.pickLeft(w.en))
                }) {
                    Text(foreign(w.en), Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.ExtraBold, autoSize = WholeWords(16.sp), fontSize = 16.sp,
                        color = if (st == OptState.Gone) C.Muted.copy(alpha = 0.6f) else C.Text)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            right.forEach { w ->
                val st = when { round.isMatched(w.en) -> OptState.Gone; wrong?.second == w.en -> OptState.Wrong; else -> OptState.Normal }
                OptionCard(Modifier.fillMaxWidth().heightIn(min = 56.dp), selected = round.right == w.en, state = st, onClick = {
                    val l = round.left
                    val before = l != null && round.wasMissed(l)
                    after(l, w.en, before, round.pickRight(w.en))
                }) {
                    Text(w.pl, Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.ExtraBold, autoSize = WholeWords(16.sp), fontSize = 16.sp,
                        color = if (st == OptState.Gone) C.Muted.copy(alpha = 0.6f) else C.Text)
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    val explained = lastWrong
    if (explained != null) {
        val (l, r) = explained
        HintLine(stringResource(Res.string.ex_match_wrong, l.en, l.pl, r.pl, r.en), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    } else Text(stringResource(Res.string.ex_match_hint), color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun GqEx(app: AppController, lc: LessonController, ex: Ex.Gq, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    if (ex.tag == null) Tag(stringResource(Res.string.tag_check_yourself))
    val shown = if (sel >= 0 && "___" in ex.q) ex.q.replace("___", "[ ${ex.opts[sel]} ]") else ex.q
    val english = isSpeakableQuestion(ex.q, app.lang)
    Title(shown, spoken = if ("___" in ex.q) spokenGap(if (sel >= 0) ex.q.replace("___", ex.opts[sel]) else ex.q, english) else null)
    OptionList(ex.opts, sel, locked, app.showKeyHints, ex.opts.indexOf(ex.ans), foreign = "___" in ex.q) { sel = it }
    footer.ready = sel >= 0
    val full = if ("___" in ex.q) ex.q.replace("___", ex.ans) else ex.ans
    footer.onOption = { i -> if (!locked && i in ex.opts.indices) sel = i }
    footer.onCheck = { lc.submit(ex.opts[sel] == ex.ans, answer = full, why = raw(ex.why), speakOnOk = if (english) full else null, given = ex.opts[sel]) }
}

/** The first [n] lines of the story; lines after [shown] can only be heard. */
@Composable
private fun ChatBubbles(app: AppController, ui: Int, n: Int, dim: Boolean, shown: Int = n) {
    val story = app.known.units[ui].story
    val ids = story.who.map { it.id }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        story.lines.take(n).forEachIndexed { i, ln ->
            val sp = story.who.firstOrNull { it.id == ln.who } ?: story.who.first()
            val right = ids.indexOf(ln.who) % 2 == 1
            var tr by remember(i) { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (right) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Bottom) {
                if (!right) { Avatar(sp.avatar, 38.dp); Spacer(Modifier.width(8.dp)) }
                Column(
                    Modifier.widthIn(max = 270.dp).clip(RoundedCornerShape(16.dp)).background(if (right) C.PrimaryLight else C.Surface)
                        .border(1.dp, C.Line, RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button, onClickLabel = stringResource(if (i < shown) Res.string.a11y_story_line else Res.string.cd_listen)) { if (i < shown) tr = !tr; app.platform.tts.speak(ln.en, pitch = sp.pitch) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(sp.name, fontSize = 11.sp, color = C.Muted, fontWeight = FontWeight.Black)
                    if (i < shown) Text(foreign(ln.en), fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = if (dim) C.Muted else C.Text)
                    else Row(verticalAlignment = Alignment.CenterVertically) {
                        LisIcon(LisIcons.Speaker, C.OkText, 20.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.ex_story_hidden), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = C.Muted)
                    }
                    if (tr && i < shown) Text(ln.pl, fontSize = 13.5.sp, color = C.Muted, fontWeight = FontWeight.Bold)
                }
                if (right) { Spacer(Modifier.width(8.dp)); Avatar(sp.avatar, 38.dp) }
            }
        }
    }
}

@Composable
private fun StoryLineEx(app: AppController, lc: LessonController, ex: Ex.SLine, footer: FooterState) {
    val story = app.known.units[ex.ui].story
    footer.cardLabel = Res.string.common_next
    Tag(stringResource(Res.string.tag_story, story.title), C.OkText, Modifier.taskStart().asHeading())
    Spacer(Modifier.height(10.dp))
    val shown = if (lc.storyText) ex.n else ex.shown
    ChatBubbles(app, ex.ui, ex.n, dim = false, shown = shown)
    Text(stringResource(if (shown < ex.n) Res.string.ex_story_listen_hint else Res.string.ex_story_tap_hint), color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
    if (shown < ex.n) SkipLink(Res.string.ex_story_show_text) { lc.showStoryText() }
    LaunchedEffect(ex) {
        delay(250)
        val ln = story.lines[ex.n - 1]
        val pitch = story.who.firstOrNull { it.id == ln.who }?.pitch ?: 1f
        if (app.speaksAlone) app.platform.tts.speak(ln.en, pitch = pitch)
    }
}

@Composable
private fun StoryQuestionEx(app: AppController, lc: LessonController, ex: Ex.Sq, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    Tag(stringResource(Res.string.tag_story_question), C.OkText, Modifier.taskStart())
    Spacer(Modifier.height(10.dp))
    val shown = if (lc.storyText || (locked && ex.reveal)) ex.n else ex.shown
    ChatBubbles(app, ex.ui, ex.n, dim = true, shown = shown)
    if (ex.byEar && !lc.storyText) {
        val story = app.known.units[ex.ui].story
        // on its own (catching up) the question has not been preceded by the lines, so they play at once
        var plays by remember(ex) { mutableStateOf(if (lc.mode is LessonMode.Session) 1 else 0) }
        LaunchedEffect(ex, plays) { if (plays > 0) playLines(app.platform.tts, story.lines.subList(ex.shown, ex.n).map { it.who to it.en }, story.who) }
        Spacer(Modifier.height(12.dp))
        GhostBtn(stringResource(Res.string.ex_story_play), Modifier.fillMaxWidth()) { plays++ }
        if (lc.mode is LessonMode.Session) CantListen(lc, locked) else if (!locked) SkipLink(Res.string.ex_story_show_text) { lc.showStoryText() }
    }
    Spacer(Modifier.height(18.dp))
    Title(ex.q, start = false) // the story comes before the question
    OptionList(ex.opts, sel, locked, app.showKeyHints, ex.opts.indexOf(ex.ans)) { sel = it }
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in ex.opts.indices) sel = i }
    footer.onCheck = { lc.submit(ex.opts[sel] == ex.ans, answer = ex.ans, soft = true) }
}

@Composable
private fun PairExView(app: AppController, lc: LessonController, ex: Ex.PairEx, footer: FooterState, locked: Boolean) {
    var sel by remember { mutableStateOf(-1) }
    Tag(stringResource(Res.string.tag_pronunciation, ex.group.sound), C.BlueText)
    Title(stringResource(Res.string.ex_pair_title))
    ListenButtons(app, ex.target)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(ex.pair.a to ex.pair.aPl, ex.pair.b to ex.pair.bPl).forEachIndexed { i, (en, pl) ->
            OptionCard(Modifier.weight(1f), selected = sel == i, onClick = if (locked) null else ({ sel = i })) {
                Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(foreign(en), autoSize = WholeWords(24.sp), fontSize = 24.sp, fontWeight = FontWeight.Black, color = C.Text)
                    Text(pl, fontSize = 14.sp, color = C.Muted, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    CantListen(lc, locked)
    footer.ready = sel >= 0
    footer.onOption = { i -> if (!locked && i in 0..1) sel = i }
    footer.onCheck = {
        val ok = (sel == 0) == ex.targetIsA
        lc.submit(ok, answer = "${ex.target} (${if (ex.targetIsA) ex.pair.aPl else ex.pair.bPl})", why = raw(stripTags(ex.group.tip)), markKey = false)
    }
}

@Composable
fun DoneScreen(app: AppController, r: LessonResult) {
    r.placement?.let { (start, units) -> PlacementResultScreen(app, r, start, units); return }
    Celebrate(app, r.courseDone, Rewards(r.xp, r.goalHit, r.achievements)) { TaskResult(app, r) }
}

@Composable
private fun TaskResult(app: AppController, r: LessonResult) {
    r.speed?.let { SpeedRoundDone(app, r, it); return }
    if (r.kind != ResultKind.LESSON) { ReviewDoneScreen(app, r); return }
    val plan = remember { app.plan() } // daily planner: suggest the next best step right away
    val next = nextStepLabel(app, plan)
    PicturePage(
        r.art,
        buttons = {
            if (next != null) {
                Btn3D(next, Modifier.fillMaxWidth()) { app.startPlan(plan) }
                GhostBtn(stringResource(Res.string.done_back_to_path), Modifier.fillMaxWidth()) { app.goHome() }
            } else Btn3D(stringResource(Res.string.common_next), Modifier.fillMaxWidth()) { app.goHome() }
        },
    ) {
        PageHeading(r.title.resolve(), r.sub.resolve())
        ResultStats(r)
        if (r.cando.isNotEmpty()) SectionCard {
            Text(stringResource(if (r.candoConfirmed) Res.string.done_cando else Res.string.done_cando_later), fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.padding(bottom = 6.dp))
            r.cando.forEach {
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    CanDoMark(r.candoConfirmed); Spacer(Modifier.width(8.dp))
                    Text(it, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
        if (r.words.isNotEmpty()) NewWords(app, r.words)
        if (next == null) Text(stringResource(Res.string.done_rest), color = C.Muted, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun nextStepLabel(app: AppController, p: Plan): String? {
    val units = app.known.units
    return when (p) {
        is Plan.Review -> if (Planner.backlog(p.due)) stringResource(Res.string.done_next_review_backlog) else stringResource(Res.string.done_next_review_count, p.due)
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
internal fun ResultStats(r: LessonResult) = StatGrid(listOf(
    Stat("+${r.xp}", stringResource(Res.string.done_stat_xp), C.PrimaryText),
    Stat("${r.accuracy}%", stringResource(Res.string.done_stat_accuracy), C.OkText),
    Stat("${r.seconds / 60}:${(r.seconds % 60).toString().padStart(2, '0')}", stringResource(Res.string.done_stat_time), C.BlueText),
))

/** Words met for the first time in the lesson; a tap says the word. */
@Composable
private fun NewWords(app: AppController, words: List<Word>) {
    SectionCard {
        Text(stringResource(Res.string.done_new_words), fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.padding(bottom = 10.dp))
        WordStrip(app, words) { app.platform.tts.speak(it.en) }
    }
}

/** A green tick for a confirmed "I can…", a dot for one that still waits for its check. */
@Composable
internal fun CanDoMark(confirmed: Boolean) {
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        if (confirmed) LisIcon(LisIcons.Check, C.Ok, 20.dp) else Box(Modifier.size(7.dp).clip(CircleShape).background(C.Muted))
    }
}

/** Resolved label for a task tag set by the exercise factory. */
@Composable
private fun ExTag.label(): String = when (this) {
    ExTag.NewWord -> stringResource(Res.string.tag_new_word)
    ExTag.WarmUp -> stringResource(Res.string.tag_warm_up)
    is ExTag.GrammarFromUnit -> stringResource(Res.string.tag_grammar_from_unit, unitTitle)
    is ExTag.FromUnit -> stringResource(Res.string.tag_from_unit, unitTitle)
    ExTag.StorySentence -> stringResource(Res.string.tag_story_sentence)
    is ExTag.GrammarTopic -> stringResource(Res.string.tag_grammar_topic, topic)
    is ExTag.Test -> stringResource(Res.string.tag_test, unitNumber)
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
            } else Btn3D(stringResource(Res.string.common_next), Modifier.fillMaxWidth()) { app.goHome() }
        },
    ) {
        Tag(stringResource(Res.string.placement_result_label))
        PageHeading(r.title.resolve(), r.sub.resolve())
        if (start > 0) SectionCard {
            listOf(Res.string.placement_point_passed, Res.string.placement_point_reviews, Res.string.placement_point_back).forEach {
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    LisIcon(LisIcons.Check, C.OkText, 20.dp); Spacer(Modifier.width(10.dp))
                    Text(stringResource(it), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}
