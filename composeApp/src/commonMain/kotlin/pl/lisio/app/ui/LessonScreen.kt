package pl.lisio.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.ai.ChatMsg
import pl.lisio.app.ai.Prompts
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.ExTag
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.logic.stripTags
import pl.lisio.app.model.ReadQuestion
import pl.lisio.app.resources.*

/** Footer state set by the current exercise. */
class FooterState {
    var ready by mutableStateOf(false)
    var hidden by mutableStateOf(false)
    var cardLabel by mutableStateOf<StringResource?>(null)
    var checkLabel by mutableStateOf(Res.string.common_check)

    /** The learner writes a longer text: Enter starts a new line and does not press the button. */
    var enterIsNewLine by mutableStateOf(false)

    /** Replaces the footer button (flashcard ratings). */
    var content by mutableStateOf<(@Composable () -> kotlin.Unit)?>(null)
    var onCheck: (() -> kotlin.Unit)? = null

    /** Choice exercises: selects option n (keys 1–4). */
    var onOption: ((Int) -> kotlin.Unit)? = null
}

/** Height of the exercise area between the progress bar and the footer. */
internal val LocalExerciseHeight = staticCompositionLocalOf { Dp.Infinity }

@Composable
fun LessonScreen(app: AppController, model: LessonViewModel) {
    val lesson by model.state.collectAsState()
    LessonScreen(app, lesson, model)
}

@Composable
private fun LessonScreen(app: AppController, lesson: LessonUiState, on: LessonActions) {
    if (lesson.outOfHearts) {
        OutOfHeartsScreen(ScreenArt.of(app.known, lesson.mode), on) { app.goHome() }
        return
    }
    val session = (lesson.mode as? LessonMode.Session)?.kind?.takeIf { it == SessionKind.REVIEW || it == SessionKind.MISTAKES }
    Box(Modifier.fillMaxSize()) {
        val footer = remember(lesson.stepId) { FooterState() }
        // The focus starts at the title of each task. When what had it goes away (an answer that can no longer be changed), it goes back
        // there, or the keys would stop working.
        // Not while a screen reader reads the result: moving the focus would interrupt it.
        val start = remember(lesson.stepId) { TaskStart() }
        val byKeyboard = LocalKeyboardUse.current
        var inside by remember { mutableStateOf(false) }
        LaunchedEffect(lesson.stepId) {
            // a screen reader first goes through the new screen and would move its own focus to the first
            // element, which is the progress bar
            if (app.platform.screenReader) delay(READER_LOOKS_AROUND)
            runCatching { start.focus.requestFocus() }
        }
        LaunchedEffect(lesson.stepId, lesson.feedback) {
            withFrameNanos { }
            if (!inside && !app.platform.screenReader) {
                runCatching { start.focus.requestFocus() }
            }
        }
        CompositionLocalProvider(LocalTaskStart provides start) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(C.Ground)
                    .belowSystemBar()
                    .onPreviewKeyEvent { e ->
                        e.type == KeyEventType.KeyDown && app.leaveQuestion == null && handleLessonKey(
                            e.key,
                            lesson,
                            on,
                            footer,
                            enter = start.waiting || !byKeyboard.value,
                        )
                    }.onFocusChanged { inside = it.hasFocus },
            ) {
                if (session != null) {
                    SessionHeader(session, lesson) { app.back() }
                } else {
                    Row(
                        Modifier.inTheMiddle(LESSON_WIDTH).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconAction(LisIcons.Close, stringResource(Res.string.cd_close)) { app.back() }
                        Spacer(Modifier.width(12.dp))
                        ProgressBar(lesson.progress, Modifier.weight(1f), name = stringResource(Res.string.a11y_progress))
                        Spacer(Modifier.width(12.dp))
                        if (lesson.heartsOn) Hearts(lesson.hearts)
                    }
                }
                val wide = LocalWide.current
                Row(Modifier.weight(1f).inTheMiddle(LESSON_WIDTH)) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                        val room = maxHeight
                        // the text stays where it is between questions about it
                        val text = (lesson.current as? Ex.TextQuestion)?.takeIf { it.q.kind != ReadQuestion.FIND }?.ui
                        val scroll = remember(text?.let { "text $it" } ?: lesson.stepId) { ScrollState(0) }
                        key(lesson.stepId) {
                            Column(
                                Modifier.widthIn(max = PAGE_WIDTH).fillMaxSize().verticalScroll(scroll).padding(
                                    horizontal = if (wide) 32.dp else 18.dp,
                                    vertical = 6.dp,
                                ),
                            ) {
                                lesson.current.tag?.let {
                                    Tag(it.label())
                                    Spacer(Modifier.height(4.dp))
                                }
                                lesson.earlierMistake?.let { EarlierMistakeNote(app, it) }
                                CompositionLocalProvider(LocalExerciseHeight provides room) {
                                    ExerciseView(app, lesson, on, lesson.current, footer, locked = lesson.feedback != null)
                                }
                                Spacer(Modifier.height(20.dp))
                            }
                        }
                    }
                    if (wide) LessonSidePanel(app, lesson)
                }
                Footer(app, lesson, on, footer)
            }
        }
    }
}

/** Time a screen reader needs to find its way on a new screen, measured with TalkBack 16. */
private const val READER_LOOKS_AROUND = 900L

/** How many hearts are left. */
@Composable
internal fun Hearts(count: Int) = Row(
    Modifier.says(stringResource(Res.string.a11y_hearts, count)),
    verticalAlignment = Alignment.CenterVertically,
) {
    LisIcon(LisIcons.Heart, C.BadText, 22.dp)
    Spacer(Modifier.width(4.dp))
    Text("$count", fontWeight = FontWeight.Black, color = C.BadText, fontSize = 17.sp)
}

/**
 * Keyboard shortcuts (hardware keyboard, desktop): Enter = the footer button (check / continue / next),
 * 1–4 = pick an option in choice exercises. Returns true when the key was used.
 * [enter] = false when Enter belongs to a button or an answer that has the focus.
 */
private fun handleLessonKey(key: Key, lesson: LessonUiState, on: LessonActions, footer: FooterState, enter: Boolean): Boolean {
    if (key == Key.Enter || key == Key.NumPadEnter) {
        if (!enter || footer.enterIsNewLine) return false
        when {
            lesson.feedback != null -> on.next()
            footer.cardLabel != null -> on.cardNext()
            footer.ready && !footer.hidden && footer.content == null -> footer.onCheck?.invoke()
            else -> return false
        }
        return true
    }
    val option = optionOf(key)
    val select = footer.onOption
    if (option == null || select == null || lesson.feedback != null) return false
    select(option)
    return true
}

@Composable
private fun Footer(app: AppController, lesson: LessonUiState, on: LessonActions, footer: FooterState) {
    val fb = lesson.feedback
    // first encounter with an item: a mistake is a guess, so the feedback is neutral (not red)
    val learnNew = fb != null && !fb.ok && fb.firstTime
    val bg by animateColorAsState(
        when {
            fb == null -> C.Surface
            fb.ok -> C.OkLight
            learnNew -> C.PrimaryLight
            else -> C.BadLight
        },
    )
    val scope = rememberCoroutineScope()
    var mnemonic by remember(lesson.stepId, fb) { mutableStateOf<String?>(null) }
    var loading by remember(lesson.stepId, fb) { mutableStateOf(false) }
    if (fb == null && footer.hidden) {
        Spacer(Modifier.aboveSystemBar())
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(bg)
            .aboveSystemBar()
            .inTheMiddle(LESSON_WIDTH)
            .padding(end = if (LocalWide.current) SIDE_PANEL else 0.dp)
            .pageWidth()
            .padding(horizontal = if (LocalWide.current) 32.dp else 18.dp)
            .padding(top = if (fb == null) 14.dp else 18.dp, bottom = 14.dp),
    ) {
        // always there, also without a result: a screen reader reads out what changes inside it
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            if (fb != null) {
                val accent = when {
                    fb.ok -> C.OkDeep
                    learnNew -> C.PrimaryDeep
                    else -> C.BadDeep
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LisIcon(
                        when {
                            fb.ok -> LisIcons.Check
                            learnNew -> LisIcons.Star
                            else -> LisIcons.Close
                        },
                        accent,
                        22.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(fb.title.resolve(), fontSize = 20.sp, fontWeight = FontWeight.Black, color = accent)
                }
                fb.answer?.let {
                    Text(it, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = if (learnNew) C.PrimaryDeep else C.BadDeep)
                }
                fb.yours?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        stringResource(Res.string.feedback_yours, it),
                        fontSize = 14.sp,
                        color = C.Text,
                        textDecoration = TextDecoration.LineThrough,
                    )
                }
                fb.note?.let { Text(it.resolve(), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.Text) }
                fb.why?.resolve()?.takeIf { it.isNotBlank() }?.let {
                    Row(Modifier.padding(top = 4.dp)) {
                        LisIcon(LisIcons.Eye, C.Muted, 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(it, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.Text)
                    }
                }
            }
        }
        if (fb != null) {
            val w = fb.mnemonicWord
            // the picture again; a word that needs context comes with the sentence its picture shows
            if (w != null && w.img.isNotEmpty()) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    WordPicture(w.img, Modifier.size(80.dp), corner = 16.dp, debug = app.platform.debugBuild)
                    Spacer(Modifier.width(12.dp))
                    // without an example the text would only repeat the answer line above
                    if (w.ex != null || fb.answer == null) {
                        Column(Modifier.weight(1f)) {
                            Text(foreign(w.ex?.text ?: w.text), fontWeight = FontWeight.Black, fontSize = 16.sp, color = C.Text)
                            Text(w.ex?.translation ?: w.translation, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.Text)
                        }
                    }
                }
            }
            if (w != null && !fb.ok && app.aiEnabled && app.ai.configured) {
                if (mnemonic == null) {
                    Text(
                        if (loading) {
                            stringResource(Res.string.feedback_mnemonic_loading)
                        } else {
                            stringResource(Res.string.feedback_mnemonic_ask, w.text)
                        },
                        color = C.PrimaryText,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 8.dp).clickable(role = Role.Button, enabled = !loading) {
                            loading = true
                            scope.launch {
                                mnemonic = try {
                                    app.ai.send(Prompts.TEACHER, listOf(ChatMsg("user", Prompts.mnemonic(w.text, w.translation))), 200)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    e.message ?: ""
                                }
                                loading = false
                            }
                        },
                    )
                } else {
                    Row(Modifier.padding(top = 8.dp)) {
                        LisIcon(LisIcons.Star, C.GoldDeep, 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(mnemonic ?: "", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = C.Text)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Btn3D(
                stringResource(
                    when {
                        fb.ok -> Res.string.common_next
                        learnNew -> Res.string.common_remember
                        else -> Res.string.common_understood
                    },
                ),
                Modifier.fillMaxWidth(),
                color = when {
                    fb.ok -> C.Ok
                    learnNew -> C.Primary
                    else -> C.Bad
                },
                shadow = when {
                    fb.ok -> C.OkDark
                    learnNew -> C.PrimaryDark
                    else -> C.BadDark
                },
            ) { on.next() }
        } else if (footer.cardLabel != null) {
            Btn3D(stringResource(footer.cardLabel!!), Modifier.fillMaxWidth()) { on.cardNext() }
        } else {
            if (lesson.isPlacementTest) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostBtn(stringResource(Res.string.placement_dont_know), Modifier.weight(1f)) { on.dontKnow() }
                    Btn3D(stringResource(Res.string.common_check), Modifier.weight(1.6f), enabled = footer.ready) {
                        footer.onCheck
                            ?.invoke()
                    }
                }
            } else {
                footer.content?.invoke()
                    ?: Btn3D(stringResource(footer.checkLabel), Modifier.fillMaxWidth(), enabled = footer.ready) {
                        footer.onCheck?.invoke()
                    }
            }
        }
    }
}

@Composable
private fun ExerciseView(app: AppController, lesson: LessonUiState, on: LessonActions, ex: Ex, footer: FooterState, locked: Boolean) {
    val tts = app.platform.tts
    when (ex) {
        is Ex.Pick -> PickEx(app, on, ex, footer, locked)
        is Ex.Mc -> ChoiceEx(
            app,
            stringResource(Res.string.ex_mc_title),
            ex.w.text,
            ex.opts.map { it.translation },
            ex.opts.indexOf(ex.w),
            footer,
            locked,
            onResult = { i ->
                on.submit(
                    ex.opts[i] == ex.w,
                    answer = ex.w.text + " – " + ex.w.translation,
                    mnemonicWord = ex.w,
                    given = ex.opts[i].translation,
                )
            },
        )
        is Ex.Mcs -> ChoiceEx(
            app,
            stringResource(Res.string.ex_mcs_title),
            ex.s.text,
            ex.opts.map { it.translation },
            ex.opts.indexOf(ex.s),
            footer,
            locked,
            onResult = { i -> on.submit(ex.opts[i] == ex.s, answer = ex.s.translation, given = ex.opts[i].translation) },
        )
        is Ex.Type -> TypeEx(app, lesson, on, ex, footer, locked)
        is Ex.Fill -> FillEx(app, on, ex, footer, locked)
        is Ex.Build -> BuildEx(app, lesson, on, ex, footer, locked)
        is Ex.Write -> WriteEx(app, on, ex, footer, locked)
        is Ex.Speak -> SpeakEx(app, lesson, on, ex, footer)
        is Ex.Flash -> FlashEx(app, lesson, on, ex, footer)
        is Ex.Match -> MatchEx(app, lesson, on, ex, footer)
        is Ex.Gq -> GqEx(app, on, ex, footer, locked)
        is Ex.Gw -> GwEx(app, on, ex, footer, locked)
        is Ex.GCard -> {
            footer.cardLabel = Res.string.common_next
            Tag("${ex.topic} · ${ex.n}/${ex.of}")
            Title(stripTags(ex.card.h))
            RichText(ex.card.body)
            Spacer(Modifier.height(14.dp))
            ExampleList(app, ex.card.ex.map { it.text to it.translation })
        }
        is Ex.GMist -> {
            Tag(stringResource(Res.string.tag_common_mistake), C.BadText)
            var sel by remember { mutableStateOf(-1) }
            footer.ready = sel >= 0
            footer.onOption = { i -> if (!locked && i in ex.opts.indices) sel = i }
            footer.onCheck = { (ex.opts[sel] == ex.m.good).let { ok -> on.submit(ok, answer = ex.m.good, soft = true) } }
            Title(stringResource(if (locked) Res.string.ex_mistake_title else Res.string.ex_mistake_pick))
            if (!locked) {
                OptionList(ex.opts, sel, locked, app.showKeyHints) { sel = it }
                return
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.BadLight).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LisIcon(LisIcons.Close, C.BadDeep, 20.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    ex.m.bad,
                    color = C.BadDeep,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    textDecoration = TextDecoration.LineThrough,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.OkLight).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LisIcon(LisIcons.Check, C.OkDeep, 20.dp)
                Spacer(Modifier.width(8.dp))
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
        is Ex.SLine -> StoryLineEx(app, lesson, on, ex, footer)
        is Ex.Sq -> StoryQuestionEx(app, lesson, on, ex, footer, locked)
        is Ex.Text -> TextEx(app, ex, footer)
        is Ex.TextQuestion -> TextQuestionEx(app, on, ex, footer, locked)
        is Ex.OwnWords -> OwnWordsEx(app, on, ex, footer)
        is Ex.Tip -> CultureEx(ex, footer)
        is Ex.PairEx -> PairExView(app, lesson, on, ex, footer, locked)
    }
    // autoplay for tasks with target-language text
    LaunchedEffect(lesson.stepId) {
        delay(300)
        if (!app.speaksAlone) return@LaunchedEffect
        when (ex) {
            is Ex.Pick -> tts.speak(ex.w.text)
            is Ex.Mc -> tts.speak(ex.w.text)
            is Ex.Mcs -> tts.speak(ex.s.text)
            is Ex.Type -> if (ex.dictation) tts.speak(ex.w.text)
            is Ex.Build -> if (ex.listen) tts.speak(ex.s.text)
            is Ex.Speak -> if (ex.shadow) tts.speak(ex.s.text)
            is Ex.PairEx -> tts.speak(ex.target)
            else -> {}
        }
    }
}

/** Resolved label for a task tag set by the exercise factory. */
@Composable
private fun ExTag.label(): String = when (this) {
    ExTag.NewWord -> stringResource(Res.string.tag_new_word)
    is ExTag.WarmUp -> stringResource(Res.string.tag_warm_up, unitTitle)
    is ExTag.GrammarFromUnit -> stringResource(Res.string.tag_grammar_from_unit, unitTitle)
    is ExTag.FromUnit -> stringResource(Res.string.tag_from_unit, unitTitle)
    ExTag.StorySentence -> stringResource(Res.string.tag_story_sentence)
    is ExTag.GrammarTopic -> stringResource(Res.string.tag_grammar_topic, topic)
    is ExTag.Test -> stringResource(Res.string.tag_test, unitNumber)
}
