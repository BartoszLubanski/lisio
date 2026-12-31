package pl.lisio.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

// The landscape of the Learn path (#144): hills, the road and the things beside it.
// Hills and the road are drawn in code, so the path can have any length, any width and both themes.

/** Colours of the landscape; everything on top of it (signs, sheets, bars) uses [LisColors]. */
@Immutable
internal class LandscapeColors(
    /** The first one is the ground; the others are the hills crossing it. */
    val hills: List<Color>,
    val road: Color,
    val roadEdge: Color,
    val locked: Color,
    val lockedShadow: Color,
    val lockedIcon: Color,
    /** Ring around the lesson to do now. */
    val ring: Color,
)

private val DayLandscape = LandscapeColors(
    hills = listOf(Color(0xFFDCE4C9), Color(0xFFE4EAD4), Color(0xFFD1DCBB)),
    road = Color(0xFFF3DFB5),
    roadEdge = Color(0xFFE6C78E),
    locked = Color(0xFFFFFDF8),
    lockedShadow = Color(0xFFD9CBB0),
    lockedIcon = Color(0xFF746C7C),
    ring = Color(0xFFFFFDF8),
)
private val NightLandscape = LandscapeColors(
    hills = listOf(Color(0xFF232F3D), Color(0xFF293747), Color(0xFF1F2935)),
    road = Color(0xFF646779),
    roadEdge = Color(0xFF4C5163),
    locked = Color(0xFF4A4560),
    lockedShadow = Color(0xFF383350),
    lockedIcon = Color(0xFFBDB7CE),
    ring = Color(0xFF5A3220),
)

internal val landscape: LandscapeColors
    @Composable @ReadOnlyComposable
    get() = if (C.IsDark) NightLandscape else DayLandscape

/** Sizes of one stretch of road with the steps of a topic, measured from the top of the stretch. */
internal object Road {
    val STEP = 84.dp

    /** Centre of the first lesson, below the sign of the topic. */
    val FIRST = 70.dp
    fun height(steps: Int): Dp = FIRST + STEP * (steps - 1) + 62.dp

    fun y(lesson: Int): Dp = FIRST + STEP * lesson

    /** How far the road swings to the sides on a screen of the given [width]. */
    fun swing(width: Dp): Dp = (width / 2 - 78.dp).coerceIn(72.dp, 120.dp)

    /** Distance of a lesson from the middle; [side] (1 or -1) says where the road turns first. */
    fun x(lesson: Int, side: Int, width: Dp): Dp = swing(width) * (side * sin(PI * lesson / 3).toFloat())
}

/** Ground with hills. The first and the last colour are the same, so pieces of the path join without a seam. */
internal fun Modifier.hills(colors: LandscapeColors): Modifier = drawBehind {
    drawRect(colors.hills[0])
    var bands = (size.height / 150.dp.toPx()).roundToInt()
    if (bands % 3 == 1) bands++
    val swing = 24.dp.toPx() * (size.width / 390.dp.toPx()).coerceIn(1f, 1.6f)
    for (i in 0 until bands) {
        val y = size.height * (i + 0.55f) / (bands + 0.45f)
        val k = if (i % 2 == 0) -1 else 1
        val hill = Path().apply {
            moveTo(0f, y + k * swing)
            cubicTo(size.width * .28f, y - k * swing * 1.7f, size.width * .7f, y + k * swing * 2f, size.width, y - k * swing * .9f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(hill, colors.hills[(bands - 1 - i) % 3])
    }
}

/** A road through [points]; it leaves every point straight down, so stretches of different topics fit together. */
internal fun DrawScope.road(points: List<Offset>, colors: LandscapeColors) {
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for ((a, b) in points.zipWithNext()) {
            val m = (a.y + b.y) / 2
            cubicTo(a.x, m, b.x, m, b.x, b.y)
        }
    }
    drawPath(path, colors.roadEdge, style = Stroke(42.dp.toPx()))
    drawPath(path, colors.road, style = Stroke(32.dp.toPx()))
}

/** A thing beside the road: picture key, left and top edge, size. */
internal class Decor(val key: String, val x: Dp, val y: Dp, val size: Dp)

/** What grows and stands along the road of a section: large things first, then small ones. */
private val DECOR: Map<String, Pair<List<String>, List<String>>> = mapOf(
    "town" to (listOf("tree", "house", "fir") to listOf("bush", "tree", "fir")),
    "home" to (listOf("house", "apple-tree", "tree") to listOf("bush", "bench", "tree")),
    "street" to (listOf("cafe", "tree", "tower") to listOf("lamp", "bush", "tree")),
    "park" to (listOf("tree", "mill", "apple-tree") to listOf("bench", "lamp", "bush")),
    "station" to (listOf("train", "fir", "mill") to listOf("suitcase", "bush", "fir")),
    "lake" to (listOf("fir", "tent", "tree") to listOf("fir", "bush", "tree")),
)

/** Keys of the cut-outs by the road: `files/art/decor-<key>.webp`. */
internal val DECOR_KEYS: Set<String> get() = DECOR.values.flatMap { it.first + it.second }.toSet()

/**
 * Decorations of one topic with its number of [steps]: large ones inside the bends, small ones at the edges
 * and more of them on wide screens.
 */
internal fun decorations(unit: Int, scene: String, side: Int, width: Dp, steps: Int): List<Decor> {
    val (large, small) = DECOR[scene] ?: DECOR.getValue("town")
    val middle = width / 2
    val swing = Road.swing(width)
    fun beside(key: String, dir: Int, gap: Dp, y: Dp, size: Dp): Decor {
        val left = if (dir > 0) middle + gap else middle - gap - size
        return Decor(key, left.coerceIn(4.dp, width - size - 4.dp), y - size / 2, size)
    }
    val big = (middle * .74f).coerceIn(104.dp, 148.dp)
    return buildList {
        // the road turns every three steps
        for (bend in 0 until steps / 3) {
            val out = if (bend % 2 == 0) side else -side
            add(beside(large[(unit + bend) % large.size], -out, 14.dp, Road.y(1 + 3 * bend) + Road.STEP * .5f, big))
            add(
                beside(
                    small[(unit + bend) % small.size],
                    out,
                    swing + (if (bend % 2 == 0) 22.dp else 14.dp),
                    Road.y(3 * bend) - 14.dp,
                    if (bend % 2 == 0) 54.dp else 58.dp,
                ),
            )
        }
        // tablets and desktop: a loose row of trees and houses further from the road, every second one shifted
        var gap = swing + 86.dp
        var column = 0
        while (gap + 90.dp < middle) {
            for (dir in listOf(-1, 1)) {
                for (row in 0..(steps - 1) / 2) {
                    val other = if (dir > 0) 1 else 0 // not the same thing on both sides, nor the one inside the bend next to it
                    val key = if ((row + column) % 2 == 0) {
                        large[(unit + row / 2 + column + 1 + other) % large.size]
                    } else {
                        small[(unit + row + other) % small.size]
                    }
                    val size = if ((row + column) % 2 == 0) 118.dp else 66.dp
                    add(beside(key, dir, gap, Road.y(row * 2) + 22.dp + (if ((column + dir) % 2 == 0) 0.dp else 40.dp), size))
                }
            }
            gap += 150.dp
            column++
        }
    }
}
