# 09. Conventions and testing

The workflow (branches, commits, pull requests, Definition of Done) is defined in [CONTRIBUTING.md](../CONTRIBUTING.md).
This chapter covers code conventions and testing.

## 1. Code style

- **Kotlin official code style** (`kotlin.code.style=official` in `gradle.properties`), editor settings in [`.editorconfig`](../.editorconfig).
- **Checked by a tool** (#138): `./gradlew detekt` looks at the style (rules of ktlint) and at the code itself: lost causes of errors, conditions that are hard to read,
  functions that are too complex. It runs in the pre-push hook and in CI, and one finding fails both.
  - `./gradlew detekt --auto-correct` repairs the formatting. Run it again until nothing changes: a broken line gets its indentation in the next run.
  - The rules are in [`config/detekt.yml`](../config/detekt.yml). Each one that is off has its reason there.
  - [`config/detekt-baseline.xml`](../config/detekt-baseline.xml) lists the functions that were too complex before the check. Only new ones fail. After simplifying one, remove its line; do not add lines.
  - detekt 2 is still an alpha version. The stable 1.23 does not know Kotlin 2.5, and a tool of the build does not get into the app.
- **Language**: everything in English (identifiers, comments, KDoc). UI strings belong in resources, always in English and Polish ([08](08-ui-and-design-system.md#8-ui-strings-and-translations)).
- **Line length**: up to 140 characters.
- **Names in the content model**: short JSON keys (`o`, `q`, `mist`, `sent`) stay for size and compatibility, but **new Kotlin code uses descriptive names** mapped with `@SerialName`:
  ```kotlin
  @Serializable data class Quiz(@SerialName("q") val question: String, @SerialName("o") val options: List<String>, val why: String = "")
  ```
- **Kotlin keywords as JSON field names** (`fun`, `in`, `is`, `object`) always go through `@SerialName`. That is how the `fun` → `funFact` compile error happened.

## 2. Package structure

The current structure is described in [02](02-architecture.md#structure). Target:

```
pl.lisio.app
├─ di/                 AppGraph
├─ domain/
│  ├─ content/         domain content models (ItemId, Unit, Lesson…)
│  ├─ lesson/          LessonState, LessonPlanner, ExerciseKind, AnswerChecker
│  ├─ memory/          Scheduler, LeitnerScheduler, ItemMemory
│  └─ progress/        Gamification (XP, streak, goal)
├─ data/
│  ├─ content/         JSON DTOs, BundledContentRepository
│  ├─ progress/        ProgressRepository, migrations
│  ├─ settings/
│  └─ ai/              AiRepository, ProxyAiRepository
├─ designsystem/       theme, colors, components
├─ feature/
│  ├─ home/  lesson/  practice/  grammar/  words/  profile/  ai/
│     └─ XxxScreen.kt, XxxViewModel.kt, XxxUiState.kt
└─ platform/           service interfaces
```

## 3. Coding rules

| Rule | Why |
|---|---|
| **Do not swallow `Exception` silently.** The code has 19 `catch (Exception)` blocks today, three of them empty (sounds and speech on Android). Catch specific exceptions; if you must catch everything, log it (`println` in debug, a `Logger` later) and handle the state | Silent errors once hid a possible loss of progress in `Store.load()` (fixed in #16) |
| **Do not catch `CancellationException`** in coroutines (rethrow it from `catch (e: Exception)`) | Otherwise scope cancellation breaks |
| **Time only through `PlatformServices.nowMillis()` / `Clock`**, never `System.currentTimeMillis()` in common code | Testability, consistent local days |
| **Randomness through an injected `Random`** | Deterministic lesson generator tests |
| **`expect/actual` only for things that must be composables or compile-time constants**; services through interfaces | Easier fakes in tests |
| **Immutable UI state** in new code (`data class` + `copy`, `StateFlow`) | [02](02-architecture.md#presentation-pattern-unidirectional-data-flow-udf) |
| **A rule returns the next state** and never changes the one it gets. Mark its file with `@file:MustUseReturnValues` | The compiler warns when a next state is thrown away, also in tests |
| **No learning logic in composables.** A composable decides *how* to show; the ViewModel and the domain decide *what* | Testable rules |
| **Types instead of strings** (`enum`/`sealed`), e.g. `ExerciseKind.Pick` instead of `"pick"` | A typo becomes a compile error |
| **Public domain APIs have KDoc** (1–2 sentences: what and why) | The wiki does not replace docs next to the code |

## 4. Testing

### Pyramid

| Level | What | Where | Tools | Coverage goal |
|---|---|---|---|---|
| Domain unit tests | `Memory`, answer checking, `ExerciseFactory`, `LessonState`, `LessonEnd`, `CoursePath`, `Planner`, `Streak`, exams | `commonTest` of `:core:domain` | `kotlin.test` | ≥ 90% of domain lines, checked in CI ([below](#test-coverage)) |
| Content | validation of every package ([03](03-course-content.md#44-validation)) | `commonTest` of `:core:domain` / `androidHostTest` | `kotlin.test` + JSON loading | 100% of packages |
| Migrations | saved JSON of an old version → new | `commonTest` of `:core:domain` | `kotlin.test` | every migration |
| Account and sync | sign-in, exchange of progress, access errors | `desktopTest` | `FakeFirestore`: a small HTTP server on localhost | every answer the app handles |
| Look of the screens | 30 pictures compared with their references ([below](#reference-pictures-of-the-screens)) | `desktopTest` | `ReferenceScreensTest` | every kind of screen |
| Screens | real screens drawn off-screen in 8 sizes, clicked and typed into, also in dark theme and with a large font | `desktopTest` | `TestScene`, `ScreenShots` | every screen |
| ViewModels | event → state | `desktopTest` (`ViewModelsTest`, `LessonViewModelTest`), it has a main thread | fake progress | every ViewModel |
| Manual | iOS, microphone, notifications, TTS | devices | checklist in [10](10-build-and-release.md#6-release-checklist) | before every release |

Today there are 527 tests (2026-12-27). The pre-push hook runs them before every push and CI on every pull request:

| Folder | Tests | What they cover |
|---|---|---|
| [`commonTest`](../composeApp/src/commonTest/kotlin/pl/lisio/app) | 261, run on the desktop and the Android JVM | the rules: memory, exercises, answer checking, planner, exams, streak, statistics, migrations, merging of progress |
| [`androidHostTest`](../composeApp/src/androidHostTest/kotlin/pl/lisio/app) | 45 | the real content: every lesson of every course through the generators, word pictures, UI strings in both languages, no emoji; Android voices and reminder times |
| [`desktopTest`](../composeApp/src/desktopTest/kotlin/pl/lisio/app) | 221 | the screens, screen readers, contrast, account and sync against a local server, files and secrets on the desktop |

Good places to start reading: [`LessonStateTest`](../core/domain/src/commonTest/kotlin/pl/lisio/app/LessonStateTest.kt) (rules of a lesson),
[`StateMergeTest`](../core/domain/src/commonTest/kotlin/pl/lisio/app/StateMergeTest.kt) (progress from two devices) and
[`CourseContentTest`](../composeApp/src/androidHostTest/kotlin/pl/lisio/app/CourseContentTest.kt) (the courses).

The drawn screens are saved in `composeApp/build/screens`. The pictures of the README come from there too ([10](10-build-and-release.md)).

### Most important missing tests

1. **The access rules of Firestore**: they need the Firebase emulator (#218).
2. **Travel between time zones** in `Streak`. The end of a day and the change to summer time are covered (`NewDayTest`, `ReminderTimeTest`).
3. **iOS**: the common tests do not run there, because the iOS job is switched off for now (#161).

### Test coverage

[Kover](https://github.com/Kotlin/kotlinx-kover) measures it on the desktop, where the shared tests and those of the screens run (#138):

```
./gradlew :composeApp:koverHtmlReportDesktop   # composeApp/build/reports/kover/htmlDesktop/index.html
./gradlew :composeApp:koverVerifyDomain        # fails below 90% of the domain
```

- **Domain** = `model`, `logic`, `data`, `account` and `sync`: the rules, the progress and the account, without screens and platforms.
- CI shows a table per package on the page of every run ([`scripts/coverage.py`](../scripts/coverage.py)). After a merge the badge of the README and
  [the report](https://bartoszlubanski.github.io/lisio/coverage/) are published together with the web page.
- State of 2026-12-31: 96.8% of the domain, 87.1% of the screens. A sudden drop may also mean lost data: the test processes run side by side and join
  their results at the end, which needs the larger heap set in `composeApp/build.gradle.kts`.
- The tests of the real courses (`androidHostTest`) are not counted, so the true number is a bit higher.
- A covered line was only run. Whether its result is checked, nobody measures.

### Reference pictures of the screens

30 screens are drawn and compared with the pictures in `composeApp/src/desktopTest/references`
([`ReferenceScreensTest`](../composeApp/src/desktopTest/kotlin/pl/lisio/app/ReferenceScreensTest.kt), #139). They cover every kind of screen,
the dark theme, a tablet, a wide window, a small phone with a large font and the English interface.

- **CI compares**, in the job "Desktop tests and screenshots". A changed screen fails it. The page of the run lists what changed, and the artifact
  `reference-screens` shows every changed screen before, after and with the difference in red.
- **An unintended change**: repair the code.
- **An intended change**: accept it in the same pull request, so the reviewer sees the old and the new picture among the changed files:

  ```
  python scripts/accept_screens.py    # takes the pictures from the last finished CI run of the branch; needs the GitHub CLI
  ```

- **On your computer the screens are only drawn** (`composeApp/build/reference-screens/drawn`), because Windows and macOS draw letters differently from Linux.
  To compare two versions of the code on one computer, copy that folder and give its path in `LISIO_REFERENCES`.
- **The same every time**: the clock stands still, chance has a fixed start (`AppController.rnd`) and nothing moves. A new screen in the test has to keep to that.
- Differences of up to 3 of 255 shades and up to 20 pixels are ignored.

### Test conventions

- The test name describes the behavior: `@Test fun wrongAnswerReturnsExerciseToEndOfQueue()`.
- One test, one behavior; a *given / when / then* structure (with comments when the test is longer than 10 lines).
- Shared fakes: `FakeServices` in [`ScreenShots.kt`](../composeApp/src/desktopTest/kotlin/pl/lisio/app/ScreenShots.kt) (all platform services, also what the microphone "heard") and
  [`FakeFirestore`](../composeApp/src/desktopTest/kotlin/pl/lisio/app/FakeFirestore.kt) (the server). Tests never talk to the real Firebase project.
- Tests that draw a screen use [`TestScene`](../composeApp/src/desktopTest/kotlin/pl/lisio/app/TestScene.kt), never `ImageComposeScene` directly: with its default
  dispatcher a test can wait for a text for ever (the reason is in the class comment, #151). It draws on the event thread of Swing, like the app. An action of an element (`SemanticsActions`) belongs there too: `onMainThread { … }` (#251).
- No `Thread.sleep` and no real time in tests of rules: the time is an argument (`now`).

Running: `./gradlew :core:domain:desktopTest :composeApp:testAndroidHostTest :composeApp:desktopTest` (environment details in [10](10-build-and-release.md)).

## 5. Git and workflow

The full workflow is in [CONTRIBUTING.md](../CONTRIBUTING.md). In short:

- `main` always builds and passes tests. Work happens on branches `<type>/<issue>-<slug>` (e.g. `feat/12-stable-content-ids`).
- Commits follow Conventional Commits in English (`feat(lesson): ...`, `content(a1): ...`, `fix(store): ...`).
- One commit = one logical change. Content changes separate from code changes.
- One issue = one branch = one pull request, titled `#<issue> type(scope): summary`, merged with squash when the checks pass.
- AI agents follow [CLAUDE.md](../CLAUDE.md).

## 6. Definition of Done

See [CONTRIBUTING.md](../CONTRIBUTING.md#definition-of-done). A change is done when it builds, the tests pass, new domain logic has tests,
saved state changes include a migration, new UI strings are in resources, it was checked manually on Android, and the wiki and ADRs are up to date.
