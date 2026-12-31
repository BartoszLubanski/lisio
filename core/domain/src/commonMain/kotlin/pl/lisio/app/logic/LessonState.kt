package pl.lisio.app.logic

/**
 * The rules of a lesson (#245): the queue of tasks, hearts, tasks that come back at the end, skipping and the end of the lesson.
 * The state never changes: every rule is a function that returns the next one. Sounds, memory and screens are not its business.
 * See the learning engine chapter of the wiki (lesson flow).
 */
data class LessonState(
    val queue: List<Ex>,
    /** A failed task comes back at the end. Off in the placement test and the mastery check, where every task is asked once. */
    val repeats: Boolean = true,
    val heartsOn: Boolean = repeats,
    /** Number of different tasks to do; a task that comes back does not count again. */
    val total: Int = queue.size,
    /** Place of the current task in [queue]. */
    val index: Int = 0,
    /** Tasks that are over, out of [total]. */
    val done: Int = 0,
    val hearts: Int = HEARTS,
    val mistakes: Int = 0,
    /** Right answers in a row. */
    val combo: Int = 0,
    /** Tasks answered wrong at least once. */
    val failed: Set<Ex> = emptySet(),
    val finished: Boolean = false,
) {
    val current: Ex get() = queue[index]
    val outOfHearts: Boolean get() = heartsOn && hearts <= 0

    /** Tasks still to do. */
    val left: Int get() = total - done

    /** Tasks that were right at once. */
    val firstTry: Int get() = (total - failed.size).coerceAtLeast(0)

    /** Tasks against mistakes, in per cent: a task failed twice counts twice. */
    val accuracy: Int get() = total * 100 / maxOf(1, total + mistakes)

    /** Something to read is over (grammar card, line of a story). */
    fun read() = copy(done = done + 1)

    fun right() = copy(done = done + 1, combo = combo + 1)

    /**
     * A wrong answer. The task comes back at the end, unless the lesson asks once or [soft] is set (stories, own judgement of speaking).
     * Only a task that comes back costs a heart, and a [guess] never does: the first meeting with a word teaches it.
     */
    fun wrong(soft: Boolean = false, guess: Boolean = false): LessonState {
        val s = copy(mistakes = mistakes + 1, combo = 0, failed = failed + current)
        return if (soft || !repeats) {
            s.copy(done = done + 1)
        } else {
            s.copy(queue = queue + current, hearts = if (heartsOn && !guess) hearts - 1 else hearts)
        }
    }

    /** A mistake inside a task that goes on (a wrong pair). */
    fun slip() = copy(mistakes = mistakes + 1)

    /** One more question at the end: the placement test chooses it after the answer. */
    fun ask(ex: Ex) = copy(queue = queue + ex, total = queue.size + 1)

    /**
     * Skips the tasks that match [needs] from the current one on. The total shrinks by the different tasks among them.
     * The current one stays in the queue until [next]. A total of zero means that nothing is left of the lesson.
     */
    fun skip(needs: (Ex) -> Boolean): LessonState {
        val (over, left) = queue.take(index + 1) to queue.drop(index + 1)
        val skipped = (listOf(current) + left).filter(needs).distinct().size
        return copy(queue = over + left.filterNot(needs), total = total - skipped)
    }

    fun withoutHearts() = copy(heartsOn = false)

    /** Moves on. The lesson is over when every task is done or the queue is empty. */
    fun next() = if (done >= total || index + 1 >= queue.size) copy(finished = true) else copy(index = index + 1)

    companion object {
        const val HEARTS = 5
    }
}
