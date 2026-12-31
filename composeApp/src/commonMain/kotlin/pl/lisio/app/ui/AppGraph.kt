package pl.lisio.app.ui

import pl.lisio.app.data.LevelProgress
import pl.lisio.app.data.Store
import pl.lisio.app.model.Course
import pl.lisio.app.platform.PlatformServices
import kotlin.random.Random

/** Puts the parts of the app together by hand (ADR-0007): the only place that knows what a ViewModel needs. */
class AppGraph(
    private val platform: PlatformServices,
    private val store: Store,
    private val level: LevelProgress,
    private val sounds: Sounds,
    private val rnd: Random,
) {
    fun stats() = StatsViewModel(store.progress, store::today, platform::nowMillis)
    fun achievements() = AchievementsViewModel(store.progress)
    fun courseMap(course: Course, chosen: () -> Pair<Int, Int>?) = CourseMapViewModel(store.progress, course, chosen)
    fun word(course: Course, unit: Int, word: Int) = WordViewModel(store.progress, course, unit, word, platform.tts, platform::nowMillis)
    fun lesson(start: LessonStart, host: LessonHost) = LessonViewModel(start, store, level, sounds, host, platform::nowMillis, rnd)
}
