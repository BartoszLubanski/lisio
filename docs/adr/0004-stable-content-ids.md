# 0004. Stabilne identyfikatory elementów treści

- **Status:** Proponowana
- **Data:** 2026-11-21

## Kontekst

Postęp ucznia (pamięć elementów, ukończone lekcje) jest dziś przypisany do **pozycji** w pliku treści:
`w|A1|3|7` to 8. słowo 4. części, a `A1|3|2` to 3. lekcja 4. części. Każde wstawienie, usunięcie albo przestawienie
elementu w JSON przesuwa indeksy i przypisuje postęp do innego elementu, **po cichu**. Przed wydaniem łatwo to zmienić;
po wydaniu każda zmiana wymaga migracji danych prawdziwych użytkowników.

## Decyzja

1. Każdy element treści dostaje pole `id`: część, słowo, zdanie, pytanie gramatyczne, pytanie do historyjki.
2. Format: małe litery, cyfry, `.` i `-`, z prefiksem poziomu: `a1.u04.family`, `a1.w.mother`, `a1.s.u04.01`, `a1.g.u04.01`.
3. ID **nigdy się nie zmienia** i nie jest używane ponownie. Zmiana znaczenia elementu oznacza nowe ID.
4. Słowa mają ID niezależne od części, więc to samo słowo w kilku częściach dzieli pamięć.
5. Lekcja ma ID `<id części>#<numer lekcji>`.
6. Klucze w `AppState.mem` i `done` przechodzą na ID w migracji 1→2 ([05 §4](../05-dane-i-stan.md#4-migracje)). Mapowanie pozycja → ID jest wyliczane z `a1.json` w wersji z dnia migracji i zapisane w kodzie migracji.
7. Walidator sprawdza unikalność i format ID.

## Konsekwencje

- ✅ Treść można swobodnie porządkować i rozbudowywać bez psucia postępu.
- ✅ Gotowość na synchronizację, analitykę („które słowo sprawia najwięcej trudności”) i wspólną pamięć słów między poziomami.
- ⚠️ Jednorazowa praca: skrypt nadający ID w `a1.json` + migracja + testy.
- ⚠️ Autor treści musi pilnować reguły „nie zmieniaj ID” (pomaga walidator porównujący z poprzednią wersją).

## Rozważane alternatywy

| Opcja | Dlaczego nie |
|---|---|
| Zostawić indeksy, dodawać tylko na końcu | blokuje porządkowanie treści na zawsze; łatwo o pomyłkę |
| ID jako hash tekstu angielskiego | poprawka literówki zmienia ID i gubi postęp |
| UUID | nieczytelne w treści i w diffach; trudna ręczna edycja |
