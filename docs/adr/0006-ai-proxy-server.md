# 0006. Proxy server for AI

- **Status:** Postponed (2026-11-21). AI features will be developed in the future; until then they are hidden behind a feature flag in release builds, so the server is no longer a release requirement ([12-roadmap](../12-roadmap-and-tech-debt.md))
- **Date:** 2026-11-21

## Context

The app calls the Claude API directly, and the user enters the key. A regular user has no key.
Embedding the key in the app means leaking it, because any APK/IPA file can be unpacked. There are also no cost limits
and no way to change prompts without releasing the app. Details in [06-ai](../06-ai.md).

## Decision

1. Our own small HTTP server that keeps the API key in secrets and is the only component that talks to the Claude API.
2. The app sends an **intent** (`/v1/roleplay/turn`, `/v1/writing/feedback`, `/v1/mnemonic`, …) with content IDs, not a ready prompt.
3. Prompts, model choice and parameters (`effort`, `max_tokens`) live on the server, versioned.
4. The server uses the **official Anthropic SDK**. Technology to choose at implementation time:
   - **Ktor (JVM) + Java SDK**: the same language, DTOs shared with the app (`:core:ai-contract`), hosting e.g. on Cloud Run / Fly.io;
   - **Cloudflare Workers + TypeScript SDK**: no server to maintain, pay per use, built-in rate limits and KV.
5. Anonymous authentication: an installation token + Play Integrity / App Attest. Daily limits per installation and a global budget.
6. The server does not store conversation content and logs only metadata.

## Consequences

- ✅ The key is safe, costs are under control, prompts change without an app release, streaming and structured outputs are possible.
- ✅ A place for future server features (accounts, sync, content packages).
- ⚠️ A new component to maintain and monitor (availability, costs, updates).
- ⚠️ AI features need internet access and a working server; the app must handle a missing server gracefully.
- ⚠️ The project pays for AI, so a business model decision is needed at a larger scale.

## Alternatives considered

| Option | Why not |
|---|---|
| Key embedded in the app (encrypted/obfuscated) | can still be extracted; no limits |
| The user's own key (current state) | nobody but testers has one; app stores may object |
| Ready-made "AI proxy" from BaaS providers | dependence on an external service and its pricing; less control over prompts and limits. Worth considering if it turns out cheaper to maintain |
| On-device model | correction and conversation quality is insufficient with small models; app size |
