package pl.lisio.app.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Line icons of the redesign (#68), drawn on a 24 × 24 grid with a 2 px round stroke, like the mockups.
 * They replace emoji in the UI chrome; words have pictures, see [WordPicture].
 */
object LisIcons {
    private fun stroke(name: String, vararg paths: String, width: Float = 2f) = ImageVector
        .Builder(name, 24.dp, 24.dp, 24f, 24f)
        .apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private fun filled(name: String, path: String) = ImageVector
        .Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
        .build()

    val Home = stroke("Home", "M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z")
    val Practice = stroke("Practice", "M6 8v8M3 10v4M18 8v8M21 10v4M6 12h12")
    val Grammar = stroke("Grammar", "M4 19V5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2z")
    val Words = stroke("Words", "M6 5h11v15H6a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M8 3h10a2 2 0 0 1 2 2v12")
    val Profile = stroke("Profile", "M12 4a4 4 0 1 1 0 8a4 4 0 1 1 0-8z", "M4 21a8 8 0 0 1 16 0")
    val Timer = stroke("Timer", "M12 5a8 8 0 1 0 0 16a8 8 0 0 0 0-16M12 9v4l3 2M10 2h4")
    val Flame = stroke("Flame", "M12 3c1 4 5 5 5 10a5 5 0 0 1-10 0c0-3 2-4 2-7 1 1 2 2 3 4")
    val Gem = stroke("Gem", "M6 3h12l3 6-9 12L3 9zM3 9h18")
    val Snow = stroke("Snow", "M12 3v18M4.2 7.5l15.6 9M4.2 16.5l15.6-9")
    val Heart = filled("Heart", "M12 20s-7-4.5-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.5-7 10-7 10z")
    val Close = stroke("Close", "M6 6l12 12M18 6L6 18", width = 2.4f)
    val Speaker = stroke("Speaker", "M4 10v4h4l5 4V6L8 10z", "M16 9a4 4 0 0 1 0 6", "M18.5 6.5a8 8 0 0 1 0 11")
    val SpeakerOff = stroke("SpeakerOff", "M4 10v4h4l5 4V6L8 10z", "M16.5 9.5l5 5M21.5 9.5l-5 5")
    val Slow = stroke("Slow", "M3 17h14a4 4 0 0 0 4-4v-1a3 3 0 0 0-3-3h-1a6 6 0 0 0-12 0v8", "M7 17v2M15 17v2")
    val Mic = stroke("Mic", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M5 11a7 7 0 0 0 14 0M12 18v3")
    val Stop = filled("Stop", "M7 7h10v10H7z")
    val Send = stroke("Send", "M4 12l16-8-6 16-2-6z")
    val Check = stroke("Check", "M5 12l5 5 9-10", width = 3f)
    val Lock = stroke("Lock", "M7 11h10a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2z", "M8 11V8a4 4 0 0 1 8 0v3")
    val Play = filled("Play", "M7 5l12 7-12 7z")
    val Star = filled("Star", "M12 3l2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1L3.2 9.5l6.1-.9z")
    val Refresh = stroke("Refresh", "M4 12a8 8 0 0 1 14-5l2-2v6h-6l2-2a5 5 0 1 0 1 6")
    val Headphones = stroke(
        "Headphones",
        "M3 14v-2a9 9 0 0 1 18 0v2",
        "M3 14a2 2 0 0 0 2 2h1v-5H5a2 2 0 0 0-2 2z",
        "M21 14a2 2 0 0 1-2 2h-1v-5h1a2 2 0 0 1 2 2z",
    )
    val Shuffle = stroke("Shuffle", "M16 3h5v5M4 20L21 3M21 16v5h-5M15 15l6 6M4 4l5 5")
    val Eye = stroke("Eye", "M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z", "M12 9a3 3 0 1 1 0 6a3 3 0 1 1 0-6z")
    val Chat = stroke("Chat", "M4 5h16v11H9l-5 4z")
    val Pencil = stroke("Pencil", "M4 20h4L19 9l-4-4L4 16z")
    val Search = stroke("Search", "M11 4a7 7 0 1 1 0 14a7 7 0 1 1 0-14z", "M20 20l-4-4")
    val Map = stroke("Map", "M9 4l6 2 6-2v14l-6 2-6-2-6 2V6z", "M9 4v14M15 6v14")
    val ChevronRight = stroke("ChevronRight", "M9 6l6 6-6 6", width = 2.4f)
    val ChevronLeft = stroke("ChevronLeft", "M15 6l-6 6 6 6", width = 2.4f)
    val ChevronDown = stroke("ChevronDown", "M6 9l6 6 6-6", width = 2.4f)
    val ChevronUp = stroke("ChevronUp", "M6 15l6-6 6 6", width = 2.4f)
}

/** An icon in a given colour; decorative unless [description] is given. */
@Composable
fun LisIcon(icon: ImageVector, tint: Color, size: Dp = 24.dp, description: String? = null, modifier: Modifier = Modifier) =
    Icon(icon, contentDescription = description, tint = tint, modifier = modifier.size(size))
