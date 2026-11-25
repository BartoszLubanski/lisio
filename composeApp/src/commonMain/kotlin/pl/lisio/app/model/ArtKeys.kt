package pl.lisio.app.model

/**
 * Artwork keys course content may use (#101): `CourseUnit.icon` and `Speaker.avatar`.
 * Each key has a drawing in `ui/ContentArt.kt`; a test checks that both lists match.
 */
object ArtKeys {
    val UNIT_ICONS = setOf(
        "wave", "me", "numbers", "palette", "family", "apple", "dog", "cup", "house", "pencil", "shirt", "hand",
        "calendar", "clock", "alarm", "ball", "weather", "city", "cart", "briefcase", "train", "smile",
    )
    val AVATARS = setOf(
        "girl", "boy", "kid", "woman", "man", "grandma", "grandpa", "teacher", "doctor", "chef", "waiter",
        "saleswoman", "clerk", "farmer", "redhead",
    )
}
