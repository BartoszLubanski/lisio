# 0004. Stable content item identifiers

- **Status:** Proposed (implementation tracked in issue #7)
- **Date:** 2026-11-21

## Context

Learner progress (item memory, completed lessons) is attached to the **position** in the content file today:
`w|A1|3|7` is the 8th word of the 4th unit, and `A1|3|2` is the 3rd lesson of the 4th unit. Every insertion, removal or reordering
of an item in the JSON shifts the indexes and **silently** attaches progress to another item. Before the release this is easy to change;
after the release every change requires migrating real users' data.

## Decision

1. Every content item gets an `id` field: unit, word, sentence, grammar question, story question.
2. Format: lowercase letters, digits, `.` and `-`, prefixed with the target language so future courses can share IDs:
   `en.u04.family`, `en.w.mother`, `en.s.u04.01`, `en.g.u04.01`.
3. An ID **never changes** and is never reused. Changing an item's meaning means a new ID.
4. Words have IDs independent of units, so the same word in several units shares one memory.
5. A lesson has the ID `<unit id>#<lesson number>`.
6. Keys in `AppState.mem` and `done` move to IDs in migration 1→2 ([05 §4](../05-data-and-state.md#4-migrations)). The position → ID mapping is computed from `a1.json` as of the migration date and stored in the migration code.
7. A validator checks ID uniqueness and format.

## Consequences

- ✅ Content can be reordered and extended freely without breaking progress.
- ✅ Ready for sync, analytics ("which word causes the most trouble") and shared word memory across levels and courses.
- ⚠️ One-time work: a script assigning IDs in `a1.json` + a migration + tests.
- ⚠️ The content author must follow the "never change an ID" rule (a validator comparing with the previous version helps).

## Alternatives considered

| Option | Why not |
|---|---|
| Keep indexes, only append at the end | blocks reorganizing content forever; easy to make a mistake |
| ID as a hash of the English text | fixing a typo changes the ID and loses progress |
| UUID | unreadable in content and diffs; hard to edit by hand |
