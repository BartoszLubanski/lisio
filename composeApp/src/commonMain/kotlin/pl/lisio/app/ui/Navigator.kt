package pl.lisio.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Where the learner is: the open tab and the screens on top of it. It knows nothing about lessons or progress; whether a screen may be
 * left now is decided by [AppController.back].
 */
class Navigator {
    var tab by mutableStateOf(Tab.Learn)
        private set

    /** The first one is always [Screen.Home]. */
    private var stack by mutableStateOf(listOf<Screen>(Screen.Home))

    val screen: Screen get() = stack.last()

    /** There is nowhere to go back to. */
    val atStart: Boolean get() = stack.size == 1 && tab == Tab.Learn

    /** Shows [next] over the current screen; [back] returns here. */
    fun open(next: Screen) {
        if (next != screen) stack = stack + next
    }

    /** Shows [next] instead of whatever is over the tabs: a new task, or the result of the finished one. Nobody goes back into a task. */
    fun start(next: Screen) {
        stack = listOf(Screen.Home, next)
    }

    /** One screen back; from the other tabs to the path. */
    fun back() {
        if (stack.size > 1) stack = stack.dropLast(1) else tab = Tab.Learn
    }

    /** Closes everything over the tabs and shows [tab]. */
    fun home(tab: Tab = this.tab) {
        stack = listOf(Screen.Home)
        this.tab = tab
    }
}
