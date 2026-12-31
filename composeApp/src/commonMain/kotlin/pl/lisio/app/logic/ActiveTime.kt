package pl.lisio.app.logic

/**
 * Learning time without breaks (#165): it stands still while the app is in the background, and one step counts for
 * at most [STEP_MAX], because the phone may lie on the table with the lesson open. All times in ms.
 */
class ActiveTime(now: Long) {
    private var from: Long? = now
    private var sum = 0L

    /** The learner went on to the next step. */
    fun step(now: Long) {
        pause(now)
        from = now
    }

    fun pause(now: Long) {
        from?.let { sum += (now - it).coerceIn(0, STEP_MAX) } // the clock can also go back
        from = null
    }

    fun resume(now: Long) {
        if (from == null) from = now
    }

    /** Whole seconds up to [now]. */
    fun seconds(now: Long): Int {
        step(now)
        return (sum / 1000).toInt()
    }

    companion object {
        const val STEP_MAX = 2 * 60 * 1000L
    }
}
