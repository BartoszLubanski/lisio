# 0014. Minimum system versions: few and recent

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

One person maintains Lisio on several platforms ([ADR-0010](0010-target-platforms.md)). Every supported system version is one more to test and to think about.
Until now `minSdk` was 26 (Android 8), a value from the project skeleton, and iOS had no minimum at all: 15 was only what the Kotlin compiler allows.
Nothing was released yet, so raising a minimum takes the app away from nobody.

State in December 2026:

- AndroidX, Compose 1.13 and Firebase need Android 7 (API 24).
- Kotlin 2.5, Xcode 27 and Firebase need iOS 15. Xcode 27 has simulators only from iOS 17, so an older system could not be tested with it.
- Phones in Poland (StatCounter, page views, November 2026): Android 12 or newer 91.3%, Android 8 or newer 99.5%; iOS 18 or newer 98.3%.

## Decision

1. **Android 12** (`minSdk` 31) and **iOS 18** are the oldest systems we support.
2. Desktop and web have the minimum of Compose Multiplatform; we do not add our own support for anything older. The list is in [07](../07-platforms.md#minimum-system-versions).
3. The minimums are looked at once a year, together with `targetSdk`. We raise one when that removes something we maintain, or when a library needs it.

Why these two:

- **Android 12** is the first version that reads `data_extraction_rules.xml`. Older ones need a second file with the same rule, and the rule keeps the API key out of backups:
  two copies that must agree are a risk. No other version up to 13 removes anything from the project.
- **iOS 18** runs on the same iPhones as iOS 17, so it excludes no model that iOS 17 would allow.

## Consequences

- ✅ Fewer versions to test, one backup rule.
- ✅ New APIs of Android 12 and iOS 18 can be used without a version check.
- ⚠️ About 8% of Android phones in Poland (Android 8 to 11) cannot install the app. Worldwide the share is higher.
- ⚠️ iPhones older than XR and XS cannot install it.
- ⚠️ The minimum itself has to be tested: before the first release run the app on an emulator with Android 12.
- The iOS minimum becomes a setting (`IPHONEOS_DEPLOYMENT_TARGET = 18.0`) together with the Xcode project (#142).

## Alternatives considered

| Option | Why not |
|---|---|
| Keep Android 8, iOS 15 | the widest reach, but the most to test, and iOS 15 and 16 have no simulator in Xcode 27 |
| Android 10 or 11 | loses fewer phones (1.4% or 4%), but both backup files stay |
| Android 13 | would also remove the version check for the notification permission, one line; about 4% more phones lost |
| iOS 26 | loses another 15% of iPhones in Poland and the models XR and XS |
