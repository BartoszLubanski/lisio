# 0003. Usługi platformowe przez interfejs `PlatformServices`

- **Status:** Przyjęta
- **Data:** 2026-11-21 (spisane wstecznie)

## Kontekst

Lektor, rozpoznawanie mowy, powiadomienia, zapis danych i czas działają inaczej na Androidzie i iOS. Kotlin Multiplatform oferuje
dwa mechanizmy: `expect/actual` albo interfejsy z implementacjami wstrzykiwanymi z platformy.

## Decyzja

- Interfejsy w `commonMain/platform/` (`Tts`, `SpeechInput`, `KeyValueStore`, `Reminders` + `beep`, `nowMillis`, `tzOffsetMillis`), zebrane w `PlatformServices`.
- Implementacje w `androidMain` (`AndroidServices`) i `iosMain` (`IosServices`), przekazywane do `App(platform)`.
- `expect/actual` tylko tam, gdzie to konieczne (Composable `PlatformBackHandler`).
- Każda usługa, która może nie istnieć, ma `available`, a kod wspólny ma wariant bez niej.

## Konsekwencje

- ✅ W testach łatwo podstawić podróbkę (`FakePlatformServices`).
- ✅ Brak usługi na jednej platformie (np. mowa na iOS) nie blokuje pracy: implementacja „niedostępna”.
- ⚠️ Jeden duży obiekt `PlatformServices` przekazywany wszędzie, więc docelowo rozbijamy go na osobne interfejsy wstrzykiwane tam, gdzie są potrzebne ([07 §5](../07-platformy.md#7-kierunek-docelowy)).

## Rozważane alternatywy

| Opcja | Dlaczego nie |
|---|---|
| `expect/actual` dla wszystkiego | trudniejsze testy (nie da się podmienić implementacji), wymaga kontekstu Androida w globalnym stanie |
| Biblioteki KMP dla każdej usługi | nie ma dojrzałych dla TTS/STT; zależności od małych bibliotek to ryzyko |
