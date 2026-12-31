package pl.lisio.app.logic

/** What the learner can do with an item (#118, ADR-0013). [code] is saved in the item's memory, so it must not change. */
enum class Skill(val code: String) {
    WRITE("w"),
    HEAR("h"),
    SAY("s"),
    RECOGNISE("r"),
    ;

    companion object {
        /** Skills the app can train for an item kind, see [Memory.kindOf]. */
        fun of(kind: Char): List<Skill> = when (kind) {
            'w' -> listOf(WRITE, HEAR, RECOGNISE)
            's' -> entries
            else -> listOf(WRITE, RECOGNISE)
        }
    }
}
