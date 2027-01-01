# 12. Roadmap and tech debt

Sizes: **S** up to half a day, **M** 1–3 days, **L** more than 3 days. Status: ⬜ to do · 🟨 in progress · ✅ done.
Tasks are tracked as GitHub issues; this page is the overview. State of 2026-12-27.

**What comes next**, in this order: what is left of English in depth: the grammar and words that the comparison with the A2 Key exam of Cambridge English found missing ([list in #288](https://github.com/BartoszLubanski/lisio/issues/288#issuecomment-8270289863)); the privacy policy (#221), which opens the account to more people; usage statistics with consent (#295);
ViewModels and the local database (stage 3); Google Play (stage 6).

**Direction (2026-11-21):** Lisio is a portfolio project built to commercial standards ([01](01-vision-and-goals.md#project-goal)).
Work that shows craftsmanship comes first: repository and CI, architecture, tests, four platforms ([ADR-0010](adr/0010-target-platforms.md)),
account and sync ([ADR-0011](adr/0011-backend-accounts-and-sync.md)), a real release. **AI is postponed** to the end ([ADR-0006](adr/0006-ai-proxy-server.md)).

| Stage | Goal | Why in this order |
|---|---|---|
| 0 | Foundations: git, public repository, CI | the first thing a recruiter sees; commit history from the start |
| 0.5 | Learning engine v2 ✅ | — |
| 1 | Library upgrades and data safety ✅ | prerequisite for desktop and web; stable IDs before any release and sync |
| 1.5 | More target languages (Spanish first) | builds on stable IDs and migrations from stage 1; paused since 2026-12-27: English A1 and A2 in depth come first (#288) |
| 1.8 | Interface languages (English and Polish) | a visitor from outside Poland can use the app |
| 2 | Desktop ✅ without installers | cheap, speeds up development, enforces clean platform code |
| 3 | Architecture and local database | the strongest portfolio point; asynchronous repositories needed for web |
| 4 | Web ✅ as a trial version | anybody can open the app from the README |
| 5 | Account and sync, for testers so far | backend, offline + sync |
| 6 | Android release | the full publishing process |
| 7 | iOS | requires a Mac |
| 8 | Better learning and content | improving the method and the material |
| 9 | AI (future) | once the rest is stable |

Internal testing on Google Play can start any time after stage 1, regardless of the order.

## Stage 0: Foundations

| Task | Size | Status |
|---|---|---|
| Git repository, layered import of the existing code (#3), workflow and conventions ([CONTRIBUTING.md](../CONTRIBUTING.md)) | S | ✅ |
| Agent guidance and repository setup: labels, milestones, merge settings, [CLAUDE.md](../CLAUDE.md) (#9) | M | ✅ |
| Code comments in English (#2) | M | ✅ |
| CI: tests + `assembleDebug` + docs link check on every pull request (#5) | S | ✅ |
| Documentation in English (#4) | L | ✅ |
| README as a portfolio landing page: screenshots drawn by the tests, architecture, how to run, wiki link (#296) | S | ✅ |
| Pre-push hook with tests, build and link check (#27) | S | ✅ |
| Repository public; CI for Android, desktop, web and docs; Dependabot (#134) | S | ✅; the iOS job is started by hand for now (#161) |
| Security features, dependency graph, code scanning, license and community files ([10 §4](10-build-and-release.md#security-features-of-github-143), #143) | S | ✅, only secret scanning is still off |
| Code style, static analysis and test coverage checked in CI ([09](09-conventions-and-testing.md#1-code-style), #138) | S | ✅ |
| Changed screens shown and checked in pull requests ([09](09-conventions-and-testing.md#reference-pictures-of-the-screens), #139) | S | ✅ |
| Branch protection: pull request and the "All checks" job required on `main` (#143) | S | ✅ |
| GitHub Project board (needs the `project` token scope) | S | ⬜ |
| Content validation test ([03 §4.4](03-course-content.md#44-validation)): `ContentValidator` on the real content (#21) | M | ✅ |
| `ExerciseFactory` tests with `Random(seed)` for all units and lessons (`CourseContentTest`) | M | ✅ |

## Stage 0.5: Learning engine v2 ✅ (2026-11-21)

Based on [13](13-research.md), decision [ADR-0009](adr/0009-learning-engine-v2.md), description [04](04-learning-engine.md).

| Task | Status |
|---|---|
| Grades AGAIN / HARD / GOOD; promotion counted from the last answer | ✅ |
| Recognition cap (choice → max box 2 for words and sentences) | ✅ |
| Reversed picture exercise: EN → picture, the options are pictures only | ✅ |
| First encounter with a word without penalty + "New word" label, always recognition | ✅ |
| Second chance with a hint (typing, sentence building) | ✅ |
| Answer log + daily statistics + "Learning effectiveness" in the profile | ✅ |
| Daily planner "Learn" + "Next" on the result screen + soft new item limit | ✅ |
| Adaptive placement test + seeding reviews | ✅ |
| Streak freezes | ✅ |
| Interleaved grammar in the "Review" lesson | ✅ |
| No-hearts mode | ✅ |
| 27 new tests (`EngineV2Test`, `CourseContentTest`) | ✅ |
| Manual check on a device: "Learn" card, EN → picture, first encounter without penalty, profile ✅ (emulator); second chance, placement test, "Next" on the result screen, streak freezes ⬜ | 🟨 |

## Stage 1: Library upgrades and data safety

| Task | Size | Status |
|---|---|---|
| Upgrade Kotlin 2.4.21, Compose Multiplatform 1.11.1, AGP 8.13.2, Gradle 8.14.8 (#20) | M | ✅ |
| Android app in its own module, AGP 9.1.1, Gradle 9.5.1, Kotlin 2.5.0, Compose Multiplatform 1.13.0 (#151) | M | ✅ |
| AI feature flag: hidden in releases (debug builds only), API key field not visible (#19) | S | ✅ |
| UI strings in resources: lesson flow (#6), Home and AI screens (#15) | M | ✅ |
| Stable content IDs ([ADR-0004](adr/0004-stable-content-ids.md)): a script assigning IDs in `a1.json` + validation (#17) | M | ✅ |
| `schemaVersion` in saved state + migration mechanism + backup before migration ([05 §4](05-data-and-state.md#4-migrations)) (#16) | M | ✅ |
| Migration 1→2: positional keys → IDs (#18) | M | ✅ |
| `Store.load()` never silently resets the state (#16) | S | ✅ |

## Stage 1.5: More target languages ✅ (2026-11-22)

Decision: [ADR-0012](adr/0012-multiple-target-languages.md). Milestone "Stage 1.5: Multiple target languages".

| Task | Size | Status |
|---|---|---|
| ADR-0012 and wiki (#36) | S | ✅ |
| Course catalog, `en-a1.json`, loading the selected course (#37) | M | ✅ |
| Per-course progress and settings, migration 2→3 (#38) | M | ✅ |
| `LanguageProfile` for answer checking and text processing (#40) | M | ✅ |
| Content tooling for several languages (#43) | S | ✅ |
| Speech in the course language (#41), UI strings naming the language (#42) | M | ✅ |
| Course picker (#39), optional pronunciation pairs (#44) | M | ✅ |
| Spanish A1: pilot units 1–3 (#45), units 4–22 (#46) | L | ✅ |

## Stage 1.6: Visual redesign

Mockups: the "Lisio – redesign ekranów" canvas. Milestone "Stage 1.6: Visual redesign".

| Task | Status |
|---|---|
| Palette, Nunito, warm ground (#67) | ✅ |
| Line icons instead of emoji in the UI (#68), fox mascot (#69) | ✅ |
| Learn tab (#70), Practice / Grammar / Words / Profile (#71) | ✅ |
| Lesson screens with the Spanish typing bar (#72) | ✅ |
| Course picker, grammar reader, story and AI screens (#73) | ✅ |
| App icon with the new fox (#89) | ✅ |

## Stage 1.8: Interface languages

Decisions: [ADR-0015](adr/0015-interface-languages.md), [ADR-0016](adr/0016-language-to-learn-in.md).

| Task | Size | Status |
|---|---|---|
| ADR-0015 and the plan (#226) | S | ✅ |
| English interface with a switch (#228) | M | ✅ |
| Courses know the language they are explained in (#229) | S | ✅ |
| Neutral names of content fields, course codes like `pl-en` (#230) | M | ✅ |
| Polish as a target language: answer checking and content tools (#231) | M | ✅ |
| Polish A1 for English speakers, plan and pilot of three units (#232) | L | ✅ as beta |
| One choice of the language to learn in, for the interface and the courses; the pilot offered as beta (#284) | M | ✅ |
| One screen to choose a course, with flags of both its languages (#286) | S | ✅ |
| Planned courses shown as plans, without lessons ([ADR-0018](adr/0018-planned-courses.md), #335) | S | ✅ |
| Polish A1 for English speakers, units 4–48 ([plan](03-course-content.md#polish-a1-for-english-speakers)) | L | ⬜ paused, English comes first (#288) |

## Stage 2: Desktop

[ADR-0010](adr/0010-target-platforms.md), [07 §4](07-platforms.md#4-desktop).

| Task | Size | Status |
|---|---|---|
| `jvm("desktop")` target, `desktopMain` source set, app window (#22) | S | ✅ |
| `DesktopServices`: file storage, text-to-speech (system commands or none), `stt.available = false`, sound (#23) | M | ✅ |
| `actual PlatformBackHandler` (Esc) (#22) | S | ✅ |
| Wide-window layout (centered content, max width) + keyboard shortcuts (Enter, 1–4) (#24) | M | ✅ |
| Logic tests running on the desktop target (`desktopTest`, #22) | S | ✅ |
| Installers (`compose.desktop`: msi/dmg/deb) and GitHub Releases from CI (#25) | M | ⬜ |

## Stage 3: Architecture and local database

[02 §4](02-architecture.md#4-migration-plan-order-matters).

| Task | Size | Status |
|---|---|---|
| Rules of a lesson as a pure state (`LessonState`) + tests (#245) | M | ✅ |
| Immutable state, observed instead of the `Store.version` counter (#254, #256, #258, #260) | L | ✅ |
| Learning rules, course model and saved state in a module of their own, `:core:domain` ([ADR-0017](adr/0017-gradle-modules.md), #322) | M | ✅ |
| `Navigator` with a stack of screens (#321) | S | ✅ |
| ViewModels per screen; screens without `AppController` (#321) | L | ⬜ |
| SQLDelight (Android, iOS, JVM, web) behind asynchronous repositories; answer log in a `review_log` table ([ADR-0008](adr/0008-data-persistence.md)) | L | ⬜ |
| `enum ExerciseKind` instead of strings (#247) | S | ✅ |
| `kotlinx-datetime` + `Clock` | S | ⬜ |

## Stage 4: Web

[ADR-0010](adr/0010-target-platforms.md), [07 §5](07-platforms.md#5-web).

| Task | Size | Status |
|---|---|---|
| `wasmJs { browser() }` target, `wasmJsMain` source set, start page (#198) | S | ✅ |
| `WebServices`: speech via the Web Speech API, storage in localStorage, one tab at a time (#199) | M | ✅ |
| First visit: loading page, browsers that are too old, on-screen keyboard, fonts, size (#200) | S | ✅ |
| Integration with the browser back button (#199) | S | ✅ |
| Deployment to GitHub Pages from CI (#201) | S | ✅ |
| Link in the README, as a trial version (#296) | S | ✅ |
| Check in Safari on an iPhone and in Firefox, then drop the word "trial" (#201) | S | ⬜ |

## Stage 5: Account and sync

[ADR-0011](adr/0011-backend-accounts-and-sync.md).

| Task | Size | Status |
|---|---|---|
| Choose the provider: Firebase through its web API ([ADR-0011](adr/0011-backend-accounts-and-sync.md)) | S | ✅ |
| Progress that can be merged: parts per device, dates of change, `StateMerge` ([05 §6](05-data-and-state.md#6-merging-progress-from-two-devices), #210) | M | ✅ |
| `AuthRepository`: optional account with e-mail and password, also deleting it ([02](02-architecture.md#simplified-flow), #212); later Google / Apple | M | 🟡 for testers (#241); for everybody after the privacy policy (#221) |
| `SyncRepository`: exchange of states at the start and after a lesson, access rules ([05 §7](05-data-and-state.md#7-sync-with-the-account), #213) | L | 🟡 for testers; tests of the rules need the Firebase emulator |
| Privacy policy (#221): the draft waits for a contact address and the region of the database from the maintainer | M | 🟨 |
| Crash reporting (Crashlytics on Android and iOS), only with consent | S | ⬜ |

## Stage 6: Android release

| Task | Size | Status |
|---|---|---|
| **Decision: age group.** 16 and over, confirmed when an account is created ([01](01-vision-and-goals.md#who-it-is-for)) | S | ✅ |
| A version for friends before the store: the beta APK ([10](10-build-and-release.md#before-the-app-goes-to-friends)) | S | 🟨 |
| Test mode off for new learners in releases; the switch stays in the profile | S | ✅ #236 |
| Reminders after a phone restart ([07 §2](07-platforms.md#known-android-gaps)) | S | ✅ #173 |
| R8 + release build test | S | ✅ #236 |
| Icon, screenshots, privacy policy (#221). Store texts and answers for the forms are ready: [Google Play](google-play.md) | M | 🔨 |
| Accessibility: screen reader, contrast, large font, keyboard ([08 §7](08-ui-and-design-system.md#7-accessibility)) | M | ✅ #187, #238 |
| Automated releases from CI (signed AAB → a Google Play testing track) | M | ⬜ |
| Closed testing on Google Play → production | — | ⬜ |

## Stage 7: iOS

| Task | Size | Status |
|---|---|---|
| Xcode project in the repository + build in CI (macOS) | M | ⬜ |
| Speech recognition (`SFSpeechRecognizer`) | M | ⬜ |
| Back gesture | S | ⬜ |
| TestFlight → App Store | M | ⬜ |

## Stage 8: Better learning and content

| Task | Size | Status |
|---|---|---|
| Exercise weight (recognition vs. recall) in memory updates | S | ✅ (v2) |
| Daily limit of new items | S | ✅ (v2) |
| `Scheduler` interface; FSRS experiment (on answer log data) | M | ⬜ |
| Review length limit after a long break (avalanche of due items) (#183) | S | ✅ |
| Grammar production: gap fills, "find the mistake", transformations (#114) | L | ✅ |
| "Common mistake" as an exercise (#115) | S | ✅ |
| Stories listening-first (text revealed afterwards) (#116) | S | ✅ |
| Complete English A1: 48 units, section tests, final exam (#110) | L | ✅ |
| Typing whole sentences with fair grading (#112) | M | ✅ |
| Listening and speaking tasks can be put off, but not past the end of the level (#113) | M | ✅ |
| Unit mastery check before "Now you can…" (#119) | M | ✅ |
| Separate memory per skill (recognition, recall, listening, speaking) (#118) | L | ✅ |
| Register of mistakes typical for Poles + targeted exercises (#115) | L | ✅ |
| Word pictures instead of emoji, bundled with the app (#102) ([03](03-course-content.md#46-word-pictures)) | M + images | ✅ |
| Downloadable content packages (JSON + images + recordings, version and checksum) | M | ⬜ |
| Words in new sentences: 630 extra sentences for reviews (#117) | L (content) | ✅ |
| Real-life situations, one per section of English A1 (#121) | M | ✅ |
| Speed round: a minute of recognising known words (#90) | M | ✅ |
| The same situations for Spanish A1; a local AI model as the partner | M | ⬜ |
| Longer reading texts built from known words (input) | L (content) | ✅ English A1 and A2 (#288) |
| Content sources per unit (YAML) + merge tool | M | ⬜ |
| English A2, part 1: people, food and shopping, units 1–16 (#223) | L (content) | ✅ |
| English A2, part 2: city, travel, school, work and technology, units 17–32 (#224) | L (content) | ✅ |
| English A2, part 3: health, nature, culture and stories, final exam; the level is visible for everybody (#225) | L (content) | ✅ |
| Spanish A1, units 23–28: the first two sections are complete (#271) | M (content) | ✅ |
| Spanish A1, units 29–33: everyday life (#273) | M (content) | ✅ |
| Spanish A1, units 34–40: among people (#276) | M (content) | ✅ |
| Spanish A1, units 41–48: the world and stories (#278) | M (content) | ✅ |
| Spanish A1: final exam, situations and minimal pairs (#281, [03](03-course-content.md#spanish-a1)) | M (content) | ✅ |
| Spanish A1 offered as beta: nobody who knows Spanish has checked the texts yet (#289) | S | ✅ |
| English A1 and A2 in depth: reading, own writing, more grammar, a test after every topic (#288) | L (content) | 🟨 the maintainer accepted the pilot on 2026-12-27; all 104 units are complete, the texts get longer and harder with the level, words of earlier units come back in later ones (#315), and a seventh section of A2 teaches the common words that were missing (#337). Left: a check against public requirements |
| Pilot: three English units in their complete form (#290, [03](03-course-content.md#units-in-their-complete-form)) | M | ✅ |
| Spanish A2, new languages, English B1 | L (content) | ⬜ after English A1 and A2 in depth |

## Stage 9: AI (future)

Current state and plan: [06](06-ai.md).

| Task | Size | Status |
|---|---|---|
| Quick fix: `effort: low`, `stop_reason` handling (the key is out of backups since #185) | S | ⬜ |
| XP for AI only once per task (today it can be farmed by repeating) | S | ⬜ |
| Proxy server (the chosen backend's server functions), installation token, quotas ([ADR-0006](adr/0006-ai-proxy-server.md)) | L | ⬜ |
| `AiRepository` in the app, remove the API key field | M | ⬜ |
| Safety rules in prompts + evaluation set | M | ⬜ |
| Structured replies (rating, corrections, **mistake tags**) + native correction UI | M | ⬜ |
| Mistakes found by AI go to reviews and the mistake register (AI ↔ learning engine) | M | ⬜ |
| Streaming role-plays | M | ⬜ |

## Later / to decide

- Product analytics with consent (#295): the age group is decided, the privacy policy (#221) comes first.
- Parent / teacher dashboard (needs the backend from stage 5).

---

## Tech debt register

Every item has an owner stage in the roadmap. New debt is added here (or as a `tech-debt` issue), not as `TODO` comments scattered across the code.

| # | Debt | Location in code | Risk | Stage |
|---|---|---|---|---|
| D1 | ~~Position-based progress keys~~ stable content IDs since #18 | `logic/Memory.kt` (`keyWord`…), `ui/AppController.kt` (`isDone`) | ✅ paid | 1 |
| D2 | ~~Silent state reset on read errors~~ copies and messages since #16, #170 | `data/StateStorage.kt` | ✅ paid | 1 |
| D20 | ~~Outdated Kotlin and Compose~~ upgraded in #20 and #151 | `gradle/libs.versions.toml` | ✅ paid | 1 |
| D3 | API key in the app (out of the progress and backups since #185) | `ai/Claude.kt`, `Store.apiKey` | 🟠 debug-only once AI is hidden in releases | 1 (hide), 9 |
| D4 | No `stop_reason` handling; small `max_tokens` with the model's default thinking | `ai/Claude.kt` (`send`) | 🟡 (AI postponed) | 9 |
| D22 | AI XP can be farmed by repeating ("Check with AI", role-play summary) | `ui/AiScreens.kt` | 🟡 (AI postponed) | 9 |
| D7 | `AppController` as a god object; screens depend on it | `ui/AppController.kt`, all `ui/*Screen.kt` | 🟠 cost of change | 3 |
| D8 | ~~Lesson logic mixed with UI and navigation~~ the rules are in `LessonState` since #245 | `logic/LessonState.kt` | ✅ paid | 3 |
| D9 | ~~Mutable state + `version` counter~~ immutable and observed since #260 | `data/AppState.kt` | ✅ paid | 3 |
| D21 | Synchronous data access. The web version works with localStorage; SQLDelight in the browser needs asynchronous access | `data/AppState.kt` (`Store`) | 🟡 blocks the database, not the web | 3 |
| D10 | ~~Exercise types as strings~~ an enum since #247 | `logic/ExerciseKind.kt` | ✅ paid | 3 |
| D11 | ~~UI strings in code~~ in resources since #6 and #15, in two languages since #228 | `composeResources/values*` | ✅ paid | 1 |
| D15 | TTS engine shut down only when a new one replaces it; services hold the `Activity` | `AndroidServices.kt`, `MainActivity.kt` | 🟡 | 3 |
| D17 | Answer log only in `AppState` (1,000 entries, whole state saved on every answer) | `data/AppState.kt`, `logic/Journal.kt` | 🟡 short history, save cost | 3 |
| D18 | ~~Shared components inside a screen file~~ `LessonScreen.kt` is split since #262 | `ui/ExerciseParts.kt` | ✅ paid | 3 |
| D5 | ~~Test mode on by default~~ off for new learners in releases since #236 | `AppState.unlockAll`, `Store` | ✅ paid | 6 |
| D6 | ~~Reminders do not survive a phone restart~~ restored since #173 | `AndroidServices.kt` (`ReminderRestoreReceiver`) | ✅ paid | 6 |
| D14 | ~~`Tts.available` is always `true` on Android~~ real voice status since #109 | `AndroidServices.kt` (`AndroidTts`) | ✅ paid | 6 |
| D16 | Texts are marked with their language, but TalkBack ignores it and reads English words with a Polish voice ([08 §7](08-ui-and-design-system.md#7-accessibility)); the layout at 200% text size is not checked on every screen | `ui/*` | 🟢 | 6 |
| D13 | No Xcode project | `iosApp/` | 🟠 iOS cannot be built without manual work | 7 |
| D12 | 19 `catch (Exception)` blocks, three of them empty (sounds and speech on Android) | whole project | 🟢 | ongoing |
| D19 | Boxes earned in v1 through recognition alone remain (they even out in reviews) | `AppState.mem` | 🟡 temporarily inflated strength for testers | — |
