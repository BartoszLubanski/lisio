package pl.lisio.app

import pl.lisio.app.logic.SentenceChecker
import pl.lisio.app.logic.SentenceResult
import pl.lisio.app.logic.SentenceResult.*
import pl.lisio.app.logic.expandChoices
import pl.lisio.app.model.Sentence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SentenceCheckerTest {
    private val base = EngineV2Test.testCourse(1)
    private val extra = listOf("She works in a bank.", "I work here.", "I went home, then I want tea.", "Where were you?")
    private val english = SentenceChecker(
        base.copy(units = base.units.map { u -> u.copy(sent = u.sent + extra.map { Sentence(it, "x") }) }),
    )
    private val spanish = SentenceChecker(base.copy(language = "es"))
    private fun en(model: String, answer: String, vararg alts: String) = english.check(answer, Sentence(model, "x", alts = alts.toList()))
    private fun es(model: String, answer: String, vararg alts: String) = spanish.check(answer, Sentence(model, "x", alts = alts.toList()))
    private fun right(r: SentenceResult) = assertEquals(Correct(true), r)

    @Test fun shortAndFullFormsAreEqual() {
        right(en("I'm at home because I'm ill.", "i am at home because i am ill"))
        right(en("I don't like fish.", "I do not like fish."))
        right(en("I can't dance.", "I cannot dance"))
        right(en("What's the weather like?", "What is the weather like"))
        right(en("I'd like the soup, please.", "I would like the soup, please"))
        right(en("I'll have the chicken with rice.", "I will have the chicken with rice."))
        right(en("Let's not go out today.", "let us not go out today"))
        right(en("She isn't working today.", "She’s not working today"))
    }

    @Test fun haveGotEqualsHave() {
        right(en("I have got two uncles.", "I have two uncles"))
        right(en("She has got long hair.", "She's got long hair"))
        right(en("He doesn't have a car.", "He hasn't got a car"))
        right(en("Do you have this in red?", "Have you got this in red?"))
        right(en("It is late, so I must go.", "It's late, so I have to go"))
    }

    /** "Have to" equals "must" only in its right form: the wrong ones were once taken for "must" too (#337). */
    @Test fun haveToEqualsMustOnlyWhenItIsRight() {
        right(en("She has to work.", "She must work"))
        right(en("My brother must wait.", "My brother has to wait"))
        right(en("You don't have to pay.", "You do not have to pay"))
        right(en("Did she have to wait?", "did she have to wait"))
        listOf(
            "She has to work." to "She have to work",
            "We have to go." to "We has to go",
            "What did he have to do?" to "What did he has to do",
            "What did he have to do?" to "What did he must do",
            "Did you have to wait?" to "Did you must wait",
            "Does your sister have to work?" to "Does your sister has to work",
            "You will have to wait." to "You will must wait",
        ).forEach { (model, answer) -> assertTrue(en(model, answer) !is Correct, answer) }
        assertEquals(Close(Problem.MISSING), en("Do you have to go?", "Do you have go"))
    }

    @Test fun timePlacePleaseAndNumbers() {
        right(en("I was at home yesterday.", "Yesterday I was at home."))
        right(en("There is a table in the kitchen.", "In the kitchen there is a table"))
        right(en("Open the window, please.", "Please open the window"))
        right(en("I am twelve years old.", "I'm 12"))
        right(en("It is three o'clock.", "It's three"))
        right(en("My favourite colour is grey.", "My favorite color is gray"))
        // a question is not a statement in another order
        assertEquals(Close(Problem.ORDER), en("Today is Monday.", "Is Monday today"))
    }

    @Test fun listedTranslations() {
        assertEquals(Correct(false), en("I eat an apple.", "I'm eating an apple", "I am eating an apple."))
        assertEquals(Correct(false), en("How much is it?", "How much does that cost", "How much (is|does) (it|this|that) (cost|)?"))
        assertEquals(listOf("a c", "a d", "b c", "b d"), expandChoices("(a|b) (c|d)"))
        assertEquals(listOf("a b", "b"), expandChoices("(a |)b"))
    }

    @Test fun realMistakesAreNotAccepted() {
        assertEquals(Close(Problem.WORD, "work"), en("She works in a bank.", "She work in a bank"))
        assertEquals(Close(Problem.WORD, "want"), en("I went home.", "I want home"))
        assertEquals(Close(Problem.WORD, "where"), en("We were at home.", "We where at home"))
        assertEquals(Close(Problem.MISSING), en("She is a doctor.", "She is doctor"))
        assertEquals(Close(Problem.EXTRA), en("I love music.", "I love the music"))
        assertEquals(Close(Problem.ORDER), en("Where do you live?", "Where you do live"))
        assertEquals(Wrong, en("I am twelve years old.", "I have twelve years"))
        assertTrue(en("I am twelve years old.", "I am twelve year old") !is Correct)
        assertTrue(en("Close the door, please.", "Close the please door") !is Correct)
        assertTrue(en("It is three o'clock.", "It is o'clock three") !is Correct)
        assertEquals(Wrong, en("You must not eat in bed.", "You don't have to eat in bed"))
        assertEquals(Wrong, en("Hello there my friend.", " ?! "))
    }

    @Test fun typosAndArticles() {
        assertEquals(Almost(Detail.TYPO), en("The film was very interesting.", "The film was very intresting"))
        assertEquals(Almost(Detail.TYPO), en("My friend is Italian.", "My freind is Italian"))
        assertEquals(Almost(Detail.ARTICLE), en("I have a dog.", "I have the dog"))
    }

    @Test fun spanishRules() {
        right(es("Tengo dos gatos.", "Yo tengo dos gatos"))
        right(es("Hoy hace sol.", "Hace sol hoy"))
        right(es("Abre el libro, por favor.", "Por favor, abre el libro"))
        assertEquals(Almost(Detail.ACCENT), es("Él está en el salón.", "Esta en el salon"))
        assertEquals(Almost(Detail.ARTICLE), es("Hay una mesa.", "Hay la mesa"))
        assertEquals(Close(Problem.WORD, "El"), es("La mesa es grande.", "El mesa es grande"))
        assertEquals(Close(Problem.WORD, "tiene"), es("Tengo un perro.", "tiene un perro"))
        assertTrue(es("Mi madre es médica.", "Mi madre es médico") is Close)
        assertTrue(es("Una ensalada para mí.", "Una ensalada para") !is Correct)
    }
}
