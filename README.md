# Lisio: learn English and Spanish

[![CI](https://github.com/BartoszLubanski/lisio/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/BartoszLubanski/lisio/actions/workflows/ci.yml)
[![Web page](https://github.com/BartoszLubanski/lisio/actions/workflows/pages.yml/badge.svg?branch=main)](https://github.com/BartoszLubanski/lisio/actions/workflows/pages.yml)
[![CodeQL](https://github.com/BartoszLubanski/lisio/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/BartoszLubanski/lisio/actions/workflows/codeql.yml)
[![Test coverage of the domain](https://bartoszlubanski.github.io/lisio/coverage/badge.svg)](https://bartoszlubanski.github.io/lisio/coverage/)

A language-learning app for Polish speakers, built with **Kotlin Multiplatform** and **Compose Multiplatform**.
One codebase runs on Android, on the desktop and in the browser. The lessons work offline, and there are no ads.

### ▶ [Try it in the browser](https://bartoszlubanski.github.io/lisio/)

Nothing to install and no account needed. It is a trial version, so far tested only in Chrome.

<img src="docs/images/cover.webp" width="100%" alt="The learning path in a wide window and, in front of it, a text to read on a phone: a tapped sentence is highlighted and translated">

[**Project wiki**](docs/README.md) · [Architecture](docs/02-architecture.md) · [Learning engine](docs/04-learning-engine.md) · [Decision records](docs/adr/README.md) · [Roadmap](docs/12-roadmap-and-tech-debt.md) · [How it is made](#how-it-is-made)

## At a glance

| | |
|---|---|
| **Courses** | English A1 and A2: 112 units, 1300 words, 1120 sentences, 1345 grammar questions, section tests and final exams. In beta: Spanish A1 (48 units) and the first 3 units of Polish for English speakers. The app also shows the topics of the planned ones: English B1, German, French and more |
| **Platforms** | Android 12+, Windows and modern browsers. macOS and Linux share the desktop version, but nobody has tried it there yet. The iOS code compiles, the app has not run on an iPhone yet |
| **Shared code** | about 14,600 lines of Kotlin for all platforms, about 1,500 for the differences between them |
| **Tests** | 527, from the rules of memory to real screens that are drawn, clicked and typed into |
| **Way of working** | one issue = one branch = one pull request, 16 decision records, a wiki that changes together with the code |

Numbers of December 2026.

## A tour of the app

### A lesson

Each unit starts with a rule and new words, goes on to sentences and ends with a story. The path always shows the next step.

<table>
  <tr>
    <td width="25%"><img src="docs/images/path.webp" alt="The learning path through a landscape with the open topic 'My day'"></td>
    <td width="25%"><img src="docs/images/topic.webp" alt="The card of a topic with its lessons, four of them done"></td>
    <td width="25%"><img src="docs/images/pick.webp" alt="Which picture shows a horse? Four illustrations to choose from"></td>
    <td width="25%"><img src="docs/images/done.webp" alt="The result of a lesson: points, accuracy, time and the new words"></td>
  </tr>
  <tr align="center"><td><sub>The path</sub></td><td><sub>A topic</sub></td><td><sub>A new word</sub></td><td><sub>The result</sub></td></tr>
</table>

### Using the language, not only recognising it

Choosing an answer lifts a word only to a low level of memory. To go higher, the learner has to write it, hear it or say it. Mistakes typical for Polish speakers come with an explanation.

<table>
  <tr>
    <td width="25%"><img src="docs/images/write.webp" alt="'He watch TV every evening' is corrected to 'He watches', with the rule explained"></td>
    <td width="25%"><img src="docs/images/conversation.webp" alt="A conversation in a café, the learner's lines are typed freely"></td>
    <td width="25%"><img src="docs/images/speak.webp" alt="Repeating a sentence aloud, two words that were not recognised are underlined"></td>
    <td width="25%"><img src="docs/images/word.webp" alt="The card of the word 'wake up' with a separate strength for recognising, writing and hearing"></td>
  </tr>
  <tr align="center"><td><sub>A typical mistake</sub></td><td><sub>In a café</sub></td><td><sub>Saying it aloud</sub></td><td><sub>Memory per skill</sub></td></tr>
</table>

### Reading, writing and a test of the topic

This is the complete form of a unit. All 112 English units have it.

<table>
  <tr>
    <td width="25%"><img src="docs/images/text.webp" alt="A text to read, a tapped sentence is translated"></td>
    <td width="25%"><img src="docs/images/text-question.webp" alt="True or false? The sentence with the answer is highlighted in the text"></td>
    <td width="25%"><img src="docs/images/own-text.webp" alt="The learner's own text next to a model, with a list of things to check and one mistake found"></td>
    <td width="25%"><img src="docs/images/test.webp" alt="A topic test passed with 91%, split into vocabulary, grammar, listening and reading"></td>
  </tr>
  <tr align="center"><td><sub>Tap a line to hear it</sub></td><td><sub>The answer in the text</sub></td><td><sub>Own text, with checks</sub></td><td><sub>Topic test</sub></td></tr>
</table>

### Progress and choices

<table>
  <tr>
    <td width="25%"><img src="docs/images/stats.webp" alt="Statistics of the week: points per day, time, known words, accuracy by kind of exercise"></td>
    <td width="25%"><img src="docs/images/courses.webp" alt="Choosing a course; each has the flags of both its languages, and Spanish is marked as beta"></td>
    <td width="25%"><img src="docs/images/path-dark.webp" alt="The learning path at night, in the dark theme"></td>
    <td width="25%"><img src="docs/images/english-path.webp" alt="The app in English with the Polish course"></td>
  </tr>
  <tr align="center"><td><sub>Statistics</sub></td><td><sub>Courses</sub></td><td><sub>Dark theme</sub></td><td><sub>In English</sub></td></tr>
</table>

### On a big screen

Wide windows get their own layout and keyboard shortcuts. Tests draw the screens in eight sizes, from a small phone to a 27" monitor.

<table>
  <tr>
    <td width="50%"><img src="docs/images/wide-path-dark.webp" alt="The path in a wide window with a side menu, dark theme"></td>
    <td width="50%"><img src="docs/images/wide-pick.webp" alt="A picture exercise in a wide window with a panel about the lesson"></td>
  </tr>
</table>

## What it does

- **Spaced repetition with a daily plan.** The app decides whether today starts with reviews or something new, and keeps the pile of reviews doable after a long break.
- **Fair grading.** Many correct translations are accepted, a typo is not treated like a missing word, and an almost right answer gets a hint and a second try.
- **Mistakes typical for Polish speakers** are recognised, explained and practised again later.
- **Twelve real-life conversations** and **24 texts for the exams**, separate from everything seen in lessons.
- **More than 1,300 word pictures in one style**, included in the app.
- **A placement test**, a daily goal, a streak that survives a day off, and a mode without hearts.
- **Listening and speaking can wait** when there is no sound or microphone, but have to be done before the end of a level.
- **Accessibility:** screen readers, keyboard, large font, contrast checked by tests ([details](docs/08-ui-and-design-system.md#7-accessibility)).
- **An optional account** keeps the progress the same on every device. For now it is for testers.

The method and the research behind it are described in [Learning engine](docs/04-learning-engine.md) and [Research](docs/13-research.md).

## How it is built

```mermaid
flowchart LR
    subgraph shared [commonMain: shared by all platforms]
        UI[Compose screens] --> Logic[Learning engine: pure Kotlin]
        Logic --> State[Immutable state, migrations, merging]
        Content[(Courses: JSON)] --> Logic
        State --> Sync[Account and sync]
    end
    shared --> PS{{PlatformServices}}
    PS --> Android
    PS --> Desktop
    PS --> Web
    PS --> iOS
    Sync -->|optional| Firebase[(Firebase)]
```

What may interest a developer:

- **Platforms implement one interface**, [`PlatformServices`](composeApp/src/commonMain/kotlin/pl/lisio/app/platform/Platform.kt): speech, microphone, storage, reminders. Everything else is shared ([02](docs/02-architecture.md)).
- **Exercises are generated from the content.** Tests run every lesson of every course through the generators and catch ambiguous or impossible tasks before a learner does ([03](docs/03-course-content.md#44-validation)).
- **The learning rules are a module of their own**, [`:core:domain`](core/domain/build.gradle.kts), in pure Kotlin: without Compose, network and platforms, and the compiler guards it ([ADR-0017](docs/adr/0017-gradle-modules.md)).
- **The rules of a lesson are an immutable state**, and every rule is a function that returns the next one: [`LessonState`](core/domain/src/commonMain/kotlin/pl/lisio/app/logic/LessonState.kt).
- **Progress from two devices is merged, not overwritten.** The order of merging and repeating it change nothing; tests check it on random histories of three devices ([05](docs/05-data-and-state.md#6-merging-progress-from-two-devices)).
- **Saved progress is versioned.** Every change of the format has a migration, a test and a copy made before it ([05](docs/05-data-and-state.md#4-migrations)).
- **Firebase without its SDK:** accounts and sync use the web API through Ktor, so the same code works on every platform ([ADR-0011](docs/adr/0011-backend-accounts-and-sync.md)).
- **Tests draw the real screens** without a device. The pictures on this page were made by [one of them](composeApp/src/desktopTest/kotlin/pl/lisio/app/ReadmePicturesTest.kt), with real answers typed and checked.
- **CI** builds and tests Android, desktop and web on every pull request, checks the code style and the test coverage of the domain (at least 90%), compares 30 screens with reference pictures, and publishes the web version from `main` ([10](docs/10-build-and-release.md#4-continuous-integration)).

Kotlin 2.5 · Compose Multiplatform 1.13 · Ktor · kotlinx.serialization · Kotlin/Wasm · Firebase Authentication and Firestore · GitHub Actions

## How it is made

The maintainer sets the direction, decides about scope and design, and accepts the changes. Most of the code and the course texts are written by an AI agent
(Claude Code), which works on GitHub issues under the rules in [CLAUDE.md](CLAUDE.md): one issue, one branch, one pull request, checks must pass.
The illustrations come from an image model that runs locally and were selected one by one ([style guide](art/STYLE.md)).

What is not finished, said openly:

- **No language teacher has reviewed the courses yet.** The texts have automatic checks, and Spanish and Polish are marked as beta in the app.
- **iOS** has no Xcode project in the repository, and nobody has run the app on an iPhone.
- **The account** is not open to everybody until the privacy policy is published.
- **AI conversations** exist in the code and stay hidden in releases until there is a server for them ([ADR-0006](docs/adr/0006-ai-proxy-server.md)).

The rest is in the [roadmap and the register of tech debt](docs/12-roadmap-and-tech-debt.md).

## Build and run

> Building from the terminal needs JDK 17 or 21, e.g. the JBR bundled with
> Android Studio: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`.
> Details: [docs/10-build-and-release.md](docs/10-build-and-release.md).

### Android

1. Install **Android Studio** Panda 2 (2025.3.2) or newer; older versions do not support the Android Gradle Plugin 9.1.
2. *File → Open* → choose the `Lisio` folder.
3. Wait for the Gradle sync (Kotlin 2.5.0, Compose Multiplatform 1.13.0, AGP 9.1.1).
4. Pick the **androidApp** configuration and run it on a phone or emulator (Android 12+).
5. Tests: `./gradlew :composeApp:testAndroidHostTest :composeApp:desktopTest`

### Desktop (Windows, macOS, Linux)

`./gradlew :composeApp:run` opens the app in a window (Esc = back). Progress is saved in the user data folder; audio uses the
system voices (install English / Spanish voices in the OS for listening exercises).

### Web

`./gradlew :composeApp:wasmJsBrowserDevelopmentRun` builds the web version and serves it at <http://localhost:8080> (Chrome 119, Firefox 120, Safari 18.2 or newer).
The first run downloads Node.js and Binaryen. Progress is saved in the browser (Safari deletes it after 7 days without a visit).

### iOS (requires a Mac)

The repository contains only the Swift files (`iosApp/iosApp`), not an Xcode project. With Xcode 26.2+:

1. Generate an empty project at <https://kmp.jetbrains.com> (Android + iOS, "Share UI") named **Lisio**.
2. Copy its `iosApp` folder (with the `.xcodeproj` file) into this project and replace `ContentView.swift` /
   `iOSApp.swift` with ours.
3. Add the entries from `iosApp/iosApp/Info.plist.additions.txt` to Info.plist.
4. Open `iosApp/iosApp.xcodeproj` in Xcode, set the minimum deployment to iOS 18.0 and run.

## Project structure

```
androidApp/        ← the Android application: MainActivity, icon, theme, version
composeApp/src/
├─ commonMain/     ← shared by all platforms
│  ├─ composeResources/files/   ← courses (en-a1.json, en-a2.json, es-a1.json, pl-en-a1.json) and pictures
│  └─ kotlin/pl/lisio/app/
│     ├─ model/            ← content of the courses and its validation
│     ├─ logic/            ← learning engine: memory, exercises, answer checking, planner, exams
│     ├─ data/             ← state of the app, saving, migrations, merging
│     ├─ account/, sync/   ← optional account, progress on several devices
│     ├─ platform/         ← interfaces of the system services
│     ├─ ui/               ← Compose screens
│     └─ ai/               ← Claude API client and prompts (postponed)
├─ androidMain/, desktopMain/, wasmJsMain/, iosMain/   ← speech, storage, reminders of each platform
├─ commonTest/, androidHostTest/, desktopTest/         ← rules, course content, screens
docs/              ← the wiki and the decision records
scripts/, art/     ← tools for the content, the style guide of the illustrations
```

More in [02-architecture](docs/02-architecture.md). Adding a level: [11-guides](docs/11-guides.md#new-level-eg-a2).

## Contributing

Work is tracked in GitHub Issues: one issue = one branch = one pull request, Conventional Commits, squash merge.
See [CONTRIBUTING.md](CONTRIBUTING.md). Rules for the AI coding agent are in [CLAUDE.md](CLAUDE.md).

## License

No open-source license: **all rights reserved**, see [LICENSE](LICENSE). The code and course content are published for portfolio purposes.

Found a security problem? Please report it privately, as described in [SECURITY.md](SECURITY.md).
