# 0009. Learning engine v2: answer grades, recognition cap, daily planner

- **Status:** Accepted
- **Date:** 2026-11-21

## Context

An analysis of the engine (v1) and the research ([13-research](../13-research.md)) showed that:
- every correct answer promoted an item the same way, including a hit in a multiple-choice test and an answer to a "picture" exercise that could be passed from the emoji alone, so **memory strength was overestimated**;
- after a mistake the item came back in the same lesson and was immediately promoted back;
- the learner chose between a review and a new lesson, and the new lesson was more attractive, so **review debt grew** and there was no limit on new material;
- a mistake on the first encounter with a word (guessing, by definition) cost a heart;
- for an almost correct answer we showed the solution immediately instead of giving a chance to self-correct;
- the placement test was decided by a single mistake, and skipped units did not enter reviews;
- we had no data on learning effectiveness.

## Decision

1. **Three answer grades** (`Grade`): `AGAIN` (mistake: box / 2, review now), `HARD` (correct with a typo or after a hint: no promotion, new due date based on the current box), `GOOD` (correct: promotion if at least half of the current box's interval has passed since the last answer).
2. **The promotion condition is counted from the last answer** (`last`), not from the due date. After a mistake, a correct answer in the same lesson no longer restores the box.
3. **Recognition cap**: choice exercises (`Effort.RECOGNITION`) can raise a word or sentence at most to box 2. Only recall exercises (`RECALL`: type, dictation, arrange, speak) go higher. Grammar questions are exempt from the cap until they have production exercises.
4. **The picture exercise is reversed to EN → picture**: the learner sees and hears the English word and picks the picture.
5. **No penalty on first encounter**: a mistake on a word with no history does not cost a heart (the task comes back at the end of the lesson anyway). Sentences and grammar questions appear after the words and the rule have been introduced, so a mistake there costs a heart as usual. The first exercise for a new word is always recognition and carries the label "✨ NOWE SŁOWO".
6. **Second chance**: when typing, if the answer is close (edit distance ≤ 2), and when arranging a sentence, if the words are right but the order is wrong, we show a hint and allow another try. A correct second attempt gives `HARD`.
7. **Answer log** (last 1000 entries) and **daily statistics** (90 days) in `AppState`: accuracy on due reviews (target 80–90%), new items per day.
8. **Daily planner** (`Planner`): one "Ucz się" (Learn) button. When there are ≥ 12 due reviews, the planner suggests a review first. After the daily new-item limit is reached (default 30, adjustable in Profile) it suggests a review or practice instead of a new lesson. Otherwise it suggests the next lesson. The limit is soft: the path still works.
9. **Adaptive placement test**: binary search, 2 questions (word + grammar) per tested unit; two correct answers mean the learner knows the unit. Words and grammar questions from skipped units enter memory in box 2 with due dates spread over 14 days.
10. **Streak freezes**: 1 freeze for every 7 days of streak, at most 2. A freeze is used automatically for each missed day.
11. **Interleaved grammar**: in the "Powtórka" (Review) lesson, one grammar question comes from an earlier unit.
12. **No-hearts mode** as a setting (for younger learners and people discouraged by penalties).

## Consequences

- ✅ Memory strength better reflects actual knowledge; reviews go where they are needed.
- ✅ Less review debt, a steadier pace, less frustration at the start.
- ✅ The first data for tuning (and a future FSRS).
- ⚠️ Slower "progress" on strength bars (because it is more honest). Bars in Practice may drop at first.
- ⚠️ `AppState` grows by the log (about 70 KB at 1000 entries). When moving to SQLDelight the log moves to a table ([ADR-0008](0008-data-persistence.md)).
- ⚠️ State saved by v1 loads without a migration (new fields have defaults), but boxes earned in v1 through choice exercises remain. They will even out over subsequent reviews.

## Alternatives considered

| Option | Why not (now) |
|---|---|
| Separate memory for each skill (recognition, recall, listening, speaking) | the best long-term, but multiplies keys and needs a database; the recognition cap gives most of the benefit at a small cost |
| FSRS right away | needs an answer history to tune parameters; we collect the log first |
| Hard block on new lessons after the limit | discourages motivated learners; we prefer a soft recommendation |
| A presentation card before every new word | pretesting research suggests that guessing with feedback works at least as well; the card makes the lesson longer |
| "Energy" as in Duolingo | limits practice, i.e. learning; serves monetization |
