package pl.lisio.app.logic

import pl.lisio.app.model.Course
import pl.lisio.app.model.Sentence

/** Data for the word detail screen (#88): example sentences and when the word comes back. */
object WordInfo {
    /**
     * Course sentences that contain [word] as a whole word or phrase (case-insensitive), sentences from
     * [unitIndex] first. At most [max] results.
     */
    fun examples(course: Course, unitIndex: Int, word: String, max: Int = 2): List<Sentence> {
        val needle = word.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        val own = course.units.getOrNull(unitIndex)?.words?.firstOrNull { it.text.equals(word, ignoreCase = true) }?.ex
        val order = listOf(unitIndex) + course.units.indices.filter { it != unitIndex }
        return (
            sequenceOf(own).filterNotNull() + order
                .asSequence()
                .mapNotNull { course.units.getOrNull(it) }
                .flatMap { it.sent.asSequence() + it.more.asSequence() }
                .filter { findWord(it.text, needle) != null }
            ).distinctBy { it.text }
            .take(max)
            .toList()
    }

    /** Position of [needle] (lowercase) in [text] as a whole word or phrase, or null. */
    fun findWord(text: String, needle: String): IntRange? {
        val lower = text.lowercase()
        var from = 0
        while (true) {
            val i = lower.indexOf(needle, from)
            if (i < 0) return null
            val end = i + needle.length
            val before = lower.getOrNull(i - 1)
            val after = lower.getOrNull(end)
            if ((before == null || !before.isLetterOrDigit()) && (after == null || !after.isLetterOrDigit())) return i until end
            from = i + 1
        }
    }

    /** Whole days until the next review (0 = due today or overdue). */
    fun daysUntil(due: Long, now: Long): Int = if (due <= now) 0 else ((due - now + DAY_MS - 1) / DAY_MS).toInt()

    private const val DAY_MS = 86_400_000L
}
