# Decyzje architektoniczne (ADR)

ADR (Architecture Decision Record) to krótka notatka o jednej istotnej decyzji: jaki był kontekst, co zdecydowaliśmy, jakie są skutki i co odrzuciliśmy.
Dzięki temu za pół roku wiadomo, **dlaczego** coś jest zrobione tak, a nie inaczej.

## Kiedy pisać ADR

- nowa biblioteka albo framework (DI, baza danych, nawigacja),
- zmiana struktury (nowy moduł Gradle, nowa warstwa),
- zmiana formatu danych (treść, zapis stanu, API serwera),
- decyzja, którą łatwo podjąć, a trudno odwrócić.

## Jak

1. Skopiuj [`szablon.md`](szablon.md) jako `NNNN-krotka-nazwa.md` (kolejny numer).
2. Status: **Proponowana** → **Przyjęta** (albo **Odrzucona**). Później ewentualnie **Zastąpiona przez NNNN**.
3. Przyjętego ADR nie edytujemy merytorycznie. Zmiana decyzji = nowy ADR, który zastępuje stary.

## Rejestr

| # | Decyzja | Status |
|---|---|---|
| [0001](0001-kotlin-multiplatform-compose.md) | Kotlin Multiplatform + Compose Multiplatform ze wspólnym UI | Przyjęta |
| [0002](0002-tresc-jako-zasoby-json.md) | Treść kursu jako pakiety JSON w zasobach aplikacji | Przyjęta |
| [0003](0003-uslugi-platformowe.md) | Usługi platformowe przez interfejs `PlatformServices` | Przyjęta |
| [0004](0004-stabilne-id-tresci.md) | Stabilne identyfikatory elementów treści | Proponowana |
| [0005](0005-powtorki-system-pudelek.md) | Rozłożone powtórki: system pudełek z możliwością wymiany algorytmu | Przyjęta |
| [0006](0006-serwer-posredniczacy-ai.md) | Serwer pośredniczący dla AI | Odłożona |
| [0007](0007-stan-i-prezentacja.md) | Stan i prezentacja: ViewModel + StateFlow + UDF, ręczne DI | Proponowana |
| [0008](0008-trwalosc-danych.md) | Trwałość danych: SQLDelight + dziennik odpowiedzi | Proponowana |
| [0009](0009-silnik-nauki-v2.md) | Silnik nauki v2: oceny odpowiedzi, limit rozpoznania, planer dnia | Przyjęta |
| [0010](0010-platformy-docelowe.md) | Platformy docelowe: Android, iOS, desktop i web | Przyjęta |
| [0011](0011-backend-konta-synchronizacja.md) | Backend: konta i synchronizacja (rekomendacja: Supabase) | Proponowana |
