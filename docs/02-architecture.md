# 02. Architecture

This document describes **how things are today**, **what does not scale**, and **where we are heading**, including the order of changes.
The decisions behind the architecture are recorded as [ADRs](adr/README.md).

---

## 1. Current state

### Technology stack

| Area | Technology | Version |
|---|---|---|
| Language | Kotlin Multiplatform | 2.5.0 |
| UI | Compose Multiplatform (Material 3) | 1.13.0 |
| Serialization | kotlinx.serialization (JSON) | 1.13.0 |
| Concurrency | kotlinx.coroutines | 1.11.0 |
| HTTP | Ktor Client (OkHttp on Android and desktop, Darwin on iOS, JS on the web) | 3.6.3 |
| Build | Gradle 9.5.1, AGP 9.1.1, version catalog `gradle/libs.versions.toml` | how the versions depend on each other: [10](10-build-and-release.md#dependency-updates) |
| Android | minSdk 31, targetSdk 36, compileSdk 37, JVM 17 | minimum versions of all platforms: [07](07-platforms.md#minimum-system-versions) |
| iOS | iosArm64, iosSimulatorArm64; static framework `ComposeApp` | iosX64 (Intel simulator) dropped: Compose no longer publishes it |
| Desktop | `jvm("desktop")` | runs from Gradle; installers come later (#25), see [07](07-platforms.md#4-desktop) |
| Web | `wasmJs { browser() }` without webpack, Compose on Wasm (beta) | [published](https://bartoszlubanski.github.io/lisio/) from CI, see [07](07-platforms.md#5-web) |
| Accounts and sync | Firebase Authentication and Cloud Firestore through their web API, no SDK | [ADR-0011](adr/0011-backend-accounts-and-sync.md) |

Versions live in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml).

### Structure

Three Gradle modules (#151, #322):

- `:core:domain`: how the app teaches: the model of a course, the learning rules, the saved progress with its migrations. Pure Kotlin for all
  platforms. It has no dependency on Compose, Ktor or a platform, so code that needs them does not compile there.
- `:composeApp`: the rest of the shared code: screens, account, sync, and the platforms. For Android it is a library (namespace `pl.lisio.app.shared`).
- `:androidApp`: the Android application and nothing else: `MainActivity`, launcher icon, theme, `applicationId` and version.
  AGP 9 does not allow the application plugin in a multiplatform module. The other platforms do not need such a module.

```
androidApp/src/main/            MainActivity, launcher icon, theme, application manifest
core/domain/src/
├─ commonMain/kotlin/pl/lisio/app/
│  ├─ model/                    content models, course catalog, content IDs and the content validator
│  ├─ data/                     AppState (all progress), migrations, merging of two devices, KeyValueStore (what the storage has to offer)
│  └─ logic/                    the learning engine:
│                               Exercises (steps, lesson generator), LessonState (rules of a lesson), Memory, Skill, Planner,
│                               Journal, Placement, Exam, Mastery, Streak, SentenceCheck, Mistakes, OwnText, Situations…
└─ commonTest/                  rules: memory, planner, answer checking, migrations, merging…
composeApp/src/
├─ commonMain/
│  ├─ composeResources/files/   courses (en-a1.json, en-a2.json, es-a1.json, pl-en-a1.json; 35–600 KB each),
│  │                            pics/ (word pictures), art/ (covers, scenes, avatars), licenses/
│  ├─ composeResources/values/, values-pl/   UI strings in English and Polish
│  └─ kotlin/pl/lisio/app/
│     ├─ App.kt                 entry point: course loading, main screen switch, toast
│     ├─ data/                  Store: the newest progress as Compose state, and saving it
│     ├─ account/               AuthRepository (optional account) and its Firebase implementation
│     ├─ sync/                  Sync, SyncRepository and its Firestore implementation
│     ├─ ai/                    Claude API client and prompts (postponed)
│     ├─ platform/              platform service interfaces (PlatformServices, Tts, …)
│     └─ ui/                    AppController, Navigator, screens, ViewModels, components, theme
├─ androidMain/                 AndroidServices, reminder receivers, permissions
├─ iosMain/                     MainViewController, IosServices
├─ desktopMain/                 window, DesktopServices, system voices, one-window lock
├─ wasmJsMain/                  main.kt, WebServices, sign-in form of the page, index.html
├─ commonTest/                  the course of a speed round and a conversation, contrast of the theme, voices, page history
├─ androidHostTest/             the real courses, pictures and strings; Android voices and reminders
└─ desktopTest/                 screens drawn off-screen, accessibility, account and sync against a fake server
iosApp/iosApp/                  Swift files (no Xcode project)
```

Size in December 2026: about 14,600 lines of shared Kotlin, 1,500 lines for the four platforms together and 8,300 lines of tests.

### Simplified flow

```mermaid
flowchart TD
    MA["Entry point of the platform"] -->|PlatformServices| App
    App -->|"course files up to the chosen level"| Course
    App --> AC[AppController]
    App --> Sync
    Sync --> Store
    Sync -->|"optional account"| FB[(Firebase)]
    AC --> Store[Store / AppState]
    AC --> AI[ClaudeClient]
    AC -->|startLesson / startSession| EF[ExerciseFactory]
    EF --> Mem[Memory]
    AC --> LC[LessonViewModel]
    LC -->|mark| Mem
    LC -->|update| Store
    Screens[Compose screens] -->|read and call| AC
    Screens --> LC
```

- **`AppController`** ([file](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/AppController.kt)) ties everything together: the course, `Store`, the AI client, platform services, toast, progress counters and lesson start.
- **`LessonState`** ([file](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/LessonState.kt)) holds the rules of a single lesson: step queue, hearts, repeating failed tasks, skipping, the end. It is immutable, and every rule is a function that returns the next state.
- **`LessonViewModel`** ([file](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/LessonViewModel.kt)) connects it with memory, the answer log and sounds. The screen gets a `LessonUiState` and `LessonActions`. What it needs from the app around it (points, the result screen, the same lesson again) is the interface `LessonHost`.
- **`LevelProgress`** ([file](../composeApp/src/commonMain/kotlin/pl/lisio/app/data/LevelProgress.kt)) is the chosen course at its level with what the learner did in it: the questions that more than one screen asks.
- **Compose state** is `mutableStateOf` fields in the controllers. `Store.state` is one too, so Compose draws a screen again when the progress changes (#260). `AppState` and the records inside it are immutable: a screen changes a setting with `store.update { it.copy(goal = 30) }`, and every rule (`Memory`, `Streak`, `Exam`…) returns the next state, or `Changed(state, result)` when it has more to say. A state in a local variable is a snapshot: read `app.st` again after a change.
- **Long lists** are lazy (`ListTab` in `HomeScreen.kt`), because a decoded picture takes about 1 MB. Filter the data before the list is built. Never leave a composable loop early (`return@forEach`) for hidden rows: the state of the rows gets mixed up and the app crashes (#216).
- **Navigation**: `Navigator` ([file](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Navigator.kt)) holds the open tab and the stack of screens over it, `App.kt` draws the top one. A page (a word, the statistics) goes on the stack with `open`,
  and a task or its result replaces the whole stack with `start`, because nobody goes back into a finished lesson. `AppController.back()` is the one way back for the button, the gesture, Esc and the browser: it asks first when answers would be lost.
- **ViewModels** (step 8, in progress): the lesson, the statistics, the achievements, a word and the course map have one. It turns the progress (`Store.progress`, a `StateFlow`) into an `XxxUiState`,
  and the screen gets only that state and functions. It lives as long as its screen is on the stack of `Navigator`. The other screens still get `AppController`.
- **DI** is manual: the platform passes `PlatformServices` to `App()`, `AppGraph` creates the ViewModels and `AppController` the rest.
- **Account** (#212): screens know only `AuthRepository`. `FirebaseAuth` implements it with the web API of Firebase Authentication and Ktor
  ([ADR-0011](adr/0011-backend-accounts-and-sync.md)). `App` creates it once, next to `Store`, because it outlives a change of the course. The address of the
  project is in `account/Firebase.kt` and nowhere else. What a build offers around the account
  is `PlatformServices.accounts` (#241): `ALL` in debug builds and in the Android build `beta`, `SIGN_IN` on the published web page, `NONE` in the other releases.
- **Sync** (#213): `Sync` exchanges the progress with the account through `SyncRepository` (`FirestoreSync`), see [05 §7](05-data-and-state.md#7-sync-with-the-account).

### What is good and stays

- ✅ **All code is common**, and platform differences are hidden behind a single `PlatformServices` interface ([ADR-0003](adr/0003-platform-services.md)).
- ✅ **Content as data** (JSON), so a new level needs no new code ([ADR-0002](adr/0002-content-as-bundled-json.md)).
- ✅ **Pure rules in `:core:domain`**: they do not know the UI, the network or the platform, and the compiler guards it.
- ✅ **Injected time** (`nowMillis()`, `tzOffsetMillis()`) and randomness (`Random` in `ExerciseFactory`), so tests can be deterministic.
- ✅ **Simplicity**: no frameworks you need to learn to understand the code.

### What does not scale

| # | Problem | Consequence | Where |
|---|---|---|---|
| A1 | ~~**Progress keys based on position**~~ fixed in #18: keys are stable content IDs ([ADR-0004](adr/0004-stable-content-ids.md)) | — | — |
| A2 | **`AppController` does everything** | Every screen depends on the whole app. Hard to test and to preview (`@Preview`) | `ui/AppController.kt` |
| A3 | ~~**Lesson engine mixed with UI and navigation**~~ the rules of a lesson are in `logic/LessonState.kt` since #245, and the lesson has a ViewModel that does not know the app | — | — |
| A4 | ~~**Mutable `AppState` + `version` counter**~~ fixed in #254, #256, #258 and #260: an immutable state that changes only through `Store.update` and is observed directly | — | `data/AppState.kt` |
| A5 | **Saving the whole state as one JSON on every answer** | At C1–C2 (thousands of items) saving gets slow. Limited answer history | `Store.save()` |
| A6 | ~~**No state versioning or migrations**~~ fixed in #16: `schemaVersion`, tested migrations, copies of a state that cannot be read ([05 §4](05-data-and-state.md#4-migrations)) | — | — |
| A7 | **API key in the app** | Not acceptable in a store ([06](06-ai.md)); AI is postponed, so releases hide it behind a feature flag | `ai/Claude.kt` |
| A11 | **Synchronous data access** | SQLDelight in the browser is asynchronous only, so `Store` has to change together with the database (step 9). Until then it is fast enough, see [05 §1](05-data-and-state.md#save-cycle) | `data/AppState.kt` |
| A8 | ~~**UI strings hardcoded**~~ fixed in #6 and #15: all UI strings in `strings.xml`, English and Polish since #228 | — | — |
| A9 | ~~**Exercise types as strings**~~ fixed in #247: `ExerciseKind` | — | — |
| A10 | **State lost when the process is killed** | Android may kill the app in the background and an ongoing lesson is lost | `App.kt` (`remember`) |

---

## 2. Target architecture

### Guiding principle

**Three layers, dependencies only point down.** The domain knows nothing about Compose, the platform or the storage format.

```mermaid
flowchart TB
    subgraph presentation [Presentation: Compose]
        Screens[Screens: stateless composables] --> VM[ViewModel: UiState + onEvent]
    end
    subgraph domain [Domain: pure Kotlin]
        Engine[LessonState]
        Planner[LessonPlanner]
        SRS[Scheduler: reviews]
        Check[AnswerChecker]
        Rules[Gamification: XP, streak, goal]
    end
    subgraph data [Data]
        CR[ContentRepository]
        PR[ProgressRepository]
        SR[SettingsRepository]
        AR[AiRepository]
    end
    subgraph platform [Platform]
        PS[PlatformServices: Tts, SpeechInput, Reminders, Clock, Storage]
    end
    VM --> domain
    VM --> data
    domain --> data
    data --> PS
    AR -->|HTTPS| Proxy[(AI proxy server)]
```

### Layers and responsibilities

| Layer | Package | Contains | Must not |
|---|---|---|---|
| **Domain** | `pl.lisio.app.domain` | Domain models (`ItemId`, `ItemMemory`, `LessonPlan`, `Exercise`), `LessonState` (lesson state machine), `LessonPlanner` (today's `ExerciseFactory`), `Scheduler` (today's `Memory`), `AnswerChecker`, XP and streak rules | import `androidx.compose.*`, `io.ktor.*`, `platform.*`; read the clock other than through `Clock` |
| **Data** | `pl.lisio.app.data` | Repositories (interface + implementation), content DTOs (`@Serializable`), state migrations, AI client | know screens or ViewModels |
| **Presentation** | `pl.lisio.app.feature.<name>` | `XxxScreen` (composable), `XxxViewModel`, `XxxUiState`, `XxxEvent` | contain learning rules (e.g. how much XP a lesson gives) |
| **Design system** | `pl.lisio.app.designsystem` | Theme, colors, typography, components (`Btn3D`, `OptionCard`, ...) | depend on app features |
| **Platform** | `pl.lisio.app.platform` + `androidMain`/`iosMain` | Service interfaces and their implementations | contain app logic |
| **Composition** | `pl.lisio.app.di` | `AppGraph`, i.e. creating and wiring dependencies | — |

### Presentation pattern: unidirectional data flow (UDF)

```kotlin
// feature/lesson/LessonViewModel.kt
data class LessonUiState(
    val step: ExerciseUi,
    val progress: Float,
    val hearts: Int,
    val feedback: FeedbackUi?,
)

sealed interface LessonEvent {
    data class Answer(val value: AnswerInput) : LessonEvent
    data object Continue : LessonEvent
    data object Quit : LessonEvent
}

class LessonViewModel(
    private val lesson: LessonState,
    private val progress: ProgressRepository,
    private val effects: LessonEffects,      // sound, text-to-speech: injected, easy to replace in tests
) : ViewModel() {
    val state: StateFlow<LessonUiState> = ...
    fun onEvent(e: LessonEvent) { ... }
}

// feature/lesson/LessonScreen.kt
@Composable
fun LessonScreen(state: LessonUiState, onEvent: (LessonEvent) -> Unit) { ... }   // no access to AppController
```

- **State is immutable** (`data class` + `copy`). The source of truth is a `StateFlow` in the ViewModel or a `Flow` from a repository.
- **Composables receive state and a lambda**, not a controller. This makes `@Preview` and UI tests on fake state possible.
- **ViewModel** from `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel` (the KMP version by JetBrains) belongs to its screen on the stack of `Navigator`. After process death, state is restored from the repository; the stack itself is not saved yet (A10).
- **One-off effects** (toast, navigation after a lesson) go through a `Channel`/`SharedFlow`, not a state field.

### Lesson engine as a pure state machine

Done in #245, as an immutable state instead of a class with a state inside: a ViewModel can publish it as it is, and a test needs no fakes.

```kotlin
// logic/LessonState.kt: no Compose, no platform
data class LessonState(val queue: List<Ex>, val repeats: Boolean, val heartsOn: Boolean, val hearts: Int, ...) {
    fun right(): LessonState
    fun wrong(soft: Boolean, guess: Boolean): LessonState   // takes a heart, puts the task at the end
    fun skip(needs: (Ex) -> Boolean): LessonState
    fun next(): LessonState                                 // the next task, or finished = true
}
```

What a finished lesson changes in the progress is in `logic/LessonEnd.kt`: it gets a `FinishedLesson` and returns the next progress with a `LessonOutcome` (the unit is done, the level is done, the check passed).

`LessonViewModel` saves a single answer and chooses the texts of the feedback and of the result. Still in the screens of the tasks: judging what the learner has typed or said.

### Navigation

At the current scale our own `Navigator` with a stack of `Screen`s is enough. It knows nothing about lessons or progress, so it is tested without the app.

We move to Navigation Compose (KMP) when deep links appear, e.g. a notification that opens a specific review or a link to a role-play.

### Dependency injection

We use a **manual composition root** (`AppGraph`), created once per platform:

```kotlin
class AppGraph(platform: PlatformServices) {
    val clock = platform.clock
    val content: ContentRepository = BundledContentRepository(...)
    val progress: ProgressRepository = ...
    val ai: AiRepository = ProxyAiRepository(...)
    fun lessonViewModel(ref: LessonRef) = LessonViewModel(...)
}
```

We consider Koin only when `AppGraph` exceeds about 30 dependencies ([ADR-0007](adr/0007-state-and-presentation.md), [ADR-0017](adr/0017-gradle-modules.md)).

### Dependency rules (the first one is checked by the compiler, the others in code review)

1. `:core:domain` imports nothing outside `kotlin.*`, `kotlinx.coroutines.*`, `kotlinx.serialization.*` and `kotlinx.datetime.*`.
2. `feature.a` does not import `feature.b`. Shared things go to `domain` or `designsystem`.
3. Composables do not call repositories or platform services directly, only through the ViewModel.
4. Nothing outside `data` knows the content JSON format or the state storage format.
5. Time only through `Clock`, randomness only through an injected `Random`.
6. **Repositories are asynchronous** (`suspend` / `Flow`), even where a platform allows synchronous access, because the web does not ([ADR-0010](adr/0010-target-platforms.md)).
7. **Only libraries that support all targets** (Android, iOS, JVM, wasmJs). A library available on some platforms only is hidden behind an interface with per-platform implementations.
8. **The backend only behind interfaces** (`AuthRepository`, `SyncRepository`); the provider is replaceable ([ADR-0011](adr/0011-backend-accounts-and-sync.md)).

---

## 3. Gradle modules

The split goes layer by layer ([ADR-0017](adr/0017-gradle-modules.md), plan in #321). Desktop and web need no modules of their own: they are targets of `:composeApp`.

| Module | Contains | State |
|---|---|---|
| `:androidApp` | the Android application | ✅ |
| `:composeApp` | screens, `AppGraph`, the four platforms | ✅ |
| `:core:domain` | course model, learning rules, saved state with migrations; no Compose, no network | ✅ #322 |
| `:core:data` | progress as a repository, account, sync | planned |
| `:core:designsystem` | theme and components | planned |
| `:server`, `:core:ai-contract` | AI proxy server and what it shares with the app | only when AI comes back ([06](06-ai.md)) |

A module per feature, or for a tool that checks courses outside the app, comes only when something needs it.

---

## 4. Migration plan (order matters)

Every step leaves a working app. Details and status are in [12](12-roadmap-and-tech-debt.md).

| Step | Change | Closes | Roadmap stage |
|---|---|---|---|
| 1 | ✅ Git, CI, content validation test | foundation | 0 |
| 2 | ✅ Kotlin and Compose upgrade; AI hidden behind a release feature flag | A7 (for now) | 1 |
| 3 | ✅ **Stable content IDs + progress key migration** ([ADR-0004](adr/0004-stable-content-ids.md)) | A1 | 1 |
| 4 | ✅ `schemaVersion` in saved state + migrations | A6 | 1 |
| 5 | ✅ Desktop target + `DesktopServices` + wide window layout | — | 2 |
| 6 | ✅ Rules of a lesson (`LessonState`) + tests (#245) | A3 | 3 |
| 7 | ✅ Immutable state: the records in it (#254), every change through `Store.update` (#256), `AppState` itself (#258), observed instead of a counter (#260) | A4 | 3 |
| 7a | ✅ The domain as a module, `:core:domain` (#322) | — | 3 |
| 7b | ✅ `Navigator` with a stack of screens, out of `AppController` | A2 | 3 |
| 8 | ViewModels per screen with a `StateFlow<UiState>`; screens without `AppController` | A2, A10 | 3 |
| 9 | SQLDelight + answer log ([ADR-0008](adr/0008-data-persistence.md)) behind **asynchronous** repositories (`suspend` / `Flow`) | A5, A11 | 3 |
| 10 | ✅ Exercise kinds as an enum (#247); UI strings in resources (#6) | A8, A9 | 3 |
| 11 | ✅ Web target + `WebServices` + website deployment | — | 4 |
| 12 | ✅ `AuthRepository` / `SyncRepository` and the backend ([ADR-0011](adr/0011-backend-accounts-and-sync.md)); for testers until the privacy policy is published | — | 5 |
| 13 | AI proxy server ([ADR-0006](adr/0006-ai-proxy-server.md)) | A7 | 9 |

Step 7 has no `StateFlow` on purpose: every screen reads the progress through `AppController`, so a flow would need a bridge to Compose that step 8 removes again.

Steps 3–4 came **before** the first release and before sync, because afterwards every key change requires migrating real users' data (including on the server).
Steps 11–12 were done before 8–9: the state is small enough to be saved and exchanged as a whole ([05 §1](05-data-and-state.md#save-cycle)), so the database was not in their way.
