package pl.lisio.app

import pl.lisio.app.data.Ans
import pl.lisio.app.data.AppState
import pl.lisio.app.logic.*
import pl.lisio.app.logic.MistakeType.*
import pl.lisio.app.model.Sentence
import pl.lisio.app.model.TypedGrammar
import kotlin.random.Random
import kotlin.test.*

class MistakesTest {
    private val base = EngineV2Test.testCourse(2)
    private val english = SentenceChecker(base)
    private val spanish = SentenceChecker(base.copy(language = "es"))
    private fun en(good: String, answer: String, vararg alts: String) = english.diagnose(answer, Sentence(good, "x", alts = alts.toList()))
    private fun es(good: String, answer: String) = spanish.diagnose(answer, Sentence(good, "x"))

    @Test fun englishMistakesAreNamed() {
        assertEquals(ARTICLE_MISSING, en("She is a doctor.", "She is doctor"))
        assertEquals(ARTICLE_EXTRA, en("I like cats.", "I like the cats"))
        assertEquals(THIRD_PERSON, en("She always goes to work.", "She always go to work"))
        assertEquals(THIRD_PERSON, en("She doesn't like tea.", "She don't like tea"))
        assertEquals(BARE_VERB, en("Does he like tea?", "Does he likes tea?"))
        assertEquals(BARE_VERB, en("I must go.", "I must to go"))
        assertEquals(BARE_VERB, en("Did you go there?", "Did you went there?"))
        assertEquals(BARE_VERB, en("Let's go!", "Let's to go"))
        assertEquals(TO_MISSING, en("I want to go home.", "I want go home"))
        assertEquals(DO_MISSING, en("Where do you live?", "Where you live?"))
        assertEquals(DO_MISSING, en("I don't understand.", "I not understand"))
        assertEquals(BE_FORM, en("They were happy.", "They was happy"))
        assertEquals(AGE, en("I am twelve years old.", "I have twelve years"))
        assertEquals(SUBJECT_MISSING, en("It is raining.", "Is raining"))
        assertEquals(PLURAL, en("I have two brothers.", "I have two brother"))
        assertEquals(OBJECT_PRONOUN, en("I like him.", "I like he"))
        assertEquals(PREPOSITION, en("The party is on Monday.", "The party is in Monday"))
        assertEquals(ORDER, en("I always drink tea.", "I drink always tea"))
    }

    @Test fun spanishMistakesAreNamed() {
        assertEquals(ARTICLE_EXTRA, es("Soy profesor.", "Soy un profesor"))
        assertEquals(ARTICLE_MISSING, es("Me gusta la leche.", "Me gusta leche"))
        assertEquals(SER_ESTAR, es("Hoy estoy cansado.", "Hoy soy cansado"))
        assertEquals(HAY_ESTAR, es("¿Dónde está la cocina?", "¿Dónde hay la cocina?"))
        assertEquals(TENER, es("Tengo sed.", "Estoy sed"))
        assertEquals(CONTRACTION, es("Voy al cine.", "Voy a el cine"))
        assertEquals(REFLEXIVE, es("Me levanto a las siete.", "Levanto a las siete"))
        assertEquals(GENDER, es("La casa es blanca.", "La casa es blanco"))
        assertEquals(VERB_NUMBER, es("Me gustan los perros.", "Me gusta los perros"))
    }

    @Test fun nothingIsNamedWithoutCertainty() {
        assertNull(en("I am at home.", "I'm at home")) // correct
        assertNull(en("I am at home.", "The dog sleeps"))
        assertNull(en("I have two cats.", "I have two dogs")) // another word
        assertNull(en("I like cats.", "I like cat")) // plural or article: unclear
        assertNull(en("I have twelve books.", "I am twelve books"))
        assertNull(en("My cat drinks milk.", "My cat eats milk"))
        assertNull(en("She must go.", "He must goes")) // two mistakes
        assertNull(en("I go to school.", "I go school")) // a missing "to" of direction is not the "to" of a verb
        assertNull(es("Trabajo en un banco.", "Trabaja en un banco")) // person, not gender
        assertNull(es("Me gusta nadar.", "Gusta nadar"))
        assertNull(en("Anna is here with her husband.", "Anna is here with she husband")) // an owner, not an object
        assertNull(en("This is my bag.", "This is mine bag", "This bag is mine.")) // not the order of words
        assertNull(es("El agua está fría.", "La agua está fría")) // agua is feminine
        assertNull(en("Go!", ""))
    }

    /** Different correct versions that point at different mistakes leave the type open. */
    @Test fun competingExplanationsAreDropped() = assertNull(en("I like the cat.", "I like cat", "I like cats."))

    @Test fun repeatedMistakeIsPractised() {
        val fix = TypedGrammar("fix", "She is doctor.", "She is a doctor.", translation = "Ona jest lekarką.")
        val course = base.copy(units = base.units.map { u -> u.copy(gram = u.gram.copy(quiz = u.gram.quiz.map { it.copy(typed = fix) })) })
        var st = AppState()
        val sent = course.units[0].sent[0].id
        repeat(Mistakes.REPEATS - 1) { st = st.copy(log = st.log + Ans(sent, "write", 0, false, 1, 0, ARTICLE_MISSING.code)) }
        assertNull(Mistakes.frequent(st))
        st = st.copy(log = st.log + Ans(sent, "write", 1, false, 1, 0, ARTICLE_MISSING.code))
        assertEquals(ARTICLE_MISSING, Mistakes.frequent(st))
        val steps = ExerciseFactory(course, st, audioOn = true, now = 0, rnd = Random(1)).session(SessionKind.FREQUENT_MISTAKE)
        assertTrue(steps[0].let { it is Ex.Write && it.key == sent } && steps.any { it is Ex.Gw } && steps.size <= 8)
        assertTrue(steps.all { it.effort == Effort.RECALL })
        repeat(Mistakes.WINDOW) { st = st.copy(log = st.log + Ans(sent, "write", 2, false, 1, 0)) }
        assertNull(Mistakes.frequent(st), "old mistakes are forgotten")
    }

    @Test fun oldLogEntriesHaveNoType() = assertNull(
        kotlinx.serialization.json.Json
            .decodeFromString(Ans.serializer(), """{"k":"en.w.cat","x":"mc","g":2,"r":false,"b":0,"t":1}""")
            .m,
    )
}
