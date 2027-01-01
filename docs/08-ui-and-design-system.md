# 08. UI and design system

## 1. Visual style

- **Warm and illustrated** (#144, #145): the app looks like the pictures in it: a cream ground, burnt orange, teal and muted blue, soft
  shapes. Pictures are the main decoration; icons stay small and functional (no emoji, #101).
- **The path is a landscape**: a road leads through hills, trees and houses, and every section has its own scene.
- **One picture per topic**: a cover marks the topic on the path, in the topic card, on the result screen and in practice, so it is
  recognized everywhere.
- **Sheets over pictures**: full-screen moments show a picture at the top and a rounded sheet with the content over its lower edge.
- **"3D" buttons** with a shadow underneath that "press down" when tapped.
- **Mascot**: the fox (loading screen, welcome screen, the `FoxBubble` speech bubble with prompts).
- **Typography**: Nunito with strong weights (`Black`, `ExtraBold`) in headings and buttons; labels in sentence case, never in capitals.
- **Light and dark theme** (#86): follows the system by default; Profile → "Motyw" can force light or dark (`AppState.theme`).
- **English and Polish interface** (#228): follows the system by default, see [§8](#8-ui-strings-and-translations).

## 2. Colors (`object C`, [`ui/Theme.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Theme.kt))

Palette taken from the illustrations (#144). The tokens live in `LisColors`
(`LightColors`, `DarkColors`), provided by `LisTheme` through `LocalLisColors`; `C.Xxx` reads the current theme, so it can only be
used inside composables. The values below are the light theme.

Rules (dark theme, #86):
- Cards and panels use `Surface` (white in light), never `Color.White`. White stays only for text and icons on fills.
- Fills (`Primary`, `Ok`, `Bad`, `Blue`) carry white text in both themes. Text in an accent color uses `PrimaryText` / `OkText` /
  `BadText` / `BlueText` on the ground or a surface, and `PrimaryDeep` / `OkDeep` / `BadDeep` / `BlueDeep` / `GoldDeep` on the
  matching light tint. `Ink` is an always-dark background for white text.
- `Tag` takes a `*Text` token, because it is a label on the ground.
- `ThemeContrastTest` checks 4.5:1 for the text/background pairs in both themes.

| Role | Token | Value | Used for |
|---|---|---|---|
| Ground | `Ground` / `Surface` / `Soft` | #F7F0E4 / #FFFDF8 / #F3EADB | screen background, cards, quiet areas |
| Primary (fox orange) | `Primary` / `PrimaryDark` / `PrimaryLight` | #C4501A / #8F3A12 / #FBE7D8 | buttons, accents, bold text in content |
| Success | `Ok` / `OkDark` / `OkLight` | #0F7A6C / #0A564C / #DCEEE7 | correct answer, progress, listening |
| Error | `Bad` / `BadDark` / `BadLight` | #B83A48 / #842431 / #F9E1DF | wrong answer, hearts |
| Text | `Text` / `Muted` | #26233A / #625C70 | body text / secondary descriptions |
| Lines | `Line` | #E8DDCB | borders, disabled, empty progress |
| Reward | `Gold` / `GoldDark` / `GoldLight` | #F2B43A / #B9851F / #FCEFCB | XP, streak, badges |
| Fun fact | `FunBg` / `FunBorder` | #FCEFCB / #EFD58E | the "Fun fact" box, hints |
| Extra | `Blue`, `Teal`, `Pink` | #3D6A9E, #7FB7A4, #C9607A | information, memory strength, exercise labels |

Memory strength has its own steps, from weak to strong: `Primary`, `Gold`, `Teal`, `Ok` (`strengthColor`). The colors of the landscape are in
`ui/Landscape.kt` and are used only there.

Typography: **Nunito** (variable font, `composeResources/font/nunito.ttf`, SIL OFL; license bundled in `files/licenses/nunito-ofl.txt`),
set on every Material text style in `LisTheme`, so plain `Text` uses it.

Icons: line icons in `ui/LisIcons.kt` (24 × 24 grid, 2 px round stroke, #68), drawn with `LisIcon`; icon-only buttons use
`IconAction` / `SpeakerButton` with an accessibility label (`cd_*` strings, in both languages). No emoji in the UI; `NoEmojiTest` checks strings and UI code. Anything larger than an icon is a picture ([§4](#4-pictures-of-the-app)).

Mascot: `Fox(size, happy)` in `ui/LisFox.kt` (#69), a vector fox head with a normal and a happy (closed eyes) variant;
used on the loading and welcome screens, in the profile and in speech bubbles.

Android status and navigation bar icons follow the app theme (`PlatformSystemBars`); `values-night/themes.xml` avoids a white flash on start.

## 3. Components ([`ui/Components.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Components.kt))

| Component | Purpose |
|---|---|
| `Btn3D` | main action button (Check, Next, Start) |
| `GhostBtn` | secondary action |
| `OptionCard` | answer option (states: normal / selected / correct / wrong) |
| `ProgressBar` | lesson progress, daily goal |
| `StrengthBars` | item memory strength (0–4 bars) |
| `Tag` | exercise type label above the task ("Mówienie") |
| `Title` | task prompt |
| `RichText` | content with allowed HTML ([03](03-course-content.md#allowed-html-in-content-fields)) |
| `SpeakerButton`, `SlowButton` | plays text-to-speech, also at half speed ("0,5×") |
| `SayButton` | the speaker of a lesson task; without a voice it is crossed out and opens `VoiceSheet` (#109) |
| `VoiceBanner`, `VoiceRow`, `VoiceSheet` | in `Voice.kt`: missing voice on Home, in the profile and the steps to add it |
| `FoxBubble` | fox speech bubble with the text to translate |
| `Pill` | small badge (counters) |
| `SectionCard` | section card on tab screens |
| `FunBox`, `ExampleList`, `OptionList`, `ListenButtons` | in `ExerciseParts.kt`: parts of exercises, also used by the exam, the speed round and `AiScreens.kt` |

Components with pictures ([`ui/Illustrated.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Illustrated.kt),
[`ui/Art.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Art.kt)):

| Component | Purpose |
|---|---|
| `PicturePage` | full-screen moment: picture, sheet with the content, buttons that stay in place; picture on the left in wide windows, with the buttons right below the text. Results, daily goal, badges, exam intro and result, welcome, course picker |
| `PictureCard` | card with a picture on top: daily review, empty states |
| `TopicCover`, `SectionScene`, `PathDecor` | cover of a topic, scene of a section, cut-outs by the road |
| `Avatar` | round portrait of a speaker in stories, conversations and exam tasks |
| `WordStrip` | row of word pictures: new words of a lesson, other words of a topic |
| `StatGrid` | two or three numbers with labels; fewer columns when the text is large |
| `ChoiceChip` | one of several settings |
| `Modifier.pageWidth()` | keeps cards and text at most 760 dp wide and in the middle |
| `Modifier.belowSystemBar()` + `Modifier.aboveSystemBar()` | screens with a sheet of buttons at the bottom: the screen leaves room for the status bar, the sheet itself for the navigation bar and the keyboard, so its colour reaches the edge |

## 4. Pictures of the app

| Kind | File in `composeResources/files/art` | Keys |
|---|---|---|
| Topic cover | `<key>.webp`, 800 × 444 | `ArtKeys.COVERS`, set in the content (`cover`) |
| Section scene | `scene-<key>.webp`, 1152 × 640 | `ArtKeys.SCENES`, set in the content (`scene`) |
| By the road | `decor-<key>.webp`, cut-out, 360 px | `DECOR_KEYS` in `ui/Landscape.kt` |
| Practice, exam, results | `screen-<key>.webp`, 800 × 444 | `ScreenArt` in `ui/Illustrated.kt` |
| Speaker | `avatar-<key>.webp`, 256 px | `ArtKeys.AVATARS`, set in the content (`avatar`) |

- All of them are bundled with the app. `art/covers.tsv` is their catalog: key, kind, accepted variant (0 = not checked yet), description.
- New picture: add a row with 0, run `python art/gen/covers.py generate --only <key>`, check the variants against
  [`art/STYLE.md`](../art/STYLE.md), write the number of the best one in the row and run `python art/gen/covers.py export`.
- `ArtTest` fails when a key has no picture, a file or an avatar is not used, or a picture has not been checked.
- Pictures carry no information that is missing in the text, so screen readers skip them.

## 5. Screen map

UI names are given in English; in the app they are Polish.

```
App
├─ OnboardingScreen, CoursePickerScreen, StreakSavedScreen   before Home, when there is a reason
├─ HomeScreen (tabs in the bottom bar, NavRail in a wide window)
│  ├─ Learn      landscape path (PathScreen), topic card and level sheet (Sheets), bar with the next step
│  ├─ Practice   daily review, tasks to catch up on, memory strength, practice sessions, AI role-plays (TrainScreen)
│  ├─ Grammar    topic list → ReaderScreen
│  ├─ Words      dictionary with memory strength → WordDetailScreen
│  └─ Profile    account, "Learning effectiveness", settings (goal, new item limit, hearts, theme, language), reminders, reset
├─ CourseMapScreen  all sections and units at a glance
├─ StatsScreen, AchievementsScreen
├─ SignInScreen     create an account, sign in, new password
├─ LessonScreen     lesson step + footer (Check / feedback / Next)
├─ DoneScreen       result: points, accuracy, time, new words, "Now you can…"
├─ ExamScreen       topic tests, section tests and the final exam
├─ SituationScreen  real-life conversation
├─ SpeedRoundScreen rules, a minute of questions, result with the record
├─ ReaderScreen     the unit's grammar to read
├─ ChatScreen       AI role-play (debug builds)
└─ WriteScreen      "Write about yourself" with AI feedback (debug builds)
```

Reading, the learner's own text and the culture corner of a complete unit are steps of LessonScreen (`ReadingExercises.kt`, `OwnTextExercise.kt`).
The web version adds a page of its own around the app: the loading page and the sign-in form ([07 §5](07-platforms.md#5-web)).

## 6. UI rules

1. **A screen composable takes state and events**, not a controller: `XxxScreen(state, onEvent)`. This makes `@Preview` work (target, see [02](02-architecture.md#presentation-pattern-unidirectional-data-flow-udf)).
2. **A new visual element used in ≥ 2 places** goes to the components instead of being copied.
3. **Spacing** on a 2/4/8/12/16/18/26 dp grid, as in the current code. No new values without a reason.
4. **No emoji as icons**: use `LisIcons`, with text next to them or an accessibility description.
5. **Animations** are short (150–300 ms) and never block answering.
6. **Sound** can always be turned off (settings `sound`, `audio`).
7. **Every new screen works in a wide window and with a keyboard** (desktop and web, [§9](#9-screen-sizes-keyboard-and-web)).

## 7. Accessibility

| Requirement | Status | Checked by |
|---|---|---|
| Screen reader (#187, #238) | names, kinds, headings, screen names, results, gaps and tiles are read out ✅ | `ScreenReaderTest`, `AccessibilityTest` (they read the same tree as TalkBack) |
| Pronunciation of the target language in a screen reader (#238) | texts of the course carry their language; the rest is up to the reader, see below ⚠️ | `ScreenReaderTest` |
| Text scaling | at 200% no word is broken in two and no title is cut ✅ | `AccessibilityTest`, 360 dp wide |
| Contrast | text ≥ 4.5 : 1, marks that mean something (strength bars, borders of fields, progress) ≥ 3 : 1, light and dark ✅ | `ThemeContrastTest` |
| Touch target ≥ 48 dp | ✅ small elements get a larger touch area from Compose | `AccessibilityTest` |
| Keyboard | a visible focus ring, tabs before the path, lessons work without a mouse ✅ | `AccessibilityTest` |
| Less motion | endless animations stop on iOS and the web when the system asks for it; Android stops them itself ✅ | – |
| Tasks that need hearing or speaking | can be put off (#113) ✅ | – |
| Information not only by color | correct/wrong answers have ✓/✗ and text, charts have a description ✅ | `ScreenReaderTest` |

Known limits: the speed round has a time limit (it is optional and changes nothing in the course), the labels of the tab bar grow only a little,
explanations that mix Polish and English in one sentence are read by one voice, and the web and desktop versions cannot tell whether a screen reader is on.
VoiceOver on iOS has not been tried yet (there is no iOS build to run, #142).

Tried with TalkBack 16.0 on Android 16 (2026-12-26): the path, a lesson with a picture task, its result and the next task, a sentence made of tiles.
**The language of a text is ignored there:** this TalkBack reads a whole window with one voice, the one of the app, so English words sound Polish.
Its newer source code takes the language of the text when the app and the phone have the same language. Until then the listen button gives the right pronunciation.

The helpers are in [`ui/Accessibility.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Accessibility.kt). Rules for new screens:

- Everything to tap has a name and a kind: `clickable(role = Role.Button)`, one of several options `selectable(selected, role = Role.RadioButton)`. Every screen and sheet has at least one heading: `Title` or `asHeading()`. A new screen goes to the list in `AccessibilityTest`, which fails without them.
- A text in the target language is written with `foreign(text)`, otherwise a Polish voice reads English words by Polish rules, which teaches a wrong pronunciation.
- A gap ("___") is read out as "luka" / "gap" with `spokenGap`; a picture made only of colours (a chart, a week of circles) says its content with `says`.
- The app does not talk over a screen reader: what speaks by itself asks `app.speaksAlone`, a tapped word goes through `app.sayTapped`. A listen button always speaks.
- A new task starts at its `Title`, which gets the focus (`taskStart`), so it is read out and the keys of the lesson work. Nothing else in a lesson takes the focus by itself.
- Large words use `autoSize = WholeWords(size)`: they get smaller rather than break in the middle. From `LARGE_FONT` on, pictures next to texts give way.
- `LocalIndication` draws a two-colour ring for the keyboard focus. Do not pass `indication = null` without `TapIndication(null)`, or the focus cannot be seen.
- `OptionCard` says that it is selected; after the check the ✓ / ✗ adds "Dobra odpowiedź" / "Zła odpowiedź" to its name. Not as a state: TalkBack reads out every new state, so both would be heard before the result. Used tiles and matched pairs are not read again.
- A picture to choose from is named with the **Polish** word: the learner hears what a sighted learner sees, and the English answer is not given away.
- What appears by itself (the result of a task, a short message at the bottom) is inside a `liveRegion` that is always on the screen; a region that appears together with its text is not read by every reader.

## 8. UI strings and translations

UI strings live in `composeResources/values/strings.xml` (English, the default) and `values-pl/strings.xml` (Polish) and are used through
`stringResource(Res.string.xxx)`. A new text goes to both files, at the same place; `StringsTest` compares keys, arguments and forms.

The app is in the language of the learner ([ADR-0016](adr/0016-language-to-learn-in.md), #284): the one the chosen course is explained in
(`AppState.appLanguage`). The learner picks "Mówię po polsku" or "I speak English" (`SpokenLanguageChoice`, `AppController.learnIn`) right above the courses: at the first start,
in the picker and in Profile; only courses explained in it are offered. Never ask for a "language to learn in": it is read as the language to learn (#286).
Every course is marked with `CourseFlag`: the language it teaches in front, the one it is taught in behind it, and `CourseCard` says it in words too.
Below the courses stands the list of planned ones (`PlannedCourses`); each opens `CoursePlanScreen`, a path without lessons that says first of all that it is only a plan ([ADR-0018](adr/0018-planned-courses.md)).
Flags are drawn in `Flags` (Windows has no flag emoji) and only decorate, so screen readers skip them. A new language needs its flag there. Before a course is chosen, the app uses the pick of the first start or the language
of the system: Polish on a Polish device, English everywhere else. `WithLanguage` wraps the app and changes the texts at once, without a restart;
Compose has no common API for it (CMP-4197), so `PlatformLanguage` changes the language that Compose asks the platform for.
The web page shows its first message before the app starts, so `index.html` has both languages and reads the choice from `localStorage`.

All screens are migrated (#6, #15); `ui/*.kt` has no Polish literals.
Strings never hard-code the target language: they take a phrase from `LanguageNames` (`lang_<code>_name`, `_adverb` "po angielsku",
`_genitive` "angielskiego"), e.g. "Napisz %1$s" ([ADR-0012](adr/0012-multiple-target-languages.md), #42).
Course content stays in JSON, not in `strings.xml`.

- Key naming: `<screen>_<element>[_<variant>]`, e.g. `lesson_quit_title`, `feedback_typo`, `profile_reminder`.
- One full sentence per key with `%1$d` / `%1$s` arguments, no concatenation.
- Texts with a number are a `<string-array>` used through `counted(Res.array.xxx, n, n)`: three items in Polish, the forms *one*, *few*, *many*
  (1 element, 2 elementy, 5 elementów), two in English, *one* and *other*. Do not use `<plurals>`: Compose picks the form by the language
  of the device, so a phone set to English showed "9 zadania" (#122). `StringsTest` checks this.
- Code outside composables (controllers, click handlers) returns `UiText` (`ui/UiText.kt`), which the UI resolves.
  The learning engine returns typed values (e.g. `ExTag`, `SessionKind`) that the UI maps to strings.

## 9. Screen sizes, keyboard and web

Every screen is checked at real sizes, in both themes and with a larger font. `DeviceScreensTest` draws them to `composeApp/build/screens`:

| Device | Window in dp | What to look for |
|---|---|---|
| Small phone | 320 × 568, also with font 1.5 | no word broken in the middle, buttons reachable |
| Galaxy S24 | 360 × 780 | the path takes at least 60% of the height |
| Large phone, small and big tablet | 412 × 915, 600 × 960, 800 × 1280 | cards not stretched, pictures not tiny |
| Laptop, tablet on its side | 1280 × 800 | content in the middle, two columns |
| Browser on a full HD monitor | 1920 × 950 | menu and panel at the edges, no empty bars |
| Browser on a 27" 2.5K monitor | 2560 × 1305 | the same, enlarged 1.3 times |

Rules for wide windows, desktop and web ([ADR-0010](adr/0010-target-platforms.md)):

| Rule | How |
|---|---|
| Content readable in a wide window | from 1000 dp (`WIDE_BREAKPOINT`, #87) Home and the lesson use two columns: `NavRail` on the left, content up to 760 dp, `LearnSidePanel` / `LessonSidePanel` on the right; other screens stay a centered column of max 760 dp (`Modifier.pageWidth`), full-screen moments put the picture on the left (`PicturePage`) |
| Big monitors (#207) | `WindowFrame` fills the whole window. The layouts are drawn for at most 1800 × 1000 dp; a bigger window shows them enlarged, up to 2 times (`windowScale`), so texts do not get tiny. The menu stays at the left edge, the panel of Home at the right edge and the landscape fills the space between them; a lesson with its panel takes at most 1280 dp in the middle |
| Keyboard in lessons | Enter = "Check" / "Next", keys 1–4 = pick an option, Esc = ask whether to leave the lesson |
| Mouse | hover state on option cards and buttons |
| Back | Esc on desktop, the browser back button on web (`PlatformBackHandler`); everything goes through `AppController.back()`, which asks with `LeaveSheet` before the answers of a lesson, a test or a conversation are lost |
| Fonts on web | Compose draws on a canvas and does not use the fonts of the system; the characters missing in Nunito come from our own `lisio_symbols.ttf`, see [07 §5](07-platforms.md#5-web) |
| Download size on web | the first visit is several MB; the start page shows the fox and a progress bar ([07 §5](07-platforms.md#5-web)) |

Word pictures ([03 §4.6](03-course-content.md#46-word-pictures)) replaced emoji, so the look is the same on every platform.
