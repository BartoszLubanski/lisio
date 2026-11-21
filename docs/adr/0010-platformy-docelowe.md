# 0010. Platformy docelowe: Android, iOS, desktop i web

- **Status:** Przyjęta
- **Data:** 2026-11-21

## Kontekst

Lisio to projekt portfolio, robiony według standardów komercyjnych ([01](../01-wizja-i-zalozenia.md#cel-projektu)).
Kod logiki i UI jest w całości wspólny (`commonMain`, [ADR-0001](0001-kotlin-multiplatform-compose.md)), więc kolejne platformy kosztują głównie implementacje usług systemowych.
Wersja web daje coś, czego nie daje żadna inna: **link „wypróbuj w przeglądarce”**, bez instalacji. Wersja desktop przyspiesza pracę (uruchamianie bez emulatora, przeładowanie UI na gorąco, szybsze testy na JVM).

Stan technologii (listopad 2026):
- Compose Multiplatform **desktop** (JVM) jest stabilny.
- Compose Multiplatform **web** (Kotlin/Wasm) jest w **becie** od wersji 1.9. Od 1.12 brakujące znaki, w tym emoji, są doczytywane automatycznie (Noto).
- Projekt używa Compose 1.7.3 i Kotlina 2.1.0, czyli kilka wersji wstecz.

## Decyzja

1. **Platformy:** Android i iOS (teraz), **desktop** (Windows/macOS/Linux, następny), **web** (Wasm, po desktopie).
2. **Przed dodaniem platform** aktualizujemy Kotlin i Compose Multiplatform do aktualnych wersji.
3. **Kod wspólny pozostaje wspólny.** Każda platforma dostarcza wyłącznie implementacje `PlatformServices` (+ `actual` dla `PlatformBackHandler`).
4. **Wymagania architektoniczne, które obowiązują od teraz** (nawet zanim platformy powstaną):
   - repozytoria i dostęp do danych są **asynchroniczne** (`suspend` / `Flow`), bo SQLDelight w przeglądarce działa tylko asynchronicznie;
   - biblioteki wybieramy tylko te, które wspierają wszystkie cele (Android, iOS, JVM, wasmJs) albo chowamy je za interfejsem;
   - nowe ekrany są **responsywne** (szerokie okno, klawiatura, mysz).
5. **Usługi bez odpowiednika** na danej platformie mają `available = false`, a ćwiczenia przechodzą na wariant zastępczy (jak dziś iOS bez rozpoznawania mowy).
6. **Dystrybucja:** desktop jako instalatory z `compose.desktop` (msi/dmg/deb, np. w GitHub Releases), web jako statyczna strona (GitHub Pages) z linkiem w README.

## Konsekwencje

- ✅ Wartość w portfolio: działające demo w przeglądarce, jedna baza kodu na 4 platformy.
- ✅ Szybsza praca na co dzień (desktop, hot reload, testy JVM).
- ✅ Wymusza porządek: zero kodu platformowego we wspólnym, asynchroniczne repozytoria, interfejsy dla zależności.
- ⚠️ Web w becie: możliwe drobne błędy renderowania i rozmiar pobierania kilku–kilkunastu MB przy pierwszym wejściu.
- ⚠️ Lektor i mowa różnią się jakością między platformami. Desktop nie ma wspólnego API mowy, więc rozważamy nagrania lektora w pakietach treści.
- ⚠️ Backend musi mieć klienta na wszystkie cele, co wpływa na [ADR-0011](0011-backend-konta-synchronizacja.md).
- ⚠️ Więcej konfiguracji CI (budowanie desktop/web, wdrożenie strony).

## Rozważane alternatywy

| Opcja | Dlaczego nie |
|---|---|
| Tylko mobile | traci najmocniejszy element portfolio (demo w przeglądarce) |
| Web jako osobna aplikacja (React/TS) | drugi kod do utrzymania; przekreśla sens KMP |
| Web przez Kotlin/JS zamiast Wasm | Compose Multiplatform celuje w Wasm; JS ewentualnie jako tryb zgodności dla starszych przeglądarek |
