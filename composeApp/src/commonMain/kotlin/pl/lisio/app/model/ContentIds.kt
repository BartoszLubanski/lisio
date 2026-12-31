package pl.lisio.app.model

/**
 * Validation of stable content IDs (ADR-0004). IDs are assigned by `scripts/assign_content_ids.py`.
 *
 * Formats: unit `en.u04.family`, word `en.w.mother`, sentence `en.s.u04.01`, grammar question `en.g.u04.01`,
 * story question `en.q.u04.01`, extra sentence `en.x.u04.01`,
 * text to read `en.r.u04` and its questions `en.r.u04.01`, text of the topic test `en.k.u04` and `en.k.u04.01`,
 * situation `en.t.s01` (section number). Units of A2 are numbered from `u101`. IDs are unique, except that the same word in several units
 * shares one ID.
 */
object ContentIds {
    private const val COURSE = "[a-z]{2}(-[a-z]{2})?"
    private const val PART = "[a-z0-9-]+"
    private val UNIT = Regex("""$COURSE\.u\d{2,3}\.$PART""")
    private val WORD = Regex("""$COURSE\.w\.$PART""")
    private fun numbered(kind: Char) = Regex("""$COURSE\.$kind\.u\d{2,3}\.\d{2,}""")
    private val SENTENCE = numbered('s')
    private val GRAMMAR = numbered('g')
    private val STORY = numbered('q')
    private val SITUATION = Regex("""$COURSE\.t\.s\d{2}""")
    private val EXTRA = numbered('x')
    private fun ofUnit(kind: Char) = Regex("""$COURSE\.$kind\.u\d{2,3}""")
    private val READING = ofUnit('r')
    private val READING_QUESTION = numbered('r')
    private val TEST = ofUnit('k')
    private val TEST_QUESTION = numbered('k')

    /** Returns problems found in the course (empty = valid). */
    fun validate(course: Course): List<String> {
        val problems = mutableListOf<String>()
        val owners = mutableMapOf<String, String>() // id -> description of the first item with it
        val wordText = mutableMapOf<String, String>() // word id -> its text

        fun check(id: String, format: Regex, what: String, sharedWord: String? = null) {
            when {
                id.isEmpty() -> problems += "$what: missing id"
                !format.matches(id) -> problems += "$what: bad id format '$id'"
                !id.startsWith("${course.id}.") -> problems += "$what: id '$id' belongs to another course"
            }
            if (id.isEmpty()) return
            if (sharedWord != null) {
                val known = wordText[id]
                if (known == null) {
                    wordText[id] = sharedWord
                } else if (known != sharedWord) {
                    problems += "$what: id '$id' is already used by the word '$known'"
                }
                if (owners[id]?.startsWith("word") == true) return
            }
            owners[id]?.let { problems += "$what: duplicate id '$id' (also $it)" } ?: owners.put(id, what)
        }

        course.units.forEachIndexed { ui, u ->
            val where = "unit ${ui + 1} (${u.title})"
            check(u.id, UNIT, where)
            u.words.forEach { check(it.id, WORD, "word '${it.text}' in $where", sharedWord = it.text) }
            u.sent.forEach { check(it.id, SENTENCE, "sentence '${it.text}' in $where") }
            u.more.forEach { check(it.id, EXTRA, "extra sentence '${it.text}' in $where") }
            u.gram.quiz.forEach { check(it.id, GRAMMAR, "grammar question '${it.q}' in $where") }
            u.story.q.forEach { check(it.id, STORY, "story question '${it.q}' in $where") }
            u.read?.let { r ->
                check(r.id, READING, "text in $where")
                r.q.forEach {
                    check(it.id, READING_QUESTION, "question '${it.q}' in $where")
                }
            }
            u.test?.let { t ->
                check(t.id, TEST, "topic test in $where")
                t.q.forEach {
                    check(it.id, TEST_QUESTION, "test question '${it.q}' in $where")
                }
            }
        }
        course.tasks.forEach { check(it.id, SITUATION, "situation '${it.title}'") }
        return problems
    }
}
