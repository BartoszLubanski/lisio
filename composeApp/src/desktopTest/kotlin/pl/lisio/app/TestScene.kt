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
import javax.swing.SwingUtilities
import kotlin.coroutines.CoroutineContext

/**
 * Runs [block] on the event thread of Swing, the main thread of the interface on the desktop, and waits for it.
 * Compose does some work there with a delay, so whatever changes a scene has to run there too (#251).
 */
internal fun <T> onMainThread(block: () -> T): T {
    if (SwingUtilities.isEventDispatchThread()) return block()
    var result: Result<T>? = null
    SwingUtilities.invokeAndWait { result = runCatching(block) }
    return result!!.getOrThrow()
}

/**
 * An off-screen scene that is drawn on the main thread, like in the app. Its effects wait in a queue for the next [render].
 *
 * Do not use [ImageComposeScene] directly: by default it runs effects with `Dispatchers.Unconfined`, and since Compose 1.13
 * that can block the test for ever. An effect that scrolls a list draws new items at once, `stringResource` starts loading
 * their texts and waits for them, but an unconfined task started inside another one runs only after the outer one ends.
 */
class TestScene(width: Int, height: Int, density: Density = Density(1f), content: @Composable () -> kotlin.Unit) : AutoCloseable {
    /** [content] may choose its own language (`WithLanguage`), which changes the whole process: the next test must not get it. */
    private val language = Locale.getDefault()
    private val tasks = ConcurrentLinkedQueue<Runnable>()
    private val nextFrame = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            tasks += block
        }
    }
    private val scene = onMainThread { ImageComposeScene(width, height, density, coroutineContext = nextFrame, content = content) }

    /**
     * The newest frame. Its pixels lie outside the memory of Java, up to 13 MB each, so garbage collection does not see them in time:
     * before they were freed here, one test process grew to almost 6 GB, and GitHub shut the machine down (#138).
     */
    private var frame: Image? = null

    /** The picture is good until the next call. */
    fun render(nanoTime: Long = 0): Image = onMainThread {
        while (true) (tasks.poll() ?: break).run()
        frame?.close()
        scene.render(nanoTime).also { frame = it }
    }

    fun click(at: Offset) = onMainThread {
        scene.sendPointerEvent(PointerEventType.Press, at)
        scene.sendPointerEvent(PointerEventType.Release, at)
    }

    @OptIn(InternalComposeUiApi::class)
    fun press(key: Key) = onMainThread {
        for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) scene.sendKeyEvent(KeyEvent(key, type))
    }

    /** Turns the mouse wheel; a positive [by] goes down the page. */
    fun wheel(at: Offset, by: Float) = onMainThread { scene.sendPointerEvent(PointerEventType.Scroll, at, scrollDelta = Offset(0f, by)) }

    /** What a screen reader gets, in reading order; texts inside one button are merged like on a phone. */
    fun spoken(): List<SemanticsNode> = onMainThread {
        fun all(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::all)
        scene.semanticsOwners.flatMap { all(it.rootSemanticsNode) }
    }

    override fun close() {
        onMainThread {
            frame?.close()
            scene.close()
        }
        Locale.setDefault(language)
    }
}
