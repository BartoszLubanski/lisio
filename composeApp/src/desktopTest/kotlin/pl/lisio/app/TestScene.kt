package pl.lisio.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.jetbrains.skia.Image
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext

/**
 * An off-screen scene whose effects wait in a queue for the test thread, like they wait for the main thread in the app.
 *
 * Do not use [ImageComposeScene] directly: by default it runs effects with `Dispatchers.Unconfined`, and since Compose 1.13
 * that can block the test for ever. An effect that scrolls a list draws new items at once, `stringResource` starts loading
 * their texts and waits for them, but an unconfined task started inside another one runs only after the outer one ends.
 */
class TestScene(width: Int, height: Int, density: Density = Density(1f), content: @Composable () -> kotlin.Unit) : AutoCloseable {
    /** [content] may choose its own language (`WithLanguage`), which changes the whole process: the next test must not get it. */
    private val language = Locale.getDefault()
    private val tasks = ConcurrentLinkedQueue<Runnable>()
    private val testThread = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) { tasks += block }
    }
    private val scene = ImageComposeScene(width, height, density, coroutineContext = testThread, content = content)

    fun render(nanoTime: Long = 0): Image {
        while (true) (tasks.poll() ?: break).run()
        return scene.render(nanoTime)
    }

    fun click(at: Offset) {
        scene.sendPointerEvent(PointerEventType.Press, at)
        scene.sendPointerEvent(PointerEventType.Release, at)
    }

    @OptIn(InternalComposeUiApi::class)
    fun press(key: Key) {
        for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) scene.sendKeyEvent(KeyEvent(key, type))
    }

    /** Turns the mouse wheel; a positive [by] goes down the page. */
    fun wheel(at: Offset, by: Float) = scene.sendPointerEvent(PointerEventType.Scroll, at, scrollDelta = Offset(0f, by))

    /** What a screen reader gets, in reading order; texts inside one button are merged like on a phone. */
    fun spoken(): List<SemanticsNode> {
        fun all(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::all)
        return scene.semanticsOwners.flatMap { all(it.rootSemanticsNode) }
    }

    override fun close() {
        scene.close()
        Locale.setDefault(language)
    }
}
