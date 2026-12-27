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
| Storage | `storage` (`KeyValueStore`): `getString`, `putString`, `remove`, `flush` | saving `AppState` |
| Secrets | `secrets`, also a `KeyValueStore` | what must stay on this device: the login, the id of the installation, the API key ([05 §5](05-data-and-state.md#5-local-data-privacy)) |
| Reminders | `Reminders`: `available`, `schedule(hour, title, body, onResult)`, `cancel()` | daily notification |
| Sound | `beep(ok)` | short signal after an answer |
| Account | `accounts` (`ALL`, `SIGN_IN`, `NONE`), `signInPage` | what this build offers around the account, and the form of the web page |
| Kind of build | `debugBuild` | features that are not ready for a release (AI) |
| Keyboard | `hasKeyboard` | showing the shortcuts of a lesson |
| Accessibility settings | `screenReader`, `reducedMotion` | not talking over a screen reader, stopping endless animations ([08 §7](08-ui-and-design-system.md#7-accessibility)) |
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
| `INTERNET` | account, AI | — (normal) |
| `RECORD_AUDIO` | speech recognition | on the first tap of the microphone |
| `POST_NOTIFICATIONS` | reminders (API 33+) | when reminders are turned on |
| `RECEIVE_BOOT_COMPLETED` | reminders after a phone restart | — (normal) |

The `<queries>` section declares the TTS and speech recognition services, because Android hides them from the app otherwise.

### Known Android gaps

| # | Problem | Solution |
|---|---|---|
| 1 | ~~Reminders disappear after a phone restart~~ | ✅ `ReminderRestoreReceiver` (#173) |
| 2 | `AndroidServices` holds a reference to the activity | safe today thanks to `configChanges` in the manifest; target: services on `applicationContext`; permission requests already come through a separate function |
| 3 | The TTS engine is shut down only when a new one replaces it | shut it down in `onDestroy` too |
| 4 | ~~`allowBackup="true"` includes the API key~~ | ✅ backup rules, see [05](05-data-and-state.md#5-local-data-privacy) (#185) |
| 5 | ~~Release without R8~~ | ✅ smaller and without unused resources, see [10](10-build-and-release.md#android-google-play) (#236) |
| 6 | ~~Temporary icon~~ | ✅ adaptive icon with the fox and a monochrome version (#89) |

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
| 4 | Secrets are in `NSUserDefaults` | move them to the Keychain before the account or AI is shown in releases, see [05](05-data-and-state.md#5-local-data-privacy) |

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
| Page | `index.html` loads `importmap-loader.js` and `Lisio-composeApp.mjs`, `main.kt` draws the app into `#app` with `ComposeViewport` | all paths are relative, so the app also works in a folder of a site; `translate="no"`, because a translated page would give the answers away |
| First visit | the fox and a progress bar from `index.html`, removed by `main.kt` when the texts and the font of the first screen are ready (#200) | the same page explains in Polish that the browser is too old (no WasmGC), has no WebGL 2, or that the download failed. Its texts are in the page, because the string resources are not loaded yet |
| Build | `browser(bundler = KotlinBrowserBundler.NONE)`: no webpack | experimental in Kotlin 2.5. The build downloads Node.js and Binaryen, and two npm packages that kotlinx-datetime and Ktor ask for; their checksums are in `kotlin-js-store/wasm/package-lock.json` |
| Storage | `localStorage`, keys start with `lisio/`, secrets with `lisio-secrets/` | written at once; a full or forbidden storage is reported like a full disk |
| One tab | `OneTab`: a Web Lock held by the tab that uses the progress; a second tab shows "Lisio jest już otwarte" with a button that takes the learning over | the owner also leaves its number under `lisio-tab`, and only the owner may save: an old tab coming back to the front would otherwise save yesterday's progress before it notices |
| Text-to-speech | `WebTts`: `speechSynthesis`, voices of the system and the browser's own; `bestVoice` (tested in `commonTest`) picks one by country, then quality, and never one of another language | the list of voices loads in the background, `CHECKING` lasts at most 3 s; the steps are text and suggest Chrome or Edge, which have their own voices |
| Speech recognition | `WebSpeechInput`: `SpeechRecognition` where the browser has it | Firefox has none; when the browser refuses it or has no connection, `available` turns false and the exercises use self-assessment |
| Sound | `jsBeep`: the same tones as on desktop, Web Audio | |
| Back | `WebBack` and `PageHistory` (tested in `commonTest`): while a screen or a sheet can be closed, up to three extra entries of the page lie on top of the history, and leaving one means "back"; Esc does the same | browsers skip entries added without a touch, so one is added per touch; after three times "back" without a touch the page is left. On Home, back leaves the page at once |
| Fonts | Nunito, and `lisio_symbols.ttf` for →, ✓ and ʌ, which Nunito does not have (`SymbolsFont` in `main.kt`) | Compose downloads missing characters from `fonts.gstatic.com`, so Google would learn who is learning. `FontCoverageTest` fails for a character without a font; draw it in `scripts/make_symbols_font.py` |
| Text fields | `jsRepairTextFields` repairs two faults of Compose 1.13: it writes `autocorrect="on"` although the app asks for `autoCorrectEnabled = false` (the keyboard of a phone then corrected misspelled answers), and it can put the cursor behind the end of the text, which stopped the whole app | check after every upgrade of Compose whether they are still needed |
| Signing in | `WebSignIn` (`SignInPage`): a `<dialog>` with real fields from the template in `index.html`, over the app. The rules, texts and messages stay in `SignInScreen` (#214) | browsers and password managers do not see fields drawn by Compose, and letters typed right after Tab could land in the field before. Test it on `localhost` with `?debug` and an own `fetch`, never with an account in the real project |
| On-screen keyboard | `index.html` gives the app the height of the visible part of the page (`visualViewport`), so "Sprawdź" stays above the keyboard | |
| Keyboard | shortcuts are shown when the device has a mouse (`hasKeyboard`) | |
| Reminders | `available = false` | a page cannot wake itself up; the onboarding skips the question |
| `debugBuild` | only on `localhost` with `?debug` in the address | a published page always behaves like a release |
| `accounts` | `SIGN_IN` on the published page: it signs in and sets a new password, but offers no new account (#241) | the page is for everybody, the accounts are for testers of the app. A hidden button is not a lock: the web key is public, so creating accounts is closed only in the Firebase console |

### First visit

Measured on the production build (#200) in Chrome 147 on an Android emulator, with an empty cache and simulated connections. 16 files, **5.5 MB** compressed with gzip (15.4 MB unpacked):
Skia 3.1 MB, the app 1.9 MB, Nunito 0.3 MB, the English course 0.1 MB. Pictures are loaded when a screen shows them.

| Connection | Processor | The fox | The app |
|---|---|---|---|
| 100 Mbit/s, 20 ms | normal | 0.1 s | 1.6 s |
| 20 Mbit/s, 50 ms | 4 times slower | 0.2 s | 3.9 s |
| 5 Mbit/s, 100 ms | 4 times slower | 0.3 s | 10.6 s |

### Known web gaps

| # | Problem | Solution |
|---|---|---|
| 1 | Safari deletes the progress of a site that was not visited for 7 days | an account keeps the progress ([05 §7](05-data-and-state.md#7-sync-with-the-account)), for testers of the app, who can sign in on the page (#241); the README says so |
| 2 | Not tried on real devices with Safari or Firefox, only in Chrome | open it on an iPhone and in Firefox (#201); until then the README calls it a trial version |
| 3 | Letters that arrive every 20 ms can change places (Compose 1.13); every 85 ms they are right, also on a processor slowed down four times | nobody types that fast, but programs that type for people do; try again after an upgrade |
| 4 | ~~Sign-in form: password managers do not see the fields~~ | ✅ real fields of the page (#214). The question about the password when deleting the account is still drawn by Compose, so there it has to be typed |

## 6. Adding a new platform service

A step-by-step guide is in [11](11-guides.md#new-platform-service). In short:

1. an interface in `platform/` (with `available` if the service may be missing),
2. a field in `PlatformServices`,
3. implementations in `AndroidServices`, `IosServices`, `DesktopServices` and `WebServices` (even an "unavailable" one),
4. a fake implementation for tests (`FakeServices` in `desktopTest/ScreenShots.kt`),
5. an exercise variant without the service.

## 7. Target direction

- **Split `PlatformServices` into separate interfaces injected where needed** (`Tts` into the lesson ViewModel, `Reminders` into the profile), instead of the whole object everywhere.
- **`Clock`** as a separate interface (`now(): Instant`, `timeZone(): TimeZone`) from `kotlinx-datetime`, instead of `nowMillis` and `tzOffsetMillis`.
- **Permissions as state**: `PermissionState` (unknown / granted / denied / permanently denied), so the UI can show "enable the microphone in settings".
