package pl.lisio.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.data.Store
import pl.lisio.app.platform.PlatformBackHandler
import pl.lisio.app.platform.PlatformServices
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.Res
import pl.lisio.app.resources.app_load_error
import pl.lisio.app.ui.*

private val courseJson = Json { ignoreUnknownKeys = true }

@OptIn(ExperimentalResourceApi::class)
@Composable
fun App(platform: PlatformServices) {
    val store = remember { Store(platform) }
    store.version // reload when the selected course changes
    val info = CourseCatalog.find(store.state.course) ?: CourseCatalog.default
    val file = info.file(store.state.level) ?: info.levels.first().file
    var course by remember { mutableStateOf<Course?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val loadErrorFallback = stringResource(Res.string.app_load_error)
    LaunchedEffect(file) {
        try {
            val bytes = Res.readBytes(file)
            course = courseJson.decodeFromString(Course.serializer(), bytes.decodeToString())
        } catch (e: Exception) {
            loadError = e.message ?: loadErrorFallback
        }
    }
    LisTheme(store.state.theme) {
        // Home fills every window, because the landscape of the path does (#144); from WIDE_BREAKPOINT Home and the lesson
        // use the two-column layout (#87); other screens stay centered with a phone-like maximum width
        BoxWithConstraints(Modifier.fillMaxSize().background(C.Ground), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= WIDE_BREAKPOINT
        val c = course?.takeIf { it.language == info.id }
        val app = c?.let { remember(it) { AppController(platform, store, info, it) } }
        val fullWidth = app != null && app.st.onboarded && !app.needsCoursePick && !app.streakSaved &&
            (app.screen == Screen.Home || wide && app.screen == Screen.Lesson)
        CompositionLocalProvider(LocalWide provides wide) {
        Box(Modifier.fillMaxHeight().widthIn(max = if (fullWidth) MAX_WIDE_WIDTH else MAX_CONTENT_WIDTH)) {
        if (c == null) {
            Box(Modifier.fillMaxSize().background(C.Ground), contentAlignment = Alignment.Center) {
                if (loadError != null) Text(loadError ?: "", fontSize = 16.sp, textAlign = TextAlign.Center) else HomeSkeleton()
            }
        } else if (app != null) {
            when {
                !app.st.onboarded -> OnboardingScreen(app)
                app.needsCoursePick -> CoursePickerScreen(app)
                app.streakSaved -> StreakSavedScreen(app)
                else -> Root(app)
            }
        }
        }
        }
        }
    }
}

private val MAX_CONTENT_WIDTH = 640.dp
private val MAX_WIDE_WIDTH = 1600.dp

@Composable
private fun Root(app: AppController) {
    PlatformBackHandler(enabled = app.screen != Screen.Home || app.tab != Tab.Learn) {
        when {
            app.screen is Screen.Lesson -> app.lesson?.let { app.goHome() }
            app.screen != Screen.Home -> app.goHome()
            else -> app.tab = Tab.Learn
        }
    }
    Box(Modifier.fillMaxSize()) {
        when (val s = app.screen) {
            Screen.Home -> HomeScreen(app)
            Screen.Lesson -> app.lesson?.let { LessonScreen(app, it) } ?: HomeScreen(app)
            is Screen.Done -> DoneScreen(app, s.result)
            is Screen.Reader -> ReaderScreen(app, s.unit)
            is Screen.Chat -> ChatScreen(app, s.unit)
            is Screen.Write -> WriteScreen(app, s.unit)
            is Screen.WordDetail -> WordDetailScreen(app, s.unit, s.word)
            Screen.RealLife -> app.situation?.let { SituationScreen(app, it) } ?: HomeScreen(app)
            Screen.Exam -> app.exam?.let { ExamScreen(app, it) } ?: HomeScreen(app)
            Screen.CourseMap -> CourseMapScreen(app)
            Screen.Stats -> StatsScreen(app)
            Screen.Achievements -> AchievementsScreen(app)
        }
        // toast message
        val msg = app.toast
        LaunchedEffect(msg) { if (msg != null) { delay(2200); app.toast = null } }
        AnimatedVisibility(
            visible = msg != null, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 130.dp),
        ) {
            Text(
                msg?.resolve() ?: "", color = Color.White, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF33334A)).padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}
