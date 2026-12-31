# Architecture decision records (ADR)

An ADR is a short note about one significant decision: the context, what we decided, the consequences and what we rejected.
Six months later it explains **why** something is done the way it is.

## When to write an ADR

- a new library or framework (DI, database, navigation),
- a structural change (a new Gradle module, a new layer),
- a data format change (content, saved state, server API),
- a decision that is easy to make and hard to reverse.

## How

1. Copy [`template.md`](template.md) to `NNNN-short-name.md` (next number).
2. Status: **Proposed** → **Accepted** (or **Rejected**). Later possibly **Superseded by NNNN**.
3. An accepted ADR is not edited in substance. Changing a decision = a new ADR that supersedes the old one.

## Register

| # | Decision | Status |
|---|---|---|
| [0001](0001-kotlin-multiplatform-compose.md) | Kotlin Multiplatform + Compose Multiplatform with shared UI | Accepted |
| [0002](0002-content-as-bundled-json.md) | Course content as JSON packages bundled with the app | Accepted |
| [0003](0003-platform-services.md) | Platform services through the `PlatformServices` interface | Accepted |
| [0004](0004-stable-content-ids.md) | Stable content item identifiers | Accepted |
| [0005](0005-spaced-repetition-box-system.md) | Spaced repetition: a box system with a replaceable algorithm | Accepted |
| [0006](0006-ai-proxy-server.md) | Proxy server for AI | Postponed |
| [0007](0007-state-and-presentation.md) | State and presentation: ViewModel + StateFlow + UDF, manual DI | Accepted |
| [0008](0008-data-persistence.md) | Data persistence: SQLDelight + answer log | Proposed |
| [0009](0009-learning-engine-v2.md) | Learning engine v2: answer grades, recognition cap, daily planner | Accepted |
| [0010](0010-target-platforms.md) | Target platforms: Android, iOS, desktop and web | Accepted |
| [0011](0011-backend-accounts-and-sync.md) | Backend: accounts and sync with Firebase | Accepted |
| [0012](0012-multiple-target-languages.md) | Multiple target languages (Spanish first) | Accepted |
| [0013](0013-memory-per-skill.md) | Memory per skill inside one schedule | Accepted |
| [0014](0014-minimum-system-versions.md) | Minimum system versions: few and recent | Accepted |
| [0015](0015-interface-languages.md) | Interface languages, and courses for speakers of other languages | Accepted, partly replaced by 0016 |
| [0016](0016-language-to-learn-in.md) | The language you learn in decides the interface and the courses | Accepted |
| [0017](0017-gradle-modules.md) | Gradle modules: the domain first, features stay packages | Accepted |
| [0018](0018-planned-courses.md) | Planned courses are shown as plans, without lessons | Accepted |
