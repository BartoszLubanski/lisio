package pl.lisio.app.logic

/** A place in the plan of a lesson (see [ExerciseFactory]): a kind of task or something from the units before. */
internal sealed interface PlanStep

internal enum class Earlier : PlanStep { WORD, RULE }

/**
 * Kinds of tasks (#247).
 * [code] is saved in the answer log, so it must not change. [skill] is what a right answer trains.
 */
enum class ExerciseKind(val code: String, val skill: Skill = Skill.RECOGNISE) : PlanStep {
    /** A word: its picture or its meaning is chosen, or it is written (from the meaning or by ear). */
    PICK("pick"),
    CHOOSE("mc"),
    TYPE("type", Skill.WRITE),
    DICTATION("dict", Skill.HEAR),

    /** A sentence: its translation is chosen, a missing word is filled in, it is put together (also by ear) or written. */
    CHOOSE_SENTENCE("mcs"),
    FILL("fill"),
    BUILD("build", Skill.WRITE),
    LISTEN("listen", Skill.HEAR),
    WRITE("write", Skill.WRITE),

    /** A sentence said from the translation, or repeated after the speaker. */
    SPEAK("speak", Skill.SAY),
    SHADOW("shadow", Skill.SAY),

    /** A grammar question: the answer is chosen or written. */
    RULE("gq"),
    WRITE_RULE("gw", Skill.WRITE),
    COMMON_MISTAKE("mist"),
    MATCH("match"),
    FLASHCARD("flash"),
    STORY("sq"),
    READING("read"),
    PAIR("pair"),
    SPEED("speed"),
    EXAM("exam"),

    /** Something to read, without an answer. */
    CARD("card"),
    ;

    companion object {
        /** Null for a code of a newer version of the app. */
        fun of(code: String): ExerciseKind? = entries.firstOrNull { it.code == code }
    }
}
