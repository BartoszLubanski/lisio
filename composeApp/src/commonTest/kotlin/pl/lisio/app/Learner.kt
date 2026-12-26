package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changed

/** Keeps the newest state in a test of rules that also tell what they found out, like the store does in the app. */
class Learner(var st: AppState = AppState()) {
    fun <T> change(rule: (AppState) -> Changed<T>): T {
        val (next, result) = rule(st)
        st = next
        return result
    }
}
