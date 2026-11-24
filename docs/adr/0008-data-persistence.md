# 0008. Data persistence: SQLDelight + answer log

- **Status:** Proposed
- **Date:** 2026-11-21

## Context

All progress is a single JSON saved in a key-value store after every answer. At A1 (about 580 items) this is enough,
but with further levels the number of items grows to several thousand, and saving everything on every answer becomes a needless cost.
More importantly, **we have no answer history**, so we cannot measure learning effectiveness or tune the review algorithm ([ADR-0005](0005-spaced-repetition-box-system.md)).

## Decision

1. **SQLDelight** (KMP, SQLite on both platforms) for progress: `item_memory`, `review_log`, `lesson_completion`, `writing` ([05 §3](../05-data-and-state.md#database-schema-sketch)).
2. An **append-only answer log** (`review_log`) as the source of truth; `item_memory` is a view that can be rebuilt.
3. Settings stay in the key-value store; secrets in Keystore/Keychain.
4. Access only through repositories that expose `Flow`.
5. The switch happens in a later migration (4→5 or later), after stable IDs are in place ([ADR-0004](0004-stable-content-ids.md)).
6. When: roadmap stage 6. Earlier if measurements show a write performance problem.

## Consequences

- ✅ Incremental writes; queries (e.g. "items due for review today") in an indexed database.
- ✅ Data for analytics and learning tuning; ready for sync (append-only entries are easy to merge).
- ⚠️ A new dependency and Gradle plugin; SQL schema migrations to maintain.
- ⚠️ A one-time data migration from JSON.

## Alternatives considered

| Option | Why not |
|---|---|
| Stay with JSON in KV | no history; growing write cost |
| Room (KMP) | mature on Android, but KMP support is younger; SQLDelight has a longer KMP track record. To be re-evaluated at implementation time |
| JSON files per level | solves only performance, not history |
| Realm / ObjectBox | heavy dependencies, their own data model, less transparent migrations |
