package pl.lisio.app.sync

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import pl.lisio.app.data.AppState
import pl.lisio.app.data.Changes
import pl.lisio.app.data.Shares
import pl.lisio.app.data.StateStorage

/**
 * The progress as the server keeps it: a few named texts, because one document of Firestore holds at most 1 MiB.
 * After a lesson only the parts that changed are sent: `main`, `log` and the memory of that language (`mem-en`).
 *
 * The same progress always gives the same texts, on every device. So a device that has nothing to add writes nothing.
 */
object SyncFormat {
    /** Longest part in characters. Even with three bytes for each it fits into a document; `firestore.rules` has the same limit. */
    const val PART_MAX = 300_000
    private const val MAIN = "main"
    private const val LOG = "log"
    private const val MEM = "mem"

    /**
     * What leaves the device. Values that belong to the device are left out, and so is everything the learner wrote:
     * the texts of "Napisz o sobie" and the wrong answers in the log.
     */
    fun shared(st: AppState): AppState {
        val plain = AppState()
        return st.copy(
            audio = plain.audio, sound = plain.sound, speak = plain.speak, useMic = plain.useMic, theme = plain.theme, language = plain.language,
            reminder = plain.reminder, reminderHour = plain.reminderHour, freezeUsed = plain.freezeUsed,
            dayXp = plain.dayXp, dayIdx = plain.dayIdx, voiceBannerClosed = mutableSetOf(),
            device = "", others = Shares.all(st).toMutableMap(),
            writes = mutableMapOf(),
            changed = st.changed.filterKeys { !Changes.isText(it) }.toMutableMap(),
            log = st.log.mapTo(mutableListOf()) { if (it.a == null) it else it.copy(a = null) },
            done = st.done.sorted().toMutableSet(), met = st.met.sorted().toMutableSet(), situations = st.situations.sorted().toMutableSet(),
            postponed = st.postponed.sorted().toMutableSet(), frozen = st.frozen.sorted().toMutableSet(),
        )
    }

    fun split(st: AppState): Map<String, String> {
        val all = StateStorage.toJson(shared(st))
        val memory = all.getValue(MEM).jsonObject.entries.groupBy { languageOf(it.key) }
        return buildMap {
            cut(MAIN, JsonObject(all - MEM - LOG))
            cut(LOG, all.getValue(LOG))
            memory.entries.sortedBy { it.key }.forEach { (language, items) -> cut("$MEM-$language", JsonObject(items.associate { it.toPair() })) }
        }
    }

    /** Reads what [split] made. [schema] may be older than this app; a newer one has to be refused before. */
    fun join(parts: Map<String, String>): AppState {
        val texts = parts.entries.groupBy { it.key.substringBeforeLast('.') }
            .mapValues { (_, pieces) -> pieces.sortedBy { it.key.substringAfterLast('.').toInt() }.joinToString("") { it.value } }
        fun json(name: String): JsonElement? = texts[name]?.let(StateStorage::parse)
        val main = json(MAIN)?.jsonObject ?: throw SyncException("no $MAIN")
        val memory = texts.keys.filter { it.startsWith("$MEM-") }.flatMap { json(it)!!.jsonObject.entries }.associate { it.toPair() }
        return StateStorage.fromJson(JsonObject(main + (LOG to (json(LOG) ?: JsonArray(emptyList()))) + (MEM to JsonObject(memory))))
    }

    /** Item keys start with the language (ADR-0004). */
    private fun languageOf(key: String): String = key.substringBefore('.').takeIf { it.length == 2 && it.all { c -> c in 'a'..'z' } } ?: "xx"

    private fun MutableMap<String, String>.cut(name: String, content: JsonElement) =
        sorted(content).toString().chunked(PART_MAX).forEachIndexed { i, piece -> put("$name.$i", piece) }

    private fun sorted(e: JsonElement): JsonElement = when (e) {
        is JsonObject -> JsonObject(e.entries.sortedBy { it.key }.associate { it.key to sorted(it.value) })
        is JsonArray -> JsonArray(e.jsonArray.map(::sorted))
        else -> e
    }
}
