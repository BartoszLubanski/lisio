# 0013. Memory per skill inside one schedule

- **Status:** Accepted
- **Date:** 2026-12-23

## Context

An item (word, sentence, grammar question) had one box. A learner who types "library" without a mistake may still not
understand it by ear, and the single box hid that: any correct answer pushed the next review away, and the review task
was drawn at random. What the app promises ("you are at A1") covers all four skills (#118).

## Decision

1. **One schedule per item stays** ([ADR-0009](0009-learning-engine-v2.md)): `Mem.b` and `Mem.due` decide **when** the item comes back.
2. **Every item also keeps a box per skill**: `Mem.s: Map<"r" | "w" | "h" | "s", SkillMem(b, last, ok)>`: recognise, write, hear, say.
   They decide **how** it comes back: the review asks for the **weakest** skill (lowest box, then the longest not trained).
3. A skill box moves by the same rules as the item box, but counts its own gaps. A correct written answer also proves
   recognition, so it lifts that box to the same level. Hearing and saying prove nothing about other skills.
4. A new or weak item (box 0–1) is recognised first, as before.
5. If the weakest skill needs sound or a microphone that is off, the next one is trained and the task goes to the postponed ones (#113).
6. Migration 4→5 fills the skills from the answer log. The item box and dates do not change, so nobody loses progress.

## Consequences

- ✅ Reviews find the gaps by themselves; word details show what still needs work.
- ✅ The number of reviews does not grow.
- ⚠️ The state is larger (about 40 bytes per trained skill of an item).
- ⚠️ A skill that is never the weakest is not checked, so its strength fades on the screen although the learner may still have it.

## Alternatives considered

| Option | Pros | Cons | Why not |
|---|---|---|---|
| Separate schedule for every skill | exact | up to four times more reviews | too much for 5–10 minutes a day |
| Skills computed from the answer log | no format change | the log keeps only 1,000 answers | old items would lose their history |
| Random exercise type (as before) | simple | gaps stay hidden | the reason for this change |
