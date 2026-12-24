package pl.lisio.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Flat vector avatars for story speakers, in the style of the fox and the canvas illustrations. */
object Avatars {
    private val SKIN = Color(0xFFF4C9A8)
    private val SKIN_DARK = Color(0xFFE3AE89)
    private val SKIN_TAN = Color(0xFFD9A07A)
    private val INK = Color(0xFF1F1B2D)

    private enum class Hair { SHORT, LONG, BUN, SIDES, CURLY, PONYTAIL }

    private class Look(
        val bg: Color, val shirt: Color, val hair: Color, val style: Hair, val skin: Color = SKIN,
        val glasses: Boolean = false, val collar: Color? = null, val hat: Color? = null, val mustache: Boolean = false,
        val small: Boolean = false,
    )

    private val looks = mapOf(
        "girl" to Look(Color(0xFFFCEBDD), Color(0xFFF2B43A), Color(0xFFC4501A), Hair.PONYTAIL, small = true),
        "boy" to Look(Color(0xFFE8EFFB), Color(0xFF2F6FD6), Color(0xFF6B4A2F), Hair.SHORT, small = true),
        "kid" to Look(Color(0xFFDDF3EE), Color(0xFF0F7A6C), Color(0xFFE0A84A), Hair.CURLY, small = true),
        "woman" to Look(Color(0xFFFBE3E7), Color(0xFFE84A8A), Color(0xFF4A3426), Hair.LONG),
        "man" to Look(Color(0xFFE8EFFB), Color(0xFF2F6FD6), Color(0xFF3A2A22), Hair.SHORT, skin = SKIN_TAN),
        "grandma" to Look(Color(0xFFFCEBDD), Color(0xFFC2364B), Color(0xFFD9D4E5), Hair.BUN, glasses = true),
        "grandpa" to Look(Color(0xFFE8EFFB), Color(0xFF6B6680), Color(0xFFD9D4E5), Hair.SIDES, mustache = true),
        "teacher" to Look(Color(0xFFFFF4D6), Color(0xFF8A4CC7), Color(0xFF6B4A2F), Hair.BUN, glasses = true),
        "doctor" to Look(Color(0xFFDDF3EE), Color.White, Color(0xFF3A2A22), Hair.LONG, collar = Color(0xFF0F7A6C)),
        "chef" to Look(Color(0xFFFFF4D6), Color.White, Color(0xFF3A2A22), Hair.SHORT, hat = Color.White, skin = SKIN_DARK),
        "waiter" to Look(Color(0xFFECE6DE), Color(0xFF1F1B2D), Color(0xFF3A2A22), Hair.SHORT, collar = Color.White),
        "saleswoman" to Look(Color(0xFFE8EFFB), Color(0xFF1F4E9E), Color(0xFFC4501A), Hair.BUN),
        "clerk" to Look(Color(0xFFECE6DE), Color(0xFF4A4560), Color(0xFF3A2A22), Hair.SHORT, collar = Color(0xFFC2364B), skin = SKIN_TAN),
        "farmer" to Look(Color(0xFFDDF3EE), Color(0xFF1E8A45), Color(0xFF6B4A2F), Hair.SHORT, hat = Color(0xFFE0A84A), mustache = true),
        "redhead" to Look(Color(0xFFFCEBDD), Color(0xFF14897C), Color(0xFFC4501A), Hair.CURLY),
    )

    val keys: Set<String> get() = looks.keys

    private val cache = mutableMapOf<String, ImageVector>()

    fun of(key: String): ImageVector = cache.getOrPut(key) { build(key, looks[key] ?: looks.getValue("woman")) }

    private fun build(name: String, l: Look) = ImageVector.Builder(name, 64.dp, 64.dp, 64f, 64f).apply {
        addPath(addPathNodes("M0 32a32 32 0 1 0 64 0a32 32 0 1 0-64 0z"), fill = SolidColor(l.bg))
        group(clipPathData = addPathNodes("M0 32a32 32 0 1 0 64 0a32 32 0 1 0-64 0z")) {
            val dy = if (l.small) 3f else 0f
            // body and neck
            addPath(addPathNodes("M11 68c0-14 9-24 21-24s21 10 21 24z"), fill = SolidColor(l.shirt))
            if (l.shirt == Color.White) addPath(addPathNodes("M11 68c0-14 9-24 21-24s21 10 21 24z"), fill = null, stroke = SolidColor(Color(0xFFD6CFC4)), strokeLineWidth = 1.5f)
            addPath(addPathNodes("M27 ${42 + dy}h10l-5 8z"), fill = SolidColor(l.skin.darker()))
            l.collar?.let { addPath(addPathNodes("M26 46l6 7 6-7-2-2-4 4-4-4z"), fill = SolidColor(it)) }
            group(translationY = 6f + dy) {
                // hair behind the head
                when (l.style) {
                    Hair.LONG -> addPath(addPathNodes("M19 26c0-10 6-16 13-16s13 6 13 16v12h-5V24c-3-3-5-4-8-4s-5 1-8 4v14h-5z"), fill = SolidColor(l.hair))
                    Hair.PONYTAIL -> addPath(addPathNodes("M42 18q9 3 7 15-3-6-7-8z"), fill = SolidColor(l.hair))
                    Hair.BUN -> addPath(addPathNodes("M27 10a5 5 0 1 0 10 0a5 5 0 1 0-10 0z"), fill = SolidColor(l.hair))
                    else -> {}
                }
                // head
                addPath(addPathNodes("M21 26a11 11 0 1 0 22 0a11 11 0 1 0-22 0z"), fill = SolidColor(l.skin))
                // hair on top
                val top = when (l.style) {
                    Hair.SHORT -> "M21 24c1-8 6-12 11-12s10 4 11 12c-3-3-7-4-11-4s-8 1-11 4z"
                    Hair.LONG, Hair.PONYTAIL, Hair.BUN -> "M20 26c0-10 5-15 12-15s12 5 12 15c-2-4-6-7-12-7s-10 3-12 7z"
                    Hair.SIDES -> "M21 27c0-3 1-6 2-7v7zM43 27c0-3-1-6-2-7v7z"
                    Hair.CURLY -> "M20 25a4 4 0 0 1 3-7 4 4 0 0 1 6-4 4 4 0 0 1 6 0 4 4 0 0 1 6 4 4 4 0 0 1 3 7c-3-3-7-5-12-5s-9 2-12 5z"
                }
                addPath(addPathNodes(top), fill = SolidColor(l.hair))
                l.hat?.let {
                    if (l.shirt == Color.White) addPath(addPathNodes("M22 17c-3-6 3-10 6-7 2-4 6-4 8 0 3-3 9 1 6 7z"), fill = SolidColor(it), stroke = SolidColor(Color(0xFFD6CFC4)), strokeLineWidth = 1.2f)
                    else addPath(addPathNodes("M17 19h30l-4-3c-1-5-5-7-11-7s-10 2-11 7z"), fill = SolidColor(it))
                }
                // face
                addPath(addPathNodes("M26.8 27a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0zM34.2 27a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0z"), fill = SolidColor(INK))
                addPath(addPathNodes("M29 31.5q3 2.5 6 0"), fill = null, stroke = SolidColor(INK), strokeLineWidth = 1.4f, strokeLineCap = StrokeCap.Round)
                if (l.mustache) addPath(addPathNodes("M28 30.5q4-2 8 0q-4 1.5-8 0z"), fill = SolidColor(l.hair))
                if (l.glasses) addPath(addPathNodes("M25.3 27a3 3 0 1 0 6 0a3 3 0 1 0-6 0zM32.7 27a3 3 0 1 0 6 0a3 3 0 1 0-6 0zM31.3 27h1.4"),
                    fill = null, stroke = SolidColor(INK), strokeLineWidth = 1.2f)
            }
        }
    }.build()

    private fun Color.darker() = Color(red * 0.9f, green * 0.85f, blue * 0.82f, alpha)
}

/** A story speaker's avatar. */
@Composable
fun Avatar(key: String, size: Dp, modifier: Modifier = Modifier) = Image(Avatars.of(key), contentDescription = null, modifier = modifier.size(size))
