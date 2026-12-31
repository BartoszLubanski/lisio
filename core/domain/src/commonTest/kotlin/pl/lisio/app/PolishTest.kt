package pl.lisio.app

import pl.lisio.app.logic.*
import pl.lisio.app.logic.MistakeType.*
import pl.lisio.app.logic.SentenceResult.*
import pl.lisio.app.model.ContentValidator
import pl.lisio.app.model.Sentence
import pl.lisio.app.model.TypedGrammar
import pl.lisio.app.model.Word
import kotlin.test.*

/**
 * Polish as the language being learned (#231). Every accepted or rejected sentence here is ordinary Polish that a
 * native speaker can judge at once.
 */
class PolishTest {
    private val taught = listOf(
        "Piję kawę.", "On pije herbatę.", "To jest kawa.", "To jest mama.", "Mam książkę.", "To jest książka.", "Student czyta.",
        "Studentka czyta.", "Mój brat czyta.",
        "Nauczyciel mieszka tu.", "Jestem zmęczony.",
    )
    private val base = EngineV2Test.testCourse(1).let { c ->
        c.copy(
            language = "pl",
            from = "en",
            units = c.units.map { u ->
                u.copy(
                    sent = u.sent + taught.map { Sentence(it, "x") },
                    words = u.words + Word("kawa", "coffee", forms = listOf("kawę", "kawy", "kawą", "kawie")),
                )
            },
        )
    }
    private val checker = SentenceChecker(base)
    private fun check(model: String, answer: String, vararg alts: String) = checker.check(
        answer,
        Sentence(model, "x", alts = alts.toList()),
    )
    private fun right(model: String, vararg answers: String) = answers.forEach { assertIs<Correct>(check(model, it), "$model ← $it") }
    private fun wrong(model: String, vararg answers: String) = answers.forEach { a ->
        check(model, a).let {
            assertTrue(it !is Correct && it !is Almost, "$model ← $a: $it")
        }
    }

    @Test fun aManAndAWomanAreBothRight() {
        right("Byłem w domu.", "Byłam w domu.", "Byłem w domu")
        right("Byłem zmęczony.", "Byłam zmęczona")
        right("Jestem bardzo głodny i zmęczony.", "Jestem bardzo głodna i zmęczona")
        right("Poszedłem do sklepu.", "Poszłam do sklepu")
        right("Wszedłem do domu.", "Weszłam do domu")
        right("Przeszłam przez park.", "Przeszedłem przez park")
        right("Wzięłam książkę.", "Wziąłem książkę")
        right("Chciałbym kawę.", "Chciałabym kawę")
        right("Mógłbym tu mieszkać.", "Mogłabym tu mieszkać")
        right("Nie mogłam spać.", "Nie mogłem spać")
        right("Będę pracował jutro.", "Będę pracowała jutro")
        right("Powinienem spać.", "Powinnam spać")
        right("Gdzie byłeś?", "Gdzie byłaś")
        right("Czy jesteś głodna?", "Czy jesteś głodny?")
        right("Jestem wysoka.", "Jestem wysoki")
    }

    @Test fun theGenderOfOneSentenceIsOne() {
        wrong("Byłem zmęczony.", "Byłem zmęczona", "Byłam zmęczony")
        wrong("Jestem głodny i zmęczony.", "Jestem głodna i zmęczony")
        // the speaker and the listener are two people
        right("Byłem zmęczony, a ty byłaś wesoła.", "Byłam zmęczona, a ty byłeś wesoły", "Byłam zmęczona, a ty byłaś wesoła")
        // somebody else keeps the gender
        wrong("Ona jest zmęczona.", "Ona jest zmęczony", "On jest zmęczony", "Jest zmęczony")
        wrong("Mój brat jest chory.", "Mój brat jest chora")
    }

    @Test fun namesAndNounsHaveNoOtherGender() {
        fun same(s: String) = assertEquals(listOf(s), PolishSentenceRules.versions(s))
        same("Jestem Anna.")
        same("Jestem Kasia i mieszkam w Krakowie.")
        same("Idę z Pawłem do kina.")
        same("Kot jest pod stołem.")
        same("Jestem z Polski.")
        same("Jestem tu pierwszy raz.")
        assertEquals(
            listOf("Byłem trzy dni w Krakowie.", "Byłam trzy dni w Krakowie."),
            PolishSentenceRules.versions("Byłem trzy dni w Krakowie."),
        )
        assertEquals(listOf("Jestem głodna, a ty?", "Jestem głodny, a ty?"), PolishSentenceRules.versions("Jestem głodna, a ty?"))
    }

    @Test fun thePersonIsInTheVerb() {
        right("Lubię kawę.", "Ja lubię kawę")
        right("Ja nie mam czasu.", "Nie mam czasu")
        right("Czytasz książkę?", "Ty czytasz książkę?")
        right("Ona jest lekarką.", "Jest lekarką")
        wrong("Ona pije kawę.", "On pije kawę", "Ja pije kawę")
        wrong("Ty i ja.", "I ja")
        wrong("Mam kota, a ty?", "Mam kota, a?")
    }

    @Test fun timeHasThreePlaces() {
        right("Lubię kawę rano.", "Rano lubię kawę")
        right("Idę dziś do pracy.", "Dziś idę do pracy", "Idę do pracy dzisiaj", "Ja dziś idę do pracy")
        right("W sobotę pracuję.", "Pracuję w sobotę")
        right("Wstaję o siódmej rano.", "O siódmej rano wstaję")
        right("Co robisz jutro?", "Co jutro robisz?")
        right("Jest dziś zimno.", "Dziś jest zimno")
        right("Proszę kawę.", "Kawę, proszę")
        right("Dziękuję bardzo.", "Bardzo dziękuję")
        wrong("Dziś jest poniedziałek.", "Jest poniedziałek dziś")
        wrong("Idę dziś do pracy.", "Idę do dziś pracy")
        wrong("Moja mama pracuje dziś.", "Moja dziś mama pracuje")
        wrong("Co robisz jutro?", "Jutro co robisz?")
        wrong("Dziś pracuję, ale jutro mam wolne.", "Pracuję, ale jutro mam wolne dziś")
    }

    @Test fun contentCanAllowEveryOrder() {
        assertEquals(6, expandChoices("Lubię / kawę / rano").toSet().size)
        assertEquals(
            listOf("Mama jest w domu", "w domu Mama jest", "Tata jest w domu", "w domu Tata jest"),
            expandChoices("(Mama|Tata) jest / w domu"),
        )
        assertEquals(Correct(false), check("Mama jest w domu.", "W domu jest mama", "Mama / jest / w domu"))
        assertEquals(Close(Problem.ORDER), check("Mama jest w domu.", "W domu jest mama"))
        assertEquals(Close(Problem.ORDER), check("Mama jest w domu.", "Mama w jest domu", "Mama / jest / w domu"))
        val alts = listOf("a / b / c / d / e", "a/b")
        val problems = ContentValidator.validate(
            base.copy(units = base.units.map { it.copy(sent = listOf(Sentence("Mama jest w domu.", "x", alts = alts))) }),
        )
        assertEquals(alts.size, problems.count { "in any order" in it })
    }

    @Test fun lettersWithoutTails() {
        // a keyboard without Polish letters
        assertEquals(Almost(Detail.ACCENT), check("Piję kawę.", "pije kawe"))
        assertEquals(Almost(Detail.ACCENT), check("Dziękuję, bardzo dobrze.", "Dziekuje, bardzo dobrze"))
        assertEquals(Almost(Detail.ACCENT), check("W sobotę pracuję.", "Pracuje w sobote"))
        assertEquals(Almost(Detail.ACCENT), check("Piję kawę.", "Ja pije kawe"))
        wrong("Ona pije kawę.", "Ja pije kawe", "On pije kawe", "Piję kawę")
        // the learner has the letters and still wrote another form of the word
        assertEquals(Close(Problem.WORD, "Pije"), check("Piję kawę.", "Pije kawę"))
        // not a word of the course, so only a slip
        assertEquals(Almost(Detail.ACCENT), check("Lubię żółty ser.", "Lubię zółty ser"))
        assertEquals(Almost(Detail.TYPO), check("Mieszkam w Krakowie.", "Miezkam w Krakowie"))
        assertEquals(Close(Problem.WORD, "kawa"), check("Lubię kawę.", "Lubię kawa"))
        assertEquals(Close(Problem.WORD, "czytasz"), check("Czytam książkę.", "czytasz książkę"))
    }

    @Test fun typedGrammarKnowsTheSameRules() {
        val g = TypedGrammar("fix", "Wczoraj byłem zmęczona.", "Wczoraj byłem zmęczony.", translation = "Yesterday I was tired.")
        assertIs<Correct>(checker.check("Wczoraj byłam zmęczona", g))
        assertEquals(Wrong, checker.check(g.q, g))
        val gap = TypedGrammar("gap", "Lubię ___. (kawa)", "kawę")
        assertEquals(Correct(true), checker.check("kawę", gap))
        assertEquals(Correct(true), checker.check("Lubię kawę", gap))
        assertEquals(Wrong, checker.check("kawa", gap))
    }

    private fun diagnose(good: String, answer: String) = checker.diagnose(answer, Sentence(good, "x"))

    @Test fun mistakesOfEnglishSpeakersAreNamed() {
        assertEquals(ACCUSATIVE, diagnose("Lubię kawę.", "Lubię kawa"))
        assertEquals(GENITIVE, diagnose("Nie lubię kawy.", "Nie lubię kawę"))
        assertEquals(GENITIVE, diagnose("Nie mam książki.", "Nie mam książka"))
        assertEquals(INSTRUMENTAL, diagnose("Jestem studentem.", "Jestem student"))
        assertEquals(INSTRUMENTAL, diagnose("Ona jest studentką.", "Ona jest studentka"))
        assertEquals(INSTRUMENTAL, diagnose("On jest nauczycielem.", "On jest nauczyciel"))
        assertEquals(PERSON, diagnose("Czytam książkę.", "Czytasz książkę"))
        assertEquals(PERSON, diagnose("Oni są w domu.", "Oni jest w domu"))
        assertEquals(AGREEMENT, diagnose("Moja siostra tu mieszka.", "Mój siostra tu mieszka"))
        assertEquals(AGREEMENT, diagnose("To jest dobra kawa.", "To jest dobry kawa"))
        assertEquals(SIE, diagnose("Jak się nazywasz?", "Jak nazywasz"))
        assertEquals(PREPOSITION, diagnose("Idę do domu.", "Idę na domu"))
    }

    @Test fun nothingIsNamedWithoutCertainty() {
        assertNull(diagnose("Idę na kawę.", "Idę na kawa")) // the preposition decides
        assertNull(diagnose("Nie, lubię książki.", "Nie, lubię książka")) // this "nie" does not change the object
        assertNull(diagnose("On nie jest gotowy.", "On nie jest gotowa"))
        assertNull(diagnose("Mieszkam we Wrocławiu.", "Mieszkam w Wrocławiu"))
        assertNull(diagnose("Mama jest w domu.", "W domu mama jest")) // another order can be right as well
        assertNull(diagnose("To jest student.", "To jest studentka"))
        assertNull(diagnose("Lubię kawę.", "Ja lubię kawę"))
        assertNull(Mistakes.diagnose(listOf("ich", "bin"), listOf(listOf("bin", "ich")), "de", emptySet())) // a course without a register
    }

    @Test fun profile() {
        assertSame(PolishProfile, LanguageProfiles.of("pl"))
        assertEquals("ąćęłńóśźż", PolishProfile.typingExtras)
        assertEquals("zazolc gesla jazn", PolishProfile.foldAccents("zażółć gęślą jaźń"))
        assertEquals("dzień dobry", normAnswer(" Dzień dobry! ", PolishProfile))
        assertEquals(listOf("Cześć", "jestem", "Anna"), tokens("Cześć, jestem Anna!", PolishProfile))
        assertTrue(matchesWithoutAccents("dziekuje", listOf("dziękuję"), PolishProfile))
        assertTrue(isSpeakableQuestion("Lubię ___.", PolishProfile))
        assertTrue(speechScore("Mam trzy koty.", "mam 3 koty", PolishProfile) >= 0.99)
    }
}
