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
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.account.FirebaseAuth
import pl.lisio.app.account.LISIO_FIREBASE
import pl.lisio.app.data.Store
import pl.lisio.app.logic.LanguageProfiles
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.platform.Accounts
import pl.lisio.app.platform.PlatformBackHandler
import pl.lisio.app.platform.PlatformServices
import pl.lisio.app.resources.*
import pl.lisio.app.sync.FirestoreSync
import pl.lisio.app.sync.Sync
import pl.lisio.app.ui.*

private val courseJson = Json { ignoreUnknownKeys = true }

@Composable
fun App(platform: PlatformServices) {
    val store = remember { Store(platform) }
    val scope = rememberCoroutineScope()
    val auth = remember {
        if (platform.accounts != Accounts.NONE) {
            FirebaseAuth(LISIO_FIREBASE, platform.secrets, language = { store.state.appLanguage })
        } else {
            null
        }
    }
    val sync = remember { auth?.let { Sync(store, platform, it, FirestoreSync(LISIO_FIREBASE, it), scope) } }
    if (store.needsUpdate) {
        LisTheme { WindowFrame { UpdateAppScreen() } }
        return
    }
    WithLanguage(store.state.appLanguage) { SelectedCourse(platform, store, auth, sync) }
}

/** Loads the selected course and shows the app. */
@OptIn(ExperimentalResourceApi::class)
@Composable
private fun SelectedCourse(platform: PlatformServices, store: Store, auth: FirebaseAuth?, sync: Sync?) {
    val info = CourseCatalog.find(store.state.course) ?: CourseCatalog.default
    val levels = info.ready(hidden = platform.debugBuild)
    val level = levels.firstOrNull { it.level == store.state.level } ?: levels.first()

    /** The course up to the chosen level: the last one is the level itself, the ones before it feed the reviews. */
    var courses by remember { mutableStateOf<List<Course>>(emptyList()) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val loadErrorFallback = stringResource(Res.string.app_load_error)
    LaunchedEffect(level) {
        try {
            courses = levels.take(levels.indexOf(level) + 1).map { l ->
                courses.firstOrNull { it.id == info.id && it.level == l.level }
                    ?: courseJson.decodeFromString(Course.serializer(), Res.readBytes(l.file).decodeToString())
            }
        } catch (e: CancellationException) {
            throw e // another level was chosen meanwhile
        } catch (e: Exception) {
            loadError = e.message ?: loadErrorFallback
        }
    }
    // the learner may come back from the system settings with a new voice (#109)
    LifecycleResumeEffect(platform) {
        platform.tts.refresh()
        onPauseOrDispose { store.flush() }
    }
    LisTheme(store.state.theme) {
        CompositionLocalProvider(
            LocalCourseLanguage provides LanguageProfiles.of(info.language).speechLocale,
            LocalCalm provides platform.reducedMotion,
        ) {
            // Screens fill the window, because their pictures do (#144, #145), and keep their own content readable;
            // from WIDE_BREAKPOINT Home and the lesson use two columns (#87)
            WindowFrame {
                val c = courses.lastOrNull()?.takeIf { it.id == info.id && it.level == level.level }
                val app = c?.let { remember(it) { AppController(platform, store, info, it, auth, sync, earlier = courses.dropLast(1)) } }
                Box(Modifier.fillMaxHeight().widthIn(max = if (app == null || app.screen.isText) MAX_CONTENT_WIDTH else Dp.Infinity)) {
                    if (c == null) {
                        Box(Modifier.fillMaxSize().background(C.Ground), contentAlignment = Alignment.Center) {
                            if (loadError != null) Text(loadError ?: "", fontSize = 16.sp, textAlign = TextAlign.Center) else HomeSkeleton()
                        }
                    } else if (app != null) {
                        LaunchedEffect(app) { sync?.request() } // a browser window that is open but not active is not resumed
                        LifecycleResumeEffect(app) {
                            app.onResume()
                            onPauseOrDispose { app.onPause() }
                        }
                        // the system may have lost the alarm, and the permission may be gone: the switch must tell the truth (#173)
                        val reminderTitle = stringResource(Res.string.reminder_title)
                        val reminderBody = stringResource(Res.string.reminder_body)
                        LaunchedEffect(reminderTitle, reminderBody) {
                            if (app.st.reminder && reminderTitle.isNotEmpty() && reminderBody.isNotEmpty()) {
                                app.applyReminder(reminderTitle, reminderBody)
                            }
                        }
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

/** What a screen reader says when the screen changes. */
@Composable
private fun screenName(app: AppController): String = when (val s = app.screen) {
    Screen.Home -> stringResource(app.tab.label)
    Screen.Lesson, is Screen.Chat, is Screen.Write -> stringResource(Res.string.a11y_screen_lesson)
    is Screen.Done -> stringResource(Res.string.a11y_screen_result)
    is Screen.Reader -> app.course?.units?.getOrNull(s.unit)?.gram?.topic.orEmpty()
    is Screen.WordDetail -> app.course?.units?.getOrNull(s.unit)?.words?.getOrNull(s.word)?.translation.orEmpty()
    Screen.RealLife -> app.situation?.situation?.title.orEmpty()
    Screen.Speed -> stringResource(Res.string.session_speed)
    Screen.Exam -> examTitle(app, app.exam?.section)
    Screen.CourseMap -> stringResource(Res.string.map_title)
    is Screen.Plan -> planName(s.level)
    Screen.Stats -> stringResource(Res.string.stats_screen_title)
    Screen.Achievements -> stringResource(Res.string.ach_title)
    is Screen.SignIn -> stringResource(if (s.create) Res.string.account_create else Res.string.account_sign_in)
}

/** Time to read one character of a message. */
private const val READING_MS = 60L
private val MAX_CONTENT_WIDTH = 640.dp

/** Long texts and lists that keep a phone-like width in the middle of the window. */
private val Screen.isText get() = this is Screen.Reader || this is Screen.Chat || this is Screen.Write || this == Screen.CourseMap ||
    this is Screen.SignIn

@Composable
internal fun Root(app: AppController) {
    PlatformBackHandler(enabled = app.canGoBack) { app.back() }
    val name = screenName(app)
    Box(Modifier.fillMaxSize().semantics { paneTitle = name }) {
        when (val s = app.screen) {
            Screen.Home -> HomeScreen(app)
            Screen.Lesson -> app.lesson?.let { LessonScreen(app, it) } ?: HomeScreen(app)
            Screen.Speed -> app.speed?.let { SpeedRoundScreen(app, it) }
            is Screen.Done -> DoneScreen(app, s.result)
            is Screen.Reader -> ReaderScreen(app, s.unit)
            is Screen.Chat -> ChatScreen(app, s.unit)
            is Screen.Write -> WriteScreen(app, s.unit)
            is Screen.WordDetail -> key(s) { WordDetailScreen(app, s.unit, s.word) } // every word starts at the top
            Screen.RealLife -> app.situation?.let { SituationScreen(app, it) } ?: HomeScreen(app)
            Screen.Exam -> app.exam?.let { ExamScreen(app, it) } ?: HomeScreen(app)
            Screen.CourseMap -> CourseMapScreen(app)
            is Screen.Plan -> CoursePlanScreen(s.level, onBack = app::leavePage)
            Screen.Stats -> StatsScreen(app)
            Screen.Achievements -> AchievementsScreen(app)
            is Screen.SignIn -> SignInScreen(app, s.create)
        }
        LeaveSheet(app)
        if (app.voiceHelp) VoiceSheet(app)
        val saveFailed = app.store.saveFailed
        LaunchedEffect(saveFailed) { if (saveFailed) app.showToast(text(Res.string.toast_save_failed)) }
        // toast message
        val msg = app.toast
        val words = msg?.resolve() ?: ""
        val reader = LocalAccessibilityManager.current
        LaunchedEffect(msg, words) {
            if (msg == null) return@LaunchedEffect
            val time = maxOf(2200L, words.length * READING_MS)
            delay(reader?.calculateRecommendedTimeoutMillis(time, containsText = true) ?: time) // Android has a setting for more time
            app.toast = null
        }
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 130.dp).semantics(mergeDescendants = true) {
                liveRegion =
                    LiveRegionMode.Polite
            },
        ) {
            AnimatedVisibility(visible = msg != null, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    words,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF33334A)).padding(
                        horizontal = 16.dp,
                        vertical = 10.dp,
                    ),
                )
            }
        }
    }
}
