# 01. Vision and goals

## Why Lisio exists

Lisio teaches foreign languages to Polish speakers in short daily sessions (5–10 minutes). English is the base and gets most of the work; Spanish is a beta,
and so are the first units of Polish for English speakers ([ADR-0012](adr/0012-multiple-target-languages.md), [ADR-0016](adr/0016-language-to-learn-in.md)). The app focuses on:

- **difficulties typical for Poles**: sound pairs (ship/sheep, think/sink), common mistakes ("Good night" as a greeting),
  grammar explanations that refer to Polish,
- **long-term retention** through spaced repetition, not just "getting through" lessons,
- **speaking, listening and writing**, not just tapping: text-to-speech, dictation, microphone, whole sentences, conversations in the learner's own words.

## Project goal

**Lisio is a portfolio and learning project, not a commercial product.** We still build it as if it were commercial,
because that is exactly what we want to learn and show:

- a professional repository (commit history, CI, tests, documentation and architecture decisions),
- a well-thought-out architecture and code ready to grow,
- a real release (Google Play, later the App Store) meeting all store and GDPR requirements,
- four platforms from one codebase: Android, iOS, desktop, web ([ADR-0010](adr/0010-target-platforms.md)),
- an account and progress sync ([ADR-0011](adr/0011-backend-accounts-and-sync.md)).

Consequences:
- **No business model.** We do not design payments or ads. "Business" decisions (e.g. service costs) are an exercise, not a requirement.
- **AI is postponed** ([ADR-0006](adr/0006-ai-proxy-server.md)). The code stays, but AI features are hidden in releases until we return to them as a separate stage.
- **Work that is valuable for the portfolio and for learning comes first** ([12](12-roadmap-and-tech-debt.md)).

## Who it is for

| Persona | Description | Impact on the product |
|---|---|---|
| **Student 16+** | Learns English at school or at university and wants to practice at home | Simple language, pictures, gamification |
| **Adult beginner** | Returns to English or starts from scratch | Placement test, practical situations (café, doctor, train station) |

> **Decision (2026-12-27): 16 and over.** An account can be created from the age of 16: the sign-up screen asks for a confirmation. In Poland a person under 16
> needs the consent of a parent for such an account (GDPR art. 8), and collecting it would add a lot of work and nothing to a non-commercial project.
> The app is not directed at children, so the Google Play Families Policy and the Apple Kids Category do not apply.
> Without an account the app does not know the age and sends nothing. The content stays suitable for everybody ([03 §3](03-course-content.md#3-editorial-rules)).
> Texts suggesting a child audience should be adjusted (the AI mnemonic prompt mentions a "child"; AI is postponed).

## Product principles

1. **Offline first.** The whole course, reviews and progress work without internet. Account, sync and AI are extras, not requirements.
2. **Short and daily.** A lesson takes 2–4 minutes. The daily goal and streak encourage regularity, not marathons.
3. **A mistake is information, not punishment.** Every mistake has an explanation ("why"), and a failed task returns at the end of the lesson.
4. **The learner's own language when teaching, the target language when practicing.** English and Spanish are explained in Polish, Polish in English; the material is in the language being learned.
5. **Content separate from code.** A new level is a new content file, not new code.
6. **Privacy by default.** Progress stays on the device. We do not collect personal data without a clear need and consent.

## Scope

### Done
- English A1 (48 units in 6 sections) and A2 (56 units in 7 sections), with section tests and a final exam per level. A unit has 6 lessons: grammar, new words I and II, sentences, review, story.
- Every unit of English A1 and A2 also has the second part of the complete form (#288, [03](03-course-content.md#units-in-their-complete-form)): grammar in practice, a text to read with a culture corner, a text in the learner's own words and a test.
- In beta: Spanish A1 (48 units) and the first three units of Polish A1 for English speakers. The interface is in Polish or English, by the language of the learner.
- Exercise types: picture, choice, typing words and whole sentences, dictation, sentence choice, gap fill, sentence building (also by ear), speaking and shadowing, matching,
  grammar chosen and written, flashcards, story and text questions, minimal pairs.
- Real-life conversations answered in the learner's own words, one per section, without AI.
- Spaced repetition with a memory per skill, warm-up before lessons, practice sessions (daily review, mistakes, listening, speaking, grammar, pronunciation, a speed round).
- Placement test, checks after some days, "Now you can…" lists (can-do), XP, day streak, daily goal, hearts, achievements, statistics.
- Daily reminders. Listening and speaking tasks can be put off.
- Four platforms from one code: Android, desktop, iOS (code only, no Xcode project yet) and web, published as a [trial version](https://bartoszlubanski.github.io/lisio/).
- An optional account with progress sync, for testers until the privacy policy is published ([ADR-0011](adr/0011-backend-accounts-and-sync.md), #221).
- AI (role-play conversations, "Write about yourself" feedback, mnemonics): **the code exists, but the features are postponed** and hidden in releases.

### Planned
- English A1 and A2 in depth, what is left: eight points of grammar and some common words that the comparison with public A2 requirements found missing (#288).
- The account for everybody, after the privacy policy (#221); usage statistics with consent (#295, proposed).
- The release on Google Play, the Xcode project for iOS ([12](12-roadmap-and-tech-debt.md)).
- Eight courses: English up to B1 for Polish speakers; Spanish, German and French at A1 for Polish and for English speakers; Polish A1 for English speakers. The app already shows the topics of those not written yet ([ADR-0018](adr/0018-planned-courses.md)).
- Downloadable content packs ([03](03-course-content.md#46-word-pictures)).

### Not doing (for now)
- Payments, subscriptions and ads (non-commercial project).
- Interface languages other than Polish and English.
- Leaderboards and social features.

## Success metrics (proposal)

**Project quality (portfolio)**

| Metric | Target | Data source |
|---|---|---|
| CI green on `main` | always | GitHub Actions |
| Test coverage of domain logic | ≥ 90%, checked on every pull request | coverage report in CI ([09](09-conventions-and-testing.md#test-coverage)) |
| Platforms built in CI | Android, desktop, web (+ iOS on macOS) | CI |
| Working demo in the browser | link in the README ✅ | GitHub Pages |
| App on Google Play | closed testing → production | Play Console |
| Crash-free sessions | ≥ 99.5% | crash reports (stage 5) |

**Learning effectiveness**

| Metric | Target | Data source |
|---|---|---|
| Accuracy on due reviews | 80–90% | answer log ([04](04-learning-engine.md)) |
| Average streak (testers) | ≥ 4 days | local state |
| Units completed per user within 30 days | ≥ 3 | local state / sync |

Accuracy below 80% means reviews are too hard, above 90% too easy. It is the main signal for tuning the spaced repetition algorithm.
Today every number stays on the device of the learner, so nobody sees them together. That needs usage statistics with consent (#295).

## Constraints

- One person develops the project, so the architecture must be **simple and understandable**, not "enterprise". Every abstraction layer has to pay off.
- No budget for paid services: we pick free plans (backend, website hosting, CI). Paid AI is postponed.
- iOS builds only on a Mac. Development happens on Windows, so the iOS app has not been run yet; its code is compiled, and its tests are started by hand in CI.
- No language teacher reviews the texts. They are checked by a list of rules and by tests ([03](03-course-content.md#reviewing-texts)).
- Web (Compose Multiplatform on Wasm) is in beta, so we expect minor issues on that platform.
