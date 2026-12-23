package pl.lisio.app

import android.Manifest
import android.app.AlarmManager
import android.content.pm.ApplicationInfo
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import pl.lisio.app.platform.*
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Android implementation of the platform services. */
class AndroidServices(private val activity: MainActivity) : PlatformServices {
    private val ctx: Context = activity.applicationContext
    override val name = "Android"

    override val tts: Tts = AndroidTts(ctx)
    override val stt: SpeechInput = AndroidStt(activity)
    override val storage: KeyValueStore = PrefsStore(ctx)
    override val reminders: Reminders = AndroidReminders(activity)
    override val debugBuild: Boolean = (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private val tones = try { ToneGenerator(AudioManager.STREAM_MUSIC, 40) } catch (_: Exception) { null }

    override fun beep(ok: Boolean) {
        try { tones?.startTone(if (ok) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK, 150) } catch (_: Exception) {}
    }

    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun tzOffsetMillis(): Long = TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
}

private class AndroidTts(ctx: Context) : Tts {
    @Volatile private var ready = false
    @Volatile private var languageOk = true
    @Volatile private var tag = "en-US"
    private lateinit var engine: TextToSpeech

    init {
        engine = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                applyLanguage()
                ready = true
            }
        }
    }

    /** setLanguage returns >= 0 when the language is available; English falls back to the UK voice. */
    private fun applyLanguage() {
        var ok = engine.setLanguage(Locale.forLanguageTag(tag)) >= 0
        if (!ok && tag.startsWith("en")) ok = engine.setLanguage(Locale.UK) >= 0
        languageOk = ok
    }

    override val available: Boolean get() = languageOk

    override fun setLanguage(tag: String) {
        this.tag = tag
        if (ready) applyLanguage()
    }

    override fun speak(text: String, slow: Boolean, pitch: Float) {
        if (!ready) return
        engine.setSpeechRate(if (slow) 0.55f else 0.95f)
        engine.setPitch(pitch)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lis")
    }

    override val speaking: Boolean get() = ready && engine.isSpeaking

    override fun stop() { if (ready) try { engine.stop() } catch (_: Exception) {} }
}

private class AndroidStt(private val activity: MainActivity) : SpeechInput {
    private var recognizer: SpeechRecognizer? = null
    private var tag = "en-US"

    override fun setLanguage(tag: String) { this.tag = tag }

    override val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(activity)

    override fun listen(onResult: (List<String>?) -> kotlin.Unit) {
        val granted = ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            activity.requestPermission(Manifest.permission.RECORD_AUDIO) { ok -> if (ok) start(onResult) else onResult(null) }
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
            fun deliver(v: List<String>?) { if (!delivered) { delivered = true; onResult(v) } }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) { deliver(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)) }
                override fun onError(error: Int) { deliver(null) }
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
        activity.runOnUiThread { try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) {}; recognizer = null }
    }
}

private class PrefsStore(ctx: Context) : KeyValueStore {
    private val prefs = ctx.getSharedPreferences("lisio", Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
}

private class AndroidReminders(private val activity: MainActivity) : Reminders {
    override val available = true

    override fun schedule(hour: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) activity.requestPermission(Manifest.permission.POST_NOTIFICATIONS) {}
        val ctx = activity.applicationContext
        ctx.getSharedPreferences("lisio", Context.MODE_PRIVATE).edit()
            .putString("rem_title", title).putString("rem_body", body).apply()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pending(ctx))
    }

    override fun cancel() {
        val ctx = activity.applicationContext
        (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending(ctx))
    }

    private fun pending(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 1, Intent(ctx, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Shows the daily reminder notification. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("lisio", Context.MODE_PRIVATE)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Przypomnienia o nauce", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(prefs.getString("rem_title", "Czas na naukę z Lisio! 🦊"))
            .setContentText(prefs.getString("rem_body", "Twoje słówka czekają na powtórkę."))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(context).notify(1, n) } catch (_: SecurityException) {}
    }

    companion object { const val CHANNEL = "reminders" }
}
