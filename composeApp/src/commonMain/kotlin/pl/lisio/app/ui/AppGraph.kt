package pl.lisio.app.ui

import pl.lisio.app.data.Store
import pl.lisio.app.model.Course
import pl.lisio.app.platform.PlatformServices

/** Puts the parts of the app together by hand (ADR-0007): the only place that knows what a ViewModel needs. */
class AppGraph(private val platform: PlatformServices, private val store: Store) {
    fun stats() = StatsViewModel(store.progress, store::today, platform::nowMillis)
    fun achievements() = AchievementsViewModel(store.progress)
    fun courseMap(course: Course, chosen: () -> Pair<Int, Int>?) = CourseMapViewModel(store.progress, course, chosen)
    fun word(course: Course, unit: Int, word: Int) = WordViewModel(store.progress, course, unit, word, platform.tts, platform::nowMillis)
}
