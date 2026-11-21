# 0001. Kotlin Multiplatform + Compose Multiplatform with shared UI

- **Status:** Accepted
- **Date:** 2026-11-21 (recorded retroactively; the decision dates from the start of the project)

## Context

The app has to run on Android and iOS, and one person develops it. A web version already existed, and the logic (lesson generator, reviews)
is platform-independent. The UI consists mostly of custom components (3D buttons, cards), not native system controls.

## Decision

- Kotlin Multiplatform for all logic **and** Compose Multiplatform for all UI (`commonMain`).
- Platform code limited to system services ([ADR-0003](0003-platform-services.md)) and entry points (`MainActivity`, `MainViewController`).
- One Gradle module until the conditions for splitting are met ([02 §3](../02-architecture.md#3-gradle-modules-when-to-split)).

## Consequences

- ✅ One codebase; one person can maintain two platforms. Shared logic tests.
- ✅ Identical look on both platforms, which is an advantage with a custom visual style.
- ⚠️ The iOS UI is not native (gestures, scrolling and VoiceOver accessibility need checking).
- ⚠️ iOS builds require a Mac; developing on Windows means iOS is tested less often.
- ⚠️ The KMP ecosystem is smaller than Android's. Libraries are chosen with KMP support (Ktor, SQLDelight, kotlinx-*).

## Alternatives considered

| Option | Why not |
|---|---|
| Native: Kotlin/Compose + Swift/SwiftUI | double the work for one person |
| KMP for logic only, native UI | two UIs to maintain, and the UI is most of the code |
| Flutter | loses the existing Kotlin code; Dart; weaker integration with the Android ecosystem |
| React Native / wrapped web | worse animation and audio performance; different skills |
