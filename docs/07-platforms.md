# 07. Platforms

Common code talks to the system **only** through the `PlatformServices` interface
([`platform/Platform.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/platform/Platform.kt)).
Each platform provides an implementation and passes it to `App(platform)`.
The only exception is `PlatformBackHandler`, done with `expect/actual` because it is a composable.

### Minimum system versions

| Platform | Oldest supported | Set in |
|---|---|---|
| Android | 12 (API 31) | `android-minSdk` in [`libs.versions.toml`](../gradle/libs.versions.toml) |
| iOS | 18 | the Xcode project, once it is in the repository (#142) |
| Windows, macOS, Linux | Windows 10, macOS 13 on Apple silicon, Ubuntu 20.04 | the minimum of Compose Multiplatform 1.13 |
| Web | Chrome 119, Firefox 120, Safari 18.2 | the minimum of Kotlin/Wasm |

Why these versions and when they change: [ADR-0014](adr/0014-minimum-system-versions.md).

## 1. The `PlatformServices` contract

| Service | Interface | Used for |
|---|---|---|
| Text-to-speech | `Tts`: `status`, `available`, `setLanguage(tag)`, `refresh()`, `openVoiceSettings()`, `opensVoiceSettings`, `guide`, `speak(text, slow, pitch)`, `speaking`, `stop()` (language from the course `LanguageProfile`) | reading words, sentences, stories (different voices via `pitch`) |
| Speech recognition | `SpeechInput`: `available`, `listen(onResult)`, `cancel()` | "Say it out loud" exercise, speaking practice |
| Storage | `KeyValueStore`: `getString`, `putString` | saving `AppState` |
| Reminders | `Reminders`: `available`, `schedule(hour, title, body, onResult)`, `cancel()` | daily notification |
| Sound | `beep(ok)` | short signal after an answer |
| Keyboard | `hasKeyboard` | showing the shortcuts of a lesson |
| Time | `nowMillis()`, `tzOffsetMillis()` | reviews, day streak |

**Rule:** if a service is not available, `available = false` and the common code switches the exercise to a variant without it
(dictation → typing, speaking → self-assessment / building). The app must never get stuck on a missing service.

**Missing voice (#109).** `Tts.status` is `CHECKING`, `READY`, `MISSING_DATA` (the voice has to be downloaded) or `NOT_SUPPORTED`
(no speech engine, or it does not know the language). It is Compose state, so screens change as soon as a voice appears. For the last two
Home shows a message that can be closed (remembered per course), the profile keeps a row with the same button, and lessons show a crossed-out
speaker that explains what to do. The button calls `openVoiceSettings()`; where it returns `false`, the learner gets the steps for the
platform (`guide`) as text. `App` calls `refresh()` every time the learner comes back to the app.

## 2. Android

Code: [`androidMain/`](../composeApp/src/androidMain/kotlin/pl/lisio/app/) with a [manifest](../composeApp/src/androidMain/AndroidManifest.xml) of what the
services need (permissions, queries, the reminder receiver). The application itself is a separate module, [`androidApp/`](../androidApp/src/main/), with
`MainActivity`, the icon, the theme and its own [manifest](../androidApp/src/main/AndroidManifest.xml). The build merges both manifests.

The class name `pl.lisio.app.ReminderReceiver` must not change: alarms set by an older version point to it.

| Service | Implementation | Notes |
|---|---|---|
| Text-to-speech | `TextToSpeech`, locale of the course (`en-US` with fallback `UK`, `es-ES`), rate 0.95 / 0.55 | `setLanguage` alone is not enough: Google's engine accepts languages whose voice is not downloaded and then stays silent, so a voice with the `notInstalled` feature also counts as `MISSING_DATA`. `openVoiceSettings()` opens the engine's download screen, or the system text-to-speech settings (#41, #109) |
| Speech | `SpeechRecognizer`, course locale (`EXTRA_LANGUAGE`), up to 5 results | asks for `RECORD_AUDIO` on first use via the `RequestPermission` function that `MainActivity` passes in |
| Storage | `SharedPreferences("lisio")` | |
| Reminders | `AlarmManager.setAndAllowWhileIdle` + `ReminderReceiver` → `NotificationCompat` (channel `reminders`) | one alarm at a time, each sets the next one, so the hour stays local; `ReminderRestoreReceiver` sets it again after a restart, an app update and a change of the clock or time zone (#173); asks for `POST_NOTIFICATIONS` (API 33+), refused = the switch goes back to off |
| Sound | `ToneGenerator` | |

### Permissions

| Permission | Why | When we ask |
|---|---|---|
| `INTERNET` | AI | — (normal) |
| `RECORD_AUDIO` | speech recognition | on the first tap of the microphone |
| `POST_NOTIFICATIONS` | reminders (API 33+) | when reminders are turned on |
| `RECEIVE_BOOT_COMPLETED` | reminders after a phone restart | — (normal) |

The `<queries>` section declares the TTS and speech recognition services, because Android hides them from the app otherwise.

### Known Android gaps

| # | Problem | Solution |
|---|---|---|
| 1 | ~~Reminders disappear after a phone restart~~ | ✅ `ReminderRestoreReceiver` (#173) |
| 2 | `AndroidServices` holds a reference to the activity | safe today thanks to `configChanges` in the manifest; target: services on `applicationContext`; permission requests already come through a separate function |
| 3 | The TTS engine is never shut down (`shutdown`) | shut it down in `onDestroy` |
| 4 | ~~`allowBackup="true"` includes the API key~~ | ✅ backup rules, see [05](05-data-and-state.md#5-local-data-privacy) (#185) |
| 5 | Release without R8 (`isMinifyEnabled = false`) | enable minification and rules for kotlinx.serialization and Ktor before release |
| 6 | Temporary icon (vector) | adaptive icon (foreground + background) and a monochrome icon |

## 3. iOS

Code: [`iosMain/`](../composeApp/src/iosMain/kotlin/pl/lisio/app/), Swift: [`iosApp/iosApp/`](../iosApp/iosApp/).

| Service | Implementation | Notes |
|---|---|---|
| Text-to-speech | `AVSpeechSynthesizer`, voice for the course locale, rate 0.45 / 0.3 | `MISSING_DATA` without a voice for the language; iOS has no link to its voice settings, so the steps are text |
| Speech | **none** (`available = false`) | speaking exercises use self-assessment |
| Storage | `NSUserDefaults` | |
| Reminders | `UNUserNotificationCenter`, `UNCalendarNotificationTrigger` (daily on the hour) | asks for permission when turned on |
| Sound | `AudioServicesPlaySystemSound` (1057 / 1053) | |
| Back | none (empty `PlatformBackHandler`) | closing with the ✕ button in the app |

### Running (requires a Mac)

There is **no Xcode project** in the repository, only Swift files. Procedure from the [README](../README.md#ios-requires-a-mac):
generate an empty KMP project (kmp.jetbrains.com, "Share UI"), copy `iosApp` with its `.xcodeproj`, replace the Swift files, add the entries from
[`Info.plist.additions.txt`](../iosApp/iosApp/Info.plist.additions.txt).
**Roadmap task:** add a complete Xcode project to the repository so iOS builds reproducibly (and in CI on a macOS runner).

### Known iOS gaps

| # | Problem | Solution |
|---|---|---|
| 1 | No speech recognition | `SFSpeechRecognizer` + `AVAudioEngine`, `en-US`; the `NSMicrophoneUsageDescription` and `NSSpeechRecognitionUsageDescription` entries are prepared |
| 2 | No back gesture | when upgrading Compose Multiplatform, check support for the edge swipe gesture on iOS and wire it into `PlatformBackHandler` |
| 3 | No Xcode project | see above |

## 4. Desktop

Target `jvm("desktop")`, source set `desktopMain` (#22). Run with `./gradlew :composeApp:run`.

| Element | Implementation | Notes |
|---|---|---|
| Window | `main.kt`: `application { Window(…) }`, 480 × 860 | Esc is the back button (`DesktopBack`, `actual PlatformBackHandler`); in an unfinished task it asks first (#152) |
| Storage | `FileKeyValueStore`: one file per key in `%APPDATA%\Lisio`, `~/Library/Application Support/Lisio` or `~/.local/share/lisio` | written to a temporary file first (#23) |
| One window | `InstanceLock`: a lock on `lisio.lock` in the data folder; a second Lisio only shows "Lisio jest już otwarte" | two would overwrite each other's progress (#172) |
| Text-to-speech | `DesktopTts`: Windows System.Speech via PowerShell, macOS `say`, Linux `espeak-ng` | a voice for the course language is looked up in the background, again when the window gets the focus while it is missing; the steps are text (Windows: Settings → Time & language → Speech) |
| Sound | `Tones`: generated tones (javax.sound) | |
| Speech recognition, reminders | not available | exercises use self-assessment |
| Layout and keys | two-column Home and lesson from 1000 dp; other screens put a picture on the left or keep cards at most 760 dp wide, long texts 640 dp (`App.kt`, `ui/WideLayout.kt`, `ui/Illustrated.kt`); Enter = check / continue, 1–4 = options, Esc = back (`handleLessonKey`) | matching and sentence building still need the mouse |
| `debugBuild` | system property `lisio.debug=true` | false by default, so desktop behaves like a release build |
| Tests | `./gradlew :composeApp:desktopTest` runs `commonTest` on the JVM | also run by the pre-push hook |

## 5. Web

Target `wasmJs`, source set `wasmJsMain` (#198), roadmap stage 4, [ADR-0010](adr/0010-target-platforms.md). Run with `./gradlew :composeApp:wasmJsBrowserDevelopmentRun`. Compose on Wasm is in beta.

| Element | Implementation | Notes |
|---|---|---|
| Page | `index.html` loads `importmap-loader.js` and `Lisio-composeApp.mjs`, `main.kt` draws the app with `ComposeViewport` | all paths are relative, so the app also works in a folder of a site |
| Build | `browser(bundler = KotlinBrowserBundler.NONE)`: no webpack | experimental in Kotlin 2.5. The build downloads Node.js and Binaryen, and two npm packages that kotlinx-datetime and Ktor ask for; their checksums are in `kotlin-js-store/wasm/package-lock.json` |
| Storage | `localStorage`, keys start with `lisio/`, secrets with `lisio-secrets/` | written at once; a full or forbidden storage is reported like a full disk |
| One tab | `OneTab`: a Web Lock held by the tab that uses the progress; a second tab shows "Lisio jest już otwarte" with a button that takes the learning over | the owner also leaves its number under `lisio-tab`, and only the owner may save: an old tab coming back to the front would otherwise save yesterday's progress before it notices |
| Text-to-speech | `WebTts`: `speechSynthesis`, voices of the system and the browser's own; `bestVoice` (tested in `commonTest`) picks one by country, then quality, and never one of another language | the list of voices loads in the background, `CHECKING` lasts at most 3 s; the steps are text and suggest Chrome or Edge, which have their own voices |
| Speech recognition | `WebSpeechInput`: `SpeechRecognition` where the browser has it | Firefox has none; when the browser refuses it or has no connection, `available` turns false and the exercises use self-assessment |
| Sound | `jsBeep`: the same tones as on desktop, Web Audio | |
| Back | `WebBack`: while a screen or a sheet can be closed, one more entry of the page is kept in the history, and leaving it means "back"; Esc does the same | on Home, back leaves the page |
| Keyboard | shortcuts are shown when the device has a mouse (`hasKeyboard`) | |
| Reminders | `available = false` | a page cannot wake itself up; the onboarding skips the question |
| `debugBuild` | only on `localhost` with `?debug` in the address | a published page always behaves like a release |

## 6. Adding a new platform service

A step-by-step guide is in [11](11-guides.md#new-platform-service). In short:

1. an interface in `platform/` (with `available` if the service may be missing),
2. a field in `PlatformServices`,
3. implementations in `AndroidServices` and `IosServices` (even an "unavailable" one),
4. a fake implementation for tests (`FakePlatformServices` in `commonTest`),
5. an exercise variant without the service.

## 7. Target direction

- **Split `PlatformServices` into separate interfaces injected where needed** (`Tts` into the lesson ViewModel, `Reminders` into the profile), instead of the whole object everywhere.
- **`Clock`** as a separate interface (`now(): Instant`, `timeZone(): TimeZone`) from `kotlinx-datetime`, instead of `nowMillis` and `tzOffsetMillis`.
- **Permissions as state**: `PermissionState` (unknown / granted / denied / permanently denied), so the UI can show "enable the microphone in settings".
