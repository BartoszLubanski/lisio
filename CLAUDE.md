# CLAUDE.md

Guidance for AI coding agents (Claude Code) working in this repository. Humans: see [CONTRIBUTING.md](CONTRIBUTING.md).

## Project

Lisio is an English-learning app for Polish speakers, built with Kotlin Multiplatform and Compose Multiplatform
(Android and iOS today, desktop and web planned). It is a portfolio project built to commercial standards.
All logic and UI live in `composeApp/src/commonMain`; platforms only implement `PlatformServices`.
The course content is `composeApp/src/commonMain/composeResources/files/a1.json`.

Start with the wiki: [docs/README.md](docs/README.md) (architecture, learning engine, data, roadmap, ADRs).

## Build and test

Gradle 8.10 does not run on JDK 25. Use JDK 17/21, e.g. the JBR bundled with Android Studio:

```
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"   # Git Bash on Windows
./gradlew :composeApp:testDebugUnitTest    # unit tests (must pass)
./gradlew :composeApp:assembleDebug        # debug APK (must build)
```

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
5. Merge with **squash** when CI is green and the Definition of Done is met. Delete the branch, sync `main`.
   Exception: the layered import PR for issue #3 uses rebase merge.

Full rules: [CONTRIBUTING.md](CONTRIBUTING.md).

## Autonomy rules

Allowed without asking (for `ready-for-agent` issues):
- create branches, commit, push feature branches, open PRs,
- merge your own PR when CI is green (until CI exists, the maintainer allows merging after a local green build and tests),
- create issues for problems you find, labeled **`proposed`** (never work on them until relabeled `ready-for-agent`),
- comment on issues and PRs.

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
- Content conventions the code relies on (e.g. `o[0]` is the correct answer, 10 words per unit) are listed in the
  content chapter of the wiki.
- Never commit secrets (`local.properties`, keystores, API keys) or build outputs.
