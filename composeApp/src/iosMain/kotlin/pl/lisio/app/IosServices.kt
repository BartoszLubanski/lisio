package pl.lisio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pl.lisio.app.data.KeyValueStore
import pl.lisio.app.platform.*
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance
import platform.AudioToolbox.AudioServicesPlaySystemSound
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSTimeZone
import platform.Foundation.NSUserDefaults
import platform.Foundation.localTimeZone
import platform.Foundation.secondsFromGMT
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityIsVoiceOverRunning
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * iOS implementation of the platform services.
 * Speech recognition on iOS (SFSpeechRecognizer) is still to be added;
 * until then speaking exercises use self-assessment.
 */
private class DefaultsStore(private val prefix: String = "") : KeyValueStore {
    private val d = NSUserDefaults.standardUserDefaults
    override fun getString(key: String): String? = d.stringForKey(prefix + key)

    /** `NSUserDefaults` does not report a failed write. */
    override fun putString(key: String, value: String): Boolean {
        d.setObject(value, forKey = prefix + key)
        return true
    }
    override fun remove(key: String) {
        d.removeObjectForKey(prefix + key)
    }
}

class IosServices : PlatformServices {
    override val name = "iOS"
    override val tts: Tts = IosTts()
    override val stt: SpeechInput = object : SpeechInput {
        override val available = false
        override fun setLanguage(tag: String) {}
        override fun listen(onResult: (List<String>?) -> kotlin.Unit) = onResult(null)
        override fun cancel() {}
    }
    override val storage: KeyValueStore = DefaultsStore()

    /** Still in the backup of the phone: move it to the Keychain before AI is shown in releases (#185). */
    override val secrets: KeyValueStore = DefaultsStore("secret-")
    override val reminders: Reminders = IosReminders()

    @OptIn(kotlin.experimental.ExperimentalNativeApi::class)
    override val debugBuild: Boolean = kotlin.native.Platform.isDebugBinary

    override val screenReader: Boolean get() = UIAccessibilityIsVoiceOverRunning()
    override val reducedMotion: Boolean get() = UIAccessibilityIsReduceMotionEnabled()

    override fun beep(ok: Boolean) {
        AudioServicesPlaySystemSound(if (ok) 1057u else 1053u)
    }
    override fun nowMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()
    override fun tzOffsetMillis(): Long = NSTimeZone.localTimeZone.secondsFromGMT * 1000L
}

private class IosTts : Tts {
    private val synth = AVSpeechSynthesizer()
    private var tag = "en-US"
    override var status by mutableStateOf(VoiceStatus.CHECKING)
        private set
    override val guide = VoiceGuide.IOS

    override fun setLanguage(tag: String) {
        this.tag = tag
        refresh()
    }

    override fun refresh() {
        status = if (AVSpeechSynthesisVoice.voiceWithLanguage(tag) != null) VoiceStatus.READY else VoiceStatus.MISSING_DATA
    }

    /** iOS has no link to its voice settings. */
    override fun openVoiceSettings() = false

    override fun speak(text: String, slow: Boolean, pitch: Float) {
        synth.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        val u = AVSpeechUtterance.speechUtteranceWithString(text)
        u.voice = AVSpeechSynthesisVoice.voiceWithLanguage(tag)
        u.rate = if (slow) 0.3f else 0.45f
        u.pitchMultiplier = pitch
        synth.speakUtterance(u)
    }

    override val speaking: Boolean get() = synth.speaking

    override fun stop() {
        synth.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
    }
}

private class IosReminders : Reminders {
    private val center = UNUserNotificationCenter.currentNotificationCenter()
    override val available = true

    override fun schedule(hour: Int, title: String, body: String, onResult: (allowed: Boolean) -> kotlin.Unit) {
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { granted, _ ->
            dispatch_async(dispatch_get_main_queue()) { onResult(granted) } // iOS answers on its own thread
            if (!granted) return@requestAuthorizationWithOptions
            val content = UNMutableNotificationContent()
            content.setTitle(title)
            content.setBody(body)
            val comps = NSDateComponents()
            comps.hour = hour.toLong()
            comps.minute = 0
            val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(comps, repeats = true)
            val req = UNNotificationRequest.requestWithIdentifier(ID, content, trigger)
            center.removePendingNotificationRequestsWithIdentifiers(listOf(ID))
            center.addNotificationRequest(req, withCompletionHandler = null)
        }
    }

    override fun cancel() {
        center.removePendingNotificationRequestsWithIdentifiers(listOf(ID))
    }

    companion object {
        const val ID = "daily-reminder"
    }
}
