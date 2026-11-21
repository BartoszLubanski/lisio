# 0011. Backend: accounts and progress sync

- **Status:** Proposed (the provider is chosen when the "Account and sync" stage starts)
- **Date:** 2026-11-21

## Context

We want learners to be able to create an account, move their progress to a new phone and learn on several devices (including desktop and web, [ADR-0010](0010-target-platforms.md)).
The project is non-commercial (portfolio), but it should work "like production": securely, in line with GDPR and app store requirements.
AI features are postponed ([ADR-0006](0006-ai-proxy-server.md)), so the backend does not need to host an AI server for now.

## Decision

### Provider-independent principles

1. **Local-first.** The phone is the source of truth (SQLDelight, [ADR-0008](0008-data-persistence.md)), and learning works offline. The backend is for backup and sync.
2. **Backend behind interfaces** (`AuthRepository`, `SyncRepository`). No screen or learning engine knows the provider.
3. **Optional account.** At the start an anonymous account, invisible to the learner. The offer to create a real account appears at a good moment (e.g. after a 3-day streak). Linking Google, Apple or e-mail (passwordless link) **keeps the progress**.
4. **Sync in batches** (after a lesson/session), not after every answer:
   - the answer log is append-only, so it merges without conflicts,
   - for item memory the newer answer (`last`) wins,
   - settings: the newer change wins.
5. **What goes to the server:** profile (level, goal, new-item limit, age group), item memory (one record/document per level or item), the log and daily statistics, "Napisz o sobie" (Write about yourself) texts (only with consent).
   **What does not:** course content (file packages + CDN), AI conversations, secrets.
6. **Images and content**: file packages in the provider's file storage with a CDN, referenced by stable ID ([03](../03-course-content.md)). A1 stays in the app.
7. **Requirements:** data in an EU region, account deletion in the app, a privacy policy, "Sign in with Apple" on iOS when Google sign-in is offered, access rules "everyone sees only their own data".

### Provider: Supabase recommended

| Criterion | Supabase | Firebase |
|---|---|---|
| Kotlin Multiplatform client | `supabase-kt`, supports Android, Apple, JVM and wasmJs | no official one; GitLive (community) wraps the Android/iOS SDKs, desktop through an unofficial port of the Android SDK |
| Data model | Postgres (SQL): easy analysis of the learning log, relations | Firestore (NoSQL): analysis through export to BigQuery |
| Accounts | anonymous + identity linking, OAuth, e-mail | anonymous + linking, very mature |
| Abuse protection | RLS (rules in the database) | rules + App Check (Play Integrity / App Attest) |
| Remote config, A/B | none built in (a config table or an external service) | Remote Config + A/B Testing |
| Crash reports | external (e.g. Sentry) | Crashlytics (Android/iOS only) |
| Server functions | Edge Functions (TypeScript/Deno) | Cloud Functions (require the paid Blaze plan) |
| Free plan | yes; inactive projects may be paused | yes; daily operation limits |
| Portfolio value | SQL, Postgres, RLS | Google ecosystem, very common in Android job offers |

**Recommendation:** **Supabase**, because it is the only one with a client for all four platforms, and an SQL database makes it easier to analyze learning effectiveness.
Firebase remains a good choice if Remote Config/A/B and Crashlytics became the priority, or if desktop and web were dropped from the plans.
The final choice is made when the stage starts ([12-roadmap](../12-roadmap-and-tech-debt.md)). Then this ADR changes its status to "Accepted" with the provider's name.

## Consequences

- ✅ Progress is not lost when changing phones; learning on several devices.
- ✅ Thanks to the interfaces, changing the provider touches only the data layer.
- ⚠️ Sync and account linking are the most complex part of the project (conflicts, offline, tests).
- ⚠️ New legal obligations (privacy policy, account deletion, possibly parental consent).
- ⚠️ Dependence on an external service and its free plan.

## Alternatives considered

| Option | Why not (now) |
|---|---|
| Own server (Ktor + Postgres) | the most backend learning, but also the most work and maintenance (hosting, security, backups) |
| No accounts (file export/import only) | simple, but no sync between devices and not very "production-like" |
| Google Play Games / iCloud | only one platform |
