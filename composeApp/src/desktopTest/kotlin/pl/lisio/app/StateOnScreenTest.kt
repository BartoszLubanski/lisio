package pl.lisio.app

import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import pl.lisio.app.data.Store
import kotlin.test.*

/** A screen shows what changed in the progress, although nobody tells it to draw again (#260). */
class StateOnScreenTest : ScreenShots() {
    private fun TestScene.texts(): List<String> {
        render()
        return spoken().mapNotNull { n ->
            n.config
                .getOrNull(SemanticsProperties.Text)
                ?.joinToString(" ") { it.text }
        }
    }

    @Test fun everyChangeIsShown() {
        val store = Store(FakeServices())
        TestScene(300, 100) {
            Text("xp ${store.state.xp}")
            Text("key ${store.apiKey}")
        }.use { scene ->
            assertEquals(listOf("xp 0", "key "), scene.texts())
            store.update { it.copy(xp = 10) }
            assertEquals(listOf("xp 10", "key "), scene.texts())
            store.changeApiKey("sk-1")
            assertEquals(listOf("xp 10", "key sk-1"), scene.texts())
            store.replace(store.state.copy(xp = 25))
            store.changeApiKey("")
            assertEquals(listOf("xp 25", "key "), scene.texts())
        }
    }

    @Test fun aScreenDrawsAgainOnlyWhenWhatItReadsChanged() {
        val store = Store(FakeServices()).also { it.update { st -> st.copy(goal = 30) } }
        var drawn = 0
        TestScene(300, 100) {
            drawn++
            Text("goal ${store.state.goal}")
        }.use { scene ->
            scene.texts()
            val before = drawn
            store.update { it.copy(goal = 30) }
            scene.texts()
            assertEquals(before, drawn, "the same progress needs no new picture")
            store.update { it.copy(goal = 50) }
            assertEquals(listOf("goal 50"), scene.texts())
        }
    }
}
