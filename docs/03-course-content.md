# 03. Course content

Content is the project's most valuable asset. The code generates exercises from it, so **the quality and consistency of the content decide the quality of the lessons**.

| Course | Units | Words | Sentences, extra ones for reviews | Grammar cards, questions | Stories, conversations, exam texts |
|---|---|---|---|---|---|
| English A1 | 48 | 532 | 480 + 513 | 145, 577 | 48, 6, 12 |
| English A2 | 64 | 768 | 640 + 3101 | 216, 768 | 64, 8, 16 |
| Spanish A1 (beta) | 48 | 532 | 480 + 836 | 144, 288 | 48, 6, 12 |
| Polish A1 for English speakers (beta) | 3 so far | 36 | 30 + 52 | 12, 19 | 3, –, – |

Counted on 2027-01-01.

Course content is app content, so it stays in the language the course is explained in: Polish, and English for the Polish course. This document describes it in English.

## 1. Where it lives and how it gets into the app

- One file per level in [`composeApp/src/commonMain/composeResources/files/`](../composeApp/src/commonMain/composeResources/files/), e.g. [`en-a1.json`](../composeApp/src/commonMain/composeResources/files/en-a1.json)
- Courses: English A1 (`en-a1.json`, 48 units and a final exam), English A2 (`en-a2.json`, 64 units and a final exam), Spanish A1 (`es-a1.json`, 48 units and a final exam, Spain Spanish; AI-written and self-reviewed, no human review yet, so it is offered as beta, #289) and, also in beta, a pilot of Polish A1 for English speakers (`pl-en-a1.json`, 3 units)
- Catalog: `model/CourseCatalog.kt` lists courses (target languages, [ADR-0012](adr/0012-multiple-target-languages.md)) and their level files `files/<course>-<level>.json`; the file has `"language": "en"`
- Explanation language: `CourseInfo.from` (`pl`, and `en` for the Polish pilot) is the language of translations, grammar cards and story questions ([ADR-0015](adr/0015-interface-languages.md)). The whole app is shown in it while the course is chosen, and the course is offered only to people who learn in it ([ADR-0016](adr/0016-language-to-learn-in.md)). The file repeats it as `"from"` when it is not `pl`
- Code of a course: the target language (`en`, `es`), and for a course not explained in Polish also the explanation language (`pl-en`), see `courseId()`. Content IDs, file names and keys of the progress start with it
- Names of the fields say nothing about the language (#230): `text` is in the target language, `translation` in the explanation language
- Loading: `App.kt` reads the chosen level and the levels below it (`CourseInfo.ready`) → `Json { ignoreUnknownKeys = true }` → `Course`
- Models: [`model/Course.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/model/Course.kt)
- Planned levels: `CourseCatalog.planned` and `files/plan-<course>-<level>.json`, only titles, topics and covers of the 48 units ([ADR-0018](adr/0018-planned-courses.md)). Now: English B1, German A1 and French A1 for Polish speakers; Spanish A1, German A1, French A1 and the whole Polish A1 for English speakers. Delete the plan when the level is written
- Levels: `CourseInfo.levels`. A level with `visible = false` is still being written and opens only in debug builds. How to add one: [11](11-guides.md#new-level-eg-a2)

`ignoreUnknownKeys = true` means **new JSON fields do not break older app versions**. Content backward compatibility relies on this.

## 2. Schema (current state)

```
Course
├─ level: "A1"
├─ units: [CourseUnit]                 order = order on the path
│  ├─ sec?: "A1.1 · Pierwsze kroki"    section header, only in the first unit of a section
│  ├─ title, desc, cover (key from `ArtKeys.COVERS`, e.g. "greetings")
│  ├─ scene?                           key from `ArtKeys.SCENES`, only in the first unit of a section
│  ├─ secId?                           number of the section in saved test results, when a section was added before it (default: its place)
│  ├─ words: [Word]                    10 or 12 (two lessons take half each)
│  │  └─ text, translation, img, alts?, ex?   alts = accepted answer variants (hi ↔ hello); ex = {text, translation} example for words that need context (because)
│  ├─ sent: [Sentence]                 10 sentences (lessons take ranges 0–3, 3–6, 5–9); alts? = other correct translations
│  │  └─ text, translation
│  ├─ more?: [Sentence]                extra sentences for reviews (#117): text, translation, w = {word id: form in the sentence}
│  ├─ gram: Grammar
│  │  ├─ topic
│  │  ├─ cards: [GramCard]             3–4 cards: h (heading), body (HTML), ex: [Sentence]
│  │  ├─ mist: { bad, good, why(HTML) }   common mistake
│  │  ├─ fun (HTML)                    fun fact; in Kotlin the field is `funFact` (fun is a keyword)
│  │  └─ quiz: [Quiz]                  6–7 questions: q, o[0] = CORRECT, o[1..] = distractors, why (plain text), typed? (the rule to be written, see §2)
│  ├─ story: Story
│  │  ├─ title, who: [{id, name, avatar, pitch}]  avatar = key from `ArtKeys.AVATARS`; pitch = text-to-speech voice pitch
│  │  ├─ lines: [{who, text, translation}]   6–8 lines
│  │  └─ q: [{at, q, o}]               at = line number (from 1) after which the question appears; o[0] correct
│  ├─ cando: [String]                  2 "I can…" statements, shown after completing the unit
│  ├─ role?: { title, ai, start }      AI role-play: title in the explanation language, instruction for the AI in English, first AI line
│  ├─ write?: { p, ex, ask, min, check }  "Write about yourself" task: prompt in Polish + example; in a complete unit also questions to start with,
│  │                                   the smallest number of words and the list to check the text against: check = { t, find, n, bad }
│  │                                 -- only in units in their complete form (#290), always all of them together --
│  ├─ read?: { id, title, intro, foreignQuestions, lines: [{text, translation, p}], words: [{text, translation}], q }
│  │                                   text to read; p = starts a paragraph; words = the few new ones; q = { id, kind, q, o, at, why, ok, key }
│  ├─ culture?: { kind, title, local, by, year, body(HTML), src }  film, series, book or song that fits the topic; src = where the facts were checked
│  └─ test?: ExamTask                  short text with 2 questions for the topic test, never shown in lessons
├─ pairs: [PairGroup]                  minimal pairs (pronunciation practice)
│  └─ sound, tip (HTML), pairs: [{a, b, aTranslation, bTranslation}]
├─ tasks?: [Situation]                 real-life situations, one per section (#121): id, title, scene, name, avatar, turns, end
│                                       turn = line, goal (Polish), model, hint, ok ("(a|b)" choices, "*" = own words), key (groups of phrases)
└─ exam?: { tasks: [ExamTask] }        texts for the final exam, never shown in lessons
   └─ id, skill ("listen" | "read"), title, who (listen only), lines: [{who, text}], q: [Quiz]
```

### Conventions the code relies on

| Convention | Why | What breaks if violated |
|---|---|---|
| `o[0]` is the correct answer (quiz, story questions) | The code shuffles options and compares with `o[0]` | A wrong answer is accepted as correct |
| 10 or 12 words per unit | `wordLesson` gives half to each vocabulary lesson | Uneven lessons, empty exercises |
| The unit number in IDs is not its position | New units can be inserted anywhere; `assign_content_ids.py` gives them the next free number | Reused IDs would mix up saved progress |
| Unit `cover` and `scene` and speaker `avatar` are keys from `model/ArtKeys.kt` ([08 §4](08-ui-and-design-system.md#4-pictures-of-the-app)); the avatar fits the person (a waiter looks like a waiter) | The validator reports unknown keys, `ArtTest` missing pictures | — |
| ≥ 4 words with a picture and no `ex` per unit | The picture exercise needs 4 options | A plain choice appears instead of pictures |
| `sent.alts` lists every other natural version of `text`; `(a\|b)` = choice, `(a \|)` = may be left out, `a / b / c` = the parts may stand in any order (at most 4, every order must sound natural) | Typed sentences ([04](04-learning-engine.md#typed-sentences)) accept them | A correct answer is called wrong |
| `more` uses only words and grammar taught in this or an earlier unit; every word appears in at least 3 different sentences | `python scripts/word_coverage.py` reports both, `--write` fills `w` after an edit. A form with another meaning is not linked ("glasses" is not *szklanka*): such cases are listed in `OTHER_SENSE` | A review asks for something never taught |
| Polish: `words[].forms` lists the other forms of a word that the course uses (*kawa*: `["kawę", "kawy", "kawą"]`) | `word_coverage.py` finds the word in a sentence, and a wrong form is not taken for a typo | A wrong ending counts as a slip |
| `sent` has ≥ 7 items | Lesson II takes `subList(3, 7)` | Fewer sentences in the lesson |
| `quiz[].typed`: `kind` is `gap`, `fix`, `ask` or `neg`; `a` + `alts` list **every** correct answer; `fix` has the meaning in `translation`; at least 3 per unit | Written grammar (`Ex.Gw`); the validator checks that the answers pass and the prompt itself does not | A correct answer is called wrong |
| `quiz` has more than 8 questions only in complete units: the first 6 belong to the grammar lesson, all of them to "Grammar in practice" | `UnitSteps` | The first lesson grows too long |
| `read`: every word was met in this or an earlier unit or is explained in `words` (names aside); `at` = number of the sentence with the answer | `CourseContentTest.textsUseKnownWords` | A text nobody can read |
| `read.q[].kind`: `pick` (`o[0]` correct), `tf` (`o` = `yes` or `no`), `find` (the answer is sentence `at`), `write` (`o[0]` = model, `ok` and `key` as in situations) | `TextQuestionEx` | The validator reports it |
| `write.check[]`: `find` + `n` = phrases that have to be there, `bad` = phrases that are wrong **in every sentence** (`^` = at its start, `$` = at its end), neither = the learner ticks it | `OwnText` matches whole words, never over a comma, and does not understand the text. Before adding a phrase look for a correct sentence with it ("a furniture" is wrong, "a furniture shop" is not) and put that sentence into `correct-english.txt`: a test tries every phrase on it and on all sentences of the courses (#308) | A correct text is called wrong |
| `culture`: own words only; no lyrics, quotes, pictures or recordings; every fact in two sources; suitable for all ages | copyright and truth | — |
| `story.q[].at` is within `1..lines.size` | The question appears after line `at` | The question never shows |
| `story.lines[].who` exists in `who[].id` | Speech bubble and voice | No speaker |
| Words in `words[].text` have no punctuation | Compared via `normAnswer` | The answer is not accepted |
| Leading articles are ignored in answers (English `a/an/the/to`, Spanish `el/la/los/las/un/una/unos/unas`) | `LanguageProfile.normalize` removes them | — (intended) |
| Sentences start with a capital letter and use only `.` `,` `!` `?` (Spanish also `¿` `¡`) | `LanguageProfile.tokens` removes only these characters | Tiles with odd punctuation |

### Allowed HTML in content fields

The `body`, `mist.why`, `fun` and `tip` fields are rendered by `parseRich` ([`logic/Text.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/Text.kt)). Only these are supported:

| Tag | Effect |
|---|---|
| `<b>`, `<strong>` | bold (accent color) |
| `<s>` | strikethrough (e.g. a wrong form) |
| `<br>` | line break |
| `<table><tr><td>` | simple table (attributes such as `class="gt"` are ignored) |
| `&amp; &lt; &gt; &nbsp; &quot;` | entities |

Other tags are **silently skipped**. `quiz[].why`, `cando` and all `text`/`translation` fields are plain text without HTML.

## 3. Editorial rules

1. **Natural Polish, not word-for-word translation.** `"translation": "Miło cię poznać."`, not a literal rendering of "Nice to meet you".
2. **British or American English?** Text-to-speech uses `en-US`. Where vocabulary differs, the American variant is the main one and the British one goes to `alts` (e.g. `"text": "fall", "alts": ["autumn"]`). *Decision to confirm.*
3. **Distractors must be plausible**: same part of speech and similar length, but clearly wrong.
4. **Every mistake has a "why"**: short (one sentence), in Polish, explaining the rule rather than repeating the correct answer.
5. **Sentences use words from this and earlier units.** A new word in a sentence without introduction is a content bug.
6. **Sentence length at A1**: 3–8 words. Stories: 6–8 lines, 2–3 questions.
7. **AI role-plays (`role.ai`)** describe the character, place and goal of the conversation in English, in 1–2 sentences. No formatting instructions (those live in the system prompt, [06](06-ai.md)).
8. **Content suitable for teenagers**: no alcohol, violence or politics. Names are diverse but simple.

## 4. Target content model

### 4.1 Stable identifiers ([ADR-0004](adr/0004-stable-content-ids.md))

Every unit, word, sentence, grammar question, story question, text to read (`en.r.u04`, `en.r.u04.01`) and topic test (`en.k.u04`, `en.k.u04.01`) has a permanent `id` (assigned by
`scripts/assign_content_ids.py`, validated by `ContentIds` in `CourseContentTest`, #17), prefixed with the code of the course. Story questions use `en.q.u04.01`. Progress is keyed by these IDs (#18):

```json
{ "id": "en.u04.family", "title": "Rodzina", ...,
  "words": [ { "id": "en.w.mother", "text": "mother", "translation": "mama", "img": "mother" } ],
  "sent":  [ { "id": "en.s.u04.01", "text": "This is my mother.", "translation": "To jest moja mama." } ],
  "gram": { "quiz": [ { "id": "en.g.u04.01", "q": "...", "o": ["..."] } ] } }
```

ID rules:
- lowercase letters, digits, dots and hyphens; **never changes** after release, even when the text changes,
- a removed item never hands its ID to another item,
- words have IDs independent of units (`en.w.mother`), so the same word in two units has one memory,
- fixing a typo keeps the ID; changing the meaning (a different word) gets a new ID.

Migration (done, #18): a one-time mapping `w|A1|<unit>|<idx>` → `id` based on the order in `a1.json` on 2026-11-22 ([05](05-data-and-state.md#4-migrations)).

### 4.2 Package metadata

Planned, for packages that are downloaded. Today a file has only `language`, `from` and `level`.

```json
{ "schemaVersion": 2, "contentVersion": "2026.12.1", "language": "en", "from": "pl",
  "level": "A1", "units": [...], "pairs": [...] }
```

- `schemaVersion`: the data shape. The app refuses to load a version newer than it knows and shows "update the app".
- `contentVersion`: content version, for diagnostics and future package downloads.

### 4.3 Content sources vs. the app file

A single file of 440–600 KB is hard to review in diffs. Target layout:

```
content/en/a1/
├─ course.yaml            metadata, unit order, sections
├─ u01-greetings.yaml     one unit = one file
├─ ...
└─ pairs.yaml
```

A `:tools:content` tool (or a simple script to start with) would **validate and merge** the sources into `composeResources/files/en-a1.json` and run in CI. Not started.

### 4.4 Validation

Implemented in `model/ContentValidator.kt` (#21), run on **every catalog file** by `CourseContentTest.contentFollowsConventions` (#43).
Language rules come from the course `LanguageProfile`; Spanish questions and exclamations need `¿` / `¡`.
Errors fail the test; warnings are printed. It checks:

- all rules from the "Conventions" table above,
- `id` uniqueness across the level,
- `o` has ≥ 2 items, no duplicates, and `o[0]` is not empty,
- a unit never asks the same grammar question twice,
- HTML uses only allowed tags, with closed `<b>` and `<s>`,
- no double spaces and no spaces before punctuation,
- sentences have tokens that can form a "build the sentence" exercise (≥ 2 words),
- warnings (not errors): fewer than 4 words with a picture of their own (the picture exercise falls back to a plain choice).
- planned warnings: a word in a sentence outside the vocabulary of this and earlier units, sentences longer than 10 words at A1.

### 4.5 More levels and app size

- A1 stays **bundled in the app** (works from the first launch, offline).
- A2 is bundled too (#223): its texts take about 0.6 MB and its pictures about 5 MB. All word pictures together have 11 MB, the other illustrations 1.6 MB.
- A third level with pictures of its own should be **downloaded as a package** (smaller app, content updates without a release), with a SHA-256 checksum and a local copy.

### 4.6 Word pictures

- `Word.img` is a picture key; the file is `composeResources/files/pics/<key>.webp` (512 px, about 7 KB each). Everything ships with the app, so lessons work offline.
- Keys are shared: English `cat` and Spanish `el gato` both use `cat`. A new course reuses the pictures it needs.
- `art/pictures.tsv` is the catalog of generated pictures: key, kind, English description, surroundings. `art/picked.tsv` holds the accepted variant and, where the subject was too small, the square to cut out.
- Numbers, flags, languages, calendars, clocks, compasses, lengths and shapes must be exact, so `art/gen/cards.py` draws them. Flags stand for countries, flags in a speech bubble for languages.
- A word with an example (`ex`) has a picture **of that sentence**, e.g. "I'm at home because I'm ill". It appears in feedback and in the word details, but never as an option in the picture exercise. Another course that uses this picture needs its own example of the same scene; `PicturesTest` checks it.
- Pictures that could be taken for each other ("birthday" and "party") are listed in `logic/SimilarPictures.kt` and are never options of the same exercise. Add a new picture there when it resembles another one of its unit.
- A missing file shows a dashed placeholder, in debug builds with the key. `PicturesTest` fails when a used picture is missing or a file is unused.

New picture: describe it in `pictures.tsv`, run `python art/gen/batch.py --n 4 --only <key>`, check it against the list in [`art/STYLE.md`](../art/STYLE.md), add the seed to `picked.tsv` and run `art/gen/export.py`.

There are no voice recordings: text-to-speech reads everything. Later levels may be packages with a version and checksum, downloaded on demand ([ADR-0011](adr/0011-backend-accounts-and-sync.md)).

## 5. The courses

### English A1

48 units in 6 sections: 532 words, 480 sentences, 577 grammar questions, 48 stories, 6 groups of minimal pairs and an exam pool of 12 unseen texts.
Common A1 word lists hold roughly 500 words, so the size matches the level the app declares.

| Section | Units |
|---|---|
| A1.1 · Pierwsze kroki | Powitania, O mnie, Liczby, Kraje i języki, Kolory, Rodzina, Moi bliscy, Jedzenie |
| A1.2 · Mój świat | Zwierzęta, W kawiarni, Dom, W mieszkaniu, Szkoła, Na lekcji, Ubrania, Ciało, Jaki jest?, Liczby do tysiąca |
| A1.3 · Codzienność | Dni i miesiące, Miesiące i daty, Czas, Mój dzień, Mój tydzień, Ważne czasowniki, Dom i obowiązki, Hobby i sport, Wolny czas, Pogoda |
| A1.4 · Wśród ludzi | Znajomi, Umawianie się, Telefon i internet, Łączymy zdania, Zakupy, W sklepie spożywczym, W restauracji, Urodziny |
| A1.5 · W świecie | Miasto, Miejsca w mieście, Zawody, W pracy, Podróże, W hotelu, Uczucia, Zdrowie |
| A1.6 · Opowieści | Przyroda, Jak było wczoraj?, Co się działo?, Wspomnienia |

The first 22 units (IDs `u01`–`u22`) have 10 words each. The 26 units added in #110 (`u23`–`u48`) have 12 words, 3 grammar cards, 6 questions and a story of 8 lines with 3 questions.
Every unit also has 10 sentences, 2 can-do statements, a role-play and a writing task.

### Units in their complete form

Six lessons teach a topic, but there was little to read, nothing longer to write and only six questions about the grammar. In its complete form a unit also has
grammar in practice (12 questions, most of them typed), a text to read with questions and a culture corner, a text in the learner's own words and a topic test (#288).
The pilot (#290) had three units; the maintainer accepted the form on 2026-12-27 and the others followed two sections at a time.

| Level | Units in their complete form |
|---|---|
| A1 | all 48 units (#299, #301, #303) |
| A2 | all 64 units (#305, #307, #313, #337, #339) |

**The texts grow with the level**, from a short message to whole articles at B2. The scale is our own, the numbers are words in one text; `CourseContentTest.textsGrowWithTheLevel` guards it:

| Section | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | Longest sentence | Questions |
|---|---|---|---|---|---|---|---|---|---|---|
| A1 | 30–60 | 40–70 | 55–85 | 65–95 | 75–105 | 85–115 | – | – | 15 words | in Polish, the last one in English |
| A2 | 90–125 | 105–140 | 120–155 | 135–170 | 150–190 | 170–220 | 180–230 | 210–260 | 22 words | in English |

B1 (300 words and more) and B2 (articles of 600 and more) are plans; no such texts exist yet. The learner's own text grows too: from 12 words in the first unit to 25 and more at the end of A1 and 40 at A2.

**Words come back** (#315). A word met in one topic only is soon forgotten, so every word of A1 and of A2 units 1–56 appears in at least three later units, and a word of A2 units 57–63 in at least one:
in extra sentences, texts, stories or topic tests. Most of it is done by the extra sentences of A2, about 48 in a unit, which mix the new words with those of earlier topics. `CourseContentTest.wordsComeBackInLaterUnits` guards it.
Before #315 more than half of the words of A2 never came back.

Every complete unit needs at least a few extra sentences (`more`): the topic test takes its gaps from them. A fast way to check a new text is `CourseContentTest`: it names every word that has not been taught.
Names at the start of a sentence are listed in `CourseContentTest.PEOPLE`.

### Spanish A1

Spanish A1 has the same plan of 48 units in 6 sections, with grammar chosen for Spanish and not copied from the English course: 532 words, 480 sentences,
288 grammar questions, 48 stories, 6 situations, 6 groups of minimal pairs and an exam pool of 12 unseen texts. Units `u01`–`u22` have 10 words each, the units added later have the shape described above.

| Part | Units | Status |
|---|---|---|
| Rest of the first two sections (#271) | Kraje i języki, Moi bliscy, W mieszkaniu, Na lekcji, Jaki jest?, Liczby do tysiąca (`u23`–`u28`) | ✅ |
| Everyday life (#273) | Miesiące i daty, Mój tydzień, Ważne czasowniki, Dom i obowiązki, Wolny czas (`u29`–`u33`) | ✅ |
| Among people, a new section (#276) | Znajomi, Umawianie się, Telefon i internet, Łączymy zdania, W sklepie spożywczym, W restauracji, Urodziny (`u34`–`u40`); Zakupy (`u19`) moved here | ✅ |
| The world and stories (#278) | Miejsca w mieście, W pracy, W hotelu, Zdrowie, Przyroda, Co się dziś działo?, Jak było wczoraj?, Wspomnienia (`u41`–`u48`) | ✅ |
| Final exam, situations, minimal pairs (#281) | | ✅ |

Minimal pairs must sound different in every Spanish voice. `casa` / `caza` is left out: a device may have only a voice from Latin America, where both sound the same.

### English A2

A2 follows the plan of A1, with two sections more: 64 units in 8 sections. Every unit has 12 words with pictures, 10 sentences, extra sentences for reviews, grammar with 12 questions
(most of them have a typed version), a story of 8 lines, 2 can-do statements, a role-play and a writing task. Unit numbers start at `u101`. Every word appears in at least 3 sentences.

| Section | Units |
|---|---|
| A2.1 · Ludzie wokół mnie | Co słychać?, Jak on wygląda?, Charakter, Dzieciństwo, Historia rodziny, Dom marzeń, Przeprowadzka, Sąsiedzi |
| A2.2 · Smaki i zakupy | W kuchni, Posiłki i smaki, Owoce i warzywa, Na targu, Ubrania, Zakupy w internecie, W restauracji, Przyjęcie |
| A2.3 · Miasto i podróże | Droga przez miasto, Transport, Na lotnisku, Wakacje, Zwiedzanie, W hostelu, Samochodem, Kraje i kultury |
| A2.4 · Nauka, praca, technologia | Szkoła i egzaminy, Nauka języka, Szukam pracy, W biurze, Zawody, Komputer i telefon, Internet, Radzimy sobie |
| A2.5 · Zdrowie, natura, sport | U lekarza, Wypadek, Sport, Forma i nawyki, Zwierzęta świata, Pogoda, Środowisko, Na wsi i w górach |
| A2.6 · Świat wokół nas | Film i telewizja, Muzyka i książki, Jak to się robi?, Odkrycia, Kryminał, Pieniądze, Marzenia i przyszłość, Łączymy historię |
| A2.7 · Mówimy dokładniej | Gdzie dokładnie?, Dbam o siebie, Zmysły, Miary i kształty, Rodzina i pokolenia, Łazienka i drobiazgi, Co o tym myślisz?, Kraj i społeczeństwo |
| A2.8 · Rozmawiamy swobodnie | Weekend w plenerze, Zapisy do klubu, Co w wiadomościach?, Rzeczy znalezione, Hobby i konkursy, Nowa praca, Znajomi znajomych, Festiwal |

The seventh section (#337) was written from a list: the most common English words of A1 and A2 that no unit taught yet. Most of them are small words of every day
(*above*, *soft*, *shelf*, *neck*) that no single topic asks for.

The eighth section (#339) closes what the comparison with the public A2 Key requirements found missing ([#288](https://github.com/BartoszLubanski/lisio/issues/288#issuecomment-8270289863)). Each topic has one point of grammar:
*shall* and *may*, *need to* and *needn't*, *she says that…*, *I'm sure that…*, *swimming is fun*, *more carefully* and *faster*, *a friend of mine*, *during* and *while*.
Four topics also teach what to say when one wants to check something, interrupt politely, show sympathy or say something nice. About 80% of the vocabulary list of that exam is now taught or used in sentences;
most of the rest are international words and compounds of known ones. This is a check of the contents, not a promise that the app prepares for the exam.

The final exam draws its listening and reading tasks from 16, and every section ends with a real-life situation, like in A1.

### Polish A1 for English speakers

The first course explained in English ([ADR-0015](adr/0015-interface-languages.md), #232). File `pl-en-a1.json`, course code `pl-en`. A pilot of three units is written;
the course is offered as beta with three units (`beta = true`, `unitsSoFar = 3`: change the number together with the units, `null` when the level is complete). The maintainer, a native speaker of Polish, reads the pilot before the rest is written.

An English speaker needs other things first than a Polish learner of English. The order of the course:

1. **Sounds and letters** a few at a time, always on words the learner already knows.
2. **Pan and pani from the first unit.** Every shop, office and doctor needs them.
3. **Phrases before rules.** `Jestem z Polski` and `w domu` are learned as wholes, the case behind them is explained later.
4. **Nominative first:** `to jest`, `być`, three genders, adjectives, `mój` and `moja`.
5. **The present tense by group of verbs:** `-m, -sz` (mam), then `-ę, -isz` (lubię), then `-ę, -esz` (piję).
6. **Cases one by one, each with a reason to use it:** accusative (I have, I like, I'd like), genitive (I don't have, from, to, a kilo of), locative (where), instrumental (with, by bus, I'm a doctor).
   Dative and vocative only in phrases (`podoba mi się`, `panie doktorze`).
7. **Past and future last.** The past shows the gender of the speaker. Aspect only as pairs of common verbs; A2 comes back to it.

| Section | Units (✅ = written) |
|---|---|
| A1.1 · First steps | ✅ Greetings (pan, pani), ✅ Who are you? (być), ✅ What is this? (gender), My family (mój, moja, ten, ta), Numbers and age (mam 20 lat), Colours (adjectives), Languages (mówię po polsku), What I have (mam and the accusative) |
| A1.2 · Food and home | I like (lubię), In a café (poproszę), Meals (jem, piję), I don't have (genitive), At the market (kilo jabłek), My flat (gdzie?), Furniture (w, na and the locative), Prices (2 złote, 5 złotych) |
| A1.3 · Every day | What time is it?, Days of the week, My day (się), Work and school (jestem lekarką), Hobbies (verb and infinitive), By bus or on foot (iść, jechać), With whom? (z and the instrumental), Weather and seasons |
| A1.4 · Among people | Meeting up (chcę, mogę, muszę), On the phone, Invitations (do and the genitive), Clothes (plural), Shopping for clothes (podoba mi się), What people look like (widzę brata), Birthdays and dates, In a restaurant |
| A1.5 · Out and about | Directions (imperative), In town, At the station, In a hotel, Countries and trips (do, na), At the doctor's (boli mnie), Body and health, Feelings |
| A1.6 · Stories | Yesterday (byłem, byłam), What did you do? (past tense), They did it (oni, one), Childhood, Done! (robić and zrobić), Tomorrow (będę), Plans, My story (bo, więc, ale) |

Each unit has the shape of the English A2 ones: 12 words with pictures, 10 sentences, extra sentences for reviews, 4 grammar cards, 6 or 7 questions (at least 4 of them have a typed version),
a story of 8 lines, 2 can-do statements, a role-play and a writing task. The words list their forms (`forms`), because no rule gives them.
Rules for the texts, on top of the list below:

- natural Polish first: no `pani Nowak` as a form of address (it sounds rude), no `ja` and `ty` without a reason,
- an answer about the speaker is right in both genders, so the English side never has to say who speaks,
- a rule about endings names its common exceptions (`mężczyzna`, `noc`).

### Reviewing texts

No human reviewer checks the texts, so every change goes through this list:

- the English is natural and correct, and the Polish translation says the same thing (`I go to school` = "Chodzę", not "Idę"),
- **no wrong option is acceptable in that sentence**, not even with another meaning, tense or person ("Where do they go?" next to "Where did they go?", "pay with a card", "I love hers", `Me llevo la bufanda`, `¿Qué lleva hoy?` to a stranger); a hint in brackets can settle it: `(tú)`,
- a rule stated in a card has no common exception that goes unmentioned,
- a fun fact is well documented; legends are called legends,
- `alts` hold only real synonyms ("jeans" is not "trousers").
