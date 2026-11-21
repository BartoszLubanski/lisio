# 0005. Rozłożone powtórki: system pudełek z możliwością wymiany algorytmu

- **Status:** Przyjęta (część „interfejs `Scheduler`”: proponowana). Reguły awansu uzupełnione przez [ADR-0009](0009-silnik-nauki-v2.md) (oceny, limit rozpoznania, awans liczony od ostatniej odpowiedzi)
- **Data:** 2026-11-21

## Kontekst

Trwałe zapamiętywanie wymaga powtórek w rosnących odstępach. Algorytm musi być prosty do zrozumienia i testowania,
działać offline, bez danych treningowych na starcie, i nie „karać” ucznia lawiną powtórek.

## Decyzja

- System pudełek (Leitner) z 8 pudełkami i interwałami 0, 1, 2, 4, 7, 15, 30, 60 dni ([04 §5](../04-silnik-nauki.md#5-pamięć-elementów-memory)).
- Awans tylko, gdy minęła co najmniej połowa bieżącego interwału (wielokrotne powtórzenie w jednej sesji nie wydłuża przerwy).
- Błąd: pudełko / 2, powtórka natychmiast.
- Szacowanie przypomnienia `2^(−Δ/h)` służy do sortowania (najsłabsze najpierw) i wizualizacji siły.
- **Docelowo:** interfejs `Scheduler` (`onAnswer(memory, result, now): ItemMemory`, `recall(memory, now): Double`) z obecną implementacją jako `LeitnerScheduler`.
  Pozwoli porównać z FSRS na danych z dziennika odpowiedzi ([ADR-0008](0008-trwalosc-danych.md)) bez zmian poza domeną.

## Konsekwencje

- ✅ Przewidywalne, łatwe do wytłumaczenia uczniowi („im lepiej znasz, tym rzadziej powtarzasz”).
- ✅ Testowalne bez danych (już są testy w `LogicTest`).
- ⚠️ Nie uwzględnia trudności elementu ani typu ćwiczenia (rozpoznanie a przypomnienie), patrz [04 §8](../04-silnik-nauki.md#10-kierunki-rozwoju).
- ⚠️ Stałe interwały dla wszystkich uczniów.

## Rozważane alternatywy

| Opcja | Dlaczego nie (na teraz) |
|---|---|
| SM-2 (Anki) | „współczynnik łatwości” bywa niestabilny („ease hell”); mało zysku przy krótkich ćwiczeniach |
| FSRS | najlepsza trafność, ale wymaga historii odpowiedzi do strojenia parametrów, której jeszcze nie zbieramy; kandydat po wdrożeniu dziennika |
| Half-life regression (Duolingo) | wymaga modelu trenowanego na dużych danych |
