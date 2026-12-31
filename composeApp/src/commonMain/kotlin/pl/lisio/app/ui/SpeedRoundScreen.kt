package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.SpeedQuestion
import pl.lisio.app.logic.SpeedRound
import pl.lisio.app.model.Course
import pl.lisio.app.model.Word
import pl.lisio.app.resources.*
import kotlin.random.Random

/** What the result screen of a speed round shows; [before] = the record before this round. */
data class SpeedResult(val right: Int, val streak: Int, val before: Int, val missed: List<Word>)

/** One speed round (#90). The screen feeds the clock with [tick], so time stands still whenever the round is not on the screen. */
class SpeedSession(private val course: Course, private val known: List<String>, private val rnd: Random = Random.Default) {
    private var bag = emptyList<String>()
    private var left = SpeedRound.SECONDS * 1000L
    private var showing = 0L

    var started by mutableStateOf(false)
    var question by mutableStateOf(draw())
        private set

    /** The chosen option while its result is shown; null = waiting for an answer. */
    var chosen by mutableStateOf<Int?>(null)
        private set

    /** Time left in tenths of a second; the screen does not need to be drawn more often. */
    var tenths by mutableIntStateOf(SpeedRound.SECONDS * 10)
        private set
    var right by mutableIntStateOf(0)
        private set
    var streak by mutableIntStateOf(0)
        private set
    var bestStreak = 0
        private set
    var answered = 0
        private set
    val missed = linkedSetOf<Word>()
    val finished: Boolean get() = tenths == 0

    /** Every known word once before any of them comes back. */
    private fun draw(previous: String? = null): SpeedQuestion {
        if (bag.isEmpty()) bag = known.shuffled(rnd).let { if (it.first() == previous) it.drop(1) + it.first() else it }
        return SpeedRound.question(course, bag.first(), rnd).also { bag = bag.drop(1) }
    }

    /** Answers the question; null when it does not wait for an answer. */
    fun pick(option: Int): Boolean? {
        if (!started || finished || chosen != null || option !in question.options.indices) return null
        val ok = option == question.right
        chosen = option
        answered++
        if (ok) {
            right++
            streak++
            bestStreak = maxOf(bestStreak, streak)
        } else {
            streak = 0
            missed += question.word
        }
        showing = if (ok) SHOW_RIGHT_MS else SHOW_WRONG_MS
        return ok
    }

    /** [ms] have passed. While an answer is shown the clock waits, so reading the right one costs no time. */
    fun tick(ms: Long) {
        if (!started || finished) return
        if (chosen != null) {
            showing -= ms
            if (showing <= 0) {
                question = draw(question.word.id)
                chosen = null
            }
            return
        }
        left = maxOf(0, left - ms)
        tenths = ((left + 99) / 100).toInt()
    }

    private companion object {
        const val SHOW_RIGHT_MS = 350L
        const val SHOW_WRONG_MS = 1600L
    }
}

/** The longest step of the clock: when the app comes back from the background, the first frame must not eat the round. */
private const val MAX_STEP_MS = 200L

@Composable
fun SpeedRoundScreen(app: AppController, s: SpeedSession) {
    if (!s.started) {
        SpeedRoundIntro(app, s)
        return
    }
    val running = app.leaveQuestion == null
    LaunchedEffect(s, running) {
        if (!running) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (!s.finished) {
            val now = withFrameMillis { it }
            s.tick(minOf(now - last, MAX_STEP_MS))
            last = now
        }
        app.finishSpeedRound(s)
    }
    val start = remember { TaskStart() }
    val byKeyboard = LocalKeyboardUse.current
    LaunchedEffect(s.question) { start.focus.requestFocus() } // also when the tapped option goes away with its focus
    CompositionLocalProvider(LocalTaskStart provides start) {
        Column(
            Modifier
                .fillMaxSize()
                .background(C.Ground)
                .belowSystemBar()
                .onPreviewKeyEvent { e ->
                    running && e.type == KeyEventType.KeyDown && optionOf(e.key)?.let { app.answerSpeedRound(s, it) } != null
                },
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconAction(LisIcons.Close, stringResource(Res.string.cd_close)) { app.back() }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(
                        stringResource(Res.string.speed_right, s.right),
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        stringResource(Res.string.speed_streak, s.streak),
                        color = C.Muted,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Row(
                    Modifier.clip(CircleShape).background(C.GoldLight).padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LisIcon(LisIcons.Timer, C.GoldDeep, 20.dp)
                    Text(
                        stringResource(Res.string.speed_time, (s.tenths + 9) / 10),
                        Modifier.padding(start = 6.dp),
                        color = C.GoldDeep,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                    )
                }
            }
            ProgressBar(
                s.tenths / (SpeedRound.SECONDS * 10f),
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                color = C.GoldDeep,
                height = 10.dp,
            )
            // nobody has time to scroll: with a large font only the question and the options stay
            val roomy = LocalDensity.current.fontScale <= 1.3f
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val tall = maxHeight > 480.dp
                Column(
                    Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).pageWidth().padding(
                        horizontal = 18.dp,
                        vertical = 10.dp,
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        foreign(s.question.word.text),
                        Modifier.taskStart().asHeading().padding(bottom = if (tall) 28.dp else 12.dp),
                        autoSize = WholeWords(34.sp),
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                    )
                    SpeedOptions(app, s, if (tall) 116.dp else 92.dp)
                    if (roomy) StreakFlames(s.streak)
                }
            }
            if (roomy) {
                Text(
                    if (app.st.progress.speedBest > 0) {
                        stringResource(Res.string.speed_best, app.st.progress.speedBest)
                    } else {
                        stringResource(Res.string.speed_rules)
                    },
                    Modifier.fillMaxWidth().background(C.Surface).aboveSystemBar().padding(horizontal = 18.dp, vertical = 14.dp),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Two options in a row; below each other when the window is narrow or the system font is large. */
@Composable
private fun SpeedOptions(app: AppController, s: SpeedSession, height: Dp) {
    val q = s.question
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth / LocalDensity.current.fontScale < 270.dp) 1 else 2
        val longWord = maxWidth < 400.dp && q.options.any { o ->
            o.split(' ').any {
                it.length > 11
            }
        } // all the options get smaller then, not only "najlepsza przyjaciółka"
        val size = if (longWord && columns == 2) 15.sp else 18.sp
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            q.options.indices.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { i ->
                        val state = optionState(locked = s.chosen != null, right = i == q.right, selected = i == s.chosen)
                        OptionCard(
                            Modifier.weight(1f).fillMaxHeight(),
                            state = state,
                            radius = 20.dp,
                            onClick = if (s.chosen != null) null else ({ app.answerSpeedRound(s, i) }),
                        ) {
                            Text(
                                q.options[i],
                                Modifier
                                    .align(Alignment.Center)
                                    .heightIn(
                                        min = if (columns == 1) {
                                            0.dp
                                        } else {
                                            height
                                        },
                                    ).wrapContentHeight()
                                    .padding(horizontal = if (columns == 1) 34.dp else 8.dp, vertical = if (columns == 1) 11.dp else 26.dp),
                                color = when (state) {
                                    OptState.Right -> C.OkDeep;
                                    OptState.Wrong -> C.BadDeep;
                                    else -> C.Text
                                },
                                autoSize = WholeWords(size),
                                fontSize = size,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                            )
                            if (state != OptState.Normal) OptionMark(state, Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp))
                            if (app.showKeyHints) KeyHint(i, false, Modifier.align(Alignment.TopStart).padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}

private const val FLAMES = 5

/** The last right answers in a row. Decorative: the number is in the header. */
@Composable
private fun StreakFlames(streak: Int) {
    Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(FLAMES) { i -> LisIcon(LisIcons.Flame, if (i < streak) C.Primary else C.Line, 26.dp) }
    }
}

@Composable
private fun SpeedRoundIntro(app: AppController, s: SpeedSession) {
    val best = app.st.progress.speedBest
    PicturePage(
        ScreenArt.SPEED,
        onClose = { app.goHome() },
        buttons = { Btn3D(stringResource(Res.string.exam_start), Modifier.fillMaxWidth()) { s.started = true } },
    ) {
        PageHeading(stringResource(Res.string.session_speed), stringResource(Res.string.speed_intro, SpeedRound.SECONDS))
        InfoCard(C.GoldLight, C.GoldDeep, LisIcons.Flame, stringResource(Res.string.speed_rules))
        if (best > 0) Text(stringResource(Res.string.speed_best, best), fontWeight = FontWeight.Black, fontSize = 17.sp)
    }
}

/** Result of a speed round: the score against the record and the words that come back in a review. */
@Composable
fun SpeedRoundDone(app: AppController, r: LessonResult, speed: SpeedResult) {
    val record = when {
        speed.right <= speed.before -> stringResource(Res.string.speed_best, speed.before)
        speed.before == 0 -> stringResource(Res.string.speed_record_first)
        else -> stringResource(Res.string.speed_record_new, speed.before)
    }
    PicturePage(
        r.art,
        mark = if (speed.right > speed.before) ({ PageMark(LisIcons.Star, C.Gold) }) else null,
        buttons = {
            Btn3D(stringResource(Res.string.speed_again), Modifier.fillMaxWidth()) { app.startSpeedRound() }
            GhostBtn(stringResource(Res.string.review_done_button), Modifier.fillMaxWidth()) {
                app.goHome()
                app.tab = Tab.Train
            }
        },
    ) {
        PageHeading(counted(Res.array.speed_done_title, speed.right, speed.right), record)
        StatGrid(
            listOf(
                Stat("+${r.xp}", stringResource(Res.string.done_stat_xp), C.PrimaryText),
                Stat("${r.accuracy}%", stringResource(Res.string.done_stat_accuracy), C.OkText),
                Stat("${speed.streak}", stringResource(Res.string.speed_stat_streak), C.BlueText),
            ),
        )
        if (speed.missed.isNotEmpty()) {
            SectionCard {
                Text(
                    stringResource(Res.string.speed_missed),
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    modifier = Modifier.asHeading().padding(bottom = 6.dp),
                )
                speed.missed.forEach { w ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { app.platform.tts.speak(w.text) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LisIcon(LisIcons.Speaker, C.BlueText, 20.dp)
                        Text(foreign(w.text), Modifier.weight(1f).padding(start = 10.dp), fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text(
                            w.translation,
                            Modifier.weight(1f),
                            color = C.Muted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}
