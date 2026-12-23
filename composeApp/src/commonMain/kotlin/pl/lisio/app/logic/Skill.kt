package pl.lisio.app.logic

/** What the learner can do with an item (#118, ADR-0013). [code] is saved in the item's memory, so it must not change. */
enum class Skill(val code: String) {
    WRITE("w"), HEAR("h"), SAY("s"), RECOGNISE("r");

    companion object {
        /** Skill trained by an exercise with this code ([Ex.code]). */
        fun ofExercise(code: String): Skill = when (code) {
            "type", "build", "write", "gw" -> WRITE
            "dict", "listen" -> HEAR
            "speak", "shadow" -> SAY
            else -> RECOGNISE
        }

        /** Skills the app can train for an item kind, see [Memory.kindOf]. */
        fun of(kind: Char): List<Skill> = when (kind) {
            'w' -> listOf(WRITE, HEAR, RECOGNISE)
            's' -> entries
            else -> listOf(WRITE, RECOGNISE)
        }
    }
}
