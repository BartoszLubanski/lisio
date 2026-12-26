# 0012. Multiple target languages (Spanish first)

- **Status:** Accepted; the interface language (point 6) is decided in [ADR-0015](0015-interface-languages.md)
- **Date:** 2026-11-22

## Context

Lisio teaches English to Polish speakers. The maintainer wants a second target language, Spanish, as soon as possible.
The interface and explanations stay Polish (the learner is always a Polish speaker); only the **target language** changes.

What already supports this: stable content IDs carry the language prefix (`en.w.mother`, [ADR-0004](0004-stable-content-ids.md)),
so progress of different languages never collides, and saved state has versioned migrations (#16).

What assumes English today:
- one hard-coded content file `a1.json` and a single `Course` in `AppController`,
- `AppState.level` and `placementDone` are global,
- answer checking (`normAnswer` drops a/an/the/to, `tokens()` strips only `. , ! ?`), the "speakable" check in grammar questions,
- text-to-speech and speech recognition fixed to English,
- UI strings such as "Napisz po angielsku" and the 🇬🇧 flag in the top bar,
- pronunciation pairs (ship/sheep) and the content tooling (ID prefix `en`, validator punctuation rules).

## Decision

1. **Course = target language + its levels.** A `CourseCatalog` lists courses (`id` = language code, e.g. `en`, `es`; display name;
   flag emoji; ordered level files). `Course.language` holds the code. A course can be hidden until its first level is complete.
2. **Content files** are named `files/<lang>-<level>.json` (`en-a1.json`, `es-a1.json`). IDs use the language prefix (`es.w.madre`).
3. **Per-course state:** `AppState.course` (selected course) and a map `courses: Map<String, CourseProgress>` with `level`
   and `placementDone` (lesson and session counters stay shared, like XP). Item memory, `done`, the log and `writes` stay in their existing maps, because
   their keys are already language-prefixed. **Shared across courses:** XP, streak and freezes, daily goal, all settings.
   Migration 2→3 moves today's `level` and `placementDone` into `courses["en"]`.
4. **`LanguageProfile`** (interface in `logic/`) holds everything language-specific: articles/particles ignored in answers,
   normalization, tokenization and allowed punctuation (Spanish: `¿ ¡`), the speech locale (e.g. `es-ES`). `EnglishProfile` keeps
   today's behavior exactly. The exercise factory, answer checking, platform speech and the content validator take the profile
   of the current course.
5. **Speech:** `Tts` and `SpeechInput` receive the locale from the profile; a missing voice means `available = false` and the
   existing fallbacks.
6. **UI:** Polish UI stays. Strings that name the target language use per-language phrases from resources
   (`po angielsku` / `po hiszpańsku`), with full sentences per key where Polish grammar needs it. The top bar shows the course flag.
   A course picker appears on first run (only when more than one course is visible) and in Profile.
7. **Optional parts:** pronunciation pairs are optional per course; the training is hidden when a course has none.
   AI prompts get the target language as a parameter when AI returns (ADR-0006).
8. **Order:** catalog → per-course state → `LanguageProfile` and tooling → speech and UI strings → picker → Spanish pilot (units 1–3)
   → remaining Spanish units. Issues #37–#46.

## Consequences

- ✅ Adding a third language is content plus one `LanguageProfile`, with no changes to screens or the learning engine.
- ✅ Progress per language is separate by construction; streak and XP reward learning any language.
- ⚠️ One more saved state migration (2→3) and a little more indirection in answer checking.
- ⚠️ Content quality: Spanish content must be reviewed by someone who knows Spanish before release.
- ⚠️ Speech quality depends on installed voices; on some devices Spanish TTS may be missing.

## Alternatives considered

| Option | Why not |
|---|---|
| A separate app per language (flavors) | duplicated releases and store listings; no shared streak; the code is already shared |
| Language-specific `if`s in the existing code | spreads `when (language)` across the engine and UI; hard to test and to add a third language |
| Fully separate state per course (own XP, streak) | splits motivation; a learner of two languages would keep two streaks |
| Content in one file with all languages | large file, unrelated diffs, and every app version ships every language |
