# 0016. The language you learn in decides the interface and the courses

- **Status:** Accepted. Replaces points 1 and 5 of [ADR-0015](0015-interface-languages.md); the rest of it stays valid.
- **Date:** 2026-12-26; points 2 and 3 changed on 2026-12-27 (#286)

## Context

[ADR-0015](0015-interface-languages.md) made the language of the interface and the course two independent settings. At that time every course
was explained in Polish, so an English speaker had to be able to read the buttons of a course they could not follow anyway.

Now there is a course explained in English (Polish A1, a pilot of three units), and the two settings give combinations nobody needs:
Polish for English speakers with Polish buttons, or English buttons around Polish grammar cards. The learner has to understand the difference
between two similar settings, and gets offered courses they cannot read.

## Decision

1. **One choice instead of two: the language you learn in.** It is the language of the buttons, translations and explanations,
   and it decides which courses are offered: in Polish – English and Spanish, in English – Polish.
2. **The first start asks for it together with the course**, on one screen right after the welcome: "Mówię po polsku" or "I speak English" at the top,
   the courses for that person below. Two questions one after another were confusing: "Which language do you want to learn in?" is easily read as
   "Which language do you want to learn?", and whoever wanted English and took "English" got a course of Polish (#286).
   Until the choice is made the app uses the language of the system, English when the system uses any other language.
3. **Profile has the same choice above the list of courses**, instead of the setting of the interface language. Every course shows the flags of both
   its languages and says in words in which one it is taught. A change goes to the course used last
   in that language, or to the only one; otherwise the learner picks. The progress of every course stays.
4. **The chosen course decides.** `AppState.appLanguage` is the `from` of the course; the saved `language` counts only until a course is chosen.
   The two cannot contradict each other, also after signing in on a new device, and no migration is needed.
5. **A language is offered only with a course a learner can take.** A course whose first level is still being written may be offered as **beta**
   (`CourseInfo.beta`, `unitsSoFar`): the picker says how many units there are, there is no placement test, and finishing the units is not called a finished level.
   Polish for English speakers is the first one.

## Consequences

- ✅ The app is in one language from the first screen to the grammar cards, and nobody is offered a course they cannot read.
- ✅ A new language of the interface comes together with its first course, so the app never promises more than it has.
- ⚠️ A Pole can no longer practise English through English buttons. Whoever mixed the two before stays in their course, and the interface follows it.
- ⚠️ An English speaker has only three units until the rest is written (#269).
- ⚠️ Every new course for speakers of another language needs the whole interface in that language.

## Alternatives considered

| Option | Why not |
|---|---|
| Keep two settings and only sort the courses | that is what we had: Polish buttons around a course for English speakers |
| Change the interface silently with the course | the learner would look for a course in a list with languages they cannot read; the choice of the language comes first |
| Save both and keep them equal | two values that must agree sooner or later do not, for example after merging with another device |
| Offer English only when Polish A1 is complete | a visitor from abroad would again see an app without a single course for them |
