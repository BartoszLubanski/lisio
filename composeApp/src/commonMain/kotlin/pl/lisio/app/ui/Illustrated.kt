package pl.lisio.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.SessionKind
import pl.lisio.app.model.Course
import pl.lisio.app.model.Word
import pl.lisio.app.resources.*

// Layouts that start with a picture (#145): cards of the practice tab and full-screen pages such as a lesson result.

/** Pictures of the app's own screens: `files/art/screen-<key>.webp`, described in `art/covers.tsv`. */
object ScreenArt {
    const val REVIEW = "screen-review"
    const val MISTAKES = "screen-mistakes"
    const val LISTEN = "screen-listen"
    const val SPEAK = "screen-speak"
    const val GRAMMAR = "screen-grammar"
    const val PAIRS = "screen-pairs"
    const val SPEED = "screen-speed"
    const val EXAM = "screen-exam"
    const val PASSED = "screen-passed"
    val all = setOf(REVIEW, MISTAKES, LISTEN, SPEAK, GRAMMAR, PAIRS, SPEED, EXAM, PASSED)

    fun of(kind: SessionKind): String = when (kind) {
        SessionKind.REVIEW -> REVIEW
        SessionKind.MISTAKES, SessionKind.FREQUENT_MISTAKE -> MISTAKES
        SessionKind.LISTEN, SessionKind.CATCH_UP_LISTEN -> LISTEN
        SessionKind.SPEAK, SessionKind.CATCH_UP_SPEAK -> SPEAK
        SessionKind.GRAMMAR -> GRAMMAR
        SessionKind.PAIRS -> PAIRS
        SessionKind.PLACEMENT -> EXAM
    }

    /** The cover of the lesson's topic, or the picture of the practice kind. */
    fun of(known: Course, mode: LessonMode): String {
        val unit = when (mode) {
            is LessonMode.Lesson -> mode.unit
            is LessonMode.Check -> mode.unit
            is LessonMode.Session -> return of(mode.kind)
            is LessonMode.Placement -> return EXAM
        }
        return known.units.getOrNull(unit)?.cover ?: REVIEW
    }

    /** The place the learner is in on the path. */
    fun place(app: AppController): String {
        val c = app.course ?: return "scene-town"
        val unit = app.firstOpen()?.first ?: c.units.lastIndex
        return "scene-" + (c.units.take(unit + 1).lastOrNull { it.scene != null }?.scene ?: "town")
    }
}

/** Speaker's picture in a circle: `files/art/avatar-<key>.webp`. */
@Composable
fun Avatar(key: String, size: Dp, modifier: Modifier = Modifier) {
    val bitmap = rememberPicture("files/art/avatar-$key.webp", avatarPictures).bitmap
    Box(modifier.size(size).clip(CircleShape).background(C.Soft)) {
        if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

private val avatarPictures = BitmapCache(16)

/** A card that starts with a picture; on a wide screen the picture stands on the left. */
@Composable
fun PictureCard(art: String, title: String, text: String, action: String? = null, onAction: () -> kotlin.Unit = {}) {
    val shape = RoundedCornerShape(24.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(shape).background(C.Surface).border(1.dp, C.Line, shape)) {
        val texts: @Composable (Modifier) -> kotlin.Unit = { modifier ->
            Column(modifier.padding(16.dp)) {
                Text(
                    title,
                    Modifier.asHeading(),
                    fontWeight = FontWeight.Black,
                    autoSize = WholeWords(22.sp),
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                )
                Text(
                    text,
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (action != null) Btn3D(action, Modifier.fillMaxWidth().padding(top = 14.dp), onClick = onAction)
            }
        }
        val narrow = maxWidth < 310.dp
        if (maxWidth >= 520.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TopicCover(art, Modifier.width(260.dp).height(190.dp), corner = 0.dp)
                texts(Modifier.weight(1f))
            }
        } else {
            Column {
                TopicCover(art, Modifier.fillMaxWidth().height(if (narrow) 128.dp else 160.dp), corner = 0.dp)
                texts(Modifier.fillMaxWidth())
            }
        }
    }
}

/** A small round sign on the edge between the picture and the text of a [PicturePage]. */
@Composable
fun PageMark(icon: ImageVector, fill: Color) {
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(C.Ground).padding(5.dp).clip(CircleShape).background(fill),
        contentAlignment = Alignment.Center,
    ) {
        LisIcon(icon, Color.White, 36.dp)
    }
}

/**
 * Full-screen page: a picture that reaches the top edge, a sheet with the text and buttons that always stay in view.
 * [share] = part of the height the picture takes on a phone. The page scrolls when the text does not fit; on a wide or low window the
 * picture takes the left side.
 */
@Composable
fun PicturePage(
    art: String,
    share: Float = .33f,
    onClose: (() -> kotlin.Unit)? = null,
    mark: (@Composable () -> kotlin.Unit)? = null,
    overlay: @Composable BoxScope.() -> kotlin.Unit = {},
    buttons: @Composable ColumnScope.() -> kotlin.Unit,
    content: @Composable ColumnScope.() -> kotlin.Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(C.Ground)) {
        val aside = maxWidth >= WIDE_BREAKPOINT || (maxWidth > maxHeight && maxWidth >= 560.dp)
        val pictureHeight = (maxHeight * share).coerceIn(150.dp, 640.dp)
        Row(Modifier.fillMaxSize()) {
            if (aside) {
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    TopicCover(art, Modifier.fillMaxSize(), corner = 0.dp)
                    overlay()
                }
            }
            // next to the picture the buttons follow the text, so they are not far below it in a high window
            Column(Modifier.weight(1f).fillMaxHeight(), if (aside) Arrangement.Center else Arrangement.Top, Alignment.CenterHorizontally) {
                Box(
                    Modifier.weight(1f, fill = !aside).fillMaxWidth().verticalScroll(rememberScrollState()),
                    contentAlignment = if (aside) Alignment.Center else Alignment.TopCenter,
                ) {
                    if (!aside) {
                        Box(Modifier.fillMaxWidth().height(pictureHeight)) {
                            TopicCover(art, Modifier.fillMaxSize(), corner = 0.dp)
                            overlay()
                        }
                    }
                    val top = if (aside) 0.dp else pictureHeight - SHEET_OVERLAP
                    val shape = if (aside) {
                        RoundedCornerShape(0.dp)
                    } else {
                        RoundedCornerShape(topStart = SHEET_OVERLAP, topEnd = SHEET_OVERLAP)
                    }
                    Column(
                        Modifier
                            .padding(top = top)
                            .fillMaxWidth()
                            .clip(shape)
                            .background(C.Ground)
                            .then(if (aside) Modifier.statusBarsPadding() else Modifier)
                            .padding(top = if (mark != null) 48.dp else 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (mark != null && aside) mark()
                        Column(
                            Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            content = content,
                        )
                    }
                    if (mark != null && !aside) Box(Modifier.padding(top = top - 36.dp)) { mark() }
                }
                Column(
                    Modifier.widthIn(max = 560.dp).fillMaxWidth().navigationBarsPadding().padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = 8.dp,
                        bottom = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = buttons,
                )
            }
        }
        if (onClose != null) {
            Box(Modifier.statusBarsPadding().padding(12.dp).clip(CircleShape).background(C.Surface)) {
                IconAction(LisIcons.Close, stringResource(Res.string.cd_close), tint = C.Text, onClick = onClose)
            }
        }
    }
}

private val SHEET_OVERLAP = 28.dp

/** Widest column of cards and text; wider windows keep it in the middle. */
val PAGE_WIDTH = 760.dp

/** Takes the whole width up to [PAGE_WIDTH], in the middle of wider windows. */
fun Modifier.pageWidth(): Modifier = inTheMiddle(PAGE_WIDTH)

/** Takes the whole width up to [max], in the middle of wider windows. */
internal fun Modifier.inTheMiddle(max: Dp): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = max).fillMaxWidth()

/**
 * Room for the system bars on a screen with a sheet of buttons at the bottom; the sheet itself takes [aboveSystemBar],
 * so its colour reaches the edge.
 */
fun Modifier.belowSystemBar(): Modifier = composed {
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
}

/** Room for the navigation bar and the keyboard inside a bottom sheet of buttons. */
fun Modifier.aboveSystemBar(): Modifier = composed { windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)) }

/** Heading and lead text of a [PicturePage]. */
@Composable
fun PageHeading(title: String, text: String?, color: Color = C.Text) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            Modifier.asHeading(),
            autoSize = WholeWords(27.sp),
            fontSize = 27.sp,
            lineHeight = 33.sp,
            fontWeight = FontWeight.Black,
            color = color,
            textAlign = TextAlign.Center,
        )
        if (text != null) {
            Text(text, color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        }
    }
}

/** Words with their pictures in one row that scrolls sideways. */
@Composable
fun WordStrip(words: List<Word>, debug: Boolean, onClick: (Int) -> kotlin.Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        words.forEachIndexed { i, w ->
            Column(
                Modifier.width(84.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { onClick(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                WordPicture(w.img, Modifier.size(84.dp), corner = 16.dp, debug = debug)
                Text(
                    foreign(w.text),
                    Modifier.padding(top = 5.dp, bottom = 4.dp),
                    fontWeight = FontWeight.ExtraBold,
                    autoSize = WholeWords(14.sp),
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** One number with a label; used in rows by [StatGrid]. */
class Stat(val value: String, val label: String, val color: Color)

/** Numbers side by side, in fewer columns when the window is narrow or the system font is large. */
@Composable
fun StatGrid(stats: List<Stat>, columns: Int = 3, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = maxWidth / LocalDensity.current.fontScale / columns
        val fit = if (room < 92.dp && columns > 2) 2 else columns
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.chunked(fit).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { s ->
                        val shape = RoundedCornerShape(18.dp)
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(shape).background(C.Surface).border(1.dp, C.Line, shape).padding(
                                horizontal = 8.dp,
                                vertical = 11.dp,
                            ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                s.value,
                                fontWeight = FontWeight.Black,
                                fontSize = 22.sp,
                                lineHeight = 27.sp,
                                color = s.color,
                                maxLines = 1,
                            )
                            Text(
                                s.label,
                                color = C.Muted,
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One of a few values in the settings. */
@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> kotlin.Unit) {
    val shape = RoundedCornerShape(14.dp)
    Text(
        text,
        Modifier
            .clip(shape)
            .background(if (selected) C.PrimaryLight else C.Surface)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) C.Primary else C.Line,
                shape,
            ).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp,
        color = if (selected) C.PrimaryDeep else C.Text,
    )
}
