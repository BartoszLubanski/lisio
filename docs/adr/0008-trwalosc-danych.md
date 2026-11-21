# 0008. Trwałość danych: SQLDelight + dziennik odpowiedzi

- **Status:** Proponowana
- **Data:** 2026-11-21

## Kontekst

Cały postęp to jeden JSON zapisywany w magazynie klucz–wartość po każdej odpowiedzi. Na A1 (ok. 580 elementów) to wystarcza,
ale z kolejnymi poziomami liczba elementów rośnie do kilku tysięcy, a zapis całości przy każdej odpowiedzi staje się zbędnym kosztem.
Ważniejsze jest to, że **nie mamy historii odpowiedzi**, więc nie da się zmierzyć skuteczności nauki ani stroić algorytmu powtórek ([ADR-0005](0005-powtorki-system-pudelek.md)).

## Decyzja

1. **SQLDelight** (KMP, SQLite na obu platformach) dla postępu: `item_memory`, `review_log`, `lesson_completion`, `writing` ([05 §3](../05-dane-i-stan.md#schemat-bazy-szkic)).
2. **Dziennik odpowiedzi tylko dopisywany** (`review_log`) jako źródło prawdy; `item_memory` to widok, który można odbudować.
3. Ustawienia zostają w magazynie klucz–wartość; sekrety w Keystore/Keychain.
4. Dostęp wyłącznie przez repozytoria wystawiające `Flow`.
5. Przejście przez migrację 2→3 po wdrożeniu stabilnych ID ([ADR-0004](0004-stabilne-id-tresci.md)).
6. Kiedy: etap 6 roadmapy. Wcześniej, jeśli pomiar pokaże problem z wydajnością zapisu.

## Konsekwencje

- ✅ Zapis przyrostowy, zapytania (np. „elementy do powtórki dziś”) w bazie z indeksem.
- ✅ Dane do analityki i strojenia nauki; gotowość na synchronizację (dopisywane wpisy łatwo scalać).
- ⚠️ Nowa zależność i wtyczka Gradle; migracje schematu SQL do utrzymania.
- ⚠️ Jednorazowa migracja danych z JSON.

## Rozważane alternatywy

| Opcja | Dlaczego nie |
|---|---|
| Zostać przy JSON w KV | brak historii; rosnący koszt zapisu |
| Room (KMP) | dojrzały na Androidzie, wsparcie KMP młodsze; SQLDelight ma dłuższą historię w KMP. Do ponownej oceny przy wdrożeniu |
| Pliki JSON per poziom | rozwiązuje tylko wydajność, nie historię |
| Realm / ObjectBox | ciężkie zależności, własny model danych, mniej przejrzyste migracje |
