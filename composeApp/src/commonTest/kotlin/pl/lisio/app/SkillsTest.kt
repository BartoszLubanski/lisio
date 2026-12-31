package pl.lisio.app

import pl.lisio.app.data.AppState
import pl.lisio.app.data.Mem
import pl.lisio.app.data.SkillMem
import pl.lisio.app.logic.*
import kotlin.random.Random
import kotlin.test.*

class SkillsTest {
    private val day = Memory.DAY
    private val course = EngineV2Test.testCourse(2)
    private val word = course.units[0].words[0].id
    private val sent = course.units[0].sent[0].id
    private fun box(st: AppState, key: String, s: Skill) = st.mem[key]?.s?.get(s.code)?.b ?: 0
    private fun mem(b: Int, vararg s: Pair<Skill, Int>) = Mem(b = b, s = s.associate { it.first.code to SkillMem(it.second) })

    @Test fun everySkillHasItsOwnBox() {
        var st = AppState()
        var t = 0L
        repeat(3) {
            st = Memory.answer(st, sent, Grade.GOOD, Effort.RECALL, t, Skill.HEAR).state
            t += 40 * day
        }
        assertEquals(3, box(st, sent, Skill.HEAR))
        assertEquals(0, box(st, sent, Skill.RECOGNISE), "writing down sounds does not prove the meaning")
        st = Memory.answer(st, sent, Grade.GOOD, Effort.RECALL, t, Skill.WRITE).state
        assertEquals(1, box(st, sent, Skill.WRITE))
        assertEquals(1, box(st, sent, Skill.RECOGNISE), "writing proves recognition")
        st = Memory.answer(st, sent, Grade.AGAIN, Effort.RECALL, t, Skill.HEAR).state
        assertEquals(1, box(st, sent, Skill.HEAR))
        assertEquals(1, box(st, sent, Skill.WRITE), "a mistake touches only its skill")
        assertEquals(1, Memory.strength(st, sent, Skill.HEAR, t))
        assertEquals(4, Memory.strength(st, sent, Skill.WRITE, t))
        assertEquals(0, Memory.strength(st, sent, Skill.SAY, t))
    }

    @Test fun cramInOneSessionDoesNotLiftASkill() {
        var st = AppState()
        repeat(5) { st = Memory.answer(st, word, Grade.GOOD, Effort.RECALL, it * 1000L, Skill.WRITE).state }
        assertEquals(1, box(st, word, Skill.WRITE))
    }

    private fun review(st: AppState, key: String, audio: Boolean = true) =
        ExerciseFactory(course, st, audioOn = audio, now = 0, rnd = Random(3)).let { f ->
            assertNotNull(f.adaptive(key)).kind to f.replaced.toList()
        }

    @Test fun reviewTrainsTheWeakestSkill() {
        var st = AppState()
        st = st.copy(mem = st.mem + (word to mem(3, Skill.RECOGNISE to 3, Skill.WRITE to 3)))
        assertEquals(ExerciseKind.DICTATION, review(st, word).first)
        st = st.copy(mem = st.mem + (word to mem(3, Skill.RECOGNISE to 3, Skill.HEAR to 3, Skill.WRITE to 1)))
        assertEquals(ExerciseKind.TYPE, review(st, word).first)
        st = st.copy(mem = st.mem + (sent to mem(3, Skill.RECOGNISE to 3, Skill.HEAR to 3, Skill.WRITE to 3)))
        assertEquals(ExerciseKind.SHADOW, review(st, sent).first)
        st = st.copy(mem = st.mem + (sent to mem(3, Skill.RECOGNISE to 3, Skill.HEAR to 3, Skill.WRITE to 3, Skill.SAY to 1)))
        assertEquals(ExerciseKind.SPEAK, review(st, sent).first)
        st = st.copy(mem = st.mem + (sent to mem(3, Skill.HEAR to 3, Skill.WRITE to 3, Skill.SAY to 3)))
        assertTrue(review(st, sent).first in setOf(ExerciseKind.FILL, ExerciseKind.CHOOSE_SENTENCE))
    }

    @Test fun weakItemIsRecognisedFirst() {
        var st = AppState()
        st = st.copy(mem = st.mem + (word to mem(1, Skill.RECOGNISE to 1)))
        repeat(10) { assertTrue(review(st, word).first in setOf(ExerciseKind.PICK, ExerciseKind.CHOOSE)) }
        // known well by eye, failed by ear: the ear is trained, not the eye again
        st = st.copy(mem = st.mem + (word to mem(1, Skill.RECOGNISE to 3, Skill.WRITE to 3, Skill.HEAR to 1)))
        assertEquals(ExerciseKind.DICTATION, review(st, word).first)
    }

    @Test fun skillWithoutSoundIsPostponedAndTheNextOneTrained() {
        var st = AppState()
        st = st.copy(mem = st.mem + (word to mem(3, Skill.RECOGNISE to 3, Skill.WRITE to 2)))
        assertEquals(ExerciseKind.TYPE to listOf(QuietSkill.LISTEN to word), review(st, word, audio = false))
        st = st.copy(speak = false)
        st = st.copy(mem = st.mem + (sent to mem(3, Skill.RECOGNISE to 3, Skill.HEAR to 3, Skill.WRITE to 2)))
        assertEquals(ExerciseKind.WRITE to listOf(QuietSkill.SPEAK to sent), review(st, sent))
    }

    @Test fun sentenceIsRepeatedAfterTheSpeakerFirst() {
        fun speak(st: AppState, audio: Boolean) = ExerciseFactory(course, st, audioOn = audio, now = 0, rnd = Random(1)).sentence(
            ExerciseKind.SPEAK,
            0,
            course.units[0].sent[0],
        ) as Ex.Speak
        var st = AppState()
        val first = speak(st, true)
        assertTrue(first.shadow && first.needsSpeaking() && first.effort == Effort.RECOGNITION)
        assertFalse(speak(st, false).shadow, "nothing to repeat without sound")
        st = Memory.answer(st, sent, Grade.GOOD, first.effort, 0, first.kind.skill).state
        assertFalse(speak(st, true).shadow)
        st = st.copy(speak = false)
        val f = ExerciseFactory(course, st, audioOn = true, now = 0, rnd = Random(1))
        assertTrue(f.sentence(ExerciseKind.SPEAK, 0, course.units[0].sent[0]) is Ex.Build)
        assertEquals(listOf(QuietSkill.SPEAK to sent), f.replaced)
    }

    @Test fun wordsNotCaughtByRecognitionAreMarked() {
        fun missed(target: String, heard: String, lang: LanguageProfile = EnglishProfile) = recognisedWords(target, heard, lang)
            .filter { !it.second }
            .map { it.first }
        assertEquals(emptyList(), missed("I'm from Poland.", "I am from poland"))
        assertEquals(listOf("Poland."), missed("I'm from Poland.", "I'm from Holland tomorrow"))
        assertEquals(listOf("two"), missed("I have two brothers.", "I have too brothers"))
        assertEquals(listOf("no."), missed("No, no.", "no"), "every repetition counts")
        assertEquals(emptyList(), missed("I am ten.", "I'm 10"))
        assertTrue(speechScore("I'm ten.", "I am 10") >= 0.99)
        assertTrue(speechScore("He doesn't know.", "he does not know") >= 0.99)
        assertEquals(emptyList(), missed("¿Dónde está la cocina?", "dónde está la cocina", SpanishProfile))
        assertEquals("I have two brothers.", recognisedWords("I have two brothers.", "").joinToString(" ") { it.first })
    }

    @Test fun placementProvesOnlyRecognition() {
        var st = AppState()
        st = PlacementTest.seedKnown(st, course, 1, now = 0)
        assertEquals(2, box(st, word, Skill.RECOGNISE))
        assertNotEquals(Skill.RECOGNISE, Memory.skillsByNeed(st, word).first())
    }
}
