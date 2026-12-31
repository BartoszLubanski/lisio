package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.logic.needsListening
import pl.lisio.app.resources.*

/** Option chosen with the keys 1–4, or null for any other key. */
internal fun optionOf(key: Key): Int? = listOf(Key.One, Key.Two, Key.Three, Key.Four).indexOf(key).takeIf { it >= 0 }
    ?: listOf(Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4).indexOf(key).takeIf { it >= 0 }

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
    val fill = when (state) {
        OptState.Right -> C.Ok
        OptState.Wrong -> C.Bad
        else -> C.Primary
    }
    Box(modifier.size(26.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
        val description = when (state) {
            OptState.Right -> stringResource(Res.string.cd_right)
            OptState.Wrong -> stringResource(Res.string.cd_wrong)
            else -> null
        }
        LisIcon(if (state == OptState.Wrong) LisIcons.Close else LisIcons.Check, Color.White, 17.dp, description)
    }
}

/**
 * Options below each other. [right] = index of the correct one, marked once the answer is [locked]; -1 = never marked. [foreign] = they are
 * in the language of the course.
 */
@Composable
fun OptionList(
    opts: List<String>,
    sel: Int,
    locked: Boolean,
    keyHints: Boolean = false,
    right: Int = -1,
    foreign: Boolean = false,
    onSelect: (Int) -> kotlin.Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.forEachIndexed { i, o ->
            val state = if (right >= 0) optionState(locked, i == right, sel == i) else OptState.Normal
            OptionCard(Modifier.fillMaxWidth(), selected = sel == i, state = state, onClick = if (locked) null else ({ onSelect(i) })) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (keyHints && i < 4) {
                        KeyHint(i, sel == i)
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        if (foreign) foreign(o) else AnnotatedString(o),
                        Modifier.weight(1f),
                        fontWeight = FontWeight.ExtraBold,
                        autoSize = WholeWords(17.sp),
                        fontSize = 17.sp,
                        color = when {
                            state == OptState.Right -> C.OkDeep
                            state == OptState.Wrong -> C.BadDeep
                            sel == i -> C.PrimaryDeep
                            else -> C.Text
                        },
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
    ) {
        Text(
            "${index + 1}",
            Modifier.clearAndSetSemantics { },
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            color = if (selected) C.PrimaryDeep else C.Muted,
        )
    }
}

/** Text field for a typed answer, with the typing bar for letters missing on a Polish keyboard (Spanish á é í ó ú ü ñ ¿ ¡). */
@Composable
internal fun AnswerField(
    app: AppController,
    input: TextFieldValue,
    onChange: (TextFieldValue) -> kotlin.Unit,
    locked: Boolean,
    onDone: () -> kotlin.Unit,
    placeholder: String,
    singleLine: Boolean = true,
) {
    val field = remember { FocusRequester() }
    // type right away (after the title took the focus); with a screen reader the task is read first
    LaunchedEffect(Unit) {
        if (!app.platform.screenReader) {
            delay(100)
            runCatching { field.requestFocus() }
        }
    }
    val start = LocalTaskStart.current
    OutlinedTextField(
        value = input, onValueChange = { if (!locked) onChange(it.copy(text = it.text.replace("\n", ""))) },
        modifier = Modifier.fillMaxWidth().focusRequester(field).onFocusChanged { start?.inField = it.isFocused },
        label = { Text(stringResource(Res.string.a11y_answer)) }, placeholder = { Text(placeholder) },
        singleLine = singleLine, minLines = if (singleLine) 1 else 2, maxLines = if (singleLine) 1 else 4,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = C.Primary,
            unfocusedBorderColor = C.Muted,
            focusedLabelColor = C.PrimaryText,
        ),
        keyboardOptions = KeyboardOptions(
            capitalization = if (singleLine) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (input.text.isNotBlank() && !locked) onDone() }),
    )
    val extras = app.lang.typingExtras
    if (extras.isNotEmpty() && !locked) {
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            extras.forEach { ch ->
                Box(
                    // all letters fit without scrolling, also on the narrowest phone
                    Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 44.dp)
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.Surface)
                        .border(1.dp, C.Line, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onChange(insertAtCursor(input, ch)) },
                    contentAlignment = Alignment.Center,
                ) { Text("$ch", fontSize = 18.sp, fontWeight = FontWeight.Black, color = C.Text) }
            }
        }
    }
}

/** Replaces the selection (or inserts at the cursor) with [ch] and puts the cursor after it. */
private fun insertAtCursor(value: TextFieldValue, ch: Char): TextFieldValue {
    val start = value.selection.min
    val text = value.text.replaceRange(start, value.selection.max, ch.toString())
    return TextFieldValue(text, TextRange(start + 1))
}

/** Tip shown under an exercise (second chance, how to use it). */
@Composable
internal fun HintLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.GoldLight).padding(horizontal = 14.dp, vertical = 10.dp),
        color = C.GoldDeep,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 14.sp,
    )
}

/** "I can't listen / speak now" under an exercise: skips this and the remaining steps of that kind. */
@Composable
internal fun SkipLink(label: StringResource, onClick: () -> kotlin.Unit) {
    Text(
        stringResource(label),
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        color = C.Muted,
        fontWeight = FontWeight.Black,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun CantListen(lesson: LessonUiState, on: LessonActions, locked: Boolean) {
    if (!locked && !lesson.isPlacementTest) SkipLink(Res.string.ex_cant_listen) { on.skipSteps { it.needsListening() } }
}

@Composable
fun ListenButtons(app: AppController, text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 0.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom,
    ) {
        SpeakerButton(110.dp) { app.platform.tts.speak(text) }
        Spacer(Modifier.width(14.dp))
        SlowButton { app.platform.tts.speak(text, slow = true) }
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
fun FunBox(html: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(C.FunBg)
            .border(2.dp, C.FunBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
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
        items.forEach { (text, translation) ->
            OptionCard(Modifier.fillMaxWidth(), onClick = { if (voice) app.platform.tts.speak(text) else app.voiceHelp = true }) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(if (voice) C.OkLight else C.Soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        LisIcon(if (voice) LisIcons.Speaker else LisIcons.SpeakerOff, if (voice) C.OkDeep else C.Muted, 19.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(foreign(text), fontWeight = FontWeight.Black, fontSize = 16.sp, color = C.Text)
                        Text(translation, color = C.Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
