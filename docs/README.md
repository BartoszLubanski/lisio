# Lisio wiki 🦊

Technical and product documentation of **Lisio**, a language-learning app: English for Polish speakers first of all, Spanish and Polish as beta.
Lisio is built with Kotlin Multiplatform and Compose Multiplatform for Android, desktop, web and iOS ([ADR-0010](adr/0010-target-platforms.md)).

It is a **portfolio and learning project** built to commercial standards: repository, CI, tests, architecture and a real release ([01](01-vision-and-goals.md#project-goal)).

The wiki describes the **current state** (what is in the code today) and the **target state** (how the project should look as it grows).
Wherever they differ, we name the roadmap stage that closes the gap.

## Contents

| # | Document | When to read |
|---|---|---|
| 01 | [Vision and goals](01-vision-and-goals.md) | First. Who it is for, why, what we do not do |
| 02 | [Architecture](02-architecture.md) | Before any larger code change |
| 03 | [Course content](03-course-content.md) | When adding or editing lessons, words, levels |
| 04 | [Learning engine](04-learning-engine.md) | When changing exercises, reviews, XP |
| 05 | [Data and state](05-data-and-state.md) | When changing how progress and settings are saved |
| 06 | [AI (Claude)](06-ai.md) | When we come back to AI (postponed today) |
| 07 | [Platforms](07-platforms.md) | Text-to-speech, microphone, notifications, iOS, desktop, web |
| 08 | [UI and design system](08-ui-and-design-system.md) | New screens and components |
| 09 | [Conventions and testing](09-conventions-and-testing.md) | Always, before the first commit |
| 10 | [Build and release](10-build-and-release.md) | Environment setup, CI, store releases |
| 11 | [Guides](11-guides.md) | Step-by-step: new unit, new exercise, new screen |
| 12 | [Roadmap and tech debt](12-roadmap-and-tech-debt.md) | Planning work |
| 13 | [Research: effective learning and competitors](13-research.md) | Before changing the teaching method |
| – | [Google Play](google-play.md) | Before an upload to the store: answers for the forms, store texts |
| – | [Glossary](glossary.md) | When you are not sure what a "unit", "box" or "warm-up" is |
| – | [Architecture decision records (ADR)](adr/README.md) | Why things are done the way they are |

## The project in one paragraph

All logic and all UI live in common code: the learning rules in `core/domain`, the screens in `composeApp/src/commonMain`. Platforms only provide
text-to-speech, speech recognition, storage and notifications through the `PlatformServices` interface.
The course content is one JSON file per level in the app resources. English A1 and A2 have 48 units each with 6 lessons, section tests and a final exam; three units so far also have a text to read, a text to write and a test.
Spanish A1 (beta) has 48 units, section tests and a final exam, and the Polish course for English speakers (beta) has its first 3 units.
Learner progress is stored locally on the device. Reviews use a box system (Leitner) with answer grades,
a cap for recognition-only practice and a daily planner that sends the learner to reviews first (learning engine v2, [ADR-0009](adr/0009-learning-engine-v2.md)).
AI features (role-plays, writing feedback, mnemonics) call the Claude API. They are **postponed** and hidden in releases. The app works fully offline.
An optional account keeps the progress the same on every device; for now it is for testers ([ADR-0011](adr/0011-backend-accounts-and-sync.md)).

## Project status (2026-12-27)

- ✅ Android and desktop: build and run, covered by unit and screen tests.
- ✅ English A1 and A2: 96 units, section tests, final exams ([03](03-course-content.md)). No language teacher has reviewed the texts yet.
- ✅ English in depth: reading, own writing and topic tests in all 96 units ([12](12-roadmap-and-tech-debt.md#stage-8-better-learning-and-content)).
- ⏸️ Beta courses, paused until English is deep enough: Spanish A1 (48 units) and Polish A1 for English speakers (3 units).
- ✅ Learning engine v2 ([04](04-learning-engine.md)).
- ✅ Git repository with an agreed workflow ([CONTRIBUTING.md](../CONTRIBUTING.md)) and agent guidance ([CLAUDE.md](../CLAUDE.md)).
- ⚠️ iOS: Kotlin code is ready, but there is no Xcode project in the repository ([07](07-platforms.md#3-ios)).
- ✅ Web: published as a [trial version](https://bartoszlubanski.github.io/lisio/) with every change of `main` ([07](07-platforms.md#5-web)).
- 🟨 Account and sync: work in the web and tester versions, hidden in releases until the privacy policy is published ([05](05-data-and-state.md#7-sync-with-the-account)).
- ⏸️ AI: postponed. Until then the AI features are hidden in releases ([06](06-ai.md)).
- ⏳ Google Play: the release build is ready ([10](10-build-and-release.md#android-google-play)), the store page and the test are not ([answers and texts](google-play.md)).

## Wiki maintenance rules

1. A code change that makes a sentence in the wiki wrong updates the wiki **in the same pull request**.
2. Architectural decisions (new library, new module, change in how data is stored) are recorded as ADRs in [`adr/`](adr/README.md).
3. Links to code are relative (`../composeApp/...`) so they work in the IDE and on GitHub.
4. The wiki is written in English. Polish appears only when quoting app content (UI strings, course content).
