# Lisio: learn English and Spanish

[![CI](https://github.com/BartoszLubanski/lisio/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/BartoszLubanski/lisio/actions/workflows/ci.yml)

Lisio is a language-learning app for Polish speakers, built with **Kotlin Multiplatform** and **Compose Multiplatform**. One codebase runs on
Android, iOS and desktop; web is planned. The whole course works offline.

![Six screens: learning path, topic card, picture exercise, a conversation in a café, lesson result, dark theme](docs/images/screens.webp)

It is a portfolio project built to commercial standards: a documented architecture, decision records, tests and an issue-driven workflow.

📚 **Start here: [project wiki](docs/README.md)** · [architecture](docs/02-architecture.md) · [learning engine](docs/04-learning-engine.md) ·
[decisions (ADR)](docs/adr/README.md) · [roadmap](docs/12-roadmap-and-tech-debt.md)

## What the app does

- **Courses for Polish speakers:** English A1 and A2 (48 units each, 1108 words together, section tests and final exams) and, in beta, Spanish A1 (48 units, 532 words, section tests and a final exam; nobody who knows Spanish well has checked the texts yet).
- **A learning engine based on research** ([04](docs/04-learning-engine.md), [ADR-0009](docs/adr/0009-learning-engine-v2.md)): spaced repetition with
  answer grades, a separate memory for recognising, writing, hearing and saying a word ([ADR-0013](docs/adr/0013-memory-per-skill.md)),
  and a daily planner that keeps reviews manageable.
- **Producing, not only recognising:** typing whole sentences with fair grading, transforming and correcting sentences,
  and short real-life conversations answered in the learner's own words.
- **You choose the language you learn in.** It decides the whole interface and the courses: in Polish – English and Spanish, in English – the beginning of a Polish course (beta, 3 units).
- **Mistakes typical for Polish speakers** are recognised, explained and practised.
- **More than 600 illustrations in one style**, bundled with the app: words, topics, people and a landscape that is the learning path.
- **Adaptive placement test**, streaks with freezes, a daily goal and an optional mode without hearts.

## What may interest a developer

- All logic and UI are shared; platforms only implement [`PlatformServices`](composeApp/src/commonMain/kotlin/pl/lisio/app/platform/Platform.kt)
  (speech, microphone, notifications, storage).
- Exercises are **generated** from content files, and tests run the real courses through the generators to catch ambiguous or wrong tasks.
- Saved progress is versioned: every format change has a migration with a test ([05](docs/05-data-and-state.md#4-migrations)).
- Tests draw the real screens off-screen. The picture above was made by them.
- CI builds and tests Android and desktop on every pull request; the iOS job is started by hand for now ([10](docs/10-build-and-release.md#4-continuous-integration)).

## How it is made

The maintainer sets the direction, decides about scope and design, and accepts the changes. Most of the code and the course texts are written by an AI agent
(Claude Code), which works on GitHub issues under the rules in [CLAUDE.md](CLAUDE.md): one issue, one branch, one pull request, checks must pass.
The illustrations come from an image model that runs locally and were selected one by one ([style guide](art/STYLE.md)).

The course texts have automatic checks, but no language teacher has reviewed them yet.
AI conversations exist in the code and stay hidden in release builds until there is a server for them ([ADR-0006](docs/adr/0006-ai-proxy-server.md)).

## Build and run

> Building from the terminal needs JDK 17 or 21, e.g. the JBR bundled with
> Android Studio: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`.
> Details: [docs/10-build-and-release.md](docs/10-build-and-release.md).

### Android

1. Install **Android Studio** Panda 2 (2025.3.2) or newer; older versions do not support the Android Gradle Plugin 9.1.
2. *File → Open* → choose the `Lisio` folder.
3. Wait for the Gradle sync (Kotlin 2.5.0, Compose Multiplatform 1.13.0, AGP 9.1.1).
4. Pick the **androidApp** configuration and run it on a phone or emulator (Android 12+).
5. Unit tests: `./gradlew :composeApp:testAndroidHostTest`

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
composeApp/src/    ← the shared code
├─ commonMain/
│  ├─ composeResources/files/en-a1.json   ← English A1 course (words, sentences, grammar, stories, role-plays…)
│  ├─ composeResources/files/en-a2.json   ← English A2 course (same schema)
│  ├─ composeResources/files/es-a1.json   ← Spanish A1 course (same schema)
│  ├─ composeResources/files/pl-en-a1.json ← Polish A1 for English speakers, a pilot in beta
│  └─ kotlin/pl/lisio/app/
│     ├─ App.kt            ← entry point: loads the course, navigation
│     ├─ model/            ← content models (kotlinx.serialization)
│     ├─ data/             ← app state, saving progress, XP, streak
│     ├─ logic/            ← learning engine: memory, exercises, planner, journal, placement, streak, text
│     ├─ ai/               ← Claude API client and prompts (postponed)
│     ├─ platform/         ← interfaces for system services
│     └─ ui/               ← Compose screens
├─ androidMain/   ← TTS, SpeechRecognizer, notifications (AlarmManager), SharedPreferences
├─ desktopMain/   ← window, system voices, file storage
├─ wasmJsMain/    ← start page, browser storage
└─ iosMain/       ← AVSpeechSynthesizer, notifications (UserNotifications), NSUserDefaults
```

More in [02-architecture](docs/02-architecture.md). Adding a level: [11-guides](docs/11-guides.md#new-level-eg-a2).

## Contributing

Work is tracked in GitHub Issues: one issue = one branch = one pull request, Conventional Commits, squash merge.
See [CONTRIBUTING.md](CONTRIBUTING.md). Rules for the AI coding agent are in [CLAUDE.md](CLAUDE.md).

## License

No open-source license: **all rights reserved**. The code and course content are published for portfolio purposes;
see [CONTRIBUTING.md](CONTRIBUTING.md#license).
