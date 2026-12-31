# Contributing to Lisio

Lisio is a portfolio project built to commercial standards. This guide describes how work is planned,
written, reviewed and merged. It applies to everyone, including the maintainer.
In issues and pull requests the [code of conduct](CODE_OF_CONDUCT.md) applies. Security problems are reported [privately](SECURITY.md).

## Language policy

**Everything in this repository is written in English**: code, identifiers, comments and KDoc,
documentation and ADRs, commit messages, branch names, issues and pull requests.

The only exception is the **app's language content**:
- the Polish version of the UI strings (`values-pl`; every text also has an English version in `values`),
- Polish course content (translations, grammar explanations, story questions, etc. in the course JSON).

When you touch existing Polish comments or docs, translate them as part of your change.

## Workflow

1. **Every change starts with an issue.** Use the issue templates (feature, bug, tech debt).
   Add labels, a milestone (roadmap stage) and yourself as the assignee.
2. **Create a branch from `main`**, named after the type and the issue:

   | Prefix | Use for |
   |---|---|
   | `feat/` | new functionality |
   | `fix/` | bug fixes |
   | `refactor/` | code changes without behavior change |
   | `test/` | tests only |
   | `docs/` | documentation only |
   | `ci/` | CI/CD and tooling |
   | `chore/` | maintenance (dependencies, config, housekeeping) |

   Example: `feat/12-stable-content-ids`. GitHub's "Create a branch" button on an issue produces a good name too.
3. **Commit in small, logical steps** on the branch (see [Commit messages](#commit-messages)). `git add -p` helps split work.
   Branch commits do not need the issue number: the branch and the PR carry it. Work-in-progress commits are fine, they disappear when squashed.
4. **Open a pull request** using the template. One issue = one branch = one pull request:
   - the **PR title starts with the issue number, followed by the commit message format**, because it becomes
     the commit on `main` (e.g. `#12 feat(content): add stable content IDs`),
   - the **PR description links the issue** with `Closes #12`.
5. **Merge with "Squash and merge"** (the default) when the checks pass and the [Definition of Done](#definition-of-done) is met.
   `main` gets exactly one commit per task. GitHub also appends the PR number, so the commit shows both:
   `#12 feat(content): add stable content IDs (#13)` (issue first, pull request last).
6. Delete the branch after merging. Start the next issue only after the previous pull request is merged.

How the levels fit together:

| Level | Carries | Example |
|---|---|---|
| Branch | task type + issue number | `feat/12-stable-content-ids` |
| Commits on the branch | type of each individual change | `feat(content): add IDs to words`, `test(content): validate ID uniqueness` |
| Pull request | issue number + commit-style title, issue link | title `#12 feat(content): add stable content IDs`, description `Closes #12` |
| `main` after squash | one commit per task, issue and PR numbers | `#12 feat(content): add stable content IDs (#13)` |

Note: Git treats lines starting with `#` as comments when a commit message is edited in an editor.
The issue prefix is meant for PR titles (GitHub creates the squash commit). Commits made locally on a branch
use the plain commit message format without the prefix.

Exceptions: the very first commit, made directly on `main` while the repository was empty, and the layered import
of the pre-existing codebase (issue #3), merged with "Rebase and merge" to keep its layers visible.

## Commit messages

We use [Conventional Commits](https://www.conventionalcommits.org/):

```
<type>(<optional scope>): <summary in imperative mood, lowercase, no period>

<optional body: what and why, wrapped at ~72 characters>

<optional footer: Closes #12, BREAKING CHANGE: …>
```

| Type | Meaning |
|---|---|
| `feat` | new feature |
| `fix` | bug fix |
| `refactor` | code change that neither fixes a bug nor adds a feature |
| `test` | adding or fixing tests |
| `docs` | documentation |
| `content` | course content (`en-a1.json`, `en-a2.json` and the other course files) |
| `build` | Gradle, dependencies, version catalog |
| `ci` | CI configuration |
| `chore` | other maintenance |

Common scopes: `lesson`, `memory`, `planner`, `placement`, `content`, `data`, `ui`, `ai`, `android`, `ios`, `desktop`, `web`.

Examples:
```
feat(planner): suggest a review when 12 or more items are due
fix(memory): do not restore the box right after a wrong answer
content(a1): fix translations in the "Family" unit
docs(adr): add ADR-0012 on course language pairs
```

Rules:
- Subject line: imperative mood ("add", not "added"), lowercase after the colon, no period, at most 72 characters.
- Body (optional): explain **what and why**, not how. Separate it from the subject with a blank line.
- Footer: link the issue. `Closes #12` when the commit (or the PR merge) finishes the issue,
  `Refs #12` when it is only part of the work. Use `BREAKING CHANGE: …` for changes that break saved data or APIs.
- One logical change per commit. Keep content changes separate from code changes.
- Never commit secrets (API keys, keystores, `local.properties`) or build outputs.

## Code style

- Kotlin official code style (`kotlin.code.style=official`), formatting rules in [`.editorconfig`](.editorconfig).
- Maximum line length: 140 characters.
- Public domain APIs get a short KDoc (what it is and why it exists).
- Detailed conventions (architecture rules, testing, error handling) are described in the
  [project wiki](docs/README.md), especially the code conventions and architecture chapters.

## Testing

```
./gradlew detekt                            # code style, --auto-correct repairs the formatting
./gradlew :composeApp:testAndroidHostTest   # rules and course content
./gradlew :composeApp:desktopTest           # rules and screens
./gradlew :androidApp:assembleDebug         # debug build
python scripts/check_links.py               # links in the documentation
```

Building from a terminal requires JDK 17 or 21, the versions the project is tested with.
See the build and release chapter of the [wiki](docs/README.md) for environment setup.

## Definition of Done

A change is done when:
- [ ] a changed screen is intended, and its new reference picture is accepted (`python scripts/accept_screens.py`),
- [ ] it builds (`assembleDebug`), all tests pass (`testAndroidHostTest`, `desktopTest`) and `detekt` finds nothing,
- [ ] new domain logic has tests,
- [ ] course content changes pass content validation,
- [ ] changes to the saved state format include a migration and a migration test,
- [ ] new UI strings live in string resources, in English and Polish,
- [ ] it was checked manually on Android (emulator or device), and on iOS when iOS code changed,
- [ ] the wiki and ADRs are updated if the change makes them outdated,
- [ ] everything in the change (code, comments, docs, commit messages) is in English, apart from app content.

## Working with the AI agent

The repository is set up so an AI coding agent (Claude Code) can deliver issues on its own, within limits:

- The agent works only on issues labeled **`ready-for-agent`**. Add this label only when the issue has clear
  acceptance criteria.
- Problems the agent finds on its own are filed as issues labeled **`proposed`**. They are not worked on until the
  maintainer relabels them `ready-for-agent`.
- The agent follows the same workflow as everyone else (branch, PR, `#<issue>` title) and works on one issue at a
  time. It pushes (the pre-push hook must pass), opens the PR and stops. The maintainer reviews and merges every PR.
- Rules for the agent, including what it must ask about first, are in [`CLAUDE.md`](CLAUDE.md).
  Routine commands are allowed and destructive ones blocked in [`.claude/settings.json`](.claude/settings.json).

## License

This repository has **no open-source license**: all rights reserved, see [LICENSE](LICENSE). The code and the course content
are published for portfolio purposes. You may view the code, but copying, redistributing or reusing it
requires the author's permission. Contributions are accepted only by agreement with the author.

## Labels

| Label | Meaning |
|---|---|
| `feature` | new functionality |
| `bug` | something does not work as intended |
| `tech-debt` | known shortcut or design problem to fix |
| `docs` | documentation |
| `test` | tests |
| `content` | course content |
| `ci` | CI/CD and tooling |
| `i18n` | localization and language support |
| `chore` | maintenance |
| `ready-for-agent` / `proposed` | an AI agent may work on it / found by the agent, waits for the maintainer |
| `size:S` / `size:M` / `size:L` | up to half a day / 1–3 days / more than 3 days |
| `platform:android` / `platform:ios` / `platform:desktop` / `platform:web` | platform-specific work |

Milestones follow the stages of the roadmap (Stage 0 to Stage 9).
[`scripts/setup-github.ps1`](scripts/setup-github.ps1) creates all labels and milestones with the GitHub CLI.
