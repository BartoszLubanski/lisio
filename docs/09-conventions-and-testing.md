# 09. Conventions and testing

The workflow (branches, commits, pull requests, Definition of Done) is defined in [CONTRIBUTING.md](../CONTRIBUTING.md).
This chapter covers code conventions and testing.

## 1. Code style

- **Kotlin official code style** (`kotlin.code.style=official` in `gradle.properties`), editor settings in [`.editorconfig`](../.editorconfig). Formatting: Android Studio → *Reformat Code*.
  Target: ktlint or Spotless in CI.
- **Language**: everything in English (identifiers, comments, KDoc). UI strings are Polish app content and belong in resources ([08](08-ui-and-design-system.md#8-ui-strings-and-translations)).
- **Line length**: up to 140 characters. Existing composables have longer lines; we wrap them when touching the code.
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
| **Do not swallow `Exception` silently.** The code has 13 `catch (Exception)` blocks today, many of them empty. Catch specific exceptions; if you must catch everything, log it (`println` in debug, a `Logger` later) and handle the state | Silent errors hid, for example, the possible progress loss in `Store.load()` |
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
| Domain unit tests | `Memory`/`Scheduler`, `normAnswer`, `speechScore`, `parseRich`, `ExerciseFactory`/`LessonPlanner`, `LessonState`, XP and streak | `commonTest` | `kotlin.test` | ≥ 80% of domain lines |
| Content | validation of every package ([03](03-course-content.md#44-validation)) | `commonTest` / `androidHostTest` | `kotlin.test` + JSON loading | 100% of packages |
| Migrations | saved JSON of an old version → new | `commonTest` | `kotlin.test` | every migration |
| ViewModels | event → state | `commonTest` | `kotlinx-coroutines-test`, fake repositories | key flows (lesson, session) |
| UI | selected screens: lesson, result | `androidInstrumentedTest` or Compose Multiplatform tests | `compose.uiTest` | critical paths |
| Manual | iOS, microphone, notifications, TTS | devices | checklist in [10](10-build-and-release.md#6-release-checklist) | before every release |

Today (32 tests), run by the pre-push hook before every push and by CI on every pull request:
- [`LogicTest.kt`](../composeApp/src/commonTest/kotlin/pl/lisio/app/LogicTest.kt) (5): normalization, tokens, speech scoring, boxes, HTML parser;
- [`EngineV2Test.kt`](../composeApp/src/commonTest/kotlin/pl/lisio/app/EngineV2Test.kt) (29): grades and the recognition cap, saved state (also in the pre-v2 format), answer log, streak and freezes, planner, placement test, new words and interleaving in the generator (on a synthetic course);
- [`CourseContentTest.kt`](../composeApp/src/androidHostTest/kotlin/pl/lisio/app/CourseContentTest.kt) (3, JVM): the generator on the real `a1.json` (every lesson of every unit, 5 random seeds; options contain the correct answer), placement test questions, practice sessions.

### Most important missing tests (in this order)

1. **Full schema validation of `en-a1.json`** (rules from [03](03-course-content.md#44-validation)): uniqueness, `story.q.at`, speakers, allowed HTML.
2. ✅ **Rules of a lesson** ([`LessonStateTest.kt`](../composeApp/src/commonTest/kotlin/pl/lisio/app/LessonStateTest.kt), #245): hearts, first encounter without penalty, failed tasks coming back, soft mistakes, skipping, finishing, the placement test.
3. **Day boundaries and time zones** in `Streak` (DST changes, travel).

### Test conventions

- The test name describes the behavior: `@Test fun wrongAnswerReturnsExerciseToEndOfQueue()`.
- One test, one behavior; a *given / when / then* structure (with comments when the test is longer than 10 lines).
- Fakes (`FakePlatformServices`, `FakeClock`, `InMemoryKeyValueStore`) live in `commonTest/.../fakes/` and are shared.
- Tests that draw a screen use [`TestScene`](../composeApp/src/desktopTest/kotlin/pl/lisio/app/TestScene.kt), never `ImageComposeScene` directly: with its default
  dispatcher a test can wait for a text for ever (the reason is in the class comment, #151). It draws on the event thread of Swing, like the app. An action of an element (`SemanticsActions`) belongs there too: `onMainThread { … }` (#251).
- No `Thread.sleep` and no real time; time is advanced manually through `FakeClock`.

Running: `./gradlew :composeApp:testAndroidHostTest` (environment details in [10](10-build-and-release.md)).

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
