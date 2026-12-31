package pl.lisio.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.*

// What screen readers, keyboards and people who see little or do not like motion need from every screen (#187, #238).

// ---------------------------- Screen readers ----------------------------

/** Language of the course as a BCP 47 tag, null outside a course. */
val LocalCourseLanguage = staticCompositionLocalOf<String?> { null }

/** A text in the language of the course: a screen reader takes the voice of that language instead of the Polish one. */
@Composable
fun foreign(text: String): AnnotatedString = LocalCourseLanguage.current.let { language ->
    if (language == null) AnnotatedString(text) else AnnotatedString(text, spoken(language))
}

private fun spoken(language: String) = SpanStyle(localeList = LocaleList(language))

/**
 * A sentence with "___" in it: a screen reader says "gap" there instead of "underscore, underscore, underscore". [foreign] = the sentence
 * is in the language of the course.
 */
@Composable
fun spokenGap(sentence: String, foreign: Boolean): AnnotatedString {
    val gap = stringResource(Res.string.a11y_gap)
    val language = LocalCourseLanguage.current.takeIf { foreign }
    return buildAnnotatedString {
        sentence.split(GAP).forEachIndexed { i, part ->
            if (i > 0) append(", $gap, ")
            if (language == null) append(part) else withStyle(spoken(language)) { append(part) }
        }
    }
}

private val GAP = Regex("_{2,}")

/** A screen reader gets [text] instead of what is drawn. */
fun Modifier.says(text: AnnotatedString): Modifier = clearAndSetSemantics { this.text = text }
fun Modifier.says(text: String): Modifier = clearAndSetSemantics { contentDescription = text }

/** Screen readers jump from heading to heading. */
fun Modifier.asHeading(): Modifier = semantics { heading() }

/** Where the current task begins. The focus goes there, so a screen reader reads the new task and the keys of the lesson work. */
class TaskStart {
    val focus = FocusRequester()
    internal var onTitle = false
    internal var inField = false

    /** False when somebody went with Tab to an answer or a button: Enter belongs to that element then. */
    val waiting: Boolean get() = onTitle || inField
}

val LocalTaskStart = staticCompositionLocalOf<TaskStart?> { null }

@Composable
fun Modifier.taskStart(): Modifier = LocalTaskStart.current?.let { start ->
    focusRequester(start.focus).onFocusChanged { start.onTitle = it.isFocused }.focusable()
} ?: this

// ---------------------------- Motion ----------------------------

/** The system asks for less motion. Android stops the animations of apps on its own. */
val LocalCalm = staticCompositionLocalOf { false }

/** Goes from [from] to [to] and back as long as it is on the screen; stands still when less motion is asked for. */
@Composable
internal fun pulse(from: Float, to: Float): State<Float> = if (LocalCalm.current) {
    rememberUpdatedState(to)
} else {
    rememberInfiniteTransition().animateFloat(from, to, infiniteRepeatable(tween(800), RepeatMode.Reverse))
}

// ---------------------------- Large system font ----------------------------

/** From this size of the system font on, texts get the whole width instead of standing next to a picture. */
const val LARGE_FONT = 1.4f

/** Makes a text smaller rather than break a word in two, like "popołudnie" in half of a small screen with a system font of 200%. */
data class WholeWords(private val size: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        if (!constraints.hasBoundedWidth) return size
        // Measured in the real width: Compose draws this very layout when the size stays the same.
        val longest = performLayout(constraints, text, size).multiParagraph.minIntrinsicWidth
        return if (longest <= constraints.maxWidth) size else size * (constraints.maxWidth / longest * .98f)
    }
}

// ---------------------------- Keyboard ----------------------------

/** Whether the focus was moved with the keyboard. A click with the mouse moves it too, but nobody has to be shown where it is then. */
internal val LocalKeyboardUse = staticCompositionLocalOf { mutableStateOf(true) }

/** Put around everything that can have the focus: the window and each sheet. */
@Composable
fun Modifier.watchKeyboard(): Modifier {
    val use = LocalKeyboardUse.current
    return onPreviewKeyEvent {
        if (it.type == KeyEventType.KeyDown && it.key in MOVING) use.value = true
        false
    }.pointerInput(use) {
        awaitPointerEventScope {
            while (true) {
                if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) {
                    use.value = false
                }
            }
        }
    }
}

private val MOVING = setOf(Key.Tab, Key.DirectionDown, Key.DirectionUp, Key.DirectionLeft, Key.DirectionRight)

/**
 * How something to tap reacts: [press] (the ripple of Material) for a tap, and for the keyboard a ring in two colours,
 * so that it stands out from every background. Material only darkens the element by a tenth, which can hardly be seen.
 */
internal data class TapIndication(private val press: IndicationNodeFactory?) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressOrRing(
        interactionSource,
        press?.create(interactionSource),
    )
}

/** Shows one of the two at a time: two drawing nodes in one place would draw the content twice. */
private class PressOrRing(private val source: InteractionSource, private val press: DelegatableNode?) :
    DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {
    private val ring = FocusRing()
    private var shown: DelegatableNode? = null
    private var focused = 0

    override fun onAttach() {
        update()
        coroutineScope.launch {
            source.interactions.collect {
                when (it) {
                    is FocusInteraction.Focus -> focused++;
                    is FocusInteraction.Unfocus -> focused--;
                    else -> return@collect
                }
                update()
            }
        }
    }

    override fun onDetach() {
        focused = 0
    }
    override fun onObservedReadsChanged() = update()

    private fun update() {
        var keyboard = false
        observeReads {
            keyboard = currentValueOf(LocalKeyboardUse).value
            currentValueOf(LocalLisColors).let {
                ring.dark = it.text
                ring.light = it.surface
            }
        }
        val next = if (focused > 0 && keyboard) ring else press
        if (next === shown) return
        shown?.let { undelegate(it) }
        shown = next?.let { delegate(it) }
    }
}

private class FocusRing :
    Modifier.Node(),
    DrawModifierNode {
    var dark = Color.Unspecified
    var light = Color.Unspecified

    override fun ContentDrawScope.draw() {
        drawContent()
        // the shape is not known here: a circle for round buttons, otherwise the corners most cards have
        val round = size.width in size.height * .95f..size.height * 1.05f && size.height <= 120.dp.toPx()
        val corner = if (round) size.height / 2 else minOf(size.height / 2, 20.dp.toPx())
        ring(dark, 0f, 3.dp.toPx(), corner)
        ring(light, 3.dp.toPx(), 1.5.dp.toPx(), corner)
    }

    private fun ContentDrawScope.ring(color: Color, from: Float, width: Float, corner: Float) {
        val inset = from + width / 2
        drawRoundRect(
            color,
            Offset(inset, inset),
            Size(size.width - 2 * inset, size.height - 2 * inset),
            CornerRadius((corner - inset).coerceAtLeast(0f)),
            Stroke(width),
        )
    }
}
