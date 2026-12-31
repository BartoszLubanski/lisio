@file:MustUseReturnValues

package pl.lisio.app.logic

import pl.lisio.app.data.AppState
import pl.lisio.app.model.Course

/** Skill that needs sound or a voice, so a task can be impossible to do right now (on a bus, in a library). */
enum class QuietSkill(val code: String) { LISTEN("listen"), SPEAK("speak") }

/** Steps that cannot be done without hearing / without speaking. */
fun Ex.needsListening(): Boolean =
    (this is Ex.Type && dictation) || (this is Ex.Build && listen) || this is Ex.PairEx || (this is Ex.Sq && byEar)
fun Ex.needsSpeaking(): Boolean = this is Ex.Speak
val Ex.quietSkill: QuietSkill? get() = when {
    needsListening() -> QuietSkill.LISTEN;
    needsSpeaking() -> QuietSkill.SPEAK;
    else -> null
}

/** What a postponed step is stored under: the item, or the story question (which has no item memory). */
val Ex.quietKey: String? get() = if (this is Ex.Sq) id.ifEmpty { null } else key

/**
 * Listening and speaking tasks put off for later (#113). A skipped task costs nothing and the lesson counts as done,
 * but the level is finished only when the list is empty. An entry is "skill|item key", so a task is stored once.
 */
object Postponed {
    private fun entry(skill: QuietSkill, key: String) = "${skill.code}|$key"

    fun add(st: AppState, skill: QuietSkill, key: String): AppState = st.copy(postponed = st.postponed + entry(skill, key))

    /** A correct answer in any lesson or session settles the task. */
    fun settle(st: AppState, ex: Ex): AppState {
        val skill = ex.quietSkill ?: return st
        val key = ex.quietKey ?: return st
        return st.copy(postponed = st.postponed - entry(skill, key))
    }

    /** Keys of the postponed items of [course], oldest first; items removed from the content are ignored. */
    fun keys(st: AppState, course: Course, skill: QuietSkill): List<String> =
        st.postponed.filter { it.startsWith(skill.code + "|") }.map { it.substringAfter('|') }.filter { Memory.parse(it, course) != null }

    fun count(st: AppState, course: Course): Int = QuietSkill.entries.sumOf { keys(st, course, it).size }
}
