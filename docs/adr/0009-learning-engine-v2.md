# 0009. Silnik nauki v2: oceny odpowiedzi, limit rozpoznania, planer dnia

- **Status:** Przyjęta
- **Data:** 2026-11-21

## Kontekst

Analiza silnika (v1) i badania ([13-badania](../13-badania.md)) wykazały, że:
- każda poprawna odpowiedź awansowała element tak samo, także trafienie w teście wyboru i odpowiedź na „obrazek”, którą dało się zaliczyć po samym emoji, więc **siła pamięci była zawyżona**;
- po błędzie element wracał w tej samej lekcji i od razu awansował z powrotem;
- uczeń sam wybierał między powtórką a nową lekcją, a nowa lekcja była atrakcyjniejsza, przez co **rósł dług powtórek** i nie było limitu nowego materiału;
- błąd przy pierwszym spotkaniu ze słowem (z definicji zgadywanie) zabierał serce;
- przy prawie dobrej odpowiedzi od razu pokazywaliśmy rozwiązanie, zamiast dać szansę samodzielnej poprawy;
- test poziomujący rozstrzygał jeden błąd, a pominięte części nie trafiały do powtórek;
- nie mieliśmy żadnych danych o skuteczności nauki.

## Decyzja

1. **Trzy oceny odpowiedzi** (`Grade`): `AGAIN` (błąd: pudełko / 2, powtórka teraz), `HARD` (poprawnie z literówką albo po podpowiedzi: bez awansu, nowy termin według bieżącego pudełka), `GOOD` (poprawnie: awans, jeśli od ostatniej odpowiedzi minęła co najmniej połowa przerwy bieżącego pudełka).
2. **Warunek awansu liczony od ostatniej odpowiedzi** (`last`), a nie od terminu. Po błędzie poprawna odpowiedź w tej samej lekcji już nie przywraca pudełka.
3. **Limit rozpoznania**: ćwiczenia wyboru (`Effort.RECOGNITION`) mogą podnieść słowo lub zdanie najwyżej do pudełka 2. Wyżej prowadzą tylko ćwiczenia przypominania (`RECALL`: wpisz, dyktando, ułóż, mów). Pytania gramatyczne są wyłączone z limitu, dopóki nie mają ćwiczeń produkcyjnych.
4. **Obrazek odwrócony na EN → obraz**: uczeń widzi i słyszy angielskie słowo, wybiera obrazek.
5. **Pierwsze spotkanie bez kary**: błąd przy słowie bez historii nie zabiera serca (zadanie i tak wraca na koniec lekcji). Zdania i pytania gramatyczne pojawiają się po poznaniu słów i reguły, więc tam błąd kosztuje serce jak zwykle. Pierwsze ćwiczenie nowego słowa jest zawsze rozpoznaniem i ma etykietę „✨ NOWE SŁOWO”.
6. **Druga szansa**: przy wpisywaniu, gdy odpowiedź jest blisko (odległość edycyjna ≤ 2), i przy układaniu zdania, gdy słowa są dobre, ale kolejność zła, pokazujemy podpowiedź i pozwalamy spróbować jeszcze raz. Poprawna druga próba daje `HARD`.
7. **Dziennik odpowiedzi** (ostatnie 1000 wpisów) i **dzienne statystyki** (90 dni) w `AppState`: trafność w zaległych powtórkach (cel 80–90%), nowe elementy dziennie.
8. **Planer dnia** (`Planner`): jeden przycisk „Ucz się”. Gdy zaległych powtórek jest ≥ 12, planer proponuje najpierw powtórkę. Po osiągnięciu dziennego limitu nowych elementów (domyślnie 30, do zmiany w Profilu) proponuje powtórkę albo trening zamiast nowej lekcji. Inaczej proponuje następną lekcję. Limit jest miękki: ścieżka dalej działa.
9. **Test poziomujący adaptacyjny**: wyszukiwanie połówkowe, 2 pytania (słowo + gramatyka) na sprawdzaną część; obie dobre odpowiedzi oznaczają, że uczeń zna część. Słowa i pytania gramatyczne z pominiętych części trafiają do pamięci w pudełku 2 z terminami rozłożonymi na 14 dni.
10. **Ochrona serii**: 1 ochrona za każde 7 dni serii, maksymalnie 2. Ochrona zużywa się automatycznie za każdy opuszczony dzień.
11. **Przeplatanie gramatyki**: w lekcji „Powtórka” jedno pytanie gramatyczne pochodzi z wcześniejszej części.
12. **Tryb bez serc** jako ustawienie (dla młodszych uczniów i osób zniechęcanych przez kary).

## Konsekwencje

- ✅ Siła pamięci lepiej odpowiada rzeczywistej wiedzy; powtórki trafiają tam, gdzie są potrzebne.
- ✅ Mniejszy dług powtórek, równiejsze tempo, mniej frustracji na starcie.
- ✅ Pierwsze dane do strojenia (i przyszłego FSRS).
- ⚠️ Wolniejszy „postęp” na paskach siły (bo uczciwszy). Paski w Treningu mogą na początku spaść.
- ⚠️ `AppState` rośnie o dziennik (ok. 70 KB przy 1000 wpisach). Przy przejściu na SQLDelight dziennik przenosimy do tabeli ([ADR-0008](0008-trwalosc-danych.md)).
- ⚠️ Stan zapisany przez v1 wczytuje się bez migracji (nowe pola mają wartości domyślne), ale pudełka zdobyte w v1 na ćwiczeniach wyboru zostają. Wyrównają się przy kolejnych powtórkach.

## Rozważane alternatywy

| Opcja | Dlaczego nie (teraz) |
|---|---|
| Osobna pamięć dla każdej umiejętności (rozpoznanie, przypomnienie, słuch, mowa) | najlepsza docelowo, ale mnoży klucze i wymaga bazy danych; limit rozpoznania daje większość korzyści małym kosztem |
| FSRS od razu | wymaga historii odpowiedzi do strojenia parametrów; najpierw zbieramy dziennik |
| Twarda blokada nowych lekcji po limicie | zniechęca zmotywowanych uczniów; wolimy miękką rekomendację |
| Karta prezentacji przed każdym nowym słowem | badania nad pretestingiem wskazują, że zgadywanie z informacją zwrotną działa co najmniej równie dobrze; karta wydłuża lekcję |
| „Energia” jak w Duolingo | ogranicza ćwiczenie, czyli naukę; służy monetyzacji |
