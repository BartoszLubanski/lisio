# Lisio 🦊 – learn English and Spanish (Kotlin Multiplatform)

Lisio is a language-learning app for Polish speakers: **English and Spanish**, level A1 today. It is built for **Android and iOS** with
Kotlin Multiplatform and Compose Multiplatform. All logic and UI code is shared; each platform only provides
text-to-speech, the microphone, notifications and storage. Desktop and web are planned.

It is a portfolio project built to commercial standards: a documented architecture, ADRs, tests, automated checks and an
issue-driven workflow.

📚 **Project wiki (architecture, course content, learning engine, data, build, roadmap): [`docs/`](docs/README.md)**

## Highlights

- **Learning engine based on research** ([04](docs/04-learning-engine.md), [ADR-0009](docs/adr/0009-learning-engine-v2.md)):
  spaced repetition with answer grades, a recognition cap (only recall exercises build long-term strength),
  pretesting of new words without penalties, second-chance hints and a daily planner that keeps review debt low.
- **Adaptive placement test** that seeds reviews for skipped units.
- **Two courses, English 🇬🇧 and Spanish 🇪🇸 (Spain)**, each with **22 A1 units × 6 lessons** (grammar, new words, sentences,
  review, story) and 13 exercise types generated from
  one JSON content file.
- **Gamification without dark patterns**: XP, streaks with freezes, a daily goal, hearts with an optional no-hearts mode.
- **Pronunciation practice**: speaking exercises checked with the microphone (Android) and minimal pairs that are
  hard for Polish speakers (ship/sheep, think/sink…).
- **AI features** (role-play conversations, writing feedback, mnemonics) exist in the code, but are postponed and
  hidden in release builds until a proxy server exists ([ADR-0006](docs/adr/0006-ai-proxy-server.md)).

## Build and run

> Building from the terminal needs JDK 17 or 21 (Gradle 8.14 does not run on JDK 25), e.g. the JBR bundled with
> Android Studio: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`.
> Details: [docs/10-build-and-release.md](docs/10-build-and-release.md).

### Android

1. Install **Android Studio** (Ladybug or newer) with JDK 17.
2. *File → Open* → choose the `Lisio` folder.
3. Wait for the Gradle sync (Kotlin 2.4.21, Compose Multiplatform 1.11.1, AGP 8.13.2).
4. Pick the **composeApp** configuration and run it on a phone or emulator (Android 8.0+).
5. Unit tests: `./gradlew :composeApp:testDebugUnitTest`

### Desktop (Windows, macOS, Linux)

`./gradlew :composeApp:run` opens the app in a window (Esc = back). Progress is saved in the user data folder; audio uses the
system voices (install English / Spanish voices in the OS for listening exercises).

### iOS (requires a Mac)

The repository contains only the Swift files (`iosApp/iosApp`), not an Xcode project. With Xcode 15+:

1. Generate an empty project at <https://kmp.jetbrains.com> (Android + iOS, "Share UI") named **Lisio**.
2. Copy its `iosApp` folder (with the `.xcodeproj` file) into this project and replace `ContentView.swift` /
   `iOSApp.swift` with ours.
3. Add the entries from `iosApp/iosApp/Info.plist.additions.txt` to Info.plist.
4. Open `iosApp/iosApp.xcodeproj` in Xcode and run.

## Project structure

```
composeApp/src/
├─ commonMain/
│  ├─ composeResources/files/en-a1.json   ← English A1 course (words, sentences, grammar, stories, role-plays…)
│  ├─ composeResources/files/es-a1.json   ← Spanish A1 course (same schema)
│  └─ kotlin/pl/lisio/app/
│     ├─ App.kt            ← entry point: loads the course, navigation
│     ├─ model/            ← content models (kotlinx.serialization)
│     ├─ data/             ← app state, saving progress, XP, streak
│     ├─ logic/            ← learning engine: memory, exercises, planner, journal, placement, streak, text
│     ├─ ai/               ← Claude API client and prompts (postponed)
│     ├─ platform/         ← interfaces for system services
│     └─ ui/               ← Compose screens
├─ androidMain/   ← TTS, SpeechRecognizer, notifications (AlarmManager), SharedPreferences
└─ iosMain/       ← AVSpeechSynthesizer, notifications (UserNotifications), NSUserDefaults
```

More in [02-architecture](docs/02-architecture.md). Adding a level: [11-guides](docs/11-guides.md#new-level-eg-a2).

## Contributing

Work is tracked in GitHub Issues: one issue = one branch = one pull request, Conventional Commits, squash merge.
See [CONTRIBUTING.md](CONTRIBUTING.md). Rules for the AI coding agent are in [CLAUDE.md](CLAUDE.md).

## License

No open-source license: **all rights reserved**. The code and course content are published for portfolio purposes;
see [CONTRIBUTING.md](CONTRIBUTING.md#license).
