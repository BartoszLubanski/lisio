package pl.lisio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import kotlinx.serialization.json.Json
import org.jetbrains.skia.EncodedImageFormat
import pl.lisio.app.account.AuthRepository
import pl.lisio.app.data.KeyValueStore
import pl.lisio.app.data.Store
import pl.lisio.app.logic.EarlierMistake
import pl.lisio.app.logic.Effort
import pl.lisio.app.logic.Ex
import pl.lisio.app.logic.Grade
import pl.lisio.app.logic.LessonMode
import pl.lisio.app.logic.Memory
import pl.lisio.app.logic.Postponed
import pl.lisio.app.logic.QuietSkill
import pl.lisio.app.model.Course
import pl.lisio.app.model.CourseCatalog
import pl.lisio.app.model.CourseInfo
import pl.lisio.app.model.CoursePlan
import pl.lisio.app.model.PlannedLevel
import pl.lisio.app.platform.*
import pl.lisio.app.sync.Sync
import pl.lisio.app.ui.*
import pl.lisio.app.ui.Feedback
import pl.lisio.app.ui.LessonStart
import pl.lisio.app.ui.LessonViewModel
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNotNull

/** Draws screens with the real course [info] off-screen; the pictures land in `composeApp/build/screens`. */
abstract class ScreenShots(private val info: CourseInfo = CourseCatalog.default) {
    protected class FakeServices(
        private val heard: String? = null,
        voice: VoiceStatus = VoiceStatus.READY,
        guide: VoiceGuide = VoiceGuide.ANDROID,
    ) : PlatformServices {
        override val name = "Test"
        override var screenReader = false
        override var reducedMotion = false
        override var signInPage: SignInPage? = null
        override var accounts = Accounts.ALL
        var voice by mutableStateOf(voice)
        override val tts = object : Tts {
            override val status get() = this@FakeServices.voice
            override val guide = guide
            override fun refresh() {}
            override fun openVoiceSettings() = false
            override val speaking = false
            override fun setLanguage(tag: String) {}
            override fun speak(text: String, slow: Boolean, pitch: Float) {
                spoken += text
            }
            override fun stop() {}
        }
        override val stt = object : SpeechInput {
            override val available = heard != null
            override fun setLanguage(tag: String) {}
            override fun listen(onResult: (List<String>?) -> kotlin.Unit) = onResult(heard?.let(::listOf))
            override fun cancel() {}
        }
        val saved = mutableMapOf<String, String>()

        /** Nothing can be saved; [writesLater] = the store answers like Android, where only `flush` tells. */
        var diskFull = false
        var writesLater = false
        override val storage = object : KeyValueStore {
            override fun getString(key: String) = saved[key]
            override fun putString(key: String, value: String): Boolean {
                if (!diskFull) saved[key] = value
                return writesLater || !diskFull
            }
            override fun remove(key: String) {
                saved.remove(key)
            }
            override fun flush() = !diskFull
        }
        val savedSecrets = mutableMapOf<String, String>()
        override val secrets = object : KeyValueStore {
            override fun getString(key: String) = savedSecrets[key]
            override fun putString(key: String, value: String): Boolean {
                savedSecrets[key] = value
                return true
            }
            override fun remove(key: String) {
                savedSecrets.remove(key)
            }
        }

        /** Hour of the scheduled reminder, null = none. */
        var reminder: Int? = null
        var remindersAvailable = false
        var notificationsAllowed = true
        override val reminders = object : Reminders {
            override val available get() = remindersAvailable
            override fun schedule(hour: Int, title: String, body: String, onResult: (allowed: Boolean) -> kotlin.Unit) {
                if (notificationsAllowed) reminder = hour
                onResult(notificationsAllowed)
            }
            override fun cancel() {
                reminder = null
            }
        }
        override var debugBuild = false
        val spoken = mutableListOf<String>()
        var beeps = 0
        override fun beep(ok: Boolean) {
            beeps++
        }

        /** Moves the clock, e.g. to the next day. */
        var clockShift = 0L

        /** Stops the clock at this time, so that a screen looks the same on every day. */
        var stoppedAt: Long? = null
        override fun nowMillis() = (stoppedAt ?: System.currentTimeMillis()) + clockShift
        override fun tzOffsetMillis() = 0L
    }

    protected val course: Course = course("A1")

    protected fun course(level: String): Course = info.file(level)!!.let { path ->
        val f = listOf("src/commonMain/composeResources/$path", "composeApp/src/commonMain/composeResources/$path").map(::File).first {
            it
                .exists()
        }
        Json { ignoreUnknownKeys = true }.decodeFromString(Course.serializer(), f.readText())
    }

    /** The plan of [level] in the course [id]. */
    protected fun planned(id: String = "de", level: String = "A1") = CourseCatalog.planned.first { it.course == id && it.level == level }

    protected fun plan(level: PlannedLevel): CoursePlan =
        listOf("src/commonMain/composeResources/${level.file}", "composeApp/src/commonMain/composeResources/${level.file}")
            .map(::File)
            .first { it.exists() }
            .let { Json.decodeFromString(CoursePlan.serializer(), it.readText()) }

    protected val out = File(if (File("composeApp").isDirectory) "composeApp/build/screens" else "build/screens").apply { mkdirs() }

    protected fun app(
        theme: String = ThemeMode.LIGHT,
        heard: String? = null,
        services: FakeServices = FakeServices(heard),
        auth: AuthRepository? = null,
        sync: ((Store) -> Sync)? = null,
        rnd: Random = Random.Default,
    ): AppController {
        val store = Store(services)
        store.update { it.copy(onboarded = true, theme = theme) }
        return AppController(services, store, info, course, auth, sync?.invoke(store), rnd = rnd)
    }

    /** Renders [content] until resources and entry animations settle and saves the picture. */
    protected fun shot(
        name: String,
        theme: String = ThemeMode.LIGHT,
        width: Int = 420,
        height: Int = 900,
        font: Float = 1f,
        click: Offset? = null,
        midway: (() -> kotlin.Unit)? = null,
        content: @Composable () -> kotlin.Unit,
    ) {
        val scene = TestScene(width, height, Density(1f, font)) {
            LisTheme(theme) { Box(Modifier.fillMaxSize().background(C.Ground)) { content() } }
        }
        try {
            var image = scene.render(0)
            click?.let {
                for (frame in 1..25) {
                    Thread.sleep(6)
                    scene.render(frame * 1_000_000L)
                } // texts load first
                scene.click(it)
            }
            midway?.let {
                for (frame in 1..25) {
                    Thread.sleep(6)
                    scene.render(frame * 1_000_000L)
                }
                it()
            }
            for (frame in 1..25) {
                Thread.sleep(6)
                image = scene.render(frame * 60_000_000L)
            }
            File(out, "$name.png").writeBytes(assertNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
        } finally {
            scene.close()
        }
    }

    /**
     * Real window sizes in dp: small phone, Galaxy S24, large phone, small and large tablet, tablet held sideways or laptop, browser window
     * on a full HD and on a 2.5K monitor (#207).
     */
    protected enum class Device(val w: Int, val h: Int) {
        SMALL(320, 568),
        S24(360, 780),
        LARGE(412, 915),
        TABLET(600, 960),
        BIG_TABLET(800, 1280),
        WIDE(1280, 800),
        FULL_HD(1920, 950),
        BIG_MONITOR(2560, 1305),
    }

    protected fun device(name: String, d: Device, theme: String, font: Float = 1f, content: @Composable () -> kotlin.Unit) =
        shot("device-$name-${d.name.lowercase()}-$theme${if (font > 1f) "-font" else ""}", theme, d.w, d.h, font) {
            WindowFrame { content() }
        }

    /** A learner in the middle of the course: some words are strong, some fade, some tasks were put off. */
    protected fun busy(theme: String): AppController = busy(app(theme))

    protected fun busy(learner: AppController): AppController = learner.also { a ->
        val now = minOf(19, course.units.lastIndex) // a course in beta has only a few units
        val lessons = (0 until now).flatMap { ui -> (0 until LESSONS_PER_UNIT).map { ui to it } } + (0..2).map { now to it }
        a.store.update { st ->
            st.copy(
                done = lessons.mapTo(mutableSetOf()) { (ui, l) -> Memory.lessonKey(course, ui, l) },
                dayXp = 8,
                xp = 12450,
                streak = 23,
                lessons = 117,
                sessions = 140,
            )
        }
        a.store.update { start ->
            course.units.take(now + 1).flatMap { it.words }.foldIndexed(start) { i, before, w ->
                (0..i % 4).fold(before) { st, n ->
                    Memory
                        .answer(st, w.id, Grade.GOOD, Effort.RECALL, a.now() - (30 - n * 6 - i % 7) * Memory.DAY)
                        .state
                }
            }
        }
        val putOff = course.units[minOf(3, now)].words.take(4).map { it.id }
        a.store.update { st ->
            Postponed.add(
                putOff.take(3).fold(st) { s, key -> Postponed.add(s, QuietSkill.LISTEN, key) },
                QuietSkill.SPEAK,
                putOff[3],
            )
        }
    }

    /** Draws a screen at the sizes that differ most, in the dark theme and with a larger font. */
    protected fun everywhere(name: String, content: @Composable (AppController) -> kotlin.Unit) {
        val light = busy(ThemeMode.LIGHT)
        val dark = busy(ThemeMode.DARK)
        for (d in listOf(Device.SMALL, Device.S24, Device.BIG_TABLET, Device.WIDE)) device(name, d, ThemeMode.LIGHT) { content(light) }
        device(name, Device.S24, ThemeMode.DARK) { content(dark) }
        device(name, Device.SMALL, ThemeMode.LIGHT, font = 1.5f) { content(light) }
    }

    /** A lesson with chosen tasks, not on the path of [app]. */
    protected fun lessonOf(app: AppController, steps: List<Ex>, mode: LessonMode): LessonViewModel = app.graph.lesson(
        LessonStart(steps, mode),
        app,
    )

    /** Answers the current step the way the screens do. */
    protected fun answer(lc: LessonViewModel, ok: Boolean) {
        val ex = lc.current
        when {
            ex is Ex.Match -> {
                ex.pairs.forEach { lc.markMatch(it.id, true) }
                lc.submit(true, markKey = false)
                lc.next()
            }
            ex.isCard -> lc.cardNext()
            else -> {
                lc.submit(ok, soft = ex is Ex.Sq || ex is Ex.TextQuestion || ex is Ex.Speak)
                if (lc.feedback != null) lc.next()
            }
        }
    }
}

// what the tests ask a lesson about most often
val LessonViewModel.stepId: Int get() = state.value.stepId
val LessonViewModel.current: Ex get() = state.value.current
val LessonViewModel.queue: List<Ex> get() = state.value.lesson.queue
val LessonViewModel.mode: LessonMode get() = state.value.mode
val LessonViewModel.correct: Int get() = state.value.correct
val LessonViewModel.hearts: Int get() = state.value.hearts
val LessonViewModel.heartsOn: Boolean get() = state.value.heartsOn
val LessonViewModel.outOfHearts: Boolean get() = state.value.outOfHearts
val LessonViewModel.feedback: Feedback? get() = state.value.feedback
val LessonViewModel.earlierMistake: EarlierMistake? get() = state.value.earlierMistake
