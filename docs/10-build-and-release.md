# 10. Build and release

## 1. Environment

| Tool | Version | Notes |
|---|---|---|
| Android Studio | Ladybug or newer | with the bundled JDK (JBR) |
| JDK for Gradle | **17 or 21** | Gradle 8.14 **does not run on JDK 25** |
| Android SDK | platform 35 | path in `local.properties` (`sdk.dir`), the file is not committed |
| Xcode | 15+ (Mac only) | for iOS |

### ⚠️ Pitfall: JAVA_HOME in the terminal

If a newer Java (e.g. 25) is the system default, Gradle 8.14 fails with
`What went wrong: 25.0.4.1`. Android Studio uses its own JBR, so the problem does not occur there.
In a terminal (PowerShell), set before building:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
```

Permanent fix: add `org.gradle.java.home=...` to your user-level `~/.gradle/gradle.properties` (not the project file)
or point the `JAVA_HOME` user environment variable to the JBR / JDK 21.

## 2. Main commands

| Goal | Command |
|---|---|
| Debug APK | `./gradlew :composeApp:assembleDebug` |
| Install on a connected device | `./gradlew :composeApp:installDebug` |
| Logic tests (JVM) | `./gradlew :composeApp:testDebugUnitTest` |
| Logic tests (desktop JVM) | `./gradlew :composeApp:desktopTest` |
| Run the desktop app | `./gradlew :composeApp:run` |
| Kotlin compilation only (quick check) | `./gradlew :composeApp:compileDebugKotlinAndroid` |
| Release (AAB for Google Play) | `./gradlew :composeApp:bundleRelease` |
| iOS framework (Mac) | `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64` |
| Docs link check | `python scripts/check_links.py` |
| Desktop: run (after stage 2) | `./gradlew :composeApp:run` |
| Desktop: JVM tests (after stage 2) | `./gradlew :composeApp:desktopTest` |
| Desktop: installer for the current OS (after stage 2) | `./gradlew :composeApp:packageDistributionForCurrentOS` |
| Web: development server (after stage 4) | `./gradlew :composeApp:wasmJsBrowserDevelopmentRun` |
| Web: production build (after stage 4) | `./gradlew :composeApp:wasmJsBrowserDistribution` |

On Windows the iOS targets are disabled; `kotlin.native.ignoreDisabledTargets=true` in `gradle.properties` hides the warning.
Desktop and web task names come from the Kotlin and Compose plugins; check them with `./gradlew :composeApp:tasks` after adding the targets.

## 3. Build configuration

- Library and plugin versions live only in [`gradle/libs.versions.toml`](../gradle/libs.versions.toml). No versions in `build.gradle.kts`.
- `applicationId` / `namespace`: `pl.lisio.app`.
- App version: `versionCode` and `versionName` in [`composeApp/build.gradle.kts`](../composeApp/build.gradle.kts).
  Rule: `versionName = MAJOR.MINOR.PATCH`, `versionCode` increases by 1 with every store release (eventually computed in CI).
- Compose resources: the `Res` class in the `pl.lisio.app.resources` package, always generated (`generateResClass = always`).

### Dependency updates

- A quarterly version review (Kotlin, Compose Multiplatform, AGP, Ktor). Always **Kotlin and Compose Multiplatform together**, following the JetBrains compatibility table.
- An update is a separate pull request with a full manual test on Android.
- `targetSdk` is raised before the Google Play deadline (usually every year in August).

## 4. Continuous integration

**Current setup (since #27): local pre-push hook, GitHub CI paused.**
[`.githooks/pre-push`](../.githooks/pre-push) runs before every push: the docs link check, then unit tests and `assembleDebug`
(skipped for docs-only changes). A failure blocks the push. Enable it once per clone with `git config core.hooksPath .githooks`.
The workflow below stays in the repository but runs only manually (`workflow_dispatch`, Actions tab).
It will be re-enabled for pull requests when the repository goes public, together with branch protection.

GitHub Actions, [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) (when enabled: pushes to `main` and pull requests):

| Job | Runner | Steps | Status |
|---|---|---|---|
| Unit tests and debug build | ubuntu-latest | JDK 17 → Gradle cache → `testDebugUnitTest` → `assembleDebug` → test reports and the debug APK as artifacts | ✅ |
| Docs link check | ubuntu-latest | `python scripts/check_links.py` (relative links and anchors) | ✅ |
| Content validation | ubuntu-latest | full schema validation (part of the tests, later a separate tool) | planned |
| `desktop` (stage 2) | ubuntu-latest | `desktopTest` → compile; on a version tag installers on Windows/macOS/Linux runners → GitHub Releases | planned |
| `web` (stage 4) | ubuntu-latest | `wasmJsBrowserDistribution` → deployment to GitHub Pages (branch `main`) | planned |
| `ios` (later) | macos-latest | `linkDebugFrameworkIosSimulatorArm64` (+ Xcode build once the project is in the repository) | planned |
| `release-android` (stage 6) | ubuntu-latest | on a version tag: signed AAB → a Google Play testing track | planned |

Pull requests are merged only when the checks pass. Enforcing it with branch protection requires a public repository (or GitHub Pro).

## 5. Signing and publishing

### Android (Google Play)

1. The upload key in a `.jks` file **outside the repository**; passwords in `~/.gradle/gradle.properties` or CI secrets. **Play App Signing** enabled.
2. `buildTypes.release`: enable `isMinifyEnabled = true` + `isShrinkResources = true`, add ProGuard rules for kotlinx.serialization and Ktor, test the release build.
3. Tracks: *internal testing* → *closed testing* (required for new developer accounts: at least 12 testers for 14 days, check the current rules) → *production* (staged rollout 10% → 50% → 100%).
4. Play Console forms: Data safety, target audience and content (Families Policy if children), content rating, privacy policy (URL).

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

1. The production build (`wasmJsBrowserDistribution`) deployed by CI on every push to `main`.
2. A "try it in the browser" link at the top of the README.
3. A loading screen (fox) while the first visit downloads several MB.

## 6. Release checklist

**Blockers for the first release**
- [ ] AI features hidden in releases, API key field not visible ([06](06-ai.md), AI postponed)
- [ ] Stable content IDs and progress key migration ([ADR-0004](adr/0004-stable-content-ids.md))
- [ ] `unlockAll` defaults to `false` (test mode off)
- [ ] Age group decision (recommendation: 13+ / adults) and its requirements met ([01](01-vision-and-goals.md#who-it-is-for))
- [ ] If there are accounts: account deletion in the app, data in an EU region ([ADR-0011](adr/0011-backend-accounts-and-sync.md))
- [ ] Privacy policy published
- [ ] R8 enabled, release build tested

**Before every release**
- [ ] `versionCode` increased, `versionName` matches the changelog
- [ ] CI green, unit tests and content validation pass
- [ ] Updating from the previous version **keeps progress** (install the old version, do 2 lessons, update)
- [ ] Manual test: first launch, placement test, a lesson of each type (0–5), daily review, out of hearts, result screen
- [ ] Text-to-speech, microphone (granted and denied), reminder (turn on and receive), silent mode
- [ ] AI not visible in releases (while AI is postponed)
- [ ] Desktop and web (when available): launch, a lesson with the keyboard, wide window, progress saved after restart
- [ ] Small screen (e.g. 360×640 dp) and large system font
- [ ] Changelog for users (in Polish, 2–4 points)
