# 11. Guides

Step-by-step instructions for the most common changes. They describe the **current code**. After the refactoring from [02](02-architecture.md#4-migration-plan-order-matters), update the relevant guide.

---

## New course unit (in an existing level)

1. Open [`en-a1.json`](../composeApp/src/commonMain/composeResources/files/en-a1.json) and add an object to `units` in the right place.
   Progress is keyed by stable IDs ([ADR-0004](adr/0004-stable-content-ids.md)), so inserting a unit in the middle is safe.
   Unit IDs contain the position at creation time (`en.u23.…`); that is only a name, it does not have to match the order.
   The other levels are in the same folder.
2. Give every word a picture key (`img`, [03 §4.6](03-course-content.md#46-word-pictures)) and fill in all fields according to the schema in [03](03-course-content.md#2-schema-current-state): 12 words (10 in the oldest units), 10 sentences, 3–4 cards, a mistake, a fun fact, 6–7 questions (`o[0]` correct), a story, 2 can-do statements, a role-play and a writing task.
   For the [complete form](03-course-content.md#units-in-their-complete-form) add `read`, `test`, `write.check` and, when something really fits, `culture`.
3. If the unit starts a new section, set `sec`.
   Then run `python scripts/assign_content_ids.py` to give the new items stable IDs (existing IDs are never changed).
4. Check the editorial rules ([03 §3](03-course-content.md#3-editorial-rules)).
5. Run the tests (`CourseContentTest` runs the new unit through the generator and checks all content conventions and IDs).
6. Run the app in test mode and go through **all lessons** of the new unit. Pay attention to the tiles in "build the sentence" and the gaps in "fill the gap", because they are generated automatically.

## Fixing existing content

- **Typo / better translation**: change the text, do not change the order. Progress stays.
- **Replacing a word with another**: remove the old `id` from the item and run `scripts/assign_content_ids.py`, so the new word gets a new ID and starts without progress. Never give an ID to a different word.
- **Removing an item**: safe; its progress is ignored. Never reuse its ID.
- **Reordering**: safe; IDs and progress move with the items.

## New level (e.g. A2)

1. Add `composeResources/files/<course>-<level>.json` in the same format, with `"level": "A2"`. Then run `python scripts/assign_content_ids.py`:
   every level has its own hundred of unit numbers (A2 from `en.u101`), so nothing collides with the levels below.
2. Add a `LevelFile` to the course in `CourseCatalog`. With `visible = false` the level is open only in debug builds, so it can grow unit by unit.
3. Run `python scripts/word_coverage.py --write`. Words of the levels below count as taught. In Polish every form has to be seen in a lesson first, and the forms of a word are listed in `forms`.
4. Remove `visible = false` when the level is complete, with its final exam.

How the app uses several levels: `App` loads the chosen level and all levels below it. `AppController.course` is the chosen level (path, words, grammar, exams).
`AppController.known` adds the units of the levels below behind its units, so reviews, practice and mastery checks of A1 go on while the learner is in A2.
A unit index of `course` is valid in `known` as well.

## Pronunciation pairs for a course

`pairs` in a course file is optional. Without it the "Trening wymowy" card is hidden.
Each group has a `sound` (e.g. "ɪ / iː"), a Polish `tip` (rich text) and minimal pairs `a`/`b` with Polish meanings `aPl`/`bPl`.
Choose contrasts that Polish speakers really confuse in the target language (English: ship/sheep, think/sink).
The card shows the first two pairs as examples, so put the clearest ones first.

## New exercise type

Example: "Pick what is missing in the picture".

1. **Model**: add a class to `sealed class Ex` in [`logic/Exercises.kt`](../core/domain/src/commonMain/kotlin/pl/lisio/app/logic/Exercises.kt). If the exercise checks knowledge of an item, override `key` (memory key) and `tag`.
   Add an entry to `ExerciseKind` (a new code for the answer log, the skill it trains), a branch to `Ex.kind` and, if it is a recall exercise, to `Ex.effort` (default is recognition, i.e. capped at box 2, [04 §5](04-learning-engine.md#5-item-memory-memory)).
2. **Generation**: in `ExerciseFactory` add a branch that creates the exercise (e.g. a new code in `word()`/`sentence()`) and use it in a lesson plan (`plans`) or in `adaptive()`.
   Remember a fallback variant when data or a service is missing (like `pick` → `mc` without pictures).
3. **View**: in [`ui/LessonScreen.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/LessonScreen.kt) add a branch in `ExerciseView` (`when (ex)`). The composable `XxxEx(app, lc, ex, footer, locked)` goes to the file of its kind:
   `ChoiceExercises.kt`, `WritingExercises.kt`, `SpeakingExercises.kt` or `StoryExercises.kt`. Options, text fields and hints are in `ExerciseParts.kt`.
   - Set `footer.onCheck` and call `lc.submit(ok, answer = …, why = …)`.
   - Correct but with effort (typo, second attempt) → `grade = Grade.HARD`.
   - Almost right on the first attempt → consider a second chance (a hint instead of `submit`), as in `TypeEx`/`BuildEx`.
   - A mistake that does not mean lack of knowledge → `soft = true`.
   - If the exercise plays speech on start, add a branch in the autoplay block (`is Ex.Mc -> tts.speak(...)`).
4. **Test**: a case in the generator test (the exercise is created, options contain the correct answer).
5. **Wiki**: add a row in [04 §3](04-learning-engine.md#3-step-types-ex).

## New screen

1. Add a route to `sealed class Screen` in [`ui/AppController.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/AppController.kt) (with parameters, e.g. `data class Quiz(val unit: Int)`).
2. Add a branch in `Root()` in [`App.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/App.kt).
3. Create `XxxScreen` in a new file in `ui/`. Show it with `app.nav.open(Screen.Xxx(...))`, go back with `app.leavePage()`.
4. The Android back button works automatically: `AppController.back()` returns to the screen before. A task (something with a result) is shown with `nav.start` and ends with `app.goHome()`; add it to `Screen.isTask`,
   and to `AppController.unfinished` when leaving it loses answers, so back asks first.
5. Give it a ViewModel, like the statistics have ([`StatsViewModel.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/StatsViewModel.kt)):
   - `XxxUiState`: an immutable `data class` with everything the screen shows, already computed.
   - `XxxViewModel`: gets the progress as a flow and exposes `state: StateFlow<XxxUiState>` and a function for each thing the learner can do. `AppGraph` creates it.
   - `XxxScreen(state, onBack, …)`: gets the state and functions, never `AppController`. The short `XxxScreen(app)` next to it connects the two with `app.nav.model { … }`.
   - Test the ViewModel without the screen (`ViewModelsTest`).

## New platform service

Example: haptic feedback after an answer.

1. An interface in [`platform/Platform.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/platform/Platform.kt):
   ```kotlin
   interface Haptics { val available: Boolean; fun success(); fun error() }
   ```
2. A `val haptics: Haptics` field in `PlatformServices`.
3. Android: implementation in [`AndroidServices.kt`](../composeApp/src/androidMain/kotlin/pl/lisio/app/AndroidServices.kt) (`Vibrator`/`VibratorManager`, the `VIBRATE` permission in the manifest).
4. iOS: implementation in [`IosServices.kt`](../composeApp/src/iosMain/kotlin/pl/lisio/app/IosServices.kt) (`UINotificationFeedbackGenerator`) or `object : Haptics { override val available = false … }`.
5. Desktop and web: the same field in [`DesktopServices.kt`](../composeApp/src/desktopMain/kotlin/pl/lisio/app/DesktopServices.kt) and [`WebServices.kt`](../composeApp/src/wasmJsMain/kotlin/pl/lisio/app/WebServices.kt),
   and in the tests in `FakeServices` ([`ScreenShots.kt`](../composeApp/src/desktopTest/kotlin/pl/lisio/app/ScreenShots.kt)).
6. Use it in common code always with `if (platform.haptics.available && st.<setting>)` and a setting to turn it off in the profile.
7. Add the service to the table in [07 §1](07-platforms.md#1-the-platformservices-contract).

## New AI prompt

Today (without a server):

1. A function in `object Prompts` in [`ai/Claude.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ai/Claude.kt) returning the system prompt. Rules in [06 §5](06-ai.md#5-prompt-writing-rules).
2. Call it from a screen: `scope.launch { try { app.ai.send(Prompts.xxx(...), listOf(ChatMsg("user", text)), maxTokens) } catch (e: AiException) { … } }`.
3. Always check `app.ai.configured` and show a hint when the key is missing.
4. Add 5–10 cases to the evaluation set ([06 §6](06-ai.md#6-evaluation)).

Once the server exists, a prompt is added on the server as a new endpoint, and the app only gets a method in `AiRepository`.

## Changing the saved state shape (`AppState`)

1. **A new field with a default value**: safe, because `ignoreUnknownKeys` and default values handle old saves.
2. **Renaming a field or changing its type or meaning**: requires a migration ([05 §4](05-data-and-state.md#4-migrations)): raise the schema version and add a step that changes the old JSON, like `MigrationV6.kt`.
3. Add a test: a saved JSON of the old version loads correctly.
4. When the field should be the same on every device, decide how two versions of it are merged (`StateMerge`, [05 §6](05-data-and-state.md#6-merging-progress-from-two-devices)).
