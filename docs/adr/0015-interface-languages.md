# 0015. Interface languages, and courses for speakers of other languages

- **Status:** Accepted; points 1 and 5 are replaced by [ADR-0016](0016-language-to-learn-in.md)
- **Date:** 2026-12-26

## Context

The repository, the wiki and the issues are in English, but the app is only in Polish. Somebody from outside Poland who opens the
[web version](https://bartoszlubanski.github.io/lisio/) cannot read a single button. The maintainer wants a choice of the interface language.

[ADR-0012](0012-multiple-target-languages.md) assumed that the learner is always a Polish speaker, so three different languages were treated as two:

| | What it is | Today |
|---|---|---|
| **Target language** | the language being learned | English, Spanish |
| **Explanation language** | translations, grammar cards, story questions, unit titles: everything written by the author of a course | Polish |
| **Interface language** | buttons, settings, instructions above an exercise, messages | Polish |

The first two belong to a course. The grammar cards compare the language with Polish and the exercises are built around mistakes typical for Poles,
so a course cannot simply be translated: a course for English speakers is a different course.

What the code has today: about 690 strings and 34 string arrays in one `values/strings.xml`, `polishPlural` for texts with a number,
`LanguageNames` with the Polish forms of language names, content fields named `en` (target language) and `pl` (translation).

## Decision

1. **The interface language is a setting of the app, independent of the course.** Two languages: English and Polish. The default is the language of
   the system, and English when the system uses any other language. The choice is in Profile and on the first screen.
   Like the theme, it belongs to the device and is not merged with other devices.
   Learners who already have progress keep Polish: a migration writes `pl` for them, also when their phone is set to English.
2. **English is the default in resources:** `values/strings.xml` in English, `values-pl/strings.xml` in Polish. A test checks that both have the same keys,
   the same arguments and the right number of plural forms.
3. **Switching at run time** uses the way described in the Compose documentation: a small `LocalAppLocale` with an implementation per platform. There is no
   common API for it yet (CMP-4197), so all of it stays in one place that can be replaced later.
4. **Texts with a number** stay string arrays, and the form is chosen by the language of the interface, not of the device (#122): three forms in Polish, two in English.
5. **Existing courses do not change.** They are explained in Polish and stay that way. `CourseInfo` gets the explanation language (`from`, today always `pl`).
   When it differs from the interface language, the course picker says so: "Explained in Polish".
   The picker lists first the courses explained in the interface language.
6. **A course for speakers of another language is a new course with its own content**, never a translation of an existing file.
   Its ID is `<target>-<explanation>`: `pl-en` is Polish for English speakers. The IDs `en` and `es` keep their meaning (explained in Polish), so no progress changes.
   The course ID is also the prefix of content IDs (`pl-en.w.matka`) and of the file name (`pl-en-a1.json`).
7. **The first such course is Polish for English speakers.** The maintainer is a native speaker of Polish, so the content can be checked by a person,
   which Spanish does not have.
8. **Before the first new course, content fields get neutral names** (`en` → `text`, `pl` → `translation`). In `pl-en` the field `en` would hold Polish, which invites mistakes.

## What Polish needs as a target language

- `PolishProfile`: no articles, the letters ą ć ę ł ń ó ś ź ż (a missing one is a small mistake, not a wrong answer), voice `pl-PL`.
- **Two right answers for gender:** "Byłem w domu" and "Byłam w domu" both translate "I was at home".
- **Free word order:** "Lubię kawę rano" and "Rano lubię kawę" are both right; sentences need more accepted versions than in English.
- **Cases:** a word appears in many forms (kawa, kawę, kawy). `word_coverage.py` needs a list of forms per word, rules like `-s` and `-ing` are not enough.
- Its own register of typical mistakes: the present one is about Poles learning English.
- An easy way to type Polish letters on a foreign keyboard.

## Order

1. English interface with a switch (M)
2. The catalog knows the explanation language, the picker shows it (S)
3. Neutral names of content fields (M)
4. `PolishProfile` and content tools for Polish (M)
5. Polish A1 for English speakers: a pilot of three units, then the rest (L)

Steps 1 and 2 already solve the problem of a visitor who cannot read the app. Steps 3–5 are a separate product decision.

## Consequences

- ✅ A visitor from any country can use the app and see how it works, and a learner may practise English also through the interface.
- ✅ The learning engine and the progress of today's learners stay the same.
- ⚠️ Every new text is written twice. The test from point 2 fails when one is missing.
- ⚠️ In the English interface today's courses are mixed: English buttons, Polish translations and explanations. The label in the picker says it before the learner starts.
- ⚠️ Every screen has to be checked in both languages, because the texts have different lengths.

## Alternatives considered

| Option | Why not |
|---|---|
| Interface language follows the course | an English speaker would see Polish buttons in both courses that exist today, which is the problem we want to solve |
| Translate the existing courses to English | English explained in English to English speakers makes no sense, and Spanish cards explain Spanish by comparing it with Polish |
| Only the language of the system, no switch | on the web it depends on browser settings, and a Pole with an English phone could not choose |
| `plurals` of Compose resources | the form follows the device, which gave "9 zadania" (#122) |
| Polish stays the default in `values/` | a phone set to German would get a Polish app |
