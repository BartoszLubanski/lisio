# 10. Build and release

## 1. Environment

| Tool | Version | Notes |
|---|---|---|
| Android Studio | Panda 2 (2025.3.2) or newer | AGP 9.1 needs it; Panda 3 Patch 1 is the first with full support for API 37 |
| JDK for Gradle | **17 or 21** | CI uses 17, the JBR of Android Studio is 21 |
| Android SDK | platform 37.0, build tools 36.0.0 | path in `local.properties` (`sdk.dir`), the file is not committed |
| Xcode | 26.2+ (Mac only) | the App Store accepts builds from Xcode 26 on (since 2026-04-28), Firebase will need 26.2; Kotlin 2.5 supports Xcode up to 27.0 |

### ⚠️ Pitfall: JAVA_HOME in the terminal

A build in the terminal uses the system default Java. If that is only a runtime (JRE), the Android build fails with
`does not provide the required capabilities: [JAVA_COMPILER]`; versions other than 17 and 21 are not tested.
Android Studio uses its own JBR, so the problem does not occur there. In a terminal (PowerShell), set before building:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
```

Permanent fix: add `org.gradle.java.home=...` to your user-level `~/.gradle/gradle.properties` (not the project file)
or point the `JAVA_HOME` user environment variable to the JBR / JDK 21.

### ⚠️ Pitfall: antivirus that scans HTTPS (Windows)

Some antivirus programs (e.g. Norton Web Shield) sign every HTTPS connection with their own certificate. Windows trusts it, Java does not, and
Gradle then only says that a plugin or library `was not found in any of the following sources`. It fails only when something has to be downloaded.
A JDK with the `jdk.crypto.mscapi` module can use the certificates of Windows (the JBR of Android Studio does not have it, Temurin and Azul do):

```
./gradlew -Djavax.net.ssl.trustStoreType=Windows-ROOT :androidApp:assembleDebug
```

## 2. Main commands

| Goal | Command |
|---|---|
| Debug APK | `./gradlew :androidApp:assembleDebug` |
| Install on a connected device | `./gradlew :androidApp:installDebug` |
| Tests of the rules and of the courses (Android JVM) | `./gradlew :composeApp:testAndroidHostTest` |
| Tests of the rules, a few seconds | `./gradlew :core:domain:desktopTest` |
| Tests of the screens, the account and the sync (desktop JVM); pictures in `composeApp/build/screens` | `./gradlew :composeApp:desktopTest` |
| Pictures of the README, after a change of the look | `./gradlew :composeApp:desktopTest --tests pl.lisio.app.ReadmePicturesTest --tests pl.lisio.app.ReadmeEnglishPicturesTest`, then `python scripts/readme_images.py` (needs Pillow) |
| Run the desktop app | `./gradlew :composeApp:run` |
| Kotlin compilation only (quick check) | `./gradlew :composeApp:compileAndroidMain` |
| Release (AAB for Google Play) | `./gradlew :androidApp:bundleRelease` |
| APK for testers | `./gradlew :androidApp:assembleBeta` |
| Desktop: installer for the current OS | `./gradlew :composeApp:packageDistributionForCurrentOS` |
| iOS framework (Mac) | `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64` |
| Docs link check | `python scripts/check_links.py` |
| Web: development server | `./gradlew :composeApp:wasmJsBrowserDevelopmentRun` |
| Web: production build, about 5 minutes; result in `composeApp/build/dist/wasmJs/productionExecutable` | `./gradlew :composeApp:wasmJsBrowserDistribution` |
| Web: does the code compile | `./gradlew :composeApp:compileKotlinWasmJs` |

On Windows the iOS targets are disabled; `kotlin.native.ignoreDisabledTargets=true` in `gradle.properties` hides the warning.
Desktop and web task names come from the Kotlin and Compose plugins; `./gradlew :composeApp:tasks` lists them.

## 3. Build configuration

- Library and plugin versions live only in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml). No versions in `build.gradle.kts`.
- `applicationId` / `namespace` of the application: `pl.lisio.app`; the shared library uses the namespace `pl.lisio.app.shared` (the two must differ).
- App version: `versionCode` and `versionName` in [`androidApp/build.gradle.kts`](../androidApp/build.gradle.kts).
  Rule: `versionName = MAJOR.MINOR.PATCH`, changed by hand before a release. `versionCode` of a release is the number of commits, so on `main` it grows with
  every pull request. It needs the whole history: a shallow clone (the default in GitHub Actions) gives a wrong, low number. Debug builds always have 1.
- Compose resources: the `Res` class in the `pl.lisio.app.resources` package, always generated (`generateResClass = always`).

### Dependency updates

- A quarterly version review (Kotlin, Compose Multiplatform, AGP, Ktor). Always **Kotlin and Compose Multiplatform together**, following the JetBrains compatibility table.
- **The versions limit each other**, so "the newest of everything" does not work. State of December 2026: Kotlin 2.5.0 supports Gradle up to 9.8.1 and
  AGP up to 9.4.1; Android Studio Panda 2 opens projects with AGP up to 9.1; AGP 9.1 needs Gradle 9.3.1 or newer; Compose 1.13 and `androidx.core` 1.20
  need AGP 9.1 and compileSdk 37. That is why Dependabot does not propose new AGP versions, and a Gradle update needs a look at Kotlin's limit.
- An update is a separate pull request with a full manual test on Android.
- Ktor pins the npm package `ws` to a version with known vulnerabilities, so [`build.gradle.kts`](../build.gradle.kts) overrides it (#318). The browser never runs it. With every new Ktor
  check whether the override can go; after any change of npm packages run `./gradlew kotlinWasmUpgradePackageLock`.
- `targetSdk` is raised before the Google Play deadline (usually every year in August). It is 36 now (#186), required for new apps since 2026-08-31. With every change check on an emulator with that API: system bars, keyboard, back button and back gesture, rotation, notifications.
  At the same time look at the minimum versions ([ADR-0014](adr/0014-minimum-system-versions.md)).

## 4. Continuous integration

Checks run in two places (#134):

- **On your machine:** [`.githooks/pre-push`](../.githooks/pre-push) runs before every push: the docs link check, the code style, then unit tests, desktop tests with their coverage,
  `assembleDebug` and the compilation of the web version (skipped for docs-only changes). A failure blocks the push. Enable it once per clone with `git config core.hooksPath .githooks`.
- **On GitHub:** [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) runs on every pull request and every push to `main`.
  Standard runners, macOS included, are free for public repositories.

| Job | Runner | Steps | Status |
|---|---|---|---|
| Code style and analysis | ubuntu-latest | `detekt` ([09](09-conventions-and-testing.md#1-code-style)); the findings are on the page of the run | ✅ |
| Android tests and build | ubuntu-latest | `testAndroidHostTest` (includes content validation) → `assembleDebug` → debug APK as an artifact | ✅ |
| Desktop tests and screenshots | ubuntu-latest | `desktopTest` with coverage: table on the page of the run, at least 90% of the domain ([09](09-conventions-and-testing.md#test-coverage)) → 30 screens compared with their [reference pictures](09-conventions-and-testing.md#reference-pictures-of-the-screens) → pictures of the app screens as the `screenshots` artifact, the report as `coverage` | ✅ |
| Web build | ubuntu-latest | `wasmJsDevelopmentExecutableCompileSync`: finds compilation and linking errors of the web version | ✅ |
| iOS tests and framework | macos-latest | `iosSimulatorArm64Test` → `linkDebugFrameworkIosSimulatorArm64` (the Xcode build follows once the project is in the repository) | off, started by hand |
| Docs link check | ubuntu-latest | `python scripts/check_links.py` (relative links and anchors) | ✅ |
| All checks | ubuntu-latest | green only when every job above succeeded (iOS may be skipped); **the one check to require in branch protection** | ✅ |
| PR title | ubuntu-latest | `#<issue> <type>(<scope>): <summary>`, separate workflow | ✅ |
| Web page | ubuntu-latest | separate workflow [`pages.yml`](../.github/workflows/pages.yml), on a push to `main`: `wasmJsBrowserDistribution`, the coverage report and its badge → GitHub Pages | ✅ |
| CodeQL | ubuntu-latest | separate workflow [`codeql.yml`](../.github/workflows/codeql.yml), when a workflow, a script or the web page changes, and every Monday: GitHub's code scanner | ✅, without the Kotlin code (below) |
| Dependency graph | ubuntu-latest | separate workflow [`dependency-graph.yml`](../.github/workflows/dependency-graph.yml), on a push to `main` that changes the build files: tells GitHub which libraries are inside the app | ✅ |
| Desktop installers | Windows, macOS, Linux | on a version tag: installers → GitHub Releases | planned (#25) |
| `release-android` (stage 6) | ubuntu-latest | on a version tag: signed AAB → a Google Play testing track | planned |

**iOS is not tested in CI at the moment (#160).** GitHub often had no macOS runner for the job, which then failed after 15 minutes without running.
Start it by hand before a change to `iosMain` is merged (Actions → CI → Run workflow, pick the branch). `./gradlew :composeApp:compileKotlinIosSimulatorArm64`
also works on Windows and Linux: it finds compilation errors, but runs no tests. Turning the job back on: #161.

Rules for workflows: read-only permissions by default, actions pinned to commit hashes, values from pull requests (titles, branch names)
only through environment variables, never pasted into a script. Java comes from the runner image and is not downloaded.

[Dependabot](../.github/dependabot.yml) opens grouped updates once a month: Kotlin and Compose together, other libraries, GitHub Actions.
Its titles carry no issue number.

### Security features of GitHub (#143)

The files are in the repository, the switches are in the settings and only the maintainer can turn them.

| Feature | Where | What it does |
|---|---|---|
| Private vulnerability reporting | Settings → Advanced Security | the form that [`SECURITY.md`](../SECURITY.md) links to |
| Dependency graph | Settings → Advanced Security | the list of libraries; GitHub does not read Gradle files, so `dependency-graph.yml` sends it. Without the switch that workflow fails |
| Dependabot alerts and security updates | Settings → Advanced Security | a warning and a pull request when a library has a known vulnerability. Only libraries inside the app are on the list. The tools of the build and the tests are left out on purpose (#318): they come with AGP and Kotlin, Dependabot cannot update them one by one, and their alerts would hide the important ones. A new version of a plugin brings newer ones |
| Secret scanning and push protection | Settings → Advanced Security | stops a push that contains a password or a private key. The Firebase web key in `account/Firebase.kt` is public on purpose (it only names the project): close such an alert |
| Code scanning | `codeql.yml` | reads workflows, scripts and the web page. **Not the app:** CodeQL supports Kotlin up to 2.4.2x, the app uses 2.5 (December 2026); its code is read by detekt. Check again when CodeQL is updated |
| Rules for `main` | Settings → Rules → Rulesets → New ruleset → Import a ruleset → [`main.json`](../.github/rulesets/main.json) | changes only through a pull request with green "All checks", squash merge, no force push, no deletion. After a change in the settings export the file again |

## 5. Signing and publishing

### Android (Google Play)

1. **Key.** The upload key is a `.jks` file **outside the repository**, made and kept by the maintainer. **Play App Signing** enabled. The build reads four values from
   `~/.gradle/gradle.properties` (or, in CI, from `ORG_GRADLE_PROJECT_…` variables). Without all four the release build works, but stays unsigned.

   ```
   lisio.keystore=C:/somewhere/safe/lisio.jks
   lisio.keystore.password=…
   lisio.key.alias=…
   lisio.key.password=…
   ```

2. **Build.** `./gradlew :androidApp:bundleRelease` gives the bundle for the store, `:androidApp:assembleRelease` an APK for a phone. R8 makes the code smaller and removes unused resources:
   the APK has 14 MB, most of it pictures, and a debug one 51 MB (December 2026). The libraries bring their own rules; ours are in [`proguard-rules.pro`](../androidApp/proguard-rules.pro).
   Keep `androidApp/build/outputs/mapping/release/mapping.txt` of every version given to other people: without it the stack traces cannot be read. The native file of a library supports 16 KB memory pages.
3. Tracks: *internal testing* → *closed testing* (required for new developer accounts: at least 12 testers for 14 days, check the current rules) → *production* (staged rollout 10% → 50% → 100%).
4. Play Console forms and store texts: [prepared answers](google-play.md).

### Android for testers

`./gradlew :androidApp:assembleBeta` builds `androidApp/build/outputs/apk/beta/androidApp-beta.apk`: the release with the account ([02](02-architecture.md#simplified-flow), #241).
It is called "Lisio Beta" and has the id `pl.lisio.app.beta`, so it stands next to the app from the store, with its own progress. The testers sign in on the web page with the same account.

- Build it from `main`: the number of the version is the number of commits, and an update needs a higher one.
- It is always signed with the debug key of the maintainer's computer (`~/.android/debug.keystore`). Keep a copy of that file: with another key the testers have to uninstall the app first,
  and only the progress in an account survives that.
- Do not give debug builds to testers: they show unfinished features (AI) and are several times bigger.

#### Before the app goes to friends

The web page needs nothing more: it is public, works without an account and offers no new accounts. The APK does offer them, so first:

- [ ] Privacy policy published and linked in the app (#221). It needs a contact address and the region of the database, both from the maintainer.
- [ ] The rules in the Firebase console are the same as [`firestore.rules`](../firestore.rules) ([05 §7](05-data-and-state.md#7-sync-with-the-account)).
- [ ] A copy of the debug key outside this computer (above).
- [ ] The [release checklist](#6-release-checklist) on a real phone with the beta APK: a lesson, an account, the same progress on the web page, an update over the older version, deleting the account.
- [ ] A way to deliver it: the file itself, or Firebase App Distribution, which also announces new versions (not set up; it needs the e-mail addresses of the testers).
- [ ] A short message for the testers: Android 12 or newer, how to allow an app from outside the store, what is beta, that no teacher has reviewed the texts, where to report problems. There are no crash reports, so somebody has to tell us.

Friends with an iPhone use the web page. Safari deletes its data after 7 days without a visit, and only an account keeps the progress; the page cannot create one.

### iOS (App Store)

1. Apple Developer account, bundle ID `pl.lisio.app`, certificates and profiles (automatic management in Xcode).
2. Xcode project in the repository (missing today, see [07](07-platforms.md#3-ios)).
3. TestFlight → App Review. Permission descriptions in `Info.plist` are required (microphone, speech recognition).
4. The "App Privacy" form (privacy labels), and for children the Kids category with its requirements.

### Desktop (GitHub Releases)

1. Installers from `compose.desktop` (`nativeDistributions`: msi, dmg, deb), built in CI on the runner of each OS on a version tag.
2. Installer version matches `versionName`.
3. Without code signing the OS warns on installation (Windows SmartScreen, macOS Gatekeeper). Acceptable for a portfolio project; explain it in the README.

### Web (GitHub Pages)

1. [`pages.yml`](../.github/workflows/pages.yml) publishes the production build at <https://bartoszlubanski.github.io/lisio/> on every push to `main` that changes more than docs (#201). It can also be started by hand: Actions → Web page → Run workflow.
   The job that builds can only read the repository; the job that publishes runs no code of the project.
2. The README links to the page as a trial version. "Trial" goes away after the page has been opened in Safari on an iPhone and in Firefox.
3. The loading page is ready (#200), see [07 §5](07-platforms.md#5-web).

## 6. Release checklist

**Blockers for the first release**
- [x] AI features hidden in releases, API key field not visible ([06](06-ai.md), AI postponed)
- [x] Stable content IDs and progress key migration ([ADR-0004](adr/0004-stable-content-ids.md))
- [x] Test mode (`unlockAll`) off for new learners (#236)
- [x] Age group: 16 and over, confirmed when an account is created ([01](01-vision-and-goals.md#who-it-is-for))
- [x] If there are accounts: account deletion in the app (#212)
- [ ] If there are accounts: a page with the way to delete an account without the app, required by Google Play (#221)
- [ ] If there are accounts: check in the Firebase console that the database is in an EU region ([ADR-0011](adr/0011-backend-accounts-and-sync.md))
- [ ] Privacy policy published (#221)
- [x] R8 enabled, release build tested on an emulator (#236)

**Before every release**
- [ ] `versionCode` increased, `versionName` matches the changelog
- [ ] CI green, unit tests and content validation pass
- [ ] Updating from the previous version **keeps progress** (install the old version, do 2 lessons, update)
- [ ] Manual test: first launch, placement test, a lesson of each type (0–5), daily review, out of hearts, result screen
- [ ] Text-to-speech, microphone (granted and denied), reminder (turn on and receive), silent mode
- [ ] AI not visible in releases (while AI is postponed)
- [ ] Desktop and web: launch, a lesson with the keyboard, wide window, progress saved after restart
- [ ] Small screen (e.g. 360×640 dp) and large system font
- [ ] Changelog for users (in Polish, 2–4 points)
