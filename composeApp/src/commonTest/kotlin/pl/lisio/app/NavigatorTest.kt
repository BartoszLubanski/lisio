package pl.lisio.app

import pl.lisio.app.ui.Navigator
import pl.lisio.app.ui.Screen
import pl.lisio.app.ui.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigatorTest {
    private val nav = Navigator()

    @Test fun pagesGoBackOneByOne() {
        nav.home(Tab.Words)
        nav.open(Screen.WordDetail(0, 1))
        nav.open(Screen.WordDetail(0, 2))
        nav.back()
        assertEquals(Screen.WordDetail(0, 1), nav.screen)
        nav.back()
        assertEquals(Screen.Home to Tab.Words, nav.screen to nav.tab)
        assertFalse(nav.atStart)
        nav.back()
        assertEquals(Tab.Learn, nav.tab)
        assertTrue(nav.atStart)
        nav.back()
        assertTrue(nav.atStart, "there is nothing before the path")
    }

    @Test fun nobodyGoesBackIntoATask() {
        nav.home(Tab.Train)
        nav.open(Screen.Stats)
        nav.start(Screen.Lesson)
        nav.start(Screen.Exam)
        nav.back()
        assertEquals(Screen.Home to Tab.Train, nav.screen to nav.tab)
    }

    /** A double tap must not open the same page twice. */
    @Test fun theSamePageIsOpenedOnce() {
        nav.open(Screen.Stats)
        nav.open(Screen.Stats)
        nav.back()
        assertEquals(Screen.Home, nav.screen)
    }

    @Test fun homeClosesEverything() {
        nav.open(Screen.CourseMap)
        nav.open(Screen.Reader(3))
        nav.home(Tab.Profile)
        assertEquals(Screen.Home to Tab.Profile, nav.screen to nav.tab)
    }
}
