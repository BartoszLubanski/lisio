package pl.lisio.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelStore

/**
 * Where the learner is: the open tab and the screens on top of it. It knows nothing about lessons or progress; whether a screen may be
 * left now is decided by [AppController.back].
 */
class Navigator {
    var tab by mutableStateOf(Tab.Learn)
        private set

    /** A screen on the stack with its ViewModels: they live as long as it is there. */
    private class Entry(val screen: Screen) {
        val models = ViewModelStore()
    }

    /** The first one is always [Screen.Home]. */
    private var stack by mutableStateOf(listOf(Entry(Screen.Home)))

    val screen: Screen get() = stack.last().screen

    /** The ViewModels of [screen]. */
    val models: ViewModelStore get() = stack.last().models

    /** There is nowhere to go back to. */
    val atStart: Boolean get() = stack.size == 1 && tab == Tab.Learn

    /** Shows [next] over the current screen; [back] returns here. */
    fun open(next: Screen) {
        if (next != screen) stack = stack + Entry(next)
    }

    /** Shows [next] instead of whatever is over the tabs: a new task, or the result of the finished one. Nobody goes back into a task. */
    fun start(next: Screen) {
        closeAll()
        stack = stack + Entry(next)
    }

    /** One screen back; from the other tabs to the path. */
    fun back() {
        if (stack.size > 1) keep(stack.size - 1) else tab = Tab.Learn
    }

    /** Closes everything over the tabs and shows [tab]. */
    fun home(tab: Tab = this.tab) {
        closeAll()
        this.tab = tab
    }

    private fun closeAll() = keep(1)

    private fun keep(count: Int) {
        val closed = stack.drop(count)
        stack = stack.take(count)
        closed.asReversed().forEach { it.models.clear() }
    }
}
