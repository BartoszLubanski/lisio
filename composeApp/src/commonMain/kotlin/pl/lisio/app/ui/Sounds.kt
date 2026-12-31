package pl.lisio.app.ui

import pl.lisio.app.data.Store
import pl.lisio.app.platform.PlatformServices

/** What the app says and plays by itself: only what the learner has switched on. */
class Sounds(private val platform: PlatformServices, private val store: Store) {
    val audioOn: Boolean get() = platform.tts.available && store.state.audio

    /** Words are read out without being asked for. Never while a screen reader talks: it reads the same text itself. */
    val speaksAlone: Boolean get() = audioOn && !platform.screenReader

    fun say(text: String) {
        if (speaksAlone) platform.tts.speak(text)
    }

    /** The short sound after an answer. */
    fun answer(ok: Boolean) {
        if (store.state.sound) platform.beep(ok)
    }
}
