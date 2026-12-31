# 05. Data and state

## 1. What we store today

All progress and settings form a single `AppState` object ([`data/AppState.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/data/AppState.kt)),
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
| Courses (v3, [ADR-0012](adr/0012-multiple-target-languages.md)) | `course` (selected language), `courses: Map<lang, CourseProgress>` with `level`, `placementDone`; `courseChosen` (false = the app asks for the language to learn in and the course); `AppState.level` / `placementDone` read the selected course | XP, streak, goal and settings are shared |
| Progress | `done` (`"<unit id>#<lesson>"`, 0–5 = lessons, 6–9 = steps of complete units, [04](04-learning-engine.md#complete-units-four-more-steps-unitsteps-290)), `mem` (item memory), `writes` ("Write about yourself" texts, keyed by unit ID), `placementDone` | keys are stable content IDs, see below |
| Statistics | `xp`, `streak`, `lastDay`, `dayXp`, `dayIdx`, `lessons`, `sessions` | days computed as `(nowMillis + tzOffset) / 86,400,000` |
| Settings | `goal`, `audio`, `sound`, `speak`, `useMic`, `unlockAll`, `reminder`, `reminderHour`, `newPerDay` (new item limit, 30 by default), `hearts` (false = no-hearts mode) | |
| Habit | `freezes` (streak freezes, max 2), `freezeUsed` (for a one-time notice) | engine v2 |
| Postponed tasks (#113) | `postponed: Set<"listen\|<item id>" or "speak\|<item id>">` ([04 §3](04-learning-engine.md)) | shared set, item ids carry the language |
| Extra sentences met in reviews (#117) | `met: Set<extra sentence id>` | ids carry the language |
| Finished real-life situations (#121) | `situations: Set<situation id>` | ids carry the language |
| Closed "missing voice" messages (#109) | `voiceBannerClosed: Set<course code>` | one per course |
| Mastery checks (#119) | `checks: Map<unit id, {due, passed, tries}>` | not shared between courses: unit ids carry the language |
| Exam results (#110) | `exams: Map<"A1", "A1#<section>" or unit ID (topic test, #290), {best, passed, tries}>` per course; the number of a section is its `secId` or its place | stage 8 |
| Speed round record (#90) | `speedBest: Int` per course | most right answers in one round |
| Achievements (#85) | `achievements: Map<id, unlock time>`, `perfectLessons`, `levelsDone` (see `logic/Achievements.kt`) | stage 1.7 |
| Answer log (engine v2) | `log: List<Ans>` (last 1,000 answers), `days: Map<day, DayStat>` (90 days) | about 70 KB with a full log |
| Merging with other devices (#210) | `device` (id of this installation), `others: Map<device id, Share>` (what other devices added to the counters), `changed: Map<value, time>`, `frozen` (days saved by a streak freeze), `resets` | [§6](#6-merging-progress-from-two-devices) |
| Secrets | none | the API key is outside the state, in `PlatformServices.secrets` (#185) |

Since v2, `Mem` (item memory) has an `f` field: the time of the first encounter. Items saved earlier have `f = 0`.
Since schema 5, `s` keeps a box per skill (`r` recognise, `w` write, `h` hear, `s` say): `SkillMem(b, last, ok)`, [ADR-0013](adr/0013-memory-per-skill.md).
`Ans` (log entry): `k` key, `x` code of the exercise kind (`ExerciseKind.code`), `g` grade 0/1/2/3 (AGAIN/HARD/GOOD/EASY), `r` due review, `b` box before, `t` time, `m` recognised mistake type (#115, null in older entries), `a` the learner's answer when it was wrong (#96, at most 80 characters, null in older entries).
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

- `Store.update { it.copy(…) }` is the only way to change the progress: `AppState` is immutable, so the compiler allows no other (#258). The block returns the next state and it is saved at once, so nothing waits unsaved (#256). What belongs together goes into one block: the end of a lesson saves its counters, points and achievements in one step (`AppController.reward`).
- Saving serializes the **whole** `AppState` and writes it synchronously (Android: `apply()`, i.e. the disk write happens in the background).
  Measured on a desktop computer (#260): 0.9 ms for 2,000 practised items, 1.9 ms for 5,000, 4.5 ms for 10,000 (2.6 MB of JSON). A1 and A2 of English have about 2,650 items together.
  Not measured on a phone; even ten times slower, a save of both levels takes about 10 ms. Saving in the background would only add a moment when an answer can be lost, so it waits for the database.
- It happens after every answer, after finishing a lesson and after changing settings.
- `KeyValueStore.putString` says whether the value was saved. When it was not (full disk, file held by another program), `Store.saveFailed` is set, the learner gets one message, and every next save tries again (#167).
  Android writes later and reports a problem only in `flush()`, which runs when the app goes to the background. iOS reports nothing.
- Desktop writes a temporary file, forces it to the disk and replaces the old one in one step, so there is always one complete file.
- `Store.state` is a Compose snapshot state, so every screen that reads it is drawn again after a change (#260).
- A read error never loses progress silently, see [§4](#4-migrations).

## 2. Problems and risks

| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| ~~Reordering content breaks progress~~ | – | – | ✅ stable IDs (#17, #18) |
| ~~Changing the shape of `AppState` resets progress~~ | – | – | ✅ `schemaVersion`, migrations and tests on saved JSON (#16, [§4](#4-migrations)) |
| API key on a rooted phone (debug builds only, AI is hidden in releases) | certain with the current design (plain text, but outside backups since #185) | key leak, costs | proxy server |
| Login on an iPhone in `NSUserDefaults`, which are in the backup | certain | whoever has the backup has the account | the Keychain, before the account is shown in iOS releases |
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

Repositories expose `Flow`, so the UI refreshes automatically.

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

### Ready for sync

The progress of two devices can be joined ([§6](#6-merging-progress-from-two-devices)) and exchanged through an account ([§7](#7-sync-with-the-account)). Time is always in ms UTC; the local day is computed when reading.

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

### List of migrations

| From → to | Change |
|---|---|
| 1 → 2 ✅ (#18) | keys `w\|A1\|u\|i`, `s\|…`, `g\|…` (memory and log) → stable IDs following the order in `a1.json` on 2026-11-22 (frozen map `MigrationV2Map`); `done` → `<unit id>#<lesson>`; `writes` → unit IDs; unknown keys kept. `apiKey` removal postponed to a later migration |
| 2 → 3 ✅ (#38) | `level` and `placementDone` move into `courses["en"]`, `course = "en"` |
| 3 → 4 ✅ (#81) | `onboarded = true` for existing saved states (new installs see the onboarding) |
| 4 → 5 ✅ (#118) | `mem[…].s` (box per skill) filled from the item box and the answer log; item boxes and dates unchanged |
| 5 → 6 ✅ (#228) | `language` = `pl`: whoever learned with the Polish interface keeps it; new learners get the language of their system |
| next, planned | move from KV to SQLDelight (`item_memory`, `lesson_completion`, `writing`, log `log` → `review_log`, `days` → `daily_stats`); settings stay in KV |

## 5. Local data privacy

- The app itself sends nothing. Data leaves the device in five ways, and a privacy policy has to name them:
  - **Android backup**: with backup switched on in the phone, the progress (with the learner's own texts) goes to the learner's Google account.
  - **Microphone**: the speech service of the phone or the browser recognises the speech and may send the recording to its maker, for example Google.
  - **Reading aloud in a browser**: some voices of Chrome and Edge work online, so the text that is read, which comes from the course, goes to Google or Microsoft.
  - **Account** (optional, #212; which builds show it: [02](02-architecture.md#simplified-flow)): the e-mail address and the password go to Firebase Authentication when the learner creates an
    account, signs in or deletes the account, and the address alone for a new password. Google also gets the IP address and the kind of browser or client.
    Firebase Authentication [runs only in the USA](https://firebase.google.com/support/privacy), whatever region the database has. The sign-up screen says so. Before that, nothing is sent to Firebase.
    With an account the progress goes to Cloud Firestore (#213). What the learner wrote stays on the device: the texts of "Napisz o sobie" and the wrong answers in the log.
  - **AI** (debug builds only): texts of role-plays and "Write about yourself", after the learner deliberately uses the feature.
- Secrets are kept apart from the progress (`PlatformServices.secrets`, #185): on Android in `lisio-secrets.xml`, which `res/xml/data_extraction_rules.xml`
  leaves out of backups and device transfer; on desktop in the `secrets` folder. On iOS they are still in `NSUserDefaults`: move them to the Keychain before AI is shown in releases.
- The login (`secrets`, key `login`) is the id of the account, the e-mail address and the refresh token. The password is never saved. The token for requests is valid for an hour
  and stays in memory. Signing out removes the login; so does an answer of the server that the login is no longer valid, but not a missing connection.
  Whoever has the refresh token has the account, so on iOS it needs the Keychain before the account is shown in releases.
- Deleting the account (password asked again) first removes the progress from the server, then the account at Firebase. The progress stays on the device.
- "Reset progress" (`AppController.startAgain`, `Store.reset`) removes the progress with every backup and unreadable copy and cancels the reminder (#164). It keeps the settings: `unlockAll`, `goal`, the API key, `newPerDay`, `hearts`, sounds, reading aloud, speaking, microphone, theme and the language to learn in. The onboarding then asks for the goal and the reminder again.
  Signed in, it also counts on the server and on every other device of the account, and the question says so. Signed out, the account keeps its progress.
- There are no usage statistics today. Before they are added (#295): a clear yes of the learner, also when there is no account and the age is unknown ([01](01-vision-and-goals.md#who-it-is-for)), a published privacy policy (#221) and
  a new answer in the Google Play "Data safety" form ([google-play](google-play.md)).

## 6. Merging progress from two devices

`StateMerge.merge(mine, theirs, now, today)` joins two states of one learner (#210). It is a pure function without network, so the sync
([ADR-0011](adr/0011-backend-accounts-and-sync.md)) only has to carry states back and forth. Three laws hold for everything that is shared,
and `StateMergeTest` checks them on random histories of three devices:

- the order does not matter: `a + b = b + a` and `(a + b) + c = a + (b + c)`,
- merging the same state again changes nothing, so a repeated or interrupted exchange does no harm.

| Kind of value | Rule |
|---|---|
| Counters: XP, lessons, sessions, lessons without a mistake, statistics of a day | the parts of all devices added up (`Shares`) |
| Finished lessons, passed tests, achievements, situations, sentences met | done on either side = done; the better result, the earlier unlock time |
| Item memory | the later answer wins, for the item and for each skill on its own; the first encounter is the earlier one |
| Answer log | answers of both sides in the order of time, the last 1,000 |
| Learning settings (goal, new items a day, hearts, test mode), course level, own texts, postponed tasks | the later change wins (`Changes`) |
| Streak | counted again from the days learned on either device; a frozen day is a bridge |
| Sound, reading aloud, microphone, reminder, theme, language to learn in, selected course | not merged, they belong to the device; only a new device takes over the course |

**Counters.** The state keeps the totals, because the app shows them and counts them up. `others` says which part came from other devices; the rest
is the part of `device`. The part of one device only grows, so of two values the larger one is the newer one, and nothing is counted twice.

**Identity.** The id of the installation is random and kept with the secrets, outside the progress and the Android backup. So a backup restored on a new
phone brings the progress, but counts as another device from then on. On iOS the secrets are still in `NSUserDefaults`, which are in the backup:
two iPhones with the same backup would share the id until the secrets move to the Keychain.

**Dates.** `Changes.stamp` compares the state with the last saved one in `Store.update` and dates what differs. Screens change the state as before and cannot
forget a date. Values from before this version have no date and lose against any later change.

**Wrong clock.** A phone set to 2030 would win every comparison until 2030. `now` therefore has to be the time of the server, and later times are cut to it.
The clock of the device must not be used here: it may be the wrong one.

**Reset.** "Reset progress" raises `resets`. The state with the higher number wins, and older progress of other devices is dropped instead of coming back; the settings stay.

Known limits: `levelsDone` and the number of attempts at a test take the larger value, not the sum. A streak longer than the 90 days of statistics can
come out shorter when three devices exchange old states in an unlucky order.

## 7. Sync with the account

`Sync` keeps the progress of the device and the copy on the account the same (#213). The device is always right for the learner: learning never waits for
the network, and without a connection the progress waits on the device.

**One round:** read the revision of the copy → if another device has written, load it and join it with the progress ([§6](#6-merging-progress-from-two-devices)) →
write back the parts that the copy did not know, on the condition that its revision is still the same → otherwise begin again.

| When | |
|---|---|
| the app starts or comes to the front | `App`, `AppController.onResume` |
| a lesson, session, test, conversation or speed round is finished | `AppController.reward` |
| after signing in, after "Reset progress", "Spróbuj ponownie" in the profile | |
| not during a lesson | the progress under it must not be exchanged; the round waits until the lesson is over or left |

**On the server** (`FirestoreSync`, `SyncFormat`):

| Document | Content |
|---|---|
| `learners/{account}` | `schema` (version of the state format), `parts` (names of the parts), `saved` (time of the server) |
| `learners/{account}/parts/{name}` | `json`: a piece of the state. `main.0` = counters, lessons, settings; `log.0` = answer log; `mem-en.0`, `mem-es.0` = memory by target language (two letters, also for `pl-en`) |

- A document of Firestore holds at most 1 MiB, so a part is cut after 300,000 characters (`.0`, `.1`, …). After a lesson only the changed parts are sent.
- All writes of a round are one commit, and every commit changes the first document. Its time of change is the revision of the whole copy.
- The same progress gives the same text on every device, so a device that has nothing to add writes nothing.
- The time for the merge is the time of the server's answer, never the clock of the device.
- A copy with a newer `schema` is neither read nor overwritten: the profile asks for an update, and `firestore.rules` refuse an older `schema` too. An older one is migrated like a saved state.
- Everything that arrives goes through `StateCheck`.

**Whose progress is it?** The secrets keep the id of the account the progress belongs to (`progress-owner`), also after signing out. When somebody signs in to
another account, nothing is joined by itself: the learner chooses in the profile whether the progress is added to this account or removed from the device.
Progress made without an account is joined at once.

**Access rules** are in [`firestore.rules`](../firestore.rules): everyone reads and writes only their own documents, and only in this form. They are published by
hand (Firebase console → Firestore Database → Rules) after every change of the file.

Known limits: there are no tests of the rules themselves, because they need the Firebase emulator. After "Reset progress" without a connection the other devices
keep the old progress until this device is online again. The learner's own texts are on one device only, until there is a separate consent for them.
