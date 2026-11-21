# 0005. Spaced repetition: a box system with a replaceable algorithm

- **Status:** Accepted (the "`Scheduler` interface" part: proposed). Promotion rules complemented by [ADR-0009](0009-learning-engine-v2.md) (grades, recognition cap, promotion counted from the last answer)
- **Date:** 2026-11-21

## Context

Long-term retention requires reviews at growing intervals. The algorithm must be easy to understand and test,
work offline, need no training data at the start, and not "punish" the learner with an avalanche of reviews.

## Decision

- A box system (Leitner) with 8 boxes and intervals of 0, 1, 2, 4, 7, 15, 30, 60 days ([04 §5](../04-learning-engine.md#5-item-memory-memory)).
- Promotion only when at least half of the current interval has passed (repeating an item many times in one session does not lengthen the gap).
- Mistake: box / 2, review immediately.
- The recall estimate `2^(−Δ/h)` is used for sorting (weakest first) and for visualizing strength.
- **Target:** a `Scheduler` interface (`onAnswer(memory, result, now): ItemMemory`, `recall(memory, now): Double`) with the current implementation as `LeitnerScheduler`.
  It will allow a comparison with FSRS on data from the answer log ([ADR-0008](0008-data-persistence.md)) without changes outside the domain.

## Consequences

- ✅ Predictable and easy to explain to the learner ("the better you know it, the less often you review it").
- ✅ Testable without data (tests already exist in `LogicTest`).
- ⚠️ Does not account for item difficulty or exercise type (recognition vs recall), see [04 §10](../04-learning-engine.md#10-future-directions).
- ⚠️ The same fixed intervals for all learners.

## Alternatives considered

| Option | Why not (for now) |
|---|---|
| SM-2 (Anki) | the "ease factor" can be unstable ("ease hell"); little gain for short exercises |
| FSRS | the best accuracy, but needs an answer history to tune its parameters, which we do not collect yet; a candidate once the log exists |
| Half-life regression (Duolingo) | requires a model trained on large data |
