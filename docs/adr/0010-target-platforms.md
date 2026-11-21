# 0010. Target platforms: Android, iOS, desktop and web

- **Status:** Accepted
- **Date:** 2026-11-21

## Context

Lisio is a portfolio project built to commercial standards ([01](../01-vision-and-goals.md#project-goal)).
All logic and UI code is shared (`commonMain`, [ADR-0001](0001-kotlin-multiplatform-compose.md)), so further platforms cost mainly implementations of system services.
The web version offers something no other platform does: **a "try it in the browser" link**, with no installation. The desktop version speeds up development (running without an emulator, UI hot reload, faster tests on the JVM).

State of the technology (November 2026):
- Compose Multiplatform **desktop** (JVM) is stable.
- Compose Multiplatform **web** (Kotlin/Wasm) has been in **beta** since 1.9. Since 1.12 missing glyphs, including emoji, are loaded automatically (Noto).
- The project uses Compose 1.7.3 and Kotlin 2.1.0, a few versions behind.

## Decision

1. **Platforms:** Android and iOS (now), **desktop** (Windows/macOS/Linux, next), **web** (Wasm, after desktop).
2. **Before adding platforms** we upgrade Kotlin and Compose Multiplatform to current versions.
3. **Shared code stays shared.** Each platform provides only `PlatformServices` implementations (+ the `actual` for `PlatformBackHandler`).
4. **Architectural requirements that apply from now on** (even before the platforms exist):
   - repositories and data access are **asynchronous** (`suspend` / `Flow`), because SQLDelight in the browser works only asynchronously;
   - we choose only libraries that support all targets (Android, iOS, JVM, wasmJs), or hide them behind an interface;
   - new screens are **responsive** (wide window, keyboard, mouse).
5. **Services with no equivalent** on a given platform have `available = false`, and exercises fall back to a substitute variant (like iOS without speech recognition today).
6. **Distribution:** desktop as installers from `compose.desktop` (msi/dmg/deb, e.g. in GitHub Releases), web as a static site (GitHub Pages) linked from the README.

## Consequences

- ✅ Portfolio value: a working demo in the browser, one codebase for 4 platforms.
- ✅ Faster day-to-day work (desktop, hot reload, JVM tests).
- ✅ Enforces discipline: zero platform code in shared code, asynchronous repositories, interfaces for dependencies.
- ⚠️ Web is in beta: possible minor rendering bugs and a download of several to over a dozen MB on the first visit.
- ⚠️ Text-to-speech and speech recognition differ in quality between platforms. Desktop has no common speech API, so we are considering recorded audio in content packages.
- ⚠️ The backend must have a client for all targets, which affects [ADR-0011](0011-backend-accounts-and-sync.md).
- ⚠️ More CI configuration (desktop/web builds, site deployment).

## Alternatives considered

| Option | Why not |
|---|---|
| Mobile only | loses the strongest portfolio element (the browser demo) |
| Web as a separate app (React/TS) | a second codebase to maintain; defeats the point of KMP |
| Web through Kotlin/JS instead of Wasm | Compose Multiplatform targets Wasm; JS possibly as a compatibility mode for older browsers |
