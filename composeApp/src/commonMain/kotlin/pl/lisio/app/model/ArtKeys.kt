package pl.lisio.app.model

/**
 * Artwork keys course content may use: `CourseUnit.cover`, `CourseUnit.scene` and `Speaker.avatar`.
 * Covers and scenes are pictures described in `art/covers.tsv` (#144), avatars are drawn in `ui/ContentArt.kt` (#101);
 * tests check that the lists match the artwork.
 */
object ArtKeys {
    /** Topic covers: `files/art/<key>.webp`. The same topic uses the same cover in every course. */
    val COVERS = setOf(
        "greetings", "about-me", "numbers", "countries", "colours", "family", "relatives", "food", "animals", "cafe", "home",
        "flat", "school", "in-class", "clothes", "body", "describing", "big-numbers", "days", "dates", "time", "my-day",
        "my-week", "verbs", "chores", "hobbies", "free-time", "weather", "friends", "plans", "phone-internet", "joining",
        "shopping", "grocery", "restaurant", "birthday", "city", "town-places", "jobs", "at-work", "travel", "hotel",
        "feelings", "health", "nature", "yesterday", "what-you-did", "memories",
    )
    /** Section scenes at the top of a stretch of the path: `files/art/scene-<key>.webp`. */
    val SCENES = setOf("town", "home", "street", "park", "station", "lake")
    val AVATARS = setOf(
        "girl", "boy", "kid", "woman", "man", "grandma", "grandpa", "teacher", "doctor", "chef", "waiter",
        "saleswoman", "clerk", "farmer", "redhead",
    )
}
