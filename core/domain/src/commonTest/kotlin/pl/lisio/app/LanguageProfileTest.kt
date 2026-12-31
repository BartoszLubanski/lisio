package pl.lisio.app

import pl.lisio.app.logic.*
import kotlin.test.*

class LanguageProfileTest {
    @Test fun englishRulesAreUnchanged() {
        assertEquals("apple", normAnswer("  An Apple! ", EnglishProfile))
        assertEquals("go", normAnswer("to go", EnglishProfile))
        assertEquals(listOf("Hello", "my", "name", "is", "Anna"), tokens("Hello, my name is Anna.", EnglishProfile))
        assertTrue(EnglishProfile.keepsCapital("I"))
        assertTrue(EnglishProfile.keepsCapital("Monday"))
        assertFalse(EnglishProfile.keepsCapital("Hello"))
    }

    @Test fun spanishNormalizationKeepsAccentsAndDropsArticles() {
        assertEquals("casa", normAnswer("¡La casa!", SpanishProfile))
        assertEquals("niño", normAnswer("El Niño", SpanishProfile))
        assertEquals("café con leche", normAnswer("Un café con leche.", SpanishProfile))
        assertEquals("buenos días", normAnswer("¡Buenos días!", SpanishProfile))
    }

    @Test fun spanishTokensDropInvertedMarks() {
        assertEquals(listOf("Cómo", "te", "llamas"), tokens("¿Cómo te llamas?", SpanishProfile))
        assertEquals(listOf("Hola", "me", "llamo", "Ana"), tokens("¡Hola, me llamo Ana!", SpanishProfile))
        assertFalse(SpanishProfile.keepsCapital("Lunes"))
    }

    @Test fun spanishSpeechScore() {
        assertTrue(speechScore("¿Cómo te llamas?", "cómo te llamas", SpanishProfile) >= 0.99)
        assertTrue(speechScore("Tengo un perro.", "hola", SpanishProfile) < 0.5)
    }

    @Test fun speakableQuestionDependsOnLanguage() {
        assertTrue(isSpeakableQuestion("She ___ a cat.", EnglishProfile))
        assertFalse(isSpeakableQuestion("Wybierz: She ___ a cat.", EnglishProfile))
        assertFalse(isSpeakableQuestion("Ona ___ kota (mieć).", EnglishProfile))
        assertTrue(isSpeakableQuestion("Yo ___ de Polonia, ¿y tú?", SpanishProfile))
        assertFalse(isSpeakableQuestion("Ja ___ z Polski, a ty? Wpisz słowo", SpanishProfile))
        assertFalse(isSpeakableQuestion("No gap here.", SpanishProfile))
    }

    @Test fun unknownLanguageFallsBackToEnglish() = assertSame(EnglishProfile, LanguageProfiles.of("xx"))

    @Test fun spanishAnswersWithoutAccentsAreRecognized() {
        val goods = listOf(normAnswer("la canción", SpanishProfile))
        assertTrue(matchesWithoutAccents(normAnswer("cancion", SpanishProfile), goods, SpanishProfile))
        assertTrue(matchesWithoutAccents("nino", listOf("niño"), SpanishProfile))
        assertFalse(matchesWithoutAccents("canción", goods, SpanishProfile)) // exact match is handled earlier
        assertFalse(matchesWithoutAccents("cansion", goods, SpanishProfile))
        assertFalse(matchesWithoutAccents("cafe", listOf("tea"), EnglishProfile))
        assertEquals("cafe", EnglishProfile.foldAccents("cafe"))
    }

    @Test fun typingBarCharacters() {
        assertEquals("áéíóúüñ¿¡", SpanishProfile.typingExtras)
        assertEquals("", EnglishProfile.typingExtras)
    }
}
