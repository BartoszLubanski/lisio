package pl.lisio.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.lisio.app.resources.Res

/** Decoded pictures shown recently, so a scrolled list or the next exercise does not load them again. */
internal class BitmapCache(private val max: Int) {
    private val items = LinkedHashMap<String, ImageBitmap>()
    operator fun get(path: String): ImageBitmap? = items.remove(path)?.also { items[path] = it }
    fun put(path: String, bitmap: ImageBitmap) {
        items[path] = bitmap
        while (items.size > max) items.remove(items.keys.first())
    }
}

private val wordPictures = BitmapCache(32)

/** A picture from the app resources; [bitmap] is null until it is loaded and stays null when it is [missing]. */
internal class Picture(bitmap: ImageBitmap?, missing: Boolean) {
    var bitmap by mutableStateOf(bitmap)
    var missing by mutableStateOf(missing)
}

@Composable
internal fun rememberPicture(path: String?, cache: BitmapCache): Picture {
    val picture = remember(path) { Picture(path?.let { cache[it] }, missing = path == null) }
    LaunchedEffect(path) {
        if (path == null || picture.bitmap != null) return@LaunchedEffect
        runCatching { withContext(Dispatchers.Default) { Res.readBytes(path).decodeToImageBitmap() } }
            .onSuccess {
                cache.put(path, it)
                picture.bitmap = it
            }.onFailure { picture.missing = true }
    }
    return picture
}

/**
 * Square picture of a word from `files/pics/<key>.webp` (#102). A missing picture shows a dashed placeholder,
 * in debug builds with its [key], so the gap is easy to find in `art/pictures.tsv`.
 * No content description: in exercises it would give the answer away, elsewhere the word stands next to it.
 */
@Composable
fun WordPicture(key: String, modifier: Modifier = Modifier, corner: Dp = 18.dp, debug: Boolean = false) {
    val picture = rememberPicture(key.takeIf { it.isNotEmpty() }?.let { "files/pics/$it.webp" }, wordPictures)
    val shape = RoundedCornerShape(corner)
    val line = C.Muted
    Box(modifier.aspectRatio(1f).clip(shape).background(C.Soft), contentAlignment = Alignment.Center) {
        val b = picture.bitmap
        if (b != null) {
            Image(b, contentDescription = null, modifier = Modifier.fillMaxSize())
        } else if (picture.missing) {
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawRoundRect(
                        line,
                        cornerRadius = CornerRadius(corner.toPx()),
                        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                    )
                },
                contentAlignment = Alignment.Center,
            ) {
                if (debug) {
                    Text(
                        key,
                        Modifier.padding(4.dp),
                        color = C.Muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
