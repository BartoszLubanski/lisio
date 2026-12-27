# Glossary

The project's shared vocabulary. Code uses the names from the "In code" column; the "In the app (PL)" column shows the Polish term the learner sees.

| Term | In code | In the app (PL) | Meaning |
|---|---|---|---|
| **Level** | `level`, `LEVELS` | Poziom | CEFR level (A1–C2). One level = one content package |
| **Section** | `CourseUnit.sec` | Dział | A group of units on the path, e.g. "A1.2 · Mój świat" |
| **Unit** | `CourseUnit`, `ui` (index) | Część | A themed course unit ("Rodzina"), with 6 lessons, or 10 steps in its complete form |
| **Complete unit** | `UnitSteps` | — | A unit that also has grammar in practice, a text to read, a text to write and a topic test ([03](03-course-content.md#units-in-their-complete-form)) |
| **Lesson** | `lesson` (0–5) | Lekcja | One of the unit's 6 lessons: grammar, new words I and II, sentences, review, story |
| **Practice session** | `SessionKind` | Trening | Exercises outside the path: daily review, mistakes, listening, speaking, grammar, pronunciation |
| **Step** | `Ex` | — | A single lesson element: an exercise or a read-only card |
| **Exercise** | `Ex.Pick`, `Ex.Type`, … | Ćwiczenie | A step that checks an answer |
| **Card** | `Ex.GCard`, `GMist`, `GFun`, `SLine` | Karta | A read-only step (`isCard`) |
| **Item** | ID like `en.w.u15.01` | — | A word, sentence or grammar question whose retention we track |
| **Box** | `Mem.b` | Pudełko | An item's consolidation level 0–7. A higher box = a longer interval until the next review |
| **Answer grade** | `Grade` | — | AGAIN (wrong), HARD (correct with effort: typo, second attempt), GOOD (correct), EASY (the learner says it was easy; two boxes up) |
| **Recognition / recall** | `Effort`, `Ex.effort` | — | Picking from given options / producing the answer (type, dictation, build, speak) |
| **Recognition cap** | `Memory.RECOGNITION_CAP` | — | Recognition alone lifts a word or sentence to box 2 at most |
| **First encounter (pretest)** | `Feedback.firstTime` | Nowe słowo | An answer to a word with no history; a mistake is a guess, so it costs no heart |
| **Second chance** | `hint` in `TypeEx`/`BuildEx` | Prawie! | A hint and one more attempt for an almost correct answer |
| **Due review** | `AnswerOutcome.wasReview` | — | An answer to an item whose due date passed, at least 6 h after the previous answer; measures retention |
| **Answer log** | `AppState.log`, `Journal` | — | The last 1,000 answers + daily statistics (`AppState.days`) |
| **Review accuracy** | `Journal.reviewAccuracy` | Trafność w powtórkach | Share of correct answers on due reviews over 7 days; target 80–90% |
| **Daily planner** | `Planner`, `Plan` | Ucz się | Picks the next step: review → lesson, with a limit on new material |
| **New item limit** | `AppState.newPerDay` | Nowe elementy dziennie | Soft daily limit of new words, sentences and questions (15/30/50) |
| **Streak freeze** | `AppState.freezes`, `Streak` | Ochrona serii | Earned every 7 streak days (max 2); saves the streak for a missed day |
| **No-hearts mode** | `AppState.hearts = false` | Serca w lekcjach (off) | Mistakes cost no hearts and do not end the lesson |
| **Due date** | `Mem.due` | — | The moment from which an item is due for review |
| **Strength** | `Memory.strength` | Siła (paski) | 0–4, derived from the recall probability; bars in the word list |
| **Warm-up** | `ExerciseFactory.warmUp` | Rozgrzewka | Up to 3 due items from other units at the start of a vocabulary lesson suggested by the planner |
| **Adaptive exercise** | `ExerciseFactory.adaptive` | — | Exercise type matched to the item's box (recognition → recall) |
| **Skill memory** | `Skill` | Rozpoznawanie, Pisanie, Rozumienie ze słuchu, Mówienie | A word is remembered separately for each skill ([ADR-0013](adr/0013-memory-per-skill.md)) |
| **Mastery check** | `Mastery` | Teraz potrafisz… | A few days after a unit the app checks what is left before it confirms the can-do statements |
| **Postponed task** | `AppState.postponed` | Odłożone | A listening or speaking task put off until there is sound or a microphone; it has to be done before the end of the level |
| **Hearts** | `LessonState.hearts` | Serca | 5 per lesson; a hard mistake takes a heart |
| **Soft mistake** | `submit(soft = true)` | — | A mistake that costs no heart and the task does not come back (speech, story) |
| **XP** | `AppState.xp` | XP | Experience points for lessons and sessions |
| **Daily goal** | `AppState.goal` | Cel dnia | XP to earn per day (20 by default) |
| **Streak** | `AppState.streak` | Seria | Number of consecutive days with at least one completed lesson or session |
| **Placement test** | `SessionKind.PLACEMENT`, `PlacementTest` | Test poziomujący | Binary search for the starting unit (about 10–12 questions); skipped units go into reviews |
| **Section test / final exam** | `Exam`, `ExamScreen` | Test sekcji / Egzamin | 12 questions after a section / 40 questions after the whole level, without hints |
| **Topic test** | `CourseUnit.test` | Test z tematu | The test that closes a complete unit: words, grammar, listening and reading, without hints |
| **Situation** | `Situation`, `SituationScreen` | Z życia | A real-life conversation answered in the learner's own words, one per section; works without AI |
| **Culture corner** | `Culture` | Z kultury | A film, series, book or song that fits the topic: title and facts only, no lyrics or quotes |
| **Can-do** | `CourseUnit.cando` | Teraz potrafisz… | Skills after completing a unit, in the style of CEFR descriptors |
| **Role-play** | `CourseUnit.role`, `ChatScreen` | Scenka | An AI conversation in a given situation |
| **Write about yourself** | `CourseUnit.write`, `WriteScreen` | Napisz o sobie | A short writing task, optionally corrected by AI |
| **Mnemonic** | `Prompts.mnemonic` | Skojarzenie | An AI-generated way to remember a word |
| **Minimal pairs** | `Course.pairs` | Pary minimalne | Word pairs that differ in one sound (ship/sheep), for pronunciation practice |
| **Test mode** | `AppState.unlockAll` | Tryb testowy | All lessons unlocked, no reviews in between (for the author and testing) |
| **Platform services** | `PlatformServices` | — | Text-to-speech, speech recognition, storage, reminders, sound, time, provided by each platform |
| **Content package** | `Course` (JSON file) | — | The content of one level |
| **Beta course** | `CourseCatalog` | beta | A course whose texts nobody who knows the language well has checked yet |
| **Account, sync** | `AuthRepository`, `SyncRepository` | Konto | Optional: keeps the progress the same on every device. The app works fully without it |
| **Stable ID** | `id` | — | A permanent content item identifier, independent of its position ([ADR-0004](adr/0004-stable-content-ids.md)) |
| **Proxy server** | (target) `:server` | — | The Lisio server that holds the API key and prompts ([ADR-0006](adr/0006-ai-proxy-server.md)) |
| **CEFR** | — | ESOKJ | Common European Framework of Reference for Languages, levels A1–C2 |
