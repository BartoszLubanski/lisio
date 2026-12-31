package pl.lisio.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Illustrations of the app (#144): topic covers, section scenes and path decorations from `files/art`.
// They are decorative: the topic or section name always stands next to them.

private val artPictures = BitmapCache(16)

/** Multiplies every channel and adds a little light, so a daytime picture becomes the same place in the dark theme. */
private fun tint(red: Float, green: Float, blue: Float, addRed: Float = 0f, addGreen: Float = 0f, addBlue: Float = 0f) =
    ColorFilter.colorMatrix(
        ColorMatrix(floatArrayOf(red, 0f, 0f, 0f, addRed, 0f, green, 0f, 0f, addGreen, 0f, 0f, blue, 0f, addBlue, 0f, 0f, 0f, 1f, 0f)),
    )

private val COVER_DARK = tint(.86f, .86f, .86f)
private val SCENE_NIGHT = tint(.20f, .28f, .44f, 10f, 14f, 30f)
private val DUSK_NIGHT = tint(.52f, .56f, .68f)
private val DECOR_NIGHT = tint(.40f, .47f, .56f, 6f, 10f, 16f)

/** Width to height of a cover file. */
const val COVER_RATIO = 1.8f

/** People stand in the upper part of a cover, so a low frame cuts off more of the bottom. */
private val COVER_ALIGNMENT = BiasAlignment(0f, -.4f)

/** Cover of a topic (content field `cover`), cropped to the given size. */
@Composable
fun TopicCover(key: String, modifier: Modifier = Modifier, corner: Dp = 14.dp) {
    val bitmap = rememberPicture("files/art/$key.webp", artPictures).bitmap
    Box(modifier.clip(RoundedCornerShape(corner)).background(C.Soft)) {
        if (bitmap != null) {
            Image(
                bitmap,
                null,
                Modifier.matchParentSize(),
                COVER_ALIGNMENT,
                ContentScale.Crop,
                colorFilter = if (C.IsDark) COVER_DARK else null,
            )
        }
    }
}

/** Landscape at the start of a section (content field `scene`); it fades into the hills of the path at the bottom. */
@Composable
fun SectionScene(key: String, modifier: Modifier = Modifier, alignment: Alignment = Alignment.BottomCenter) {
    val bitmap = rememberPicture("files/art/scene-$key.webp", artPictures).bitmap ?: return
    val filter = if (!C.IsDark) {
        null
    } else if (key == "lake") {
        DUSK_NIGHT
    } else {
        SCENE_NIGHT
    }
    Image(
        bitmap,
        null,
        modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(0.72f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        },
        alignment = alignment,
        contentScale = ContentScale.Crop,
        colorFilter = filter,
    )
}

/** A cut-out standing by the road of the path, e.g. a tree or a house. */
@Composable
internal fun PathDecor(key: String, size: Dp, modifier: Modifier = Modifier) {
    val bitmap = rememberPicture("files/art/decor-$key.webp", artPictures).bitmap
    Box(modifier.size(size)) {
        if (bitmap != null) {
            Image(bitmap, null, Modifier.fillMaxSize(), colorFilter = if (C.IsDark) DECOR_NIGHT else null)
        }
    }
}
