package pl.lisio.app.platform

/**
 * Turns the back button of a browser into "back" of the app.
 *
 * A page learns about "back" only after the browser has left the current entry of its history. So while something can be
 * closed in the app, extra entries of the same page lie on top, and leaving one means "back". Browsers skip entries that a page
 * adds without a touch or a key press, so that no page can hold anyone (Chrome on phones then leaves at the second "back").
 * That is why a few are kept in reserve and each is added at another touch.
 *
 * [push] adds an entry with its number, [go] moves in the history. The base entry of the page has the number 0.
 */
internal class PageHistory(
    private var depth: Int = 0,
    private val push: (depth: Int) -> kotlin.Unit,
    private val go: (steps: Int) -> kotlin.Unit,
) {
    private val handlers = mutableListOf<() -> kotlin.Unit>()

    /** The newest handler gets "back". It is registered right after the touch that opened its screen. */
    fun register(handler: () -> kotlin.Unit) {
        handlers += handler
        if (depth == 0) add()
    }

    fun unregister(handler: () -> kotlin.Unit) {
        handlers -= handler
    }

    /** A touch or a key press: the only moment when an added entry counts. */
    fun onTouch() {
        if (handlers.isNotEmpty() && depth < RESERVE) add()
    }

    /** The browser now shows the entry number [to]. */
    fun onMoved(to: Int) {
        val back = to < depth
        depth = to
        if (!back) return
        when {
            dispatch() -> if (depth == 0 && handlers.isNotEmpty()) add()
            // nothing to close in the app: leave the page, first the entries of the reserve
            depth > 0 -> go(-depth)
            else -> go(-1)
        }
    }

    /** "Back" from the browser or from Esc. False when there is nothing to close. */
    fun dispatch(): Boolean = handlers.lastOrNull()?.let {
        it()
        true
    } ?: false

    private fun add() {
        depth++
        push(depth)
    }

    companion object {
        const val RESERVE = 3
    }
}
