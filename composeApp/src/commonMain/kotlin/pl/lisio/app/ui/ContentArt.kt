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

/**
 * Artwork for course content (#101): unit icons (content field `icon`) and story speaker avatars (`avatar`).
 * Keys are listed in the content chapter of the wiki; [ContentArtKeys] is used by the content validator test.
 */
object UnitIcons {
    private fun stroke(name: String, vararg paths: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach {
            addPath(
                pathData = addPathNodes(it), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

    private val icons: Map<String, ImageVector> by lazy {
        mapOf(
            "wave" to stroke("wave", "M8 13V5.5a1.5 1.5 0 0 1 3 0V11M11 10V4.5a1.5 1.5 0 0 1 3 0V11M14 10.5V6a1.5 1.5 0 0 1 3 0v7a7 7 0 0 1-7 7 5 5 0 0 1-4.5-2.8L4 14a1.5 1.5 0 0 1 2.6-1.5L8 14", "M19 3.5q1.6 1.2 1.9 3"),
            "me" to stroke("me", "M8 8a4 4 0 1 0 8 0a4 4 0 1 0-8 0z", "M4 21a8 8 0 0 1 16 0"),
            "numbers" to stroke("numbers", "M4 8l2-2v12", "M10 9a2 2 0 0 1 4 0c0 2-4 4-4 9h4", "M17 6h3.5l-2 4a2.5 2.5 0 1 1-2 4"),
            "palette" to stroke("palette", "M12 3a9 9 0 0 0 0 18c1.5 0 2-1 2-2s-1-1.5-1-2.5 1-1.5 2-1.5h2a4 4 0 0 0 4-4c0-4.5-4-8-9-8z", "M7.5 11.5h.01", "M9.5 7.5h.01", "M14.5 7.5h.01"),
            "family" to stroke("family", "M5 8a3 3 0 1 0 6 0a3 3 0 1 0-6 0z", "M2 20a6 6 0 0 1 12 0", "M15 10a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0z", "M15 15.5a5 5 0 0 1 7 4.5"),
            "apple" to stroke("apple", "M12 7.5c-2-1.5-7-1-7 4.5 0 4 3 9 5 9 1 0 1.5-.5 2-.5s1 .5 2 .5c2 0 5-5 5-9 0-5.5-5-6-7-4.5z", "M12 7.5c0-2 1-3.5 3-4.5"),
            "dog" to stroke("dog", "M8 6L4 8l1 5 3-1", "M16 6l4 2-1 5-3-1", "M8 6h8l1 6c0 4-2 7-5 7s-5-3-5-7z", "M10 12h.01", "M14 12h.01", "M11 15.5h2l-1 1z"),
            "cup" to stroke("cup", "M4 9h12v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5z", "M16 10h1.5a2.5 2.5 0 0 1 0 5H16", "M8 3c0 1.5 1 1.5 1 3", "M12 3c0 1.5 1 1.5 1 3"),
            "house" to stroke("house", "M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"),
            "pencil" to stroke("pencil", "M4 20l4-1L19 8l-3-3L5 16z", "M14 7l3 3"),
            "shirt" to stroke("shirt", "M8 3L3 6l2 4 2-1v12h10V9l2 1 2-4-5-3c0 2-1.5 3-4 3S8 5 8 3z"),
            "hand" to stroke("hand", "M8 13V6a1.5 1.5 0 0 1 3 0v5", "M11 11V4.5a1.5 1.5 0 0 1 3 0V11", "M14 11V6a1.5 1.5 0 0 1 3 0v5", "M17 11V9a1.5 1.5 0 0 1 3 0v4a8 8 0 0 1-8 8h-1a6 6 0 0 1-5-3l-3-5a1.5 1.5 0 0 1 2.6-1.5L8 14"),
            "calendar" to stroke("calendar", "M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M3 10h18", "M8 3v4", "M16 3v4", "M8 14h.01", "M12 14h.01", "M16 14h.01"),
            "clock" to stroke("clock", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z", "M12 7v5l3 2"),
            "alarm" to stroke("alarm", "M5 13a7 7 0 1 0 14 0a7 7 0 1 0-14 0z", "M12 10v3l2 1.5", "M4 5l3-2", "M20 5l-3-2", "M7 19l-2 2", "M17 19l2 2"),
            "ball" to stroke("ball", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z", "M12 7l4 3-1.5 4.5h-5L8 10z", "M12 3v4", "M21 10.5l-5-.5", "M18 19l-3.5-4.5", "M6 19l3.5-4.5", "M3 10.5l5-.5"),
            "weather" to stroke("weather", "M8 3v1.5", "M3 8h1.5", "M4.5 4.5l1 1", "M11.5 4.5l-1 1", "M5.5 10.5a3 3 0 0 1 5.4-2.3", "M7 20a3.5 3.5 0 0 1 0-7 5 5 0 0 1 9.6-1.5A4 4 0 1 1 17 20z"),
            "city" to stroke("city", "M3 21h18", "M5 21V9h6v12", "M11 21V4h8v17", "M7.5 12v.01", "M7.5 15.5v.01", "M14 7.5h2", "M14 11h2", "M14 14.5h2"),
            "cart" to stroke("cart", "M3 4h2l2.5 11h10l2-8H6.2", "M8 19.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0z", "M15 19.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0z"),
            "briefcase" to stroke("briefcase", "M3 9a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2", "M3 13h18"),
            "train" to stroke("train", "M6 3h12a2 2 0 0 1 2 2v9a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3V5a2 2 0 0 1 2-2z", "M4 10h16", "M8 13.5h.01", "M16 13.5h.01", "M8 17l-2 4", "M16 17l2 4"),
            "smile" to stroke("smile", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0z", "M8.5 14.5a4.5 4.5 0 0 0 7 0", "M9 9.5v.5", "M15 9.5v.5"),
        )
    }

    val keys: Set<String> get() = icons.keys

    /** The icon for a content key; a neutral book icon for unknown keys. */
    fun of(key: String): ImageVector = icons[key] ?: LisIcons.Grammar
}

/** A unit icon in a given colour. */
@Composable
fun UnitIcon(key: String, tint: Color, size: Dp = 24.dp) = LisIcon(UnitIcons.of(key), tint, size)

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
