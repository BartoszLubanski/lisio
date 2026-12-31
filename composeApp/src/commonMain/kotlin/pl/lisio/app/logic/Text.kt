package pl.lisio.app.logic

/** Normalizes a typed answer: lowercase, no punctuation, no leading article (rules of [lang]). */
fun normAnswer(s: String, lang: LanguageProfile = EnglishProfile): String = lang.normalize(s)

/** Words of a sentence without punctuation (rules of [lang]). */
fun tokens(s: String, lang: LanguageProfile = EnglishProfile): List<String> = lang.tokens(s)

/**
 * A typed answer that matches a correct one only when accents are ignored (e.g. "cancion" for "canción").
 * Both sides must already be normalized with [normAnswer]. Accepted as HARD with a note about the spelling.
 */
fun matchesWithoutAccents(answer: String, goods: List<String>, lang: LanguageProfile): Boolean {
    val a = lang.foldAccents(answer)
    return answer !in goods && goods.any { lang.foldAccents(it) == a }
}

private const val POLISH_LETTERS = "ąćęłńóśźż"

/**
 * Whether a grammar question with a gap can be read aloud by the target-language voice:
 * no Polish-only letters and no instructions (":" or "(").
 */
fun isSpeakableQuestion(q: String, lang: LanguageProfile = EnglishProfile): Boolean {
    if ("___" !in q) return false
    val polishOnly = POLISH_LETTERS.filter { it !in lang.extraLetters }
    return q.lowercase().none { it in polishOnly || it == ':' || it == '(' }
}

/** Levenshtein distance. */
fun levenshtein(a: String, b: String): Int {
    val d = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) d[i][0] = i
    for (j in 0..b.length) d[0][j] = j
    for (i in 1..a.length) {
        for (j in 1..b.length) {
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        }
    }
    return d[a.length][b.length]
}

private val CONTRACTIONS = listOf(
    "won't" to "will not", "can't" to "can not", "cannot" to "can not", "n't" to " not", "'m" to " am", "'re" to " are",
    "'ve" to " have", "'ll" to " will", "'d" to " would", "let's" to "let us", "'s" to " is",
)

/** Spoken words: the recognition writes "I am" for "I'm" and "10" for "ten", and both sound right. */
private fun spoken(s: String, lang: LanguageProfile): List<String> {
    val numbers = SentenceRules.of(lang.code).numbers
    var t = s.lowercase().replace('’', '\'').replace(Regex("\\d+"), { numbers[it.value] ?: it.value })
    if (lang.code == "en") CONTRACTIONS.forEach { (a, b) -> t = t.replace(a, b) }
    return normAnswer(t, lang).split(" ").filter { it.isNotEmpty() }
}

/**
 * Scores a speech recognition result: the share of target words that appear in the utterance
 * (word order does not have to be perfect). Returns a value from 0 to 1.
 */
fun speechScore(target: String, heard: String, lang: LanguageProfile = EnglishProfile): Double {
    val t = spoken(target, lang)
    val h = spoken(heard, lang).toMutableList()
    if (t.isEmpty()) return 0.0
    var hit = 0
    for (w in t) {
        val idx = h.indexOfFirst { it == w || (w.length > 3 && levenshtein(it, w) <= 1) }
        if (idx >= 0) {
            hit++
            h.removeAt(idx)
        }
    }
    return hit.toDouble() / t.size
}

/** The words of [target] as displayed, each with a flag: was it in the recognised utterance? Same rules as [speechScore]. */
fun recognisedWords(target: String, heard: String, lang: LanguageProfile = EnglishProfile): List<Pair<String, Boolean>> {
    val h = spoken(heard, lang).toMutableList()
    return target.split(" ").filter { it.isNotEmpty() }.map { shown ->
        // one displayed word can stand for several ("I'm" = "i am"); articles have no weight and always pass
        val ok = spoken(shown, lang)
            .map { w ->
                val idx = h.indexOfFirst { it == w || (w.length > 3 && levenshtein(it, w) <= 1) }
                if (idx >= 0) h.removeAt(idx)
                idx >= 0
            }.all { it }
        shown to ok
    }
}

/** Converts the simple HTML used in course content (b, s, br, table) into displayable blocks. */
sealed class RichBlock {
    data class Text(val spans: List<Span>) : RichBlock()
    data class Table(val rows: List<List<List<Span>>>) : RichBlock()
}

data class Span(val text: String, val bold: Boolean = false, val strike: Boolean = false)

fun parseRich(html: String): List<RichBlock> {
    val out = mutableListOf<RichBlock>()
    var rest = html
    val tableRe = Regex("<table[^>]*>(.*?)</table>", RegexOption.DOT_MATCHES_ALL)
    while (true) {
        val m = tableRe.find(rest) ?: break
        val before = rest.substring(0, m.range.first)
        if (before.isNotBlank()) out += RichBlock.Text(parseInline(before))
        val rows = Regex("<tr[^>]*>(.*?)</tr>", RegexOption.DOT_MATCHES_ALL)
            .findAll(m.groupValues[1])
            .map { tr ->
                Regex("<td[^>]*>(.*?)</td>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(tr.groupValues[1])
                    .map { parseInline(it.groupValues[1]) }
                    .toList()
            }.toList()
        out += RichBlock.Table(rows)
        rest = rest.substring(m.range.last + 1)
    }
    if (rest.isNotBlank()) out += RichBlock.Text(parseInline(rest))
    return out
}

fun parseInline(html: String): List<Span> {
    val spans = mutableListOf<Span>()
    var bold = false
    var strike = false
    val sb = StringBuilder()
    fun flush() {
        if (sb.isNotEmpty()) {
            spans += Span(sb.toString(), bold, strike)
            sb.clear()
        }
    }
    var i = 0
    while (i < html.length) {
        val c = html[i]
        if (c == '<') {
            val end = html.indexOf('>', i)
            if (end < 0) {
                sb.append(c)
                i++
                continue
            }
            val tag = html.substring(i + 1, end).trim().lowercase()
            when {
                tag == "b" || tag == "strong" -> {
                    flush()
                    bold = true
                }
                tag == "/b" || tag == "/strong" -> {
                    flush()
                    bold = false
                }
                tag == "s" -> {
                    flush()
                    strike = true
                }
                tag == "/s" -> {
                    flush()
                    strike = false
                }
                tag.startsWith("br") -> sb.append('\n')
                else -> {}
            }
            i = end + 1
        } else if (c == '&') {
            val end = html.indexOf(';', i)
            val ent = if (end > i) html.substring(i, end + 1) else ""
            val rep = when (ent) {
                "&amp;" -> "&"
                "&lt;" -> "<"
                "&gt;" -> ">"
                "&nbsp;" -> " "
                "&quot;" -> "\""
                else -> null
            }
            if (rep == null) {
                sb.append(c)
                i++
            } else {
                sb.append(rep)
                i = end + 1
            }
        } else {
            sb.append(c)
            i++
        }
    }
    flush()
    return spans
}

/** Removes HTML tags (e.g. for text sent to the AI). */
fun stripTags(html: String): String = parseRich(html).joinToString("\n") { b ->
    when (b) {
        is RichBlock.Text -> b.spans.joinToString("") { it.text }
        is RichBlock.Table -> b.rows.joinToString("\n") { r -> r.joinToString(" | ") { c -> c.joinToString("") { it.text } } }
    }
}
