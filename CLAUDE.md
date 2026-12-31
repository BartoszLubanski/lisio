# CLAUDE.md

Guidance for AI coding agents (Claude Code) working in this repository. Humans: see [CONTRIBUTING.md](CONTRIBUTING.md).

## Project

Lisio is a language-learning app, first of all English for Polish speakers, built with Kotlin Multiplatform and Compose Multiplatform
(Android, desktop and web; the iOS code compiles but has no Xcode project yet). It is a portfolio project built to commercial standards.
The learning rules, the course model and the saved state live in `core/domain` (pure Kotlin, no Compose), everything else shared in
`composeApp/src/commonMain`; platforms only implement `PlatformServices`.
`androidApp` is only the Android application: `MainActivity`, icon, theme, version.
The course content is one JSON file per level in `composeApp/src/commonMain/composeResources/files/` (`en-a1.json`, `en-a2.json`, …).
English comes first; the Spanish and Polish courses are beta and paused (#288).

Start with the wiki: [docs/README.md](docs/README.md) (architecture, learning engine, data, roadmap, ADRs).

## Build and test

Use JDK 17/21 (tested here and in CI), e.g. the JBR bundled with Android Studio:

```
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"   # Git Bash on Windows
./gradlew detekt                           # code style and analysis (must pass); --auto-correct, repeated until stable, repairs the formatting
./gradlew :composeApp:testAndroidHostTest  # unit tests (must pass)
./gradlew :core:domain:desktopTest         # tests of the learning rules, a few seconds (must pass)
./gradlew :composeApp:desktopTest          # screens, account and sync on the desktop JVM (must pass)
./gradlew :androidApp:assembleDebug        # debug APK (must build)
git config core.hooksPath .githooks        # once per clone: pre-push hook runs style, tests, coverage, build and docs link check
```

GitHub CI runs on every pull request (style, Android, desktop, web, docs; the iOS job is started by hand for now, #160); the pre-push hook is the fast local check. Never skip it with `--no-verify`.

GitHub CLI on this machine: `C:\Program Files\GitHub CLI\gh.exe` (may not be on PATH in agent shells).

## Language policy

Everything is written in English: code, identifiers, comments, docs, commit messages, issues and PRs.
Exception: the app's language content (Polish UI strings and Polish course content) stays Polish.
Talk to the maintainer in Polish.

## Workflow (one issue = one branch = one PR)

1. Pick an open issue labeled **`ready-for-agent`**, in milestone order. Do not start the next issue before the
   previous PR is merged.
2. Branch from an up-to-date `main`: `<type>/<issue>-<short-slug>` (e.g. `feat/12-stable-content-ids`).
3. Commit in small steps using Conventional Commits (`feat(scope): add ...`). Branch commits do not start with `#`.
   End commit messages with `Co-Authored-By: Claude <noreply@anthropic.com>` (use the model name you run as).
4. Open a PR with the template. Title: `#<issue> <type>(<scope>): <summary>`; body includes `Closes #<issue>`.
5. Push (the pre-push hook must pass), open the PR, then **stop**: the maintainer reviews and merges the PR (squash). After the merge,
   sync `main` and start the next issue.

Full rules: [CONTRIBUTING.md](CONTRIBUTING.md).

## Autonomy rules

Allowed without asking (for `ready-for-agent` issues):
- create branches, commit, push feature branches, open PRs,
- create issues for problems you find, labeled **`proposed`** (never work on them until relabeled `ready-for-agent`),
- comment on issues and PRs.

Never do:
- merge PRs: the maintainer approves and merges every PR.

Ask the maintainer first:
- force pushes, rewriting or resetting `main`, deleting branches you did not create,
- deleting or rewriting files outside the issue's scope,
- changing CI workflows, repository settings, branch protection or visibility (e.g. making the repo public),
- major dependency upgrades or new third-party services,
- anything the issue does not cover, or when acceptance criteria are unclear.

When blocked or unsure: comment on the issue with what you found and stop. Do not guess.

## Definition of Done

- Build passes and all tests pass; new domain logic has tests.
- Saved state format changes include a migration and a migration test.
- New UI strings go to string resources.
- Wiki and ADRs updated when the change makes them outdated.
- Everything in the change is in English (app content excepted).

## Gotchas

- `AppState` is persisted as JSON: adding fields needs defaults; renaming or changing types needs a migration.
- Content conventions the code relies on (e.g. `o[0]` is the correct answer, 10 or 12 words per unit) are listed in the
  content chapter of the wiki.
- Never commit secrets (`local.properties`, keystores, API keys) or build outputs.
