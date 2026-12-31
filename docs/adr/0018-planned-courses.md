# 0018. Planned courses are shown as plans, without lessons

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

The app teaches English A1 and A2; Spanish A1 and three units of Polish are in beta. More courses are planned: Spanish, German and French at A1 for speakers of
Polish and of English, English B1, and the rest of Polish A1. Somebody who opens the app sees two courses and cannot tell where it is going.

[ADR-0016](0016-language-to-learn-in.md) says that a language is offered only with a course a learner can take, so that the app never promises more than it has.

## Decision

1. **Planned courses have a list of their own, below the real ones**, under the title "Planned courses". The list says at once that there are no lessons yet.
2. **Opening one shows its path without lessons**: sections and units, and what each unit teaches. The first thing on that page is that it is a plan and may change.
3. **A plan cannot be chosen as the course.** Nothing about it is saved in the progress, and there are no locked lessons, prices, dates or buttons such as "notify me".
4. **A plan is content**: `CourseCatalog.planned` and one file per level, `files/plan-<course>-<level>.json`, in the language the course will be explained in.
   When a level is written, its plan is deleted together with its entry; until then `PlannedLevel.ready` says how many units already exist.
5. Point 5 of ADR-0016 stays: only a course with lessons is *offered*. A new language of the interface still comes with its first course.

## Consequences

- ✅ A visitor sees the whole plan of the app, and a learner sees what comes after the last level.
- ✅ Writing a course starts from a list of topics that has already been thought through.
- ⚠️ Seven plans have to be kept true. A test checks their size, covers, sections and the units that are already written.
- ⚠️ A plan raises expectations, and nobody promised a date. That is why the page says so before anything else.

## Alternatives considered

| Option | Why not |
|---|---|
| Planned courses among the real ones, with a "soon" badge | the learner picks one and lands in an empty course |
| The normal path with every lesson locked | it looks like lessons that can be unlocked |
| Only a list in the README | users of the app do not read it |
