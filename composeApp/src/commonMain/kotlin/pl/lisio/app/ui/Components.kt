package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.RichBlock
import pl.lisio.app.logic.Span
import pl.lisio.app.logic.parseRich
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.cd_listen
import pl.lisio.app.resources.cd_listen_slow
import pl.lisio.app.resources.cd_strength
import pl.lisio.app.resources.listen_slow

/** Text size for places that cannot grow (a ring, the bottom navigation): follows the system font size only up to [max]. */
@Composable
fun fixedSp(size: Float, max: Float = 1.15f): TextUnit = (size * minOf(1f, max / LocalDensity.current.fontScale)).sp

/** "3D" button with a shadow underneath, as in language learning apps. */
@Composable
fun Btn3D(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = C.Primary,
    shadow: Color = C.PrimaryDark,
    textColor: Color = Color.White,
    enabled: Boolean = true,
    compact: Boolean = false,
    outline: Color? = null,
    onClick: () -> kotlin.Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val bg = if (enabled) color else C.Soft
    val sh = if (enabled) shadow else C.Line
    val tc = if (enabled) textColor else C.Muted
    val drop = if (pressed && enabled) 1.dp else 4.dp
    Box(modifier.padding(top = 4.dp - drop)) {
        Box(Modifier.matchParentSize().padding(top = drop).clip(RoundedCornerShape(16.dp)).background(sh))
        Box(
            Modifier
                .fillMaxWidth()
                .padding(bottom = drop)
                .clip(RoundedCornerShape(16.dp))
                .background(bg)
                .then(if (outline != null) Modifier.border(1.dp, outline, RoundedCornerShape(16.dp)) else Modifier)
                .clickable(
                    interactionSource = src,
                    indication = remember { TapIndication(null) },
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(vertical = if (compact) 10.dp else 14.dp, horizontal = if (compact) 18.dp else 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, color = tc, fontWeight = FontWeight.Black, fontSize = if (compact) 16.sp else 17.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun GhostBtn(text: String, modifier: Modifier = Modifier, onClick: () -> kotlin.Unit) =
    Btn3D(text, modifier, color = C.Surface, shadow = C.Line, textColor = C.Text, outline = C.Line, onClick = onClick)

/**
 * Bordered card button (answer options, tiles). For screen readers (#187) [selected] is null for a card that is not one of the
 * options to choose from, and [action] says what a tap does. "Right" and "wrong" come from [OptionMark]: as a state of the card both would
 * be read out before the result.
 */
@Composable
fun OptionCard(
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    state: OptState = OptState.Normal,
    radius: Dp = 18.dp,
    line: Dp = 2.dp,
    action: String? = null,
    onClick: (() -> kotlin.Unit)?,
    content: @Composable BoxScope.() -> kotlin.Unit,
) {
    val (border, bg) = when {
        state == OptState.Right -> C.Ok to C.OkLight
        state == OptState.Wrong -> C.Bad to C.BadLight
        state == OptState.Gone -> C.Line to C.Soft
        selected == true -> C.Primary to C.PrimaryLight
        else -> C.Line to C.Surface
    }
    val shape = RoundedCornerShape(radius)
    val spoken = if (state == OptState.Gone) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier.semantics(mergeDescendants = true) {
            if (selected != null) {
                role = Role.RadioButton
                this.selected = selected
            } else if (onClick != null) {
                role = Role.Button
            }
        }
    }
    Box(
        modifier
            .padding(bottom = 3.dp)
            .then(spoken)
            .clip(shape)
            .background(bg)
            .border(line, border, shape)
            .then(
                if (onClick != null && state != OptState.Gone) {
                    Modifier.clickable(onClickLabel = action, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        content = content,
    )
}

enum class OptState { Normal, Right, Wrong, Gone }

/** [name] = what makes progress, for a screen reader; null when a text next to it already says the same. */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = C.OkText, height: Dp = 16.dp, name: String? = null) {
    val done = fraction.coerceIn(0f, 1f)
    val spoken = if (name == null) {
        Modifier
    } else {
        Modifier.semantics {
            contentDescription = name
            progressBarRangeInfo = ProgressBarRangeInfo(done, 0f..1f)
        }
    }
    Box(modifier.height(height).then(spoken).clip(RoundedCornerShape(99.dp)).background(C.Line)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(done).clip(RoundedCornerShape(99.dp)).background(color))
    }
}

/**
 * How well something is remembered: 1 = has to be repeated, 2 = fading, 3 = good, 4 = strong. At least 3:1 against a
 * card, tested in ThemeContrastTest.
 */
fun strengthColor(level: Int, colors: LisColors): Color = when (level) {
    1 -> colors.primaryText;
    2 -> colors.goldDeep;
    3 -> colors.blueText;
    4 -> colors.okText;
    else -> colors.line
}

@Composable
fun strengthColor(level: Int): Color = strengthColor(level, LocalLisColors.current)

@Composable
fun StrengthBars(level: Int) {
    val description = stringResource(Res.string.cd_strength, level)
    Row(
        Modifier.semantics { contentDescription = description },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(5, 8, 12, 16).forEachIndexed { i, h ->
            Box(Modifier.width(5.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(strengthColor(if (i < level) level else 0)))
        }
    }
}

/** Small label above a title: the kind of task or where it comes from. [color] is one of the `*Text` tokens. */
@Composable
fun Tag(text: String, color: Color = C.PrimaryText, modifier: Modifier = Modifier) {
    Text(text, modifier, color = color, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 18.sp)
}

/** Heading of a screen or a task. [spoken] = what a screen reader says instead; [start] = the task begins here, see [taskStart]. */
@Composable
fun Title(text: String, modifier: Modifier = Modifier, spoken: AnnotatedString? = null, start: Boolean = true) {
    val words = if (spoken == null) {
        Modifier.asHeading()
    } else {
        Modifier.clearAndSetSemantics {
            heading()
            this.text = spoken
        }
    }
    Text(
        text,
        modifier = modifier.then(if (start) Modifier.taskStart() else Modifier).then(words).padding(top = 4.dp, bottom = 16.dp),
        autoSize = WholeWords(26.sp),
        fontSize = 26.sp,
        fontWeight = FontWeight.Black,
        color = C.Text,
        lineHeight = 31.sp,
    )
}

fun spansToAnnotated(spans: List<Span>, boldColor: Color): AnnotatedString = buildAnnotatedString {
    spans.forEach { s ->
        val style = SpanStyle(
            fontWeight = if (s.bold) FontWeight.Black else null,
            color = if (s.bold) boldColor else Color.Unspecified,
            textDecoration = if (s.strike) TextDecoration.LineThrough else null,
        )
        withStyle(style) { append(s.text) }
    }
}

/** Renders grammar content written in simple HTML (bold text, tables). */
@Composable
fun RichText(html: String, fontSize: Int = 16, boldColor: Color = C.PrimaryDeep) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        parseRich(html).forEach { b ->
            when (b) {
                is RichBlock.Text -> Text(
                    spansToAnnotated(b.spans, boldColor),
                    autoSize = WholeWords(fontSize.sp),
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.55).sp,
                    color = C.Text,
                    fontWeight = FontWeight.SemiBold,
                )
                is RichBlock.Table -> Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(2.dp, C.Line, RoundedCornerShape(12.dp)),
                ) {
                    b.rows.forEachIndexed { ri, row ->
                        Row(
                            Modifier.fillMaxWidth().background(if (ri % 2 == 0) C.Soft else C.Surface).padding(
                                horizontal = 8.dp,
                                vertical = 7.dp,
                            ),
                        ) {
                            row.forEach { cell ->
                                Text(
                                    spansToAnnotated(cell, boldColor),
                                    Modifier.weight(1f),
                                    autoSize = WholeWords((fontSize - 1).sp),
                                    fontSize = (fontSize - 1).sp,
                                    color = C.Text,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpeakerButton(
    size: Dp = 52.dp,
    icon: ImageVector = LisIcons.Speaker,
    description: String = stringResource(Res.string.cd_listen),
    onClick: () -> kotlin.Unit,
) {
    Box(
        Modifier.size(size).clip(CircleShape).background(C.Ok).clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { LisIcon(icon, Color.White, size * 0.5f, description) }
}

/** Says the text at half speed. */
@Composable
fun SlowButton(onClick: () -> kotlin.Unit) {
    val description = stringResource(Res.string.cd_listen_slow)
    Box(
        Modifier
            .size(62.dp)
            .clip(CircleShape)
            .background(C.OkLight)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(Res.string.listen_slow), color = C.OkDeep, fontWeight = FontWeight.Black, fontSize = fixedSp(17f), maxLines = 1)
    }
}

/** Icon-only button with an accessible label (close, previous / next). */
@Composable
fun IconAction(icon: ImageVector, description: String, tint: Color = C.Muted, enabled: Boolean = true, onClick: () -> kotlin.Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(
            enabled = enabled,
            onClickLabel = description,
            role = Role.Button,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) { LisIcon(icon, if (enabled) tint else C.Line, 24.dp, description) }
}

@Composable
fun FoxBubble(text: String) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(bottom = 18.dp)) {
        if (LocalDensity.current.fontScale < LARGE_FONT) {
            Fox(52.dp)
            Spacer(Modifier.width(8.dp))
        }
        Box(
            Modifier.clip(RoundedCornerShape(18.dp)).background(C.Surface).border(1.dp, C.Line, RoundedCornerShape(18.dp)).padding(
                horizontal = 14.dp,
                vertical = 12.dp,
            ),
        ) {
            Text(text, fontWeight = FontWeight.ExtraBold, autoSize = WholeWords(18.sp), fontSize = 18.sp, color = C.Text)
        }
    }
}

/** Short text on a coloured pill; [small] = a count on an icon, which must not grow with the system font. */
@Composable
fun Pill(text: String, bg: Color, fg: Color = Color.White, small: Boolean = false) {
    Box(Modifier.clip(CircleShape).background(bg).padding(horizontal = if (small) 6.dp else 9.dp, vertical = if (small) 1.dp else 3.dp)) {
        Text(
            text,
            color = fg,
            fontSize = if (small) fixedSp(11f, max = 1f) else 13.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, onClick: (() -> kotlin.Unit)? = null, content: @Composable ColumnScope.() -> kotlin.Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(C.Surface)
            .border(1.dp, C.Line, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(16.dp),
        content = content,
    )
}
