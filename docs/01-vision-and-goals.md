# 01. Vision and goals

## Why Lisio exists

Lisio teaches foreign languages to Polish speakers (English and Spanish, [ADR-0012](adr/0012-multiple-target-languages.md)) in short daily sessions (5–10 minutes), focusing on:

- **difficulties typical for Poles**: sound pairs (ship/sheep, think/sink), common mistakes ("Good night" as a greeting),
  grammar explanations that refer to Polish,
- **long-term retention** through spaced repetition, not just "getting through" lessons,
- **speaking and listening**, not just tapping: text-to-speech, dictation, microphone, AI conversations.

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
| **Teenager 13+** | Learns English at school and wants to practice at home | Simple language, pictures, gamification |
| **Adult beginner** | Returns to English or starts from scratch | Placement test, practical situations (café, doctor, train station) |

> **Recommendation (to confirm before release): target group 13+ / adults.** The content is friendly and simple, but the app
> is not directed at children. Targeting children brings extra requirements (Google Play Families Policy, Apple Kids Category,
> GDPR art. 8, i.e. parental consent under 16 in Poland) that add nothing to a non-commercial project but complicate accounts, analytics and AI.
> With this decision, texts suggesting a child audience should be adjusted (e.g. the AI mnemonic prompt mentions a "child").

## Product principles

1. **Offline first.** The whole course, reviews and progress work without internet. Account, sync and AI are extras, not requirements.
2. **Short and daily.** A lesson takes 2–4 minutes. The daily goal and streak encourage regularity, not marathons.
3. **A mistake is information, not punishment.** Every mistake has an explanation ("why"), and a failed task returns at the end of the lesson.
4. **The learner's own language when teaching, the target language when practicing.** English and Spanish are explained in Polish, Polish in English; the material is in the language being learned.
5. **Content separate from code.** A new level is a new content file, not new code.
6. **Privacy by default.** Progress stays on the device. We do not collect personal data without a clear need and consent.

## Scope

### Done (MVP, level A1)
- English A1 (48 units in 6 sections, section tests, final exam) and Spanish A1 (the same size), each unit with 6 lessons: grammar, new words I and II, sentences, review, story.
- Three English units in their complete form (#290): also grammar in practice, a text to read, a text in the learner's own words and a test. The rest of A1 and A2 follows (#288).
- Exercise types: picture, choice, typing words and whole sentences, dictation, sentence choice, gap fill, sentence building (also by ear), speaking, matching, grammar quiz, story question, minimal pairs.
- Spaced repetition, warm-up before lessons, practice sessions (daily review, mistakes, listening, speaking, grammar, pronunciation).
- Placement test, "Now you can…" lists (can-do), XP, day streak, daily goal, hearts.
- Daily reminders.
- AI (role-play conversations, "Write about yourself" feedback, mnemonics): **the code exists, but the features are postponed** and will be hidden in releases.

### Planned
- Web from the same code (desktop already works) ([ADR-0010](adr/0010-target-platforms.md)).
- An optional account and progress sync across devices ([ADR-0011](adr/0011-backend-accounts-and-sync.md)).
- The whole of Polish A1 for English speakers, three units are ready ([ADR-0016](adr/0016-language-to-learn-in.md)).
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
| Test coverage of domain logic | ≥ 80% | coverage report in CI |
| Platforms built in CI | Android, desktop, web (+ iOS on macOS) | CI |
| Working demo in the browser | link in the README | GitHub Pages |
| App on Google Play | closed testing → production | Play Console |
| Crash-free sessions | ≥ 99.5% | crash reports (stage 5) |

**Learning effectiveness**

| Metric | Target | Data source |
|---|---|---|
| Accuracy on due reviews | 80–90% | answer log ([04](04-learning-engine.md)) |
| Average streak (testers) | ≥ 4 days | local state |
| Units completed per user within 30 days | ≥ 3 | local state / sync |

Accuracy below 80% means reviews are too hard, above 90% too easy. It is the main signal for tuning the spaced repetition algorithm.

## Constraints

- One person develops the project, so the architecture must be **simple and understandable**, not "enterprise". Every abstraction layer has to pay off.
- No budget for paid services: we pick free plans (backend, website hosting, CI). Paid AI is postponed.
- iOS builds only on a Mac. Development happens on Windows, so iOS is tested less often.
- Web (Compose Multiplatform on Wasm) is in beta, so we expect minor issues on that platform.
