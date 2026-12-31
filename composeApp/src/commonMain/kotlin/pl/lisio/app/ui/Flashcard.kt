package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.EarlierMistake
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Flashcards
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.WordInfo
import pl.lisio.app.resources.*

/** Flashcard (#96): the Polish word, then the answer with an example, then the learner's own rating. */
@Composable
internal fun FlashEx(app: AppController, lesson: LessonUiState, on: LessonActions, ex: Ex.Flash, footer: FooterState) {
    val turned = lesson.turned
    val example = remember(ex) { WordInfo.examples(app.known, ex.ui, ex.w.text, max = 1).firstOrNull() }
    Title(
        stringResource(if (turned) Res.string.flash_rate_title else Res.string.flash_title, LanguageNames.adverb(app.courseInfo.language)),
    )
    OptionCard(Modifier.fillMaxWidth(), radius = 24.dp, onClick = if (turned) null else on::turnCard) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // the answer matters more than the picture when they do not fit together above the ratings
            val cramped = turned && LocalExerciseHeight.current / LocalDensity.current.fontScale < 380.dp
            if (ex.w.img.isNotEmpty() && !cramped) {
                WordPicture(ex.w.img, Modifier.size(if (turned) 120.dp else 180.dp), corner = 18.dp, debug = app.platform.debugBuild)
            }
            Text(
                ex.w.translation,
                Modifier.padding(top = if (cramped) 0.dp else 12.dp),
                color = if (turned) C.Muted else C.Text,
                fontSize = if (turned) 18.sp else 26.sp,
                lineHeight = if (turned) 23.sp else 32.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            if (turned) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SayButton(app, ex.w.text)
                    Text(
                        foreign(ex.w.text),
                        Modifier.padding(start = 12.dp),
                        autoSize = WholeWords(28.sp),
                        fontSize = 28.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                if (ex.w.alts.isNotEmpty()) {
                    Text(
                        stringResource(Res.string.flash_also, ex.w.alts.joinToString(", ")),
                        Modifier.padding(top = 4.dp),
                        color = C.Muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                if (example != null) {
                    Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(C.Line))
                    Text(
                        foreign(example.text),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        example.translation,
                        Modifier.padding(top = 2.dp),
                        color = C.Muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
    val ratings = remember(ex) { Flashcards.ratings(app.st, ex.key, app.now()) }
    footer.checkLabel = Res.string.flash_show
    footer.ready = true
    footer.onCheck = on::turnCard
    footer.onOption = if (turned) ({ i -> ratings.getOrNull(i)?.let { on.rate(it.grade) } }) else null
    footer.content = if (turned) ({ Ratings(ratings) { on.rate(it) } }) else null
}

private val Grade.label: StringResource get() = when (this) {
    Grade.AGAIN -> Res.string.flash_again
    Grade.HARD -> Res.string.flash_hard
    Grade.GOOD -> Res.string.flash_good
    Grade.EASY -> Res.string.flash_easy
}

/** When a word rated this way comes back. */
@Composable
private fun comesBack(delay: Long): String = when (val days = (delay / Memory.DAY).toInt()) {
    0 -> stringResource(Res.string.flash_soon)
    1 -> stringResource(Res.string.flash_tomorrow)
    7 -> stringResource(Res.string.flash_week)
    30 -> stringResource(Res.string.flash_month)
    60 -> stringResource(Res.string.flash_two_months)
    else -> stringResource(Res.string.flash_days, days)
}

/** All ratings in one row; in two columns when the window is narrow or the system font is large. */
@Composable
private fun Ratings(ratings: List<Flashcards.Rating>, onRate: (Grade) -> kotlin.Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth / LocalDensity.current.fontScale < 80.dp * ratings.size) 2 else ratings.size
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ratings.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { r ->
                        val (bg, fg) = when (r.grade) {
                            Grade.AGAIN -> C.BadLight to C.BadDeep
                            Grade.HARD -> C.GoldLight to C.GoldDeep
                            Grade.GOOD -> C.OkLight to C.OkDeep
                            Grade.EASY -> C.BlueLight to C.BlueDeep
                        }
                        RatingButton(stringResource(r.grade.label), comesBack(r.delay), bg, fg, Modifier.weight(1f).fillMaxHeight()) {
                            onRate(r.grade)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingButton(label: String, sub: String, bg: Color, fg: Color, modifier: Modifier, onClick: () -> kotlin.Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, color = fg, fontWeight = FontWeight.Black, fontSize = 16.sp, textAlign = TextAlign.Center)
        Text(sub, color = fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
    }
}

/** What the learner answered the last time; neutral, because the app may not know every correct sentence. */
@Composable
internal fun EarlierMistakeNote(app: AppController, m: EarlierMistake) {
    Column(
        Modifier.padding(bottom = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Soft).padding(
            horizontal = 14.dp,
            vertical = 10.dp,
        ),
    ) {
        m.answer?.let {
            val label = when (val days = app.store.daysAgo(m.time)) {
                0 -> stringResource(Res.string.earlier_today)
                1 -> stringResource(Res.string.earlier_yesterday)
                else -> stringResource(Res.string.earlier_days, days)
            }
            Text(label, color = C.Muted, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Text(it, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 21.sp)
        }
        m.type?.let {
            Text(
                stringResource(Res.string.earlier_type, stringResource(it.title)),
                color = C.BadText,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                lineHeight = 19.sp,
            )
        }
    }
}
