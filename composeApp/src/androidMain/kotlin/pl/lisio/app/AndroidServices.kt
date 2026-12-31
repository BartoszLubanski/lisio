package pl.lisio.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import pl.lisio.app.data.KeyValueStore
import pl.lisio.app.platform.*
import pl.lisio.app.shared.R
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/** Asks for a permission and delivers the answer. */
typealias RequestPermission = (permission: String, onResult: (Boolean) -> kotlin.Unit) -> kotlin.Unit

/**
 * Android implementation of the platform services. The [activity] asks for permissions, because that needs a launcher registered before it
 * starts. [forTesters] = the build type `beta` of :androidApp.
 */
class AndroidServices(activity: ComponentActivity, requestPermission: RequestPermission, forTesters: Boolean = false) : PlatformServices {
    private val ctx: Context = activity.applicationContext
    override val name = "Android"

    override val tts: Tts = AndroidTts(activity)
    override val stt: SpeechInput = AndroidStt(activity, requestPermission)
    override val storage: KeyValueStore = PrefsStore(ctx, "lisio")

    /** Its file is left out of backups, see `res/xml` of :androidApp. */
    override val secrets: KeyValueStore = PrefsStore(ctx, "lisio-secrets")
    override val reminders: Reminders = AndroidReminders(activity, requestPermission)
    override val debugBuild: Boolean = (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    override val accounts: Accounts = if (debugBuild || forTesters) Accounts.ALL else Accounts.NONE

    private val accessibility = ctx.getSystemService(AccessibilityManager::class.java)

    /** TalkBack and similar; other accessibility services do not talk. */
    override val screenReader: Boolean get() = accessibility?.isTouchExplorationEnabled == true

    private val tones = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 40)
    } catch (_: Exception) {
        null
    }

    override fun beep(ok: Boolean) {
        try {
            tones?.startTone(if (ok) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK, 150)
        } catch (_: Exception) {}
    }

    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun tzOffsetMillis(): Long = TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
}

/**
 * Status for a [result] of [TextToSpeech.setLanguage]: 0 and more = a voice was found, maybe from another country.
 * Google's engine finds voices that are not downloaded too; they say nothing and are only marked in their [features].
 */
internal fun voiceStatus(result: Int, features: Set<String>): VoiceStatus = when {
    result >= TextToSpeech.LANG_AVAILABLE -> if (TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in features) {
        VoiceStatus.MISSING_DATA
    } else {
        VoiceStatus.READY
    }
    result == TextToSpeech.LANG_MISSING_DATA -> VoiceStatus.MISSING_DATA
    else -> VoiceStatus.NOT_SUPPORTED
}

/**
 * Sets the first voice that works: the course language, then British for English. Without any, one that can be
 * downloaded counts more than none.
 */
internal fun chooseVoice(tag: String, check: (Locale) -> VoiceStatus): VoiceStatus {
    val statuses = mutableListOf<VoiceStatus>()
    for (locale in listOfNotNull(Locale.forLanguageTag(tag), Locale.UK.takeIf { tag.startsWith("en") })) {
        val status = check(locale)
        if (status == VoiceStatus.READY) return status
        statuses += status
    }
    return if (VoiceStatus.MISSING_DATA in statuses) VoiceStatus.MISSING_DATA else VoiceStatus.NOT_SUPPORTED
}

private class AndroidTts(private val activity: ComponentActivity) : Tts {
    @Volatile private var ready = false

    @Volatile private var tag = "en-US"
    private var engine: TextToSpeech? = null

    /** Number of the newest engine: a late answer of an older one is ignored. */
    private var starts = 0

    override var status by mutableStateOf(VoiceStatus.CHECKING)
        private set
    override val guide = VoiceGuide.ANDROID

    init {
        start()
    }

    private fun start() {
        val start = ++starts
        ready = false
        engine?.shutdown()
        engine = TextToSpeech(activity.applicationContext) { result ->
            when {
                start != starts -> {}
                result == TextToSpeech.SUCCESS -> {
                    ready = true
                    applyLanguage()
                }
                else -> status = VoiceStatus.NOT_SUPPORTED
            }
        }
    }

    private fun applyLanguage() {
        val tts = engine ?: return
        status = chooseVoice(tag) { voiceStatus(tts.setLanguage(it), tts.voice?.features.orEmpty()) }
    }

    override fun setLanguage(tag: String) {
        this.tag = tag
        if (ready) applyLanguage()
    }

    /** A new engine also picks up a changed default one (e.g. Google instead of Samsung). */
    override fun refresh() {
        if (status.missing) start()
    }

    override fun openVoiceSettings(): Boolean {
        val install = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
        val settings = Intent("com.android.settings.TTS_SETTINGS")
        val ofEngine = engine?.defaultEngine?.let { Intent(install).setPackage(it) }
        // an engine that does not know the language has nothing to download: another one can be picked in the settings
        val screens = if (status == VoiceStatus.NOT_SUPPORTED) listOf(settings, ofEngine, install) else listOf(ofEngine, install, settings)
        return screens.filterNotNull().any { screen -> runCatching { activity.startActivity(screen) }.isSuccess }
    }

    override fun speak(text: String, slow: Boolean, pitch: Float) {
        val tts = engine
        if (!ready || tts == null) return
        tts.setSpeechRate(if (slow) 0.55f else 0.95f)
        tts.setPitch(pitch)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lis")
    }

    override val speaking: Boolean get() = ready && engine?.isSpeaking == true

    override fun stop() {
        if (ready) {
            try {
                engine?.stop()
            } catch (_: Exception) {}
        }
    }
}

private class AndroidStt(private val activity: ComponentActivity, private val requestPermission: RequestPermission) : SpeechInput {
    private var recognizer: SpeechRecognizer? = null
    private var tag = "en-US"

    override fun setLanguage(tag: String) {
        this.tag = tag
    }

    override val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(activity)

    override fun listen(onResult: (List<String>?) -> kotlin.Unit) {
        val granted = ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            requestPermission(Manifest.permission.RECORD_AUDIO) { ok -> if (ok) start(onResult) else onResult(null) }
            return
        }
        start(onResult)
    }

    private fun start(onResult: (List<String>?) -> kotlin.Unit) {
        activity.runOnUiThread {
            recognizer?.destroy()
            val r = SpeechRecognizer.createSpeechRecognizer(activity)
            recognizer = r
            var delivered = false
            fun deliver(v: List<String>?) {
                if (!delivered) {
                    delivered = true
                    onResult(v)
                }
            }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    deliver(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION))
                }
                override fun onError(error: Int) {
                    deliver(null)
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            }
            r.startListening(intent)
        }
    }

    override fun cancel() {
        activity.runOnUiThread {
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Exception) {}
            recognizer = null
        }
    }
}

private class PrefsStore(ctx: Context, name: String) : KeyValueStore {
    private val prefs = ctx.getSharedPreferences(name, Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)

    /** Written in the background without an answer; [flush] says whether it worked. */
    override fun putString(key: String, value: String): Boolean {
        prefs.edit().putString(key, value).apply()
        return true
    }
    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    /** Also writes what an earlier `apply` could not. */
    override fun flush(): Boolean = prefs.edit().commit()
}

private class AndroidReminders(private val activity: ComponentActivity, private val requestPermission: RequestPermission) : Reminders {
    override val available = true

    override fun schedule(hour: Int, title: String, body: String, onResult: (allowed: Boolean) -> kotlin.Unit) {
        val ctx = activity.applicationContext
        fun finish() {
            val allowed = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
            if (allowed) ReminderAlarm.start(ctx, hour, title, body)
            onResult(allowed)
        }
        val ask = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (ask) requestPermission(Manifest.permission.POST_NOTIFICATIONS) { finish() } else finish()
    }

    override fun cancel() = ReminderAlarm.stop(activity.applicationContext)
}

/** The next time the clock in [zone] shows [hour]:00, always after [now]. */
internal fun nextReminder(now: Long, hour: Int, zone: ZoneId): Long {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return generateSequence(today) { it.plusDays(1) }.map { it.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli() }.first { it > now }
}

/**
 * One alarm for the next reminder; every alarm sets the following one, so the hour is local in every time zone and after a clock change.
 * What is needed for that is saved outside the app state, because Android starts [ReminderReceiver] and [ReminderRestoreReceiver] without
 * the app.
 */
private object ReminderAlarm {
    private const val HOUR = "rem_hour"
    private const val TITLE = "rem_title"
    private const val BODY = "rem_body"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("lisio", Context.MODE_PRIVATE)
    private fun alarms(ctx: Context) = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun start(ctx: Context, hour: Int, title: String, body: String) {
        prefs(ctx).edit().putInt(HOUR, hour).putString(TITLE, title).putString(BODY, body).apply()
        setNext(ctx)
    }

    fun stop(ctx: Context) {
        prefs(ctx).edit().remove(HOUR).apply()
        alarms(ctx).cancel(pending(ctx))
    }

    /** Does nothing when the reminder is off. */
    fun setNext(ctx: Context) {
        val hour = prefs(ctx).getInt(HOUR, -1).takeIf { it in 0..23 } ?: return
        alarms(ctx).setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            nextReminder(System.currentTimeMillis(), hour, ZoneId.systemDefault()),
            pending(ctx),
        )
    }

    fun title(ctx: Context): String = prefs(ctx).getString(TITLE, null) ?: "Lisio"
    fun body(ctx: Context): String = prefs(ctx).getString(BODY, null).orEmpty()

    private fun pending(ctx: Context) = PendingIntent.getBroadcast(
        ctx,
        1,
        Intent(ctx, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/**
 * Android forgets alarms after a restart, and a fixed time is wrong after a change of the clock or the time zone: sets the reminder again.
 */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action in ACTIONS) ReminderAlarm.setNext(context)
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

/** Shows the daily reminder notification and sets the next one. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        ReminderAlarm.setNext(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Przypomnienia o nauce", NotificationManager.IMPORTANCE_DEFAULT))
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat
            .Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ReminderAlarm.title(context))
            .setContentText(ReminderAlarm.body(context))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(1, n)
        } catch (_: SecurityException) {}
    }

    companion object {
        const val CHANNEL = "reminders"
    }
}
