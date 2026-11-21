# 0002. Course content as JSON packages bundled with the app

- **Status:** Accepted
- **Date:** 2026-11-21 (recorded retroactively)

## Context

The course consists of hundreds of words, sentences, questions and stories. Content changes more often than code and should be editable by someone who does not program.
The app has to work offline from the first launch.

## Decision

- One JSON file per level (`composeResources/files/a1.json`), loaded through Compose Resources and kotlinx.serialization.
- The code **generates** exercises from the content (distractors, tiles, gaps), so the content describes the *material*, not specific tasks.
- `ignoreUnknownKeys = true`, so new fields do not break older app versions.
- Evolution (separate ADRs/tasks): stable IDs ([ADR-0004](0004-stable-content-ids.md)), `schemaVersion`, per-unit YAML sources merged at build time, validation in CI ([03 §4](../03-course-content.md#4-target-content-model)).

## Consequences

- ✅ A new unit or level without logic changes; offline; easy diffs once split into files.
- ✅ Generating exercises gives variety from a small amount of content.
- ⚠️ Exercise quality depends on content discipline (conventions in [03](../03-course-content.md#conventions-the-code-relies-on)), hence the need for validation.
- ⚠️ Content updates require an app release (until downloadable packages exist).

## Alternatives considered

| Option | Why not (for now) |
|---|---|
| Content in an SQLite database bundled with the app | harder to edit and review; negligible performance gain at 100 KB |
| CMS + download from a server | needs a backend and a connection on first launch; to consider for A2+ |
| Content in Kotlin code | mixes the author and developer roles; every fix needs a compile |
