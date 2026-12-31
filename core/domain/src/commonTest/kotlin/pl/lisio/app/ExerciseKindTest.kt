package pl.lisio.app

import pl.lisio.app.logic.ExerciseKind
import pl.lisio.app.logic.Skill
import pl.lisio.app.logic.Stats
import kotlin.test.*

class ExerciseKindTest {
    /** The answer log keeps these codes: a changed one would cut the learner off from the earlier answers. */
    @Test
    fun savedCodesStayTheSame() {
        assertEquals(
            listOf(
                "pick", "mc", "type", "dict", "mcs", "fill", "build", "listen", "write", "speak", "shadow", "gq", "gw", "mist",
                "match", "flash", "sq", "read", "pair", "speed", "exam", "card",
            ),
            ExerciseKind.entries.map { it.code },
        )
        ExerciseKind.entries.forEach { assertEquals(it, ExerciseKind.of(it.code)) }
        assertNull(ExerciseKind.of("a kind of a newer version"))
    }

    @Test
    fun everyKindTrainsTheSkillItNeeds() {
        val by = ExerciseKind.entries.groupBy { it.skill }
        assertEquals(
            setOf(ExerciseKind.TYPE, ExerciseKind.BUILD, ExerciseKind.WRITE, ExerciseKind.WRITE_RULE),
            by.getValue(Skill.WRITE).toSet(),
        )
        assertEquals(setOf(ExerciseKind.DICTATION, ExerciseKind.LISTEN), by.getValue(Skill.HEAR).toSet())
        assertEquals(setOf(ExerciseKind.SPEAK, ExerciseKind.SHADOW), by.getValue(Skill.SAY).toSet())
    }

    @Test
    fun noKindIsCountedTwiceInTheStatistics() {
        val codes = Stats.Category.entries.flatMap { it.codes }
        assertEquals(codes.distinct(), codes)
    }
}
