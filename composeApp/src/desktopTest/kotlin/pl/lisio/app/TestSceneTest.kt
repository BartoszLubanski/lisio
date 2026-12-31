package pl.lisio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onLayoutRectChanged
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class TestSceneTest {
    /** Compose does some work with a delay; on another thread it would meet the drawing half way (#251). */
    @Test fun lateWorkRunsOnTheThreadThatDraws() {
        val drawing = ConcurrentLinkedQueue<Thread>()
        val late = ConcurrentLinkedQueue<Thread>()
        var x by mutableIntStateOf(0)
        TestScene(100, 100) {
            SideEffect { drawing += Thread.currentThread() }
            Box(
                Modifier.offset(x.dp).size(10.dp).onLayoutRectChanged(throttleMillis = 0, debounceMillis = 20) {
                    late +=
                        Thread.currentThread()
                },
            )
        }.use { scene ->
            repeat(5) {
                x++
                scene.render(it * 60_000_000L)
                Thread.sleep(60)
            }
        }
        assertTrue(late.isNotEmpty(), "there was late work")
        assertEquals(drawing.toSet(), late.toSet())
    }

    @Test fun aFaultOfAScreenReachesTheTest() {
        assertFailsWith<IllegalStateException> { TestScene(100, 100) { error("broken screen") }.use { it.render() } }
    }
}
