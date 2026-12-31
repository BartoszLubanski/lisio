package pl.lisio.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Flags of languages, drawn here because Windows has no flag emoji (#286). They only decorate: the text next to them says the same.

/** The flags in the colours of the illustrations, a little softer than the official ones. */
object Flags {
    private val Red = Color(0xFFD1393F)
    private val White = Color(0xFFFDFBF6)
    private val Yellow = Color(0xFFF2BE3B)
    private val Navy = Color(0xFF2C4380)
    private val Black = Color(0xFF2B2733)

    private val drawings: Map<String, DrawScope.(Rect) -> kotlin.Unit> = mapOf(
        "pl" to { a ->
            band(a, White, 0f, 1f)
            band(a, Red, .5f, 1f)
        },
        "es" to { a ->
            band(a, Red, 0f, 1f)
            band(a, Yellow, .25f, .75f)
        },
        "de" to { a ->
            band(a, Black, 0f, 1f)
            band(a, Red, 1 / 3f, 1f)
            band(a, Yellow, 2 / 3f, 1f)
        },
        "fr" to { a ->
            band(a, White, 0f, 1f)
            drawRect(Navy, a.topLeft, Size(a.width / 3, a.height))
            drawRect(Red, Offset(a.left + a.width * 2 / 3, a.top), Size(a.width / 3, a.height))
        },
        "en" to { a ->
            band(a, Navy, 0f, 1f)
            fun cross(color: Color, width: Float, vararg lines: Pair<Offset, Offset>) = lines.forEach { (from, to) ->
                drawLine(color, from, to, a.height * width)
            }
            val diagonals = arrayOf(a.topLeft to a.bottomRight, a.bottomLeft to a.topRight)
            val straight = arrayOf(a.topCenter to a.bottomCenter, a.centerLeft to a.centerRight)
            cross(White, .22f, *diagonals)
            cross(Red, .08f, *diagonals)
            cross(White, .34f, *straight)
            cross(Red, .2f, *straight)
        },
    )

    /** Languages with a flag; both languages of every course must be here. */
    val codes: Set<String> get() = drawings.keys

    private fun DrawScope.band(area: Rect, color: Color, from: Float, to: Float) =
        drawRect(color, Offset(area.left, area.top + area.height * from), Size(area.width, area.height * (to - from)))

    /** The flag of [language] in [area] with round corners and a thin [edge]; white would not be seen on a light card. */
    internal fun DrawScope.flag(language: String, area: Rect, edge: Color) {
        val shape = outline(area)
        clipPath(shape) { drawings.getValue(language)(area) }
        drawPath(shape, edge, style = Stroke(1.dp.toPx()))
    }

    internal fun outline(area: Rect) = Path().apply { addRoundRect(RoundRect(area, CornerRadius(area.height * .18f))) }
}

private const val RATIO = .7f

/** Stronger than the lines of cards: half of the Polish flag is white. */
private val flagEdge: Color @Composable get() = C.Muted.copy(alpha = .6f)

/** The flag of one language. */
@Composable
fun LanguageFlag(language: String, width: Dp) {
    val edge = flagEdge
    Canvas(Modifier.size(width, width * RATIO)) { with(Flags) { flag(language, Rect(Offset.Zero, size), edge) } }
}

/**
 * Both languages of a course: in front the one it teaches, behind it the one it is taught in. [ground] = the
 * colour below, it separates the two.
 */
@Composable
fun CourseFlag(language: String, from: String, width: Dp, ground: Color) {
    val edge = flagEdge
    Canvas(Modifier.size(width, width * .86f)) {
        val one = Size(size.width * .73f, size.width * .73f * RATIO)
        val front = Rect(Offset(size.width - one.width, size.height - one.height), one)
        with(Flags) {
            flag(from, Rect(Offset.Zero, one), edge)
            drawPath(outline(front), ground, style = Stroke(size.width * .08f))
            flag(language, front, edge)
        }
    }
}
