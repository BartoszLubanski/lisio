# 0017. Gradle modules: the domain first, features stay packages

- **Status:** Accepted
- **Date:** 2026-12-31

## Context

All shared code was one Gradle module, `:composeApp`. The packages `model`, `logic` and `data` were meant to be pure Kotlin, but nothing checked it:
the saved state imported Compose, and a rule imported a platform type. The limit we set for a split (about 15,000 lines, [02 §3](../02-architecture.md#3-gradle-modules)) is reached.

## Decision

1. **A module for each layer, when the border is worth guarding**: `:core:domain` now (#322), later `:core:data` (progress, account, sync) and
   `:core:designsystem` (theme, components). The plan is in #321.
2. **`:core:domain` depends on Kotlin and kotlinx.serialization only.** What it needs from outside is an interface in it, e.g. `KeyValueStore`.
3. **Features stay packages** in `:composeApp`. A module per screen would cost more configuration than it gives to one developer.
4. **Packages keep their names** when they move, so a move does not touch the code that uses them.
5. **Dependencies are still put together by hand** in one place ([ADR-0007](0007-state-and-presentation.md)), without Koin.

## Consequences

- ✅ Code that brings Compose, the network or a platform into the rules does not compile.
- ✅ The tests of the rules run in seconds, without the screens.
- ⚠️ `internal` ends at the border of the module, and the compiler does not remember a null check of a property from another module: such a value goes to a local variable first.
- ⚠️ Every module repeats a few lines of the build file. A shared convention plugin pays off from about four modules.

## Alternatives considered

| Option | Why not |
|---|---|
| One module, borders checked by a test (Konsist) | one more tool, and it says later what the compiler says at once |
| A module per feature right away | about ten build files for one developer; the screens still share `AppController` |
| `:core:content-model` apart from the rules | nothing else reads the course files today |
