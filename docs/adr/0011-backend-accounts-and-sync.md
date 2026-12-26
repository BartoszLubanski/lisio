# 0011. Backend: accounts and progress sync

- **Status:** Accepted (Firebase, chosen by the maintainer on 2026-12-26)
- **Date:** 2026-11-21, provider and points 3–5 on 2026-12-26

## Context

We want learners to be able to create an account, move their progress to a new phone and learn on several devices (including desktop and web, [ADR-0010](0010-target-platforms.md)).
The project is non-commercial (portfolio), but it should work "like production": securely, in line with GDPR and app store requirements.
AI features are postponed ([ADR-0006](0006-ai-proxy-server.md)), so the backend does not need to host an AI server for now.

## Decision

### Provider-independent principles

1. **Local-first.** The device is the source of truth, and learning works offline. The backend is for backup and sync. A local database ([ADR-0008](0008-data-persistence.md)) is not needed first.
2. **Backend behind interfaces** (`AuthRepository`, `SyncRepository`). No screen or learning engine knows the provider.
3. **Optional account.** Nothing is sent before the learner creates an account, so there is no anonymous account in the background. The progress made without an account **is kept** and joined with the account.
4. **Whole states are exchanged** after a lesson or session and at the start, not after every answer. Both sides are joined by a pure function that gives the same result in any order ([05 §6](../05-data-and-state.md#6-merging-progress-from-two-devices), #210).
5. **What goes to the server:** profile (level, goal, new-item limit, age group), item memory (one record/document per level or item), the log and daily statistics, "Napisz o sobie" (Write about yourself) texts (only with consent; until the app asks for it, these texts and the wrong answers stay on the device, #213).
   **What does not:** course content (file packages + CDN), AI conversations, secrets.
6. **Images and content**: file packages in the provider's file storage with a CDN, referenced by stable ID ([03](../03-course-content.md)). A1 stays in the app.
7. **Requirements:** the progress in an EU region, account deletion in the app, a privacy policy, "Sign in with Apple" on iOS when Google sign-in is offered, access rules "everyone sees only their own data".

### Provider: Firebase, through its web API

| Criterion | Firebase | Supabase |
|---|---|---|
| Free plan | daily limits, no payment card | **pauses a project after a week of low activity**; bad for a portfolio with few visitors |
| Kotlin Multiplatform client | no official one; the community library GitLive has Android, iOS, JVM and since 3.0.0 (2026-12-07) wasmJs | `supabase-kt` (community) for all four platforms |
| Data model | Firestore (documents): fits "one learner = one state" | Postgres (SQL): easier analysis of the learning log |
| Abuse protection | security rules, App Check | rules in the database (RLS) |
| Crash reports, analytics, remote settings | Crashlytics, Analytics, Remote Config | external services |
| Portfolio value | very common in Android job offers | SQL, Postgres |

**The client is the public web API** (Identity Toolkit for accounts, Firestore REST) called with Ktor, which the project already has on every platform.
GitLive 3.0.0 was tried on 2026-12-26: desktop and Android compile, the web build does not. Our web version is built without webpack ([07 §5](../07-platforms.md#5-web)),
and the Kotlin plugin cannot make an import map from the npm packages of Firebase (`Module @firebase/analytics-types not found`). The folder of npm packages also grew to 175 MB.
The official Android and iOS SDKs stay possible for Crashlytics and Analytics, which do not exist on desktop anyway.

## Consequences

- ✅ Progress is not lost when changing phones; learning on several devices.
- ✅ Thanks to the interfaces, changing the provider touches only the data layer.
- ⚠️ Sync and account linking are the most complex part of the project (conflicts, offline, tests).
- ⚠️ New legal obligations (privacy policy, account deletion, possibly parental consent).
- ⚠️ Dependence on an external service and its free plan.
- ⚠️ Firebase Authentication [runs only in the USA](https://firebase.google.com/support/privacy) (found on 2026-12-26, after the choice). So the e-mail address, the password hash and IP addresses are processed there; only the database has a region. The app says so before sign-up, and the privacy policy has to name it.
- ⚠️ Without the SDK the app refreshes and stores the login itself, and App Check needs extra work on each platform.

## Alternatives considered

| Option | Why not (now) |
|---|---|
| Own server (Ktor + Postgres) | the most backend learning, but also the most work and maintenance (hosting, security, backups) |
| No accounts (file export/import only) | simple, but no sync between devices and not very "production-like" |
| Google Play Games / iCloud | only one platform |
| Firebase with webpack in the web build | webpack and its npm packages only for this library, and a new build of the web version to check in every browser |
