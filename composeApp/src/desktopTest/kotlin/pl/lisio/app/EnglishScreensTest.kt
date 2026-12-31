package pl.lisio.app

import androidx.compose.runtime.Composable
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.ui.*
import kotlin.test.Test

/**
 * The main screens for somebody who learns in English, so with the Polish course (ADR-0016):
 * `composeApp/build/screens/device-english-*.png`.
 */
class EnglishScreensTest : ScreenShots(CourseCatalog.all.first { it.from == "en" }) {
    private fun english(name: String, content: @Composable (AppController) -> kotlin.Unit) =
        everywhere("english-$name") { a -> WithLanguage(AppLanguage.ENGLISH) { content(a) } }

    @Test fun firstScreens() {
        english("welcome") { OnboardingScreen(it) }
        english("courses") { CoursePickerScreen(it) }
    }

    @Test fun tabs() {
        english("path") { HomeScreen(it) }
        for ((name, tab) in listOf("practice" to Tab.Train, "words" to Tab.Words, "profile" to Tab.Profile)) {
            english(name) { a ->
                a.tab =
                    tab
                HomeScreen(a)
            }
        }
    }

    @Test fun pages() {
        english("grammar") { ReaderScreen(it, 1) }
        english("lesson") { a ->
            a.startLesson(1, 3)
            LessonScreen(a, a.lesson!!)
        }
        english("stats") { StatsScreen(it) }
        english("achievements") { AchievementsScreen(it) }
        english("word") { WordDetailScreen(it, 2, 0) }
    }
}
