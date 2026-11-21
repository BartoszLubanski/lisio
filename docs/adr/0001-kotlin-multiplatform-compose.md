# 0001. Kotlin Multiplatform + Compose Multiplatform ze wspólnym UI

- **Status:** Przyjęta
- **Data:** 2026-11-21 (spisane wstecznie; decyzja z początku projektu)

## Kontekst

Aplikacja ma działać na Androidzie i iOS, a rozwija ją jedna osoba. Wersja webowa już istniała, a logika (generator lekcji, powtórki) jest
niezależna od platformy. Interfejs to w większości własne komponenty (przyciski 3D, karty), a nie natywne kontrolki systemu.

## Decyzja

- Kotlin Multiplatform dla całej logiki **i** Compose Multiplatform dla całego UI (`commonMain`).
- Kod platformowy ograniczony do usług systemowych ([ADR-0003](0003-uslugi-platformowe.md)) i punktów wejścia (`MainActivity`, `MainViewController`).
- Jeden moduł Gradle, dopóki nie zajdą warunki podziału ([02 §3](../02-architektura.md#3-moduły-gradle-kiedy-dzielić)).

## Konsekwencje

- ✅ Jeden kod, jedna osoba może utrzymać dwie platformy. Wspólne testy logiki.
- ✅ Wygląd identyczny na obu platformach, co przy własnym stylu graficznym jest zaletą.
- ⚠️ UI na iOS nie jest natywny (gesty, przewijanie, dostępność VoiceOver wymagają sprawdzenia).
- ⚠️ Build iOS wymaga Maca; rozwój na Windowsie oznacza rzadsze testy iOS.
- ⚠️ Ekosystem KMP jest mniejszy niż Androida. Biblioteki wybieramy z obsługą KMP (Ktor, SQLDelight, kotlinx-*).

## Rozważane alternatywy

| Opcja | Dlaczego nie |
|---|---|
| Natywnie: Kotlin/Compose + Swift/SwiftUI | podwójna praca przy jednej osobie |
| KMP tylko dla logiki, UI natywne | dwa UI do utrzymania, a UI to większość kodu |
| Flutter | utrata istniejącego kodu Kotlin; Dart; słabsza integracja z ekosystemem Androida |
| React Native / web w opakowaniu | gorsza wydajność animacji i dźwięku; inne kompetencje |
