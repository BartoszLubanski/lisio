package pl.lisio.app.data

/**
 * Dates of the values that can be changed back and forth, so merging knows the newer one (#210).
 * They are set in one place, when the state is saved: the screens change the state as before and cannot forget a date.
 */
object Changes {
    /** Settings about learning. The others (sound, microphone, reminder, theme, interface language) belong to the device and are not merged. */
    const val SETTINGS = "settings"
    fun level(course: String) = "level/$course"
    fun text(unitId: String) = "text/$unitId"
    fun isText(key: String) = key.startsWith(text(""))
    fun postponed(entry: String) = "postponed/$entry"

    /** Every dated value as text; a value that is not there has no entry. */
    fun facts(st: AppState): Map<String, String> = buildMap {
        put(SETTINGS, listOf(st.goal, st.newPerDay, st.hearts, st.unlockAll).joinToString())
        // a course gets the first level just by being opened, and that is not a choice of the learner
        st.courses.forEach { (id, c) -> if (c.level != CourseProgress().level) put(level(id), c.level) }
        st.writes.forEach { (id, text) -> put(text(id), text) }
        st.postponed.forEach { put(postponed(it), "") }
    }

    /** Dates everything that differs from [before] with [now] and returns the facts to compare with next time. */
    fun stamp(st: AppState, before: Map<String, String>, now: Long): Map<String, String> {
        val after = facts(st)
        (before.keys + after.keys).forEach { if (before[it] != after[it]) st.changed[it] = now }
        return after
    }
}
