# 08. UI and design system

## 1. Visual style

- **Friendly and light**: lots of white, rounded cards (14–16 dp), vivid unit colors, line icons and flat illustrations (no emoji, #101).
- **"3D" buttons** with a shadow underneath that "press down" when tapped.
- **Mascot**: the fox 🦊 (loading screen, the `FoxBubble` speech bubble with prompts).
- **Typography**: system fonts (no custom fonts), strong weights (`Black`, `ExtraBold`) in headings and buttons.
- **Light and dark theme** (#86): follows the system by default; Profile → "Motyw" can force light or dark (`AppState.theme`).

## 2. Colors (`object C`, [`ui/Theme.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Theme.kt))

Palette from the redesign (#67, mockups in the "Lisio – redesign ekranów" canvas). The tokens live in `LisColors`
(`LightColors`, `DarkColors`), provided by `LisTheme` through `LocalLisColors`; `C.Xxx` reads the current theme, so it can only be
used inside composables. The values below are the light theme.

Rules (dark theme, #86):
- Cards and panels use `Surface` (white in light), never `Color.White`. White stays only for text and icons on fills.
- Fills (`Primary`, `Ok`, `Bad`, `Blue`) carry white text in both themes. Text in an accent color uses `PrimaryText` / `OkText` /
  `BadText` / `BlueText` on the ground or a surface, and `PrimaryDeep` / `OkDeep` / `BadDeep` / `BlueDeep` / `GoldDeep` on the
  matching light tint. `Ink` is an always-dark background for white text.
- `Tag` passes its color through `C.readable()`, which lightens it in the dark theme.
- `ThemeContrastTest` checks 4.5:1 for the text/background pairs in both themes.

| Role | Token | Value | Used for |
|---|---|---|---|
| Ground | `Ground` | #FBF8F4 | screen background (warm off-white); cards stay white |
| Primary (fox orange) | `Primary` / `PrimaryDark` / `PrimaryLight` | #C4501A / #8F3A12 / #FCEBDD | buttons, accents, bold text in content |
| Success | `Ok` / `OkDark` / `OkLight` | #0F7A6C / #0A564C / #DDF3EE | correct answer, progress |
| Error | `Bad` / `BadDark` / `BadLight` | #C2364B / #8C2132 / #FBE3E7 | wrong answer, hearts |
| Text | `Text` / `Muted` | #1F1B2D / #6B6680 | body text / secondary descriptions |
| Lines | `Line` | #ECE6DE | borders, disabled |
| Reward | `Gold` / `GoldDark` / `Orange` | #F2B43A / #B9851F / #FFB020 | XP, streak |
| Fun fact | `FunBg` / `FunBorder` | #FFF6DB / #FFE08A | the "💡 Fun fact" box |
| Extra | `Teal`, `Blue` (#2F6FD6), `Pink`, `Soft` (#F7F3EE) | | exercise type tags, backgrounds |
| Units | `UnitColors[8]` | cycle of 8 colors | unit card color on the path |

Typography: **Nunito** (variable font, `composeResources/font/nunito.ttf`, SIL OFL; license bundled in `files/licenses/nunito-ofl.txt`),
set on every Material text style in `LisTheme`, so plain `Text` uses it.

Icons: line icons in `ui/LisIcons.kt` (24 × 24 grid, 2 px round stroke, #68), drawn with `LisIcon`; icon-only buttons use
`IconAction` / `SpeakerButton` with a Polish accessibility label (`cd_*` strings). No emoji in the UI: unit icons (`UnitIcons`) and story avatars (`Avatars`) are drawn in `ui/ContentArt.kt`; word pictures move from emoji to illustrations in #102. `NoEmojiTest` checks strings and UI code.

Mascot: `Fox(size, happy)` in `ui/LisFox.kt` (#69), a vector fox head with a normal and a happy (closed eyes) variant;
used on the loading screen, course picker, profile, speech bubbles and the lesson result screen.

Android status and navigation bar icons follow the app theme (`PlatformSystemBars`); `values-night/themes.xml` avoids a white flash on start.

## 3. Components ([`ui/Components.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Components.kt))

| Component | Purpose |
|---|---|
| `Btn3D` | main action button (Check, Next, Start) |
| `GhostBtn` | secondary action |
| `OptionCard` | answer option (states: normal / selected / correct / wrong) |
| `ProgressBar` | lesson progress, daily goal |
| `StrengthBars` | item memory strength (0–4 bars) |
| `Tag` | exercise type label above the task ("🗣️ SAY IT OUT LOUD") |
| `Title` | task prompt |
| `RichText` | content with allowed HTML ([03](03-course-content.md#allowed-html-in-content-fields)) |
| `SpeakerButton` | plays text-to-speech |
| `FoxBubble` | fox speech bubble with the text to translate |
| `Pill` | small badge (counters) |
| `SectionCard` | section card on tab screens |
| `FunBox`, `ExampleList`, `OptionList`, `ListenButtons` | in `LessonScreen.kt`, also used in `AiScreens.kt`; to be moved to components |

## 4. Screen map

UI names are given in English; in the app they are Polish.

```
App
├─ HomeScreen (tabs in the bottom bar)
│  ├─ 🏠 Learn      "Learn" card (daily planner), unit and lesson path, levels, placement test
│  ├─ 🏋️ Practice   practice sessions, AI role-plays, "Write about yourself", "why it works"
│  ├─ 📘 Grammar    topic list → ReaderScreen
│  ├─ 📖 Words      dictionary with memory strength
│  └─ 🦊 Profile    statistics, "Learning effectiveness", settings (goal, new item limit, hearts), reminders, API key, reset
├─ LessonScreen     lesson step + footer (Check / feedback / Next)
├─ DoneScreen       result: XP, accuracy, time, "Now you can…"
├─ ReaderScreen     the unit's grammar to read
├─ ChatScreen       AI role-play
└─ WriteScreen      "Write about yourself" with AI feedback
```

## 5. UI rules

1. **A screen composable takes state and events**, not a controller: `XxxScreen(state, onEvent)`. This makes `@Preview` work (target, see [02](02-architecture.md#presentation-pattern-unidirectional-data-flow-udf)).
2. **A new visual element used in ≥ 2 places** goes to the components instead of being copied.
3. **Spacing** on a 2/4/8/12/16/18/26 dp grid, as in the current code. No new values without a reason.
4. **No emoji as icons**: use `LisIcons` / `ContentArt`, with text next to them or an accessibility description.
5. **Animations** are short (150–300 ms) and never block answering.
6. **Sound** can always be turned off (settings `sound`, `audio`).
7. **Every new screen works in a wide window and with a keyboard** (desktop and web, [§8](#8-large-screens-keyboard-and-web)).

## 6. Accessibility (missing today, to do)

| Requirement | Status | Action |
|---|---|---|
| Screen reader descriptions | no `contentDescription`/`semantics` | add to emoji-only buttons (🔊, ✕, microphone) and to `OptionCard` (state: selected/correct) |
| Text scaling | sizes in `sp` ✅ | check the layout at 200% |
| Contrast | `Muted` too light | see above |
| Touch target ≥ 48 dp | to check | review small elements (`MiniChip`, `Pill`) |
| Information not only by color | correct/wrong answers have ✓/✗ and text ✅ | keep |

## 7. UI strings and translations

UI strings live in `composeResources/values/strings.xml` and are used through `stringResource(Res.string.xxx)`.
All screens are migrated (#6, #15); `ui/*.kt` has no Polish literals.
Strings never hard-code the target language: they take a phrase from `LanguageNames` (`lang_<code>_name`, `_adverb` "po angielsku",
`_genitive` "angielskiego"), e.g. "Napisz %1$s" ([ADR-0012](adr/0012-multiple-target-languages.md), #42).
Course content stays in JSON, not in `strings.xml`.

- Key naming: `<screen>_<element>[_<variant>]`, e.g. `lesson_quit_title`, `feedback_typo`, `profile_reminder`.
- One full sentence per key with `%1$d` / `%1$s` arguments, no concatenation.
- Plurals go through `pluralStringResource` (`one` / `few` / `many`; `other` repeats `many`, because the plural rule follows the device language).
- Code outside composables (controllers, click handlers) returns `UiText` (`ui/UiText.kt`), which the UI resolves.
  The learning engine returns typed values (e.g. `ExTag`, `SessionKind`) that the UI maps to strings.

## 8. Large screens, keyboard and web

Applies to desktop and web ([ADR-0010](adr/0010-target-platforms.md)), and to tablets as well.

| Rule | How |
|---|---|
| Content readable in a wide window | from 1000 dp (`WIDE_BREAKPOINT`, #87) Home and the lesson use two columns: `NavRail` on the left, content up to 760 dp, `LearnSidePanel` / `LessonSidePanel` on the right; other screens stay a centered column of max 640 dp |
| Width-dependent layout | window size classes (compact < 600 dp, medium, expanded); on expanded the bottom tab bar can become a side rail |
| Keyboard in lessons | Enter = "Check" / "Next", keys 1–4 = pick an option, Esc = close the lesson |
| Mouse | hover state on option cards and buttons |
| Back | Esc on desktop, the browser back button on web (`PlatformBackHandler`) |
| Fonts on web | Compose on web draws on a canvas and does not use browser fonts. Since Compose 1.12 missing characters (Polish letters, emoji) are downloaded automatically; check on first run and bundle a font if needed |
| Download size on web | the first visit is several MB; show a loading screen with the fox |

Images instead of emoji ([03 §4.6](03-course-content.md#46-images-and-recordings)) will also make the look consistent across platforms, because emoji differ between systems.
