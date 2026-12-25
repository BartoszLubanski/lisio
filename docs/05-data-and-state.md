# 05. Data and state

## 1. What we store today

All progress and settings form a single `AppState` object ([`data/AppState.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/data/AppState.kt)),
saved as JSON under the key **`lisio-state-v1`** in the platform's key-value store:

| Platform | Store | File / domain |
|---|---|---|
| Android | `SharedPreferences` | `lisio` (private mode) |
| iOS | `NSUserDefaults.standardUserDefaults` | the app's default domain |
| Desktop | one file per key | [07 §4](07-platforms.md#4-desktop) |
| Web | `localStorage` | keys start with `lisio/`; one tab at a time ([07 §5](07-platforms.md#5-web)) |

### `AppState` fields

| Group | Fields | Notes |
|---|---|---|
| Courses (v3, [ADR-0012](adr/0012-multiple-target-languages.md)) | `course` (selected language), `courses: Map<lang, CourseProgress>` with `level`, `placementDone`; `courseChosen` (first-run picker done); `AppState.level` / `placementDone` read the selected course | XP, streak, goal and settings are shared |
| Progress | `done` (`"<unit id>#<lesson>"`), `mem` (item memory), `writes` ("Write about yourself" texts, keyed by unit ID), `placementDone` | keys are stable content IDs, see below |
| Statistics | `xp`, `streak`, `lastDay`, `dayXp`, `dayIdx`, `lessons`, `sessions` | days computed as `(nowMillis + tzOffset) / 86,400,000` |
| Settings | `goal`, `audio`, `sound`, `speak`, `useMic`, `unlockAll`, `reminder`, `reminderHour`, `newPerDay` (new item limit, 30 by default), `hearts` (false = no-hearts mode) | |
| Habit | `freezes` (streak freezes, max 2), `freezeUsed` (for a one-time notice) | engine v2 |
| Postponed tasks (#113) | `postponed: Set<"listen\|<item id>" or "speak\|<item id>">` ([04 §3](04-learning-engine.md)) | shared set, item ids carry the language |
| Extra sentences met in reviews (#117) | `met: Set<extra sentence id>` | ids carry the language |
| Finished real-life situations (#121) | `situations: Set<situation id>` | ids carry the language |
| Closed "missing voice" messages (#109) | `voiceBannerClosed: Set<course code>` | one per course |
| Mastery checks (#119) | `checks: Map<unit id, {due, passed, tries}>` | not shared between courses: unit ids carry the language |
| Exam results (#110) | `exams: Map<"A1" or "A1#<section>", {best, passed, tries}>` per course | stage 8 |
| Speed round record (#90) | `speedBest: Int` per course | most right answers in one round |
| Achievements (#85) | `achievements: Map<id, unlock time>`, `perfectLessons`, `levelsDone` (see `logic/Achievements.kt`) | stage 1.7 |
| Answer log (engine v2) | `log: List<Ans>` (last 1,000 answers), `days: Map<day, DayStat>` (90 days) | about 70 KB with a full log |
| Secrets | none | the API key is outside the state, in `PlatformServices.secrets` (#185) |

Since v2, `Mem` (item memory) has an `f` field: the time of the first encounter. Items saved earlier have `f = 0`.
Since schema 5, `s` keeps a box per skill (`r` recognise, `w` write, `h` hear, `s` say): `SkillMem(b, last, ok)`, [ADR-0013](adr/0013-memory-per-skill.md).
`Ans` (log entry): `k` key, `x` exercise code, `g` grade 0/1/2/3 (AGAIN/HARD/GOOD/EASY), `r` due review, `b` box before, `t` time, `m` recognised mistake type (#115, null in older entries), `a` the learner's answer when it was wrong (#96, at most 80 characters, null in older entries).
`DayStat`: `answers`, `good`, `reviews`, `reviewsOk`, `newItems`, `xp` and `seconds` (for the statistics screen, #85; time in the background does not count and one step counts for at most 2 minutes, `ActiveTime`, #165). Meaning of the metrics: [04 §6](04-learning-engine.md#6-answer-log-and-metrics-journal).

All v2 fields have default values, so state saved before v2 loads without a migration.

### Progress keys

Since schema version 2 (#18) all progress keys are stable content IDs ([ADR-0004](adr/0004-stable-content-ids.md)):

```
mem, log[].k   en.w.mother   en.s.u04.01   en.g.u04.01     (word, sentence, grammar question)
done           en.u04.kolory#2                             (unit ID + lesson number)
writes         en.u04.kolory
```

`Memory.parse` looks the ID up in the course, so reordering or inserting content keeps progress on the same item.
Removing an item does not crash the app: its key is simply not found. The kind of an item comes from its ID (`Memory.kindOf`).
State saved before version 2 used positions (`w|A1|0|3`, `A1|0|2`) and is migrated on start (§4).

### Save cycle

- `Store.save()` serializes the **whole** `AppState` and saves it synchronously (Android: `apply()`, i.e. the disk write happens in the background).
- Saving happens after every answer with a key, after finishing a lesson and after changing settings.
- `KeyValueStore.putString` says whether the value was saved. When it was not (full disk, file held by another program), `Store.saveFailed` is set, the learner gets one message, and every next save tries again (#167).
  Android writes later and reports a problem only in `flush()`, which runs when the app goes to the background. iOS reports nothing.
- Desktop writes a temporary file, forces it to the disk and replaces the old one in one step, so there is always one complete file.
- After saving, `Store.version` increases. Screens read this value so Compose recomposes them.
- A read error never loses progress silently, see [§4](#4-migrations).

## 2. Problems and risks

| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Reordering content breaks progress | high as content grows | wrong reviews | stable IDs + migration |
| Changing the shape of `AppState` resets progress | medium | data loss | `schemaVersion` + migrations + a test on saved JSON |
| API key on a rooted phone | certain with the current design (plain text, but outside backups since #185) | key leak, costs | proxy server |
| Slow saving with many items | low at A1, grows with levels and the log | UI jank | database, incremental writes |
| Short answer history | the log in the state keeps only 1,000 entries | little data for tuning FSRS | `review_log` table in a database ([ADR-0008](adr/0008-data-persistence.md)) |

## 3. Target model

### Responsibilities

| Repository | Data | Target storage |
|---|---|---|
| `ContentRepository` | content packages (read-only) | app resources, later downloaded package files |
| `ProgressRepository` | item memory, completed lessons, answer log, written texts | **SQLDelight** (SQLite, KMP) |
| `StatsRepository` | XP, streak, daily goal | SQLDelight (`daily_stats` table), XP computed from the log |
| `SettingsRepository` | switches, reminder hour, level | key-value (`multiplatform-settings` or the current `KeyValueStore`) |
| `SecretStore` | tokens (e.g. an installation token for the AI server) | Android Keystore / iOS Keychain |

Repositories expose `Flow`, so the UI refreshes automatically and the `version` counter goes away.

### Database schema (sketch)

```sql
CREATE TABLE item_memory (
  item_id   TEXT NOT NULL PRIMARY KEY,   -- stable content ID, e.g. en.w.mother
  box       INTEGER NOT NULL,
  due_at    INTEGER NOT NULL,            -- ms UTC
  last_at   INTEGER NOT NULL,
  reviews   INTEGER NOT NULL,
  lapses    INTEGER NOT NULL,
  last_ok   INTEGER                      -- 0/1/NULL
);
CREATE INDEX item_memory_due ON item_memory(due_at);

CREATE TABLE review_log (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  item_id    TEXT NOT NULL,
  exercise   TEXT NOT NULL,              -- ExerciseKind
  correct    INTEGER NOT NULL,
  answer_ms  INTEGER,                    -- answer time
  at         INTEGER NOT NULL,
  session_id TEXT NOT NULL
);

CREATE TABLE lesson_completion (
  lesson_id  TEXT NOT NULL,              -- e.g. en.u04.family#2
  completed_at INTEGER NOT NULL,
  xp         INTEGER NOT NULL,
  accuracy   INTEGER NOT NULL,
  PRIMARY KEY (lesson_id, completed_at)
);

CREATE TABLE writing (
  unit_id TEXT NOT NULL PRIMARY KEY, text TEXT NOT NULL, updated_at INTEGER NOT NULL
);
```

`review_log` is the source of truth for analytics and algorithm tuning. `item_memory` is a "view" computed from it (it can be rebuilt from the log).

### Ready for sync (without building it)

- Every installation has a random `install_id` (UUID), saved on first launch.
- Log entries are **append-only**, so they are easy to merge across devices.
- Time is always in ms UTC; the local day is computed when reading.

## 4. Migrations

### Rules

Implemented in `data/StateStorage.kt` (`StateMigrations`, `StateStorage`), issue #16.

1. Saved state has `schemaVersion: Int`. A missing field means version 1 (state saved before versioning).
2. Migrations are pure steps `n → n+1` on the raw JSON (`StateMigrations.steps`), run in order on start, **before** decoding into the model.
   A released step is never changed; a format change adds a step and raises `StateMigrations.CURRENT`.
   A new field with a default is not such a change: older states load without a step (`Ans.a`, `CourseProgress.speedBest`).
3. Before migrating, the raw state is copied to `lisio-state-backup-v<n>` without `apiKey`. Only the newest backup is kept.
4. Loading **never silently resets the state**. If the state is corrupted or a step is missing, the raw JSON is copied to
   `lisio-state-unreadable` (then `-2` and `-3`, so an older copy stays), the app starts with a fresh state and shows a message.
   If a **newer app version** saved it, the record is not touched at all: `Store.needsUpdate` stops every write and the app shows only `UpdateAppScreen` (#170).
5. Loaded values are brought into their valid range (`StateCheck`, #171): a box outside 0–7 would crash every start. When something had to be
   corrected, the raw JSON is copied like corrupted data. Times are not corrected, because the clock of the device may be the wrong one.
6. Every migration has a test: a saved sample JSON of the old version → expected result (`StateStorageTest`).

### Planned migrations

| From → to | Change |
|---|---|
| 1 → 2 ✅ (#18) | keys `w\|A1\|u\|i`, `s\|…`, `g\|…` (memory and log) → stable IDs following the order in `a1.json` on 2026-11-22 (frozen map `MigrationV2Map`); `done` → `<unit id>#<lesson>`; `writes` → unit IDs; unknown keys kept. `apiKey` removal postponed to a later migration |
| 2 → 3 ✅ (#38) | `level` and `placementDone` move into `courses["en"]`, `course = "en"` |
| 3 → 4 ✅ (#81) | `onboarded = true` for existing saved states (new installs see the onboarding) |
| 4 → 5 ✅ (#118) | `mem[…].s` (box per skill) filled from the item box and the answer log; item boxes and dates unchanged |
| 5 → 6 | move from KV to SQLDelight (`item_memory`, `lesson_completion`, `writing`, log `log` → `review_log`, `days` → `daily_stats`); settings stay in KV |

## 5. Local data privacy

- The app itself sends nothing. Data leaves the device in four ways, and a privacy policy has to name them:
  - **Android backup**: with backup switched on in the phone, the progress (with the learner's own texts) goes to the learner's Google account.
  - **Microphone**: the speech service of the phone or the browser recognises the speech and may send the recording to its maker, for example Google.
  - **Reading aloud in a browser**: some voices of Chrome and Edge work online, so the text that is read, which comes from the course, goes to Google or Microsoft.
  - **AI** (debug builds only): texts of role-plays and "Write about yourself", after the learner deliberately uses the feature.
- Secrets are kept apart from the progress (`PlatformServices.secrets`, #185): on Android in `lisio-secrets.xml`, which `res/xml/data_extraction_rules.xml`
  leaves out of backups and device transfer; on desktop in the `secrets` folder. On iOS they are still in `NSUserDefaults`: move them to the Keychain before AI is shown in releases.
- "Reset progress" (`Store.reset`) removes the progress with every backup and unreadable copy and cancels the reminder (#164). It keeps the settings: `unlockAll`, `goal`, the API key, `newPerDay`, `hearts`, sounds, reading aloud, speaking, microphone and theme. The onboarding then asks for the goal and the reminder again.
- Before adding analytics: the age group decision ([01](01-vision-and-goals.md#who-it-is-for)), a privacy policy and the Google Play "Data safety" form.
