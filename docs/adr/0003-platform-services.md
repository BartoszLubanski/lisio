# 0003. Platform services through the `PlatformServices` interface

- **Status:** Accepted
- **Date:** 2026-11-21 (recorded retroactively)

## Context

Text-to-speech, speech recognition, notifications, storage and time work differently on Android and iOS. Kotlin Multiplatform offers
two mechanisms: `expect/actual`, or interfaces with implementations injected by the platform.

## Decision

- Interfaces in `commonMain/platform/` (`Tts`, `SpeechInput`, `KeyValueStore`, `Reminders` + `beep`, `nowMillis`, `tzOffsetMillis`), grouped in `PlatformServices`.
- Implementations in `androidMain` (`AndroidServices`) and `iosMain` (`IosServices`), passed to `App(platform)`.
- `expect/actual` only where necessary (the `PlatformBackHandler` composable).
- Every service that may be missing has `available`, and the common code has a variant without it.

## Consequences

- ✅ Easy to substitute a fake in tests (`FakePlatformServices`).
- ✅ A service missing on one platform (e.g. speech on iOS) does not block work: an "unavailable" implementation.
- ⚠️ One big `PlatformServices` object passed everywhere, so the target is to split it into separate interfaces injected where needed ([07 §7](../07-platforms.md#7-target-direction)).

## Alternatives considered

| Option | Why not |
|---|---|
| `expect/actual` for everything | harder testing (implementations cannot be replaced), requires the Android context in global state |
| A KMP library per service | no mature ones for TTS/STT; depending on small libraries is a risk |
