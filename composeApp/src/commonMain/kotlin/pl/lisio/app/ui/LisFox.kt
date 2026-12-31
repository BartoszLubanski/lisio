package pl.lisio.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.cd_fox

/** The Lisio fox (#69): front view, pointed ears with dark inner part, white cheeks in a V, nose at the snout tip. */
object LisFox {
    private val ORANGE = Color(0xFFE0682A)
    private val EAR = Color(0xFFC4501A)
    private val EAR_INNER = Color(0xFF3A2A22)
    private val CREAM = Color(0xFFFFF7EE)
    private val INK = Color(0xFF1F1B2D)

    private fun base(name: String) = ImageVector.Builder(name, 64.dp, 64.dp, 64f, 64f).apply {
        fun fill(d: String, c: Color) = addPath(addPathNodes(d), fill = SolidColor(c))
        fill("M7 5l17 15-9 9z", EAR)
        fill("M11 10l9 8-5 5z", EAR_INNER)
        fill("M57 5L40 20l9 9z", EAR)
        fill("M53 10l-9 8 5 5z", EAR_INNER)
        fill("M6 28q4-10 18-10h16q14 0 18 10l1 3Q51 46 32 59Q13 46 5 31z", ORANGE)
        fill("M5 31q10 4 19 5 4 9 8 15 4-6 8-15 9-1 19-5Q51 46 32 59Q13 46 5 31z", CREAM)
        fill("M28.4 54a3.6 2.6 0 1 0 7.2 0a3.6 2.6 0 1 0-7.2 0z", INK)
    }

    /** Neutral fox with open eyes. */
    val Normal: ImageVector = base("FoxNormal")
        .apply {
            fun fill(d: String, c: Color) = addPath(addPathNodes(d), fill = SolidColor(c))
            fill("M20.9 31a2.6 3.4 0 1 0 5.2 0a2.6 3.4 0 1 0-5.2 0z", INK)
            fill("M37.9 31a2.6 3.4 0 1 0 5.2 0a2.6 3.4 0 1 0-5.2 0z", INK)
            fill("M23.5 29.8a0.9 0.9 0 1 0 1.8 0a0.9 0.9 0 1 0-1.8 0z", Color.White)
            fill("M40.5 29.8a0.9 0.9 0 1 0 1.8 0a0.9 0.9 0 1 0-1.8 0z", Color.White)
        }.build()

    /** Happy fox with closed, smiling eyes (lesson result). */
    val Happy: ImageVector = base("FoxHappy")
        .apply {
            addPath(
                addPathNodes("M20 32q3.5-4 7 0M37 32q3.5-4 7 0"),
                fill = null,
                stroke = SolidColor(INK),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
            )
        }.build()
}

/** The mascot; decorative by default, pass [labelled] = true where it is the only content (loading screen). */
@Composable
fun Fox(size: Dp, happy: Boolean = false, labelled: Boolean = false, modifier: Modifier = Modifier) = Image(
    if (happy) LisFox.Happy else LisFox.Normal,
    contentDescription = if (labelled) stringResource(Res.string.cd_fox) else null,
    modifier = modifier.size(size),
)
