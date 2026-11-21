# 0007. State and presentation: ViewModel + StateFlow + UDF, manual DI

- **Status:** Proposed
- **Date:** 2026-11-21

## Context

Today `AppController` holds all state and navigation, and screens receive it directly. `LessonController` mixes lesson rules with the UI.
`AppState` is mutable, and refreshes are forced by the `Store.version` counter. As the number of screens and features grows, the cost of every
change grows too; `@Preview` is not possible and flows cannot be tested without Compose. Android can also kill the process in the background, and an ongoing lesson is lost.

## Decision

1. **Unidirectional data flow**: a screen is `XxxScreen(state: XxxUiState, onEvent: (XxxEvent) -> Unit)`, with no access to controllers or repositories.
2. **A ViewModel per screen** (`org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose`, the KMP version) that exposes `StateFlow<UiState>` and accepts events.
3. **Immutable state** (`data class` + `copy`); the source of truth is a `Flow` from repositories.
4. **Learning rules in the domain** (`LessonEngine`, `Gamification`), not in the ViewModel.
5. **Navigation**: our own `Navigator` with a stack of `Route`s; Navigation Compose (KMP) only once deep links are needed.
6. **Manual DI**: an `AppGraph` created once per platform. We will consider Koin above about 30 dependencies or when splitting into modules.
7. **Incremental** migration, screen by screen, starting with the lesson ([02 §4](../02-architecture.md#4-migration-plan-order-matters)).

## Consequences

- ✅ Flow tests without UI, `@Preview` for screens, surviving configuration changes, smaller blast radius of changes.
- ✅ A standard pattern with documentation and examples in the Android ecosystem.
- ⚠️ More files (State, Event, ViewModel per screen) and some "mapping" code.
- ⚠️ A transition period in which both styles coexist.

## Alternatives considered

| Option | Why not |
|---|---|
| Keep `AppController` | the cost of change grows with every feature; no flow tests |
| MVI with a library (Orbit, MVIKotlin) | extra abstraction and learning; simple UDF is enough |
| Decompose / Voyager | strong libraries, but they change the whole navigation and lifecycle model; unnecessary at the current scale |
| Koin right away | with about 10 dependencies manual DI is simpler and explicit |
