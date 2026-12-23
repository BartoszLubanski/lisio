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
import pl.lisio.app.resources.Res

/** Decoded pictures shown recently; a lesson and a word list reuse the same few. */
private object PictureCache {
    private const val MAX = 32
    private val items = LinkedHashMap<String, ImageBitmap>()
    operator fun get(key: String): ImageBitmap? = items.remove(key)?.also { items[key] = it }
    fun put(key: String, bitmap: ImageBitmap) {
        items[key] = bitmap
        while (items.size > MAX) items.remove(items.keys.first())
    }
}

/**
 * Square picture of a word from `files/pics/<key>.webp` (#102). A missing picture shows a dashed placeholder,
 * in debug builds with its [key], so the gap is easy to find in `art/pictures.tsv`.
 * No content description: in exercises it would give the answer away, elsewhere the word stands next to it.
 */
@Composable
fun WordPicture(key: String, modifier: Modifier = Modifier, corner: Dp = 18.dp, debug: Boolean = false) {
    var bitmap by remember(key) { mutableStateOf(PictureCache[key]) }
    var missing by remember(key) { mutableStateOf(key.isEmpty()) }
    LaunchedEffect(key) {
        if (bitmap != null || missing) return@LaunchedEffect
        runCatching { Res.readBytes("files/pics/$key.webp").decodeToImageBitmap() }
            .onSuccess { PictureCache.put(key, it); bitmap = it }
            .onFailure { missing = true }
    }
    val shape = RoundedCornerShape(corner)
    val line = C.Muted
    Box(modifier.aspectRatio(1f).clip(shape).background(C.Soft), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) Image(b, contentDescription = null, modifier = Modifier.fillMaxSize())
        else if (missing) Box(
            Modifier.fillMaxSize().drawBehind {
                drawRoundRect(line, cornerRadius = CornerRadius(corner.toPx()), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))))
            },
            contentAlignment = Alignment.Center,
        ) { if (debug) Text(key, Modifier.padding(4.dp), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp, textAlign = TextAlign.Center) }
    }
}
