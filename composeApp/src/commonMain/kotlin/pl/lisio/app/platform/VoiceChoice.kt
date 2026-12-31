package pl.lisio.app.platform

/** A voice as a browser describes it. [lang] is a BCP 47 tag, on Android with "_" (en_US). */
data class VoiceInfo(val name: String, val lang: String, val default: Boolean = false)

/**
 * The best voice for reading [tag] (e.g. "en-US"), null when none speaks the language.
 * The country of the course counts first, then British for English (as on Android), then any other country.
 * Among equal ones joke voices of macOS ("Bubbles", "Bad News") and its robotic ones come last, however early they are in the list.
 */
fun bestVoice(voices: List<VoiceInfo>, tag: String): VoiceInfo? {
    val language = tag.substringBefore('-').lowercase()
    fun country(v: VoiceInfo): Int {
        val lang = v.lang.replace('_', '-').lowercase()
        return when {
            lang == tag.lowercase() -> 3
            lang == "en-gb" && language == "en" -> 2
            else -> 1
        }
    }
    fun quality(v: VoiceInfo): Int = when {
        ODD_VOICES.any { v.name == it || v.name.startsWith("$it (") } -> 0
        GOOD_MARKS.any { it in v.name } -> 3
        v.default -> 2
        else -> 1
    }
    return voices
        .filter { it.lang.replace('_', '-').substringBefore('-').lowercase() == language }
        .maxWithOrNull(compareBy<VoiceInfo> { if (quality(it) == 0) 0 else 1 }.thenBy(::country).thenBy(::quality))
}

/** Parts of the names of voices that sound natural: Edge, Chrome, downloaded ones of Apple. */
private val GOOD_MARKS = listOf("Natural", "Google", "Premium", "Enhanced", "Siri", "Samantha", "Mónica")

/** Voices of macOS and iOS that sing, whisper or sound like a robot. */
private val ODD_VOICES = listOf(
    "Albert", "Bad News", "Bahh", "Bells", "Boing", "Bubbles", "Cellos", "Good News", "Jester", "Organ", "Superstar", "Trinoids", "Whisper",
    "Wobble", "Zarvox",
    "Fred", "Junior", "Kathy", "Ralph", "Eddy", "Flo", "Grandma", "Grandpa", "Reed", "Rocko", "Sandy", "Shelley",
)
