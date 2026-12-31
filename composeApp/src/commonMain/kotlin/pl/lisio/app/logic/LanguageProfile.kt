package pl.lisio.app.logic

/**
 * Everything that depends on the target language (ADR-0012): answer normalization, sentence tokens,
 * punctuation and the speech locale. Screens and the exercise factory use the profile of the current course.
 */
interface LanguageProfile {
    /** Language code, the same as `Course.language`. */
    val code: String

    /** BCP 47 tag for text-to-speech and speech recognition. */
    val speechLocale: String

    /** Letters (besides a–z) that belong to the language; used to tell target-language text from the explanations. */
    val extraLetters: String

    /** Typed answer → comparable form: lowercase, no punctuation, no leading article. */
    fun normalize(s: String): String

    /** Words of a sentence without punctuation (tiles in "build the sentence"). */
    fun tokens(s: String): List<String>

    /** Closing mark → opening mark that must precede it (Spanish `?` → `¿`, `!` → `¡`); empty for English. */
    val pairedMarks: Map<Char, Char> get() = emptyMap()

    /** Opening marks that may come before the first letter of a sentence. */
    val openingMarks: String get() = pairedMarks.values.joinToString("")

    /** Characters offered in the typing bar (missing on many keyboards): Spanish á é í ó ú ü ñ ¿ ¡, Polish ą ć ę ł ń ó ś ź ż. */
    val typingExtras: String get() = extraLetters + openingMarks

    /** Removes diacritics for a lenient comparison (Spanish "canción" → "cancion"); identity for English. */
    fun foldAccents(s: String): String = s

    /** The parts of a sentence can often change places, so the order of the course is one of several (Polish). */
    val freeWordOrder: Boolean get() = false

    /** Whether a sentence-initial word keeps its capital letter when used as a tile (e.g. English "I", day names). */
    fun keepsCapital(token: String): Boolean
}

/** Shared implementation: languages differ in letters, leading articles, punctuation and capitalization. */
open class SimpleLanguageProfile(
    override val code: String,
    override val speechLocale: String,
    override val extraLetters: String,
    private val leadingArticles: List<String>,
    private val punctuation: String,
) : LanguageProfile {
    private val notLetter = Regex("[^a-z$extraLetters' ]")
    private val leading = Regex("^(${leadingArticles.joinToString("|")}) ")
    private val punct = Regex("[${Regex.escape(punctuation)}]")

    override fun normalize(s: String): String {
        val cleaned = s
            .lowercase()
            .replace('’', '\'')
            .replace('`', '\'')
            .replace(notLetter, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.replace(leading, "")
    }

    override fun tokens(s: String): List<String> = s.replace(punct, "").split(" ").filter { it.isNotEmpty() }

    override fun keepsCapital(token: String): Boolean = false
}

object EnglishProfile : SimpleLanguageProfile(
    code = "en",
    speechLocale = "en-US",
    extraLetters = "",
    leadingArticles = listOf("a", "an", "the", "to"),
    punctuation = ".,!?",
) {
    private val day = Regex("^[A-Z][a-z]+day$")
    override fun keepsCapital(token: String) = token == "I" || day.matches(token)
}

object SpanishProfile : SimpleLanguageProfile(
    code = "es",
    speechLocale = "es-ES",
    extraLetters = "áéíóúüñ",
    leadingArticles = listOf("el", "la", "los", "las", "un", "una", "unos", "unas"),
    punctuation = ".,!?¿¡",
) {
    override val pairedMarks = mapOf('?' to '¿', '!' to '¡')

    private val folded = mapOf('á' to 'a', 'é' to 'e', 'í' to 'i', 'ó' to 'o', 'ú' to 'u', 'ü' to 'u', 'ñ' to 'n')
    override fun foldAccents(s: String) = s.map { folded[it] ?: it }.joinToString("")
}

object PolishProfile : SimpleLanguageProfile(
    code = "pl",
    speechLocale = "pl-PL",
    extraLetters = "ąćęłńóśźż",
    leadingArticles = emptyList(),
    punctuation = ".,!?",
) {
    override val freeWordOrder get() = true

    private val folded = mapOf('ą' to 'a', 'ć' to 'c', 'ę' to 'e', 'ł' to 'l', 'ń' to 'n', 'ó' to 'o', 'ś' to 's', 'ź' to 'z', 'ż' to 'z')
    override fun foldAccents(s: String) = s.map { folded[it] ?: it }.joinToString("")
}

object LanguageProfiles {
    private val all = listOf(EnglishProfile, SpanishProfile, PolishProfile).associateBy { it.code }

    /** Profile for a course language; unknown codes fall back to English rules. */
    fun of(code: String): LanguageProfile = all[code] ?: EnglishProfile
}
