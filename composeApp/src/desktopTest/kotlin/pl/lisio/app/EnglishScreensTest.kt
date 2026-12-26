package pl.lisio.app

import androidx.compose.runtime.Composable
import pl.lisio.app.ui.*
import kotlin.test.Test

/** The main screens with the English interface (#228), at the same sizes as the Polish ones: `composeApp/build/screens/device-english-*.png`. */
class EnglishScreensTest : ScreenShots() {
    private fun english(name: String, content: @Composable (AppController) -> kotlin.Unit) =
        everywhere("english-$name") { a -> WithLanguage(AppLanguage.ENGLISH) { content(a) } }

    @Test fun firstScreens() {
        english("welcome") { OnboardingScreen(it) }
        english("courses") { CoursePickerScreen(it) }
    }

    @Test fun tabs() {
        english("path") { HomeScreen(it) }
        for ((name, tab) in listOf("practice" to Tab.Train, "words" to Tab.Words, "profile" to Tab.Profile)) english(name) { a -> a.tab = tab; HomeScreen(a) }
    }

    @Test fun pages() {
        english("stats") { StatsScreen(it) }
        english("achievements") { AchievementsScreen(it) }
        english("word") { WordDetailScreen(it, 3, 0) }
    }
}
