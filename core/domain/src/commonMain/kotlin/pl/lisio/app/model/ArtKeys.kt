package pl.lisio.app.model

/**
 * Artwork keys course content may use: `CourseUnit.cover`, `CourseUnit.scene` and `Speaker.avatar`.
 * All of them are pictures described in `art/covers.tsv` (#144, #145); tests check that the lists match the files.
 */
object ArtKeys {
    /** Topic covers: `files/art/<key>.webp`. The same topic uses the same cover in every course. */
    val COVERS = setOf(
        "greetings", "about-me", "numbers", "countries", "colours", "family", "relatives", "food", "animals", "cafe", "home",
        "flat", "school", "in-class", "clothes", "body", "describing", "big-numbers", "days", "dates", "time", "my-day",
        "my-week", "verbs", "chores", "hobbies", "free-time", "weather", "friends", "plans", "phone-internet", "joining",
        "shopping", "grocery", "restaurant", "birthday", "city", "town-places", "jobs", "at-work", "travel", "hotel",
        "feelings", "health", "nature", "yesterday", "what-you-did", "memories",
        // English A2
        "small-talk", "looks", "character", "childhood", "family-history", "dream-home", "moving", "neighbours",
        "cooking", "tastes", "fruit", "street-market", "fitting-room", "online-shopping", "dining-out", "house-party",
        "directions", "public-transport", "airport", "holiday-plans", "sightseeing", "hostel", "driving", "cultures",
        "exams", "language-learning", "job-hunting", "office", "professions", "devices", "internet", "problems",
        "at-the-doctor", "accident", "sport", "healthy-habits", "wild-animals", "storm", "environment", "countryside",
        "film-tv", "arts", "how-its-made", "discoveries", "mystery", "money", "future", "my-story", "exact-places",
        "self-care", "senses", "measures", "generations", "small-things", "opinions", "society",
        "outdoors", "club", "news", "lost-and-found", "contests", "new-job", "acquaintances", "festival",
    )

    /** Section scenes at the top of a stretch of the path: `files/art/scene-<key>.webp`. */
    val SCENES = setOf(
        "town", "home", "street", "park", "station", "lake", "suburb", "market", "harbour", "campus", "valley", "city-night",
        "lighthouse", "bay",
    )

    /** Pictures of people who speak in stories, conversations and exam tasks: `files/art/avatar-<key>.webp`. */
    val AVATARS = setOf(
        "girl", "boy", "kid", "woman", "man", "grandma", "grandpa", "teacher", "doctor", "waiter", "saleswoman",
        "clerk", "receptionist", "farmer", "redhead",
    )
}
