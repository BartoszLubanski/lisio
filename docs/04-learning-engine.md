# 04. Learning engine

This document describes **how the app turns content into lessons** and **how it decides what to review and when**.
The current version is **engine v2** (2026-11-21). Rationale: [13](13-research.md), decision: [ADR-0009](adr/0009-learning-engine-v2.md).

Code:
- [`logic/Exercises.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/Exercises.kt): steps and the lesson generator
- [`logic/Memory.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/Memory.kt): item memory and grades
- [`logic/Journal.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/Journal.kt): answer log and metrics
- [`logic/Planner.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/Planner.kt): daily planner
- [`logic/Placement.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/Placement.kt): placement test
- [`logic/Streak.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/Streak.kt): streak, goal, streak freezes
- [`logic/LessonState.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/LessonState.kt): rules of a lesson (queue, hearts, repeats, end)
- [`logic/LessonEnd.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/LessonEnd.kt): points for a finished lesson and what it changes in the progress
- [`ui/LessonViewModel.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/LessonViewModel.kt): connects a lesson with memory, the answer log and sounds
- Tests: [`EngineV2Test.kt`](../core/domain/src/commonTest/kotlin/pl/lisio/app/EngineV2Test.kt), [`CourseContentTest.kt`](../composeApp/src/androidHostTest/kotlin/pl/lisio/app/CourseContentTest.kt)
  and one class per rule in `commonTest` ([09 §4](09-conventions-and-testing.md#4-testing))

UI labels below are quoted in English; in the app they are Polish (e.g. "Learn" is „Ucz się”).

## 1. Principles (summary)

1. **Recall first, new material second.** The planner sends the learner to due reviews and keeps a daily limit of new material.
2. **Recognition opens, recall consolidates.** Choice exercises lift a word or sentence to box 2 at most.
3. **The first encounter with a word is a safe guess.** A mistake on a new word costs no heart. The feedback teaches.
4. **Hint first, solution second.** An almost correct answer gets a second chance.
5. **Three grades**: wrong, hard, good.
6. **We measure**: answer log, accuracy on due reviews (target 80–90%).
7. **Interleaving** grammar from earlier units.
8. **Habit with slack**: streak freezes.

| Principle | Research basis ([13](13-research.md)) |
|---|---|
| Practice testing and distributed practice | Dunlosky et al. 2013 🟢 |
| Recall > recognition; EN→PL first, PL→EN later | Rowland 2014; flashcard direction studies 🟡 |
| Guessing with feedback | pretesting, Chua and Pan 2026 🟡 |
| A hint instead of the answer | Lyster and Saito 2010 🟡 |
| Target of about 85% accuracy | Wilson et al. 2019 🟡 |
| Interleaving grammar | Pan and Lovelett 2019 🟡 |
| Streak freezes, streak independent of the goal | Duolingo data ⚪ |

## 2. Course structure

```
Level (A1, A2) → Section (A1.1…A1.6) → Unit (48) → Lesson (6 per unit, 10 steps in a complete unit) → Step (exercise or card)
```

### Six lessons per unit

| # | Lesson | Content | Step plan |
|---|---|---|---|
| 0 | Grammar | rule cards, 2 questions after every 2 cards; common mistake; fun fact; remaining questions | `grammarLesson` |
| 1 | New words I | the first half of the words, sentences 1–4 | `plans[0]`: 10 steps |
| 2 | New words II | the other half of the words, sentences 4–7 | `plans[1]`: 10 steps |
| 3 | Sentences | all words, sentences 6–10, quiz, listening, speaking | `plans[2]`: 11 steps |
| 4 | Review | harder tasks + words (`prev`) and **grammar (`pgq`) from earlier units** the learner has started; without such units the tasks come from this one (#293) | `plans[3]`: 15 steps |
| 5 | Story | dialogue line by line **by ear**, comprehension question, then the text (#116), finally "build a sentence from the story" | `storyLesson` |

Lessons 1–4 started with the planner's button begin with a **warm-up**: up to 3 due items from *other* units (weakest first). The button says so, and the
label of each task names its unit. A lesson chosen on the path has no warm-up: it is just that lesson (#293).

**New words in a lesson** (`wordLesson`): the first exercise for a word the learner has not met yet (not in memory and not earlier in the lesson)
is labeled **"New word"** and is always **recognition**. If the plan asks for typing or dictation, it becomes a picture exercise
(when the word has its own picture) or a meaning choice. The matching exercise also counts its words as met. A lesson of new words that is done for the
first time introduces its words also when the learner has met them in a later lesson.

### Complete units: four more steps (`UnitSteps`, #290)

| # | Step | Content |
|---|---|---|
| 6 | Grammar in practice (between Sentences and Review) | every grammar question of the unit, typed wherever it has a typed version |
| 7 | Reading | the text, 4–5 questions with the text in view, the culture corner |
| 8 | Your own text | questions to start with, the learner's text, then the model text and a list to check (`OwnText`) |
| 9 | Topic test | 12 questions without hints, see [Section tests](#section-tests-and-the-final-exam-exam-uiexamscreenkt) |

- The numbers are saved with the progress, so they never change and do not give the order: the path is 0–3, 6, 4, 5, 7, 8, 9.
- **Nothing waits for steps 6–9.** The next unit, the mastery check and the end of the level need only the six lessons. A learner who has gone further is not called back
  to units that got their new steps later (`CoursePath.next`), but can open them at any time.
- In the text a tapped sentence is read aloud and translated. After an answer the sentence with the answer is marked. Mistakes cost no hearts.
- A written answer is judged like in situations (`FreeAnswer`), and the model answer always stands next to it. The app does not grade the learner's own text: it says what it
  found, what is missing and which phrases are surely wrong, and leaves the rest to the learner. The text stays on the device.

Unlocking: lessons unlock in order (`CoursePath.available`), unless **test mode** is on (`unlockAll`, a switch in the profile). It is on from the start only in debug builds (#236).
A state saved without the field means "on", so nobody who learned before loses access to a lesson.
In test mode the next step goes on from the lesson chosen last (`CoursePath.next`), and the planner leads only through lessons: reviews do not come in between,
they wait in the side panel of wide windows and in Practice (#293).

## 3. Step types (`Ex`)

| Class | UI name | Direction | Effort | Memory key | Notes |
|---|---|---|---|---|---|
| `Pick` | What is it? | EN (text + speech) → picture | recognition | word | options are **pictures only**; needs ≥ 4 words with a picture and no `ex`, otherwise `Mc` |
| `Mc` | What does this word mean? | EN → PL | recognition | word | 4 options |
| `Type` (`dictation=false`) | Write it in the target language | PL → target | recall | word | accepts `alts`; missing accents only (Spanish) = "hard" with a spelling note; a typo (distance 1) = "hard"; **second chance** at distance ≤ 2 |
| `Type` (`dictation=true`) | Dictation | listening → EN | recall | word | without text-to-speech it becomes typing |
| `Mcs` | What does this sentence mean? | EN → PL | recognition | sentence | 3 options |
| `Fill` | Fill the gap | sentence with a gap | recognition | sentence | the gap prefers a word from the unit |
| `Build` (`listen=false`) | Translate this sentence | PL → EN (tiles) | recall | sentence | another right order passes with a note; **second chance** when the words are right but the order is wrong |
| `Build` (`listen=true`) | Listen and build | listening → EN | recall | sentence | without text-to-speech it becomes `Build` |
| `Write` | Write the whole sentence | PL → target (keyboard) | recall | sentence | tiles (`Build`) until the sentence was answered correctly once; see [typed sentences](#typed-sentences) |
| `Speak` (`shadow=true`) | Listen and repeat at once (#120) | listening → speech | recognition | sentence | used until the sentence has been said well once; text hidden until asked for or tried; words the recognition missed are underlined; without a microphone self-assessment |
| `Speak` | Say it out loud | PL → spoken EN | recall | sentence | score ≥ 0.8 passes, 2 attempts; without a microphone self-assessment; a mistake is "soft" |
| `Flash` | How do you say it? (flashcard) | PL → target, self-rated | recall | word | daily review only; "no" costs no heart and the card comes back at the end, see §8 |
| `Match` | Match the pairs | EN ↔ PL | recognition | each word separately | a mistake costs no heart; the first attempt per word is what gets recorded |
| `Gq` | Grammar quiz | — | recognition | question | with a `why` explanation |
| `Gw` | Grammar written: type the form, correct the sentence, make a question or a negative (#114) | — | recall | question | asked instead of `Gq` from box 1; one retry; a wrong form costs a heart, a wrong sentence is a "soft" mistake |
| `GCard`, `GFun` | Card / fun fact | — | — | — | read-only |
| `GMist` | Common mistake: pick the right version, then read why | — | recognition | — | "soft" mistake |
| `SLine` | Story line | — | — | — | read-only, with speech |
| `Sq` | Story question; the lines since the previous question can only be heard (`byEar`) until it is answered | — | recognition | — | "soft" mistake |
| `PairEx` | Which word do you hear? | listening → choice | recognition | — | pronunciation practice, not saved to memory |

`Ex.effort` (recognition / recall) is defined in `Exercises.kt`. `Ex.kind` is an `ExerciseKind`: its code goes to the answer log and never changes, its skill is what the task trains.

### Typed sentences

`SentenceChecker` (#112) must never call a correct sentence wrong. It brings the answer and every accepted translation to a common form:
contractions = full forms, `have got` = `have`, `have to` = `must`, time or place first = last, British = American words, digits = words,
Spanish subject pronouns are optional. What the rules cannot know is listed in `Sentence.alts`.

**Polish** (`PolishSentenceRules`, #231) needs more, because one English sentence has several right translations:

| What | Right | Still a mistake |
|---|---|---|
| Gender of the speaker and of the listener: `versions` writes the whole sentence for the other gender | *Byłem zmęczony*, *Byłam zmęczona* | *Byłem zmęczona*; *On* for *Ona* |
| Subject, when the verb ending names it | *Lubię kawę*, *Ja lubię kawę* | *Ja pije kawę* |
| Time first, second or last | *Dziś idę do pracy*, *Idę dziś do pracy*, *Idę do pracy dziś* | *Idę do dziś pracy* |
| Any other order, only where the content allows it: `Mama / jest / w domu` | *W domu jest mama* | *Mama w jest domu* |
| Letters without tails, when the learner types without Polish letters at all | *pije kawe* for *piję kawę*, with a note | *Pije kawę*: the learner has the letters and wrote "he drinks" |

The rules are careful on purpose: a time expression in another place or an order nobody listed gives a hint, not a mistake that costs a heart.

| Answer | Result |
|---|---|
| the course sentence | good |
| another correct translation | good, with the course version shown |
| one slip of the keyboard, missing accent, `a` instead of `the` | hard, with a note. Another word of the course (*want* for *went*) or another form (*work* for *works*) is never a typo |
| one word wrong, missing or extra, or wrong order | a hint and a second chance |
| anything else | a soft mistake: the correct version, no heart lost, because no list of translations is complete |

A **"soft" mistake** (`soft = true`) costs no heart and the task does not come back. It is used where a mistake does not mean lack of knowledge (speech recognition, story comprehension).

**"I can't listen / speak now"** under listening steps (dictation, listen-and-build, pronunciation pair) and the
speaking step skips the current step and drops the remaining steps of that kind from the lesson queue
(`LessonState.skip`). Nothing is saved to memory, no heart is lost and the lesson total shrinks accordingly.
Not offered in the placement test.

**Stories are heard first.** Lines without a question ahead of them show their text at once. "Nie mogę teraz słuchać, pokaż tekst"
turns the rest of the story into reading and postpones its questions (stored under the question ID); they return in the
listening catch-up with the same hidden lines. When listening is off, the story is read as before and all its questions are postponed.

**Mistake types (`Mistakes`, #115).** `SentenceChecker.diagnose` compares a wrong typed or built sentence with the correct ones
and names typical mistakes: a missing article or *to*, *he go*, *must to*, *I have 20 years*, `ser` / `estar`, *a el*…
Each course has a register of its own (`REGISTERS`, by the code of the course), because the mistakes depend on both languages: an English speaker learning Polish
writes *Lubię kawa*, *Nie mam kawę*, *Jestem student*, *mój siostra*. A course without a register names nothing.
Only one difference and only patterns that leave no doubt count, and every correct version one step away must give the same type.
Everything else stays **unknown**: a wrong explanation is worse than none. The type (also of a first try corrected after the hint) goes to the
answer log (`Ans.m`) and its one-sentence explanation to the feedback. Three mistakes of one type among the last 150 answers show a card
in Practice with a short session: the items it was made in, then "correct the sentence" tasks with the same mistake.
The unit's common mistake (`GMist`) is a question first (which version is right?) and an explanation after the answer.

**Postponed tasks (`Postponed`, #113).** Skipped is not forgotten: in a new lesson or a daily review a skipped task is stored in
`AppState.postponed` as skill + item, once. When listening or speaking is off in the settings, the tasks replaced by quiet
ones are stored when the lesson is finished. The lesson counts as done and nothing is lost, but:

- Practice shows "Do nadrobienia" with separate listening and speaking sessions; a correct answer to such a task anywhere removes it,
- the path and the section tests remind about them, and the planner suggests them once all lessons are done,
- the **final exam opens only when the list is empty**. A course without an exam is completed by the last catch-up session.

Levels finished before stay finished: they neither lock again nor collect new tasks. Without speech recognition, speaking uses
self-assessment, so the list can always be emptied; listening needs a voice on the device.

## 4. Lesson flow (`LessonState`, `LessonViewModel`)

```mermaid
stateDiagram-v2
    [*] --> Step
    Step --> Hint: almost right (first attempt)
    Hint --> Answer: second attempt
    Step --> Answer: submit()
    Step --> Step: cardNext() (card)
    Answer --> Step: next(), hearts > 0
    Answer --> OutOfHearts: next(), hearts = 0
    Answer --> Result: all passed
    OutOfHearts --> [*]: restart / quit
    Result --> [*]: "Next" from the planner
```

- **Hearts**: 5 per lesson. A hard mistake takes a heart and the task goes to the end of the queue.
  - **Exception: the first encounter with a word** (not in memory). The mistake is a guess, so the heart stays. The task comes back and the feedback is neutral (primary color, "New! Remember:", button "Got it").
    This does not apply to sentences or grammar questions: they come after the words and the rule were introduced, so a mistake there is a real signal.
  - **No-hearts mode** (setting `hearts = false`): hearts never decrease and are not shown.
- **Second chance**: when a typed answer is close (edit distance ≤ 2), a hint appears: "Almost! Hint: t _ _ _ e".
  When building a sentence with the right words in the wrong order: "Right words, wrong order". A correct second attempt is graded "hard".
- **Progress** = correct / number of steps. The lesson ends when all steps are passed or the queue runs out.
- **Combo**: a message at 5, 8 and 12 correct in a row.
- **Accuracy** on the result screen = `steps / (steps + mistakes)`.
- **Every answer with a key** updates the item's memory and the answer log, then saves the state (`Memory.answer` + `Journal.record` in one `Store.update`).
- **The result screen** suggests the next step from the planner ("Next: review (12)", "Next: Family · New words II").

## 5. Item memory (`Memory`)

### Item model (`Mem`)

| Field | Meaning |
|---|---|
| `b` | box 0–7 |
| `due` | next review time (ms) |
| `last` | time of the last answer |
| `n`, `bad` | number of answers and mistakes |
| `lastOk` | whether the last answer was correct |
| `f` | first encounter (ms); 0 = item saved before v2 |

### Grades and rules (`Memory.answer(st, key, grade, effort, now)`)

```
INTERVAL_DAYS = [0, 1, 2, 4, 7, 15, 30, 60]     (index = box)
RECOGNITION_CAP = 2

AGAIN (wrong):           b = b / 2,  due = now,  bad++
HARD  (with effort):     b = max(b, 1),  due = now + INTERVAL[b]            (no promotion)
GOOD  (correct):         if b == 0 or at least half of INTERVAL[b] passed since the LAST ANSWER:
                             b = b + 1, but not above the cap
                         due = now + INTERVAL[b]
EASY  (flashcards only): like GOOD, but b = b + 2
cap = RECOGNITION_CAP for recognition exercises, otherwise 7
      (a grammar question without a typed version is ONLY_CHOICE: no cap, there is nothing stronger to wait for)
```

| Source of the grade | Grade |
|---|---|
| correct answer | GOOD |
| typo (distance 1) or missing accents only (`LanguageProfile.foldAccents`, #57) when typing | HARD |
| correct second attempt after a hint | HARD |
| mistake (including the second attempt) | AGAIN |

Consequences:
- **Recognition alone does not consolidate for long.** After box 2 a word comes back in reviews as a recall exercise (see adaptive exercises). Recognition never lowers a higher box.
- **Grammar questions without a typed version** are excluded from the cap: there is no stronger exercise to wait for.
- **After a mistake**, a correct answer in the same lesson does not restore the box (the condition counts from the last answer).
- **Repeating within one session** does not extend the interval.

`Memory.recogniseQuickly(st, key, ok, now)` is the lighter rule of the speed round (§8).
`Memory.mark(st, key, ok, now)` is a shortcut (GOOD/AGAIN, recall). `Memory.seed(...)` adds an item without overwriting existing memory (placement test).

### Recall estimate

`recall = 2^(−Δ/h)`, where Δ is the number of days since the last answer and `h` is the box interval (0.3 days for box 0).
If the last answer was wrong, `recall = 0.05`. Based on this:

| Strength | Condition | Bars in the UI |
|---|---|---|
| 0 new | not in memory | — |
| 1 due | p < 0.3 | 1 |
| 2 fading | p ≥ 0.3 | 2 |
| 3 good | p ≥ 0.5 | 3 |
| 4 strong | p ≥ 0.75 | 4 |

### Exercise selection by strength (`adaptive`)

An item also keeps a **box per skill** (`Skill`, `Mem.s`, #118, [ADR-0013](adr/0013-memory-per-skill.md)). The item's box decides **when** it
comes back, the weakest skill (lowest box, then the longest not trained) decides **how**:

| Skill | Word | Sentence |
|---|---|---|
| Recognise (always first for an item in box 0–1) | picture / choice | build (2/3) / sentence choice; later gap fill / sentence choice |
| Write | type | write |
| Hear | dictation | listen and build |
| Say | — | speak |

**Words in new sentences (#117).** From box 2 on, recognising and writing a word happen inside an extra sentence (`CourseUnit.more`) from a started unit:
a gap to fill or to type, in the form that fits ("aunts"). Sentences not met yet come first (`AppState.met`); later they alternate with the word alone.

A correct written answer also lifts recognition to the same box. When sound or the microphone is off, the next skill is trained
and the skipped task is postponed. Grammar questions: choice first, writing from box 1.
Word details show the strength of each skill.

## 6. Answer log and metrics (`Journal`)

Every answer with a key goes to:
- the **answer log** `AppState.log` (last 1,000 entries): key, code of the exercise kind, grade, whether it was a due review, box before the answer, time;
- **daily statistics** `AppState.days` (90 days): answers, correct answers, due reviews and their accuracy, new items.

A **due review** = the item was due (`due ≤ now`) and at least 6 hours passed since the last answer (not the same session). Only these answers measure retention.

| Metric | Function | Where it is shown | Target |
|---|---|---|---|
| Accuracy on due reviews (7 days) | `Journal.reviewAccuracy` | Profile → "Learning effectiveness" (from 10 reviews) | **80–90%** |
| New items today | `Journal.newToday` | Profile, planner, lesson dialog | ≤ limit |
| Accuracy of all answers | `Journal.accuracy` | (for analysis) | — |

The profile suggests: below 80% lower the new item limit, above 90% it can be raised.

## 7. Daily planner (`Planner`)

The home screen has a single **"Learn"** card and the result screen a **"Next"** button. Both use `Planner.recommend` (in test mode the next lesson always comes first, see [above](#complete-units-four-more-steps-unitsteps-290)):

| Condition (in order) | Suggestion |
|---|---|
| due reviews ≥ 12 (`REVIEW_FIRST`) and fewer than 36 reviews done today (`REVIEWS_BEFORE_NEW`) | **Review** |
| mastery check of a unit is waiting (3 days after its last lesson) | **Check** (#119) |
| there is a next lesson, but new items today ≥ limit (`newPerDay`, 30 by default; 15/30/50 in the profile) | review if anything is due; otherwise **rest** (we suggest listening practice) |
| there is a next lesson on the path | **Lesson** (showing how many reviews go into the warm-up) |
| all lessons done, reviews due (after 36 reviews today only when nothing below waits) | **Review** |
| listening or speaking tasks postponed | **Catch up** |
| final exam not passed | **Exam** |
| level finished | "level finished" |

The limit is **soft**: any lesson can still be opened on the path. The vocabulary lesson dialog then shows a note about the limit.
A smaller "Daily review" card appears when items are due but fewer than the threshold.

**After a long break (#183)** several hundred items can be due. Three review sessions a day come first, then new lessons get their turn, so the
learner is not stuck in reviews for weeks. With more than 36 due the texts do not count what is left ("a little a day is enough"); only Practice
shows the number. No review is dropped or moved, and the weakest items always come first.

**Real-life situations (`Situations.kt`, #121).** One guided conversation per section, before the section test. The partner follows a script, the learner
writes or says their own lines. The answer is never called wrong, because a script cannot know every correct one:
accepted answer → good; the key words are there → "understood", shown next to a model; anything else → "not recognised", also next to a model, with another try.
An added negation is never "understood". `SituationPartner` is the interface a language model can implement later; `ScriptedPartner` works offline.

**Mastery check (`Mastery`, #119).** Three days after the last lesson of a unit the planner offers 8 tasks written from memory (words, sentences,
grammar), without hearts and without repeats. From 75% on, "Now you can…" is confirmed; before that the list only says what will be checked.
After a failed check the missed items are due at once and the check returns in 2 days. It never blocks anything: a check left unfinished is
offered again the next day, and lessons and the exam do not wait for it. Units skipped by the placement test are not checked, but the check can be started from the grammar page of the unit.

## 8. Practice sessions (`SessionKind`)

| Session | Item selection |
|---|---|
| Daily review | up to 12 due items (weakest first), topped up to 8 with the weakest items; adaptive exercises |
| Fix mistakes | up to 12 items whose last answer was wrong, most recent first; the same thing that went wrong is asked again, next to the earlier answer |
| Listening practice | 10 steps: alternating word dictation and listen-and-build sentences from started units |
| Speaking practice | 8 sentences to say, from learned ones (≥ 5) or from started units |
| Mixed grammar | 10 questions from units with a completed grammar lesson (interleaving) |
| Pronunciation practice | 12 random minimal pairs |
| Frequent mistake | up to 8 written tasks for the mistake type that keeps coming back |
| Catch up: listening / speaking | up to 10 postponed tasks, oldest first, in the skipped form |
| Placement test | see below |

**Flashcards in the daily review (`Flashcards`, #96).** The learner sees the Polish word, recalls the answer, turns the card and picks "Nie / Trudno / Dobrze / Łatwo"
(AGAIN / HARD / GOOD / EASY). Each button shows when the word would come back, computed by the same function that saves the answer (`Memory.delayAfter`);
ratings that lead to the same date as "Dobrze" are left out. A self-rating is quick but weak evidence, so:

- only due words from box 2 up whose last answer was right, and at most every fourth task of a review,
- never two cards in a row for the same word: the next time the app asks itself,
- a card trains the recognition skill only, so writing and listening still have to be shown.

**Earlier answer in "Fix mistakes" (`EarlierMistake`, #96).** The last wrong answer and the recognised mistake type stand above the task. The answer is shown only next to a task
that asks for the same thing (a meaning, a word, a sentence, the same grammar question). It is never called wrong in red, because the app may not know every correct sentence;
an answer the course accepts by now is not shown at all.

**Result of a review.** Known words by strength before and after, with the differences ("Mocne +7").

**Speed round (`SpeedRound`, `SpeedSession`, #90).** Not a `SessionKind`, because it has a clock instead of a queue: 60 seconds to pick the meaning of as many words as possible.
It trains fluency, so only known words appear (box ≥ 1 and the last answer right; at least 12 of them are needed), each one once before any comes back.

- A right answer trains only the recognition skill. The review keeps its date, because it may ask to write the word.
- A wrong answer makes the word due now and shows it among the mistakes, but the box stays: a slip under time pressure is weak evidence.
- The clock waits while an answer is shown, while the app asks about leaving and while it is in the background.
- No hearts. One point for two right answers, at most 10; without a point the day does not count for the streak. The record is kept per course.

### Section tests and the final exam (`Exam`, `ui/ExamScreen.kt`)

| | Topic test (#290) | Section test | Final exam |
|---|---|---|---|
| Where | last step of a complete unit | after the last unit of a section | after the last unit, only if the course has an `exam` pool |
| Questions | 12: 4 words to write, 2 words missing in sentences (first letter given), 3 grammar (2 written), 1 sentence by ear, 2 about a new text | 12: 5 words, 4 grammar, 3 sentences by ear (read when sound is off) | 40: 12 words, 10 grammar, 3 dialogues and 3 texts with 3 questions each |
| Needs sound | no | no | yes: without a voice the exam cannot start |

- **Pass**: at least 70% in total **and** at least 50% in every skill, so a strong vocabulary cannot hide missing listening. A topic test has one limit, 75%: two questions of a kind say nothing about a skill.
- No hearts, hints or feedback until the end. Every second word is typed and every second grammar question is written. There is no typo tolerance, but `alts` and words with the same Polish meaning count.
- Dialogues are read line by line by text-to-speech, up to 3 times, and their text stays hidden. The texts never appear in lessons.
- Answers about items already in memory are recorded like any other answer, so mistakes come back in reviews. Items the learner has not met yet are left out.
- XP = number of correct answers. The first pass of the final exam completes the level (`levelsDone`); a course without an exam is completed by its last unit.
- Tests never lock anything and can be repeated. A topic test counts as a finished step whatever the result is. The final exam waits only for postponed tasks (see §3). Speaking and free writing are not assessed, and the result screen says so.

### Typos

In lessons one wrong letter is accepted as a typo only when the answer is not another word of the course (`isTypo`): "coffe" passes, "want" for "went" does not.

### Placement test (`PlacementTest`)

- **Binary search** for the starting unit in `[0, number of units]`.
- One probe = one unit, 2 questions: a word meaning and a grammar question. Both correct means the learner knows the unit (search later). A mistake means they do not (search earlier, the second question is skipped).
- With 48 units this is about 6 probes, i.e. at most about 12 questions. The chance of passing a probe by guessing is about 8%.
- Result: lessons of the units before the start are marked as completed, and their **words and grammar questions are added to memory** in box 2,
  with due dates spread over 14 days (`seedKnown`). Reviews quickly verify whether the learner really knows them.
- Answers in the test do not change item memory and cost no hearts.

## 9. Gamification and habit

| Element | Rule | Code |
|---|---|---|
| XP for a lesson | 10 (replaying a completed one: 5) + 5 for no mistakes | `FinishedLesson.xp` |
| XP for a session | 10 + 5 for no mistakes | same |
| XP for the placement test | 10 | same |
| Daily goal | 20 XP by default; message when reached | `Streak.addXp` |
| Day streak | +1 when the first XP of the day comes one day after the previous one (**independent of the daily goal**) | `Streak.addXp` |
| Streak freeze | +1 every 7 streak days (max 2); when the app comes to the front each missed day uses one freeze; with too few freezes the streak drops to 0 | `Streak.roll`, `Streak.addXp` |
| Day | local day from `nowMillis + tzOffsetMillis`; noticed on start, when the app comes to the front and before XP is added. A day that comes back (a flight west, a corrected clock) neither breaks nor raises the streak | `Store.today`, `Store.rollDay` |

## 10. Future directions

Done in v2: answer log, exercise weight (recognition cap), grades, planner, new material limit, placement test with seeding, streak freezes, interleaved grammar, no-hearts mode.

Done later: grammar production (#114), the common mistake as an exercise and a register of typical mistakes (#115), stories heard first (#116), a memory per skill (#118),
mastery checks (#119), words in new sentences (#117), exercise kinds as an enum (#247), reading, own texts and topic tests (#290), words that come back in later units (#315).

Next, in order of value ([12](12-roadmap-and-tech-debt.md#stage-8-better-learning-and-content)):

1. **FSRS** instead of boxes, once the answer log has data ([ADR-0005](adr/0005-spaced-repetition-box-system.md)).
2. **Lesson plans as data** instead of lists in code.
