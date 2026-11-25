package pl.lisio.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Content IDs (`id` fields) are stable: never changed or reused. See ADR-0004 and [ContentIds]. */
@Serializable
data class Course(
    val level: String,
    val units: List<CourseUnit>,
    val pairs: List<PairGroup> = emptyList(),
    /** Target language code (ADR-0012); matches the content ID prefix. */
    val language: String = "en",
)

@Serializable
data class CourseUnit(
    val id: String = "",
    val sec: String? = null,
    val title: String,
    val desc: String,
    val icon: String,
    val words: List<Word>,
    val sent: List<Sentence>,
    val gram: Grammar,
    val story: Story,
    val cando: List<String> = emptyList(),
    val role: Role? = null,
    val write: WriteTask? = null,
)

@Serializable
data class Word(val en: String, val pl: String, val emoji: String = "", val alts: List<String> = emptyList(), val id: String = "")

@Serializable
data class Sentence(val en: String, val pl: String, val id: String = "")

@Serializable
data class Grammar(
    val topic: String,
    val cards: List<GramCard>,
    val mist: Mistake,
    @SerialName("fun") val funFact: String,
    val quiz: List<Quiz>,
)

@Serializable
data class GramCard(val h: String, val body: String, val ex: List<Sentence> = emptyList())

@Serializable
data class Mistake(val bad: String, val good: String, val why: String)

/** Multiple-choice question: o[0] is the correct answer. */
@Serializable
data class Quiz(val q: String, val o: List<String>, val why: String = "", val id: String = "")

@Serializable
data class Story(
    val title: String,
    val who: List<Speaker>,
    val lines: List<StoryLine>,
    val q: List<StoryQuestion>,
)

@Serializable
/** [avatar] is a key from [ArtKeys.AVATARS] (drawn by `ui/ContentArt.kt`). */
data class Speaker(val id: String, val name: String, val avatar: String, val pitch: Float = 1f)

@Serializable
data class StoryLine(val who: String, val en: String, val pl: String)

@Serializable
data class StoryQuestion(val at: Int, val q: String, val o: List<String>, val id: String = "")

@Serializable
data class Role(val pl: String, val ai: String, val start: String)

@Serializable
data class WriteTask(val p: String, val ex: String)

@Serializable
data class PairGroup(val sound: String, val tip: String, val pairs: List<MinimalPair>)

@Serializable
data class MinimalPair(val a: String, val b: String, val aPl: String, val bPl: String)
