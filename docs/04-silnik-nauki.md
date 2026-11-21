# 04. Silnik nauki

Ten dokument opisuje, **jak aplikacja zamienia treść w lekcje** i **jak decyduje, co i kiedy powtórzyć**.
Obecna wersja to **silnik v2** (2026-11-21). Uzasadnienie zmian: [13-badania](13-badania.md), decyzja: [ADR-0009](adr/0009-silnik-nauki-v2.md).

Kod:
- [`logic/Exercises.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/logic/Exercises.kt): kroki i generator lekcji
- [`logic/Memory.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/logic/Memory.kt): pamięć elementów i oceny
- [`logic/Journal.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/logic/Journal.kt): dziennik i metryki
- [`logic/Planner.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/logic/Planner.kt): planer dnia
- [`logic/Placement.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/logic/Placement.kt): test poziomujący
- [`logic/Streak.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/logic/Streak.kt): seria, cel, ochrona serii
- [`ui/LessonController.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/LessonController.kt): przebieg lekcji
- Testy: [`EngineV2Test.kt`](../composeApp/src/commonTest/kotlin/pl/lisio/app/EngineV2Test.kt), [`CourseContentTest.kt`](../composeApp/src/androidUnitTest/kotlin/pl/lisio/app/CourseContentTest.kt)

## 1. Zasady (w skrócie)

1. **Najpierw przypomnienie, potem nowe.** Planer kieruje do zaległych powtórek i pilnuje dziennego limitu nowego materiału.
2. **Rozpoznanie otwiera, przypomnienie utrwala.** Ćwiczenia wyboru podnoszą słowo lub zdanie najwyżej do pudełka 2.
3. **Pierwsze spotkanie ze słowem to bezpieczne zgadywanie.** Błąd przy nowym słowie nie zabiera serca. Informacja zwrotna uczy.
4. **Najpierw podpowiedź, potem rozwiązanie.** Prawie dobra odpowiedź dostaje drugą szansę.
5. **Trzy oceny**: błąd, z trudem, dobrze.
6. **Mierzymy**: dziennik odpowiedzi, trafność w zaległych powtórkach (cel 80–90%).
7. **Przeplatanie** gramatyki z wcześniejszych części.
8. **Nawyk z luzem**: ochrona serii.

| Zasada | Podstawa w badaniach ([13](13-badania.md)) |
|---|---|
| Testowanie i rozkładanie w czasie | Dunlosky i in. 2013 🟢 |
| Przypominanie > rozpoznawanie; kierunek EN→PL na start, PL→EN później | Rowland 2014; badania nad kierunkiem fiszek 🟡 |
| Zgadywanie z informacją zwrotną | pretesting, Chua i Pan 2026 🟡 |
| Podpowiedź zamiast podania odpowiedzi | Lyster i Saito 2010 🟡 |
| Cel ok. 85% trafień | Wilson i in. 2019 🟡 |
| Przeplatanie gramatyki | Pan i Lovelett 2019 🟡 |
| Ochrona serii, seria niezależna od celu | dane Duolingo ⚪ |

## 2. Struktura kursu

```
Poziom (A1) → Dział (A1.1…A1.4) → Część (22) → Lekcja (6 na część) → Krok (ćwiczenie albo karta)
```

### Sześć lekcji w każdej części

| # | Lekcja | Zawartość | Plan kroków |
|---|---|---|---|
| 0 | 📘 Gramatyka | karty reguły, po każdych 2 kartach 2 pytania; częsty błąd; ciekawostka; reszta pytań | `grammarLesson` |
| 1 | 🌱 Nowe słowa I | słowa 1–5, zdania 1–4 | `plans[0]`: 10 kroków |
| 2 | 🌿 Nowe słowa II | słowa 6–10, zdania 4–7 | `plans[1]`: 10 kroków |
| 3 | 💬 Zdania | wszystkie słowa, zdania 6–10, quiz, słuchanie, mówienie | `plans[2]`: 11 kroków |
| 4 | 🔁 Powtórka | trudniejsze zadania + słowa (`prev`) i **gramatyka (`pgq`) z wcześniejszych części** | `plans[3]`: 15 kroków |
| 5 | 📖 Historyjka | dialog linia po linii, pytania o treść, na końcu „ułóż zdanie z historyjki” | `storyLesson` |

Lekcje 1–4 poprzedza **rozgrzewka**: maksymalnie 3 zaległe elementy z *innych* części (najsłabsze najpierw).

**Nowe słowa w lekcji** (`wordLesson`): pierwsze ćwiczenie słowa, którego uczeń jeszcze nie spotkał (brak w pamięci i wcześniej w lekcji),
ma etykietę **„✨ NOWE SŁOWO”** i jest zawsze **rozpoznaniem**. Jeśli plan przewiduje wpisywanie albo dyktando, zamienia się na obrazek
(gdy słowo ma emoji) albo wybór znaczenia. Ćwiczenie „połącz pary” też zalicza słowa jako spotkane.

Odblokowanie: lekcje odblokowują się po kolei (`AppController.available`), chyba że jest włączony **tryb testowy** (`unlockAll`, dziś domyślnie `true`, co trzeba zmienić przed wydaniem).

## 3. Typy kroków (`Ex`)

| Klasa | Nazwa w UI | Kierunek | Wysiłek | Klucz pamięci | Uwagi |
|---|---|---|---|---|---|
| `Pick` | Co to jest? | EN (tekst + lektor) → obrazek | rozpoznanie | słowo | opcje to **same emoji**; wymaga ≥ 4 słów z emoji, inaczej `Mc` |
| `Mc` | Co znaczy to słowo? | EN → PL | rozpoznanie | słowo | 4 opcje |
| `Type` (`dictation=false`) | Napisz po angielsku | PL → EN | przypomnienie | słowo | akceptuje `alts`; literówka (odległość 1) = „z trudem”; **druga szansa** przy odległości ≤ 2 |
| `Type` (`dictation=true`) | Dyktando | słuch → EN | przypomnienie | słowo | bez lektora zamienia się w wpisywanie |
| `Mcs` | Co znaczy to zdanie? | EN → PL | rozpoznanie | zdanie | 3 opcje |
| `Fill` | Uzupełnij lukę | zdanie z luką | rozpoznanie | zdanie | luka najchętniej na słowie z części |
| `Build` (`listen=false`) | Przetłumacz to zdanie | PL → EN (kafelki) | przypomnienie | zdanie | **druga szansa**, gdy słowa dobre, a kolejność zła |
| `Build` (`listen=true`) | Posłuchaj i ułóż | słuch → EN | przypomnienie | zdanie | bez lektora zamienia się w `Build` |
| `Speak` | Powiedz na głos | PL → mowa EN | przypomnienie | zdanie | wynik ≥ 0,8 zalicza, 2 próby; bez mikrofonu samoocena; błąd jest „miękki” |
| `Match` | Połącz pary | EN ↔ PL | rozpoznanie | każde słowo osobno | błąd nie zabiera serca; pierwsza próba dla słowa decyduje o zapisie |
| `Gq` | Quiz gramatyczny | — | rozpoznanie | pytanie | z wyjaśnieniem `why` |
| `GCard`, `GMist`, `GFun` | Karta / częsty błąd / ciekawostka | — | — | — | tylko do przeczytania |
| `SLine` | Linia historyjki | — | — | — | tylko do przeczytania, z lektorem |
| `Sq` | Pytanie do historyjki | — | rozpoznanie | — | błąd „miękki” |
| `PairEx` | Które słowo słyszysz? | słuch → wybór | rozpoznanie | — | trening wymowy, bez zapisu do pamięci |

`Ex.effort` (rozpoznanie / przypomnienie) i `Ex.code` (kod do dziennika) są zdefiniowane w `Exercises.kt`.

**Błąd „miękki”** (`soft = true`) nie zabiera serca, a zadanie nie wraca. Używamy go tam, gdzie błąd nie świadczy o niewiedzy (rozpoznawanie mowy, rozumienie historyjki).

## 4. Przebieg lekcji (`LessonController`)

```mermaid
stateDiagram-v2
    [*] --> Krok
    Krok --> Podpowiedź: prawie dobrze (pierwsza próba)
    Podpowiedź --> Odpowiedź: druga próba
    Krok --> Odpowiedź: submit()
    Krok --> Krok: cardNext() (karta)
    Odpowiedź --> Krok: next(), serca > 0
    Odpowiedź --> BrakSerc: next(), serca = 0
    Odpowiedź --> Wynik: wszystkie zaliczone
    BrakSerc --> [*]: restart / wyjście
    Wynik --> [*]: „Dalej” według planera
```

- **Serca**: 5 na lekcję. Twardy błąd zabiera serce, a zadanie trafia na koniec kolejki.
  - **Wyjątek: pierwsze spotkanie ze słowem** (brak w pamięci). Błąd to zgadywanie, więc serce zostaje. Zadanie wraca, a informacja zwrotna jest neutralna (fioletowa, „✨ Nowe! Zapamiętaj:”, przycisk „Zapamiętam”).
    Nie dotyczy zdań ani pytań gramatycznych: pojawiają się po poznaniu słów i reguły, więc błąd w nich jest prawdziwym sygnałem.
  - **Tryb bez serc** (ustawienie `hearts = false`): serca się nie zmniejszają i nie są wyświetlane.
- **Druga szansa**: przy wpisywaniu, gdy odpowiedź jest blisko (odległość edycyjna ≤ 2), pojawia się podpowiedź „Prawie! Podpowiedź: t _ _ _ e”.
  Przy układaniu zdania, gdy słowa są dobre, a kolejność zła, pojawia się „Dobre słowa, ale kolejność nie ta”. Poprawna druga próba daje ocenę „z trudem”.
- **Postęp** = poprawne / liczba kroków. Lekcja kończy się, gdy uczeń zaliczy wszystkie kroki albo skończy się kolejka.
- **Seria trafień**: komunikat przy 5, 8 i 12 poprawnych z rzędu.
- **Trafność** na ekranie wyniku = `kroki / (kroki + błędy)`.
- **Każda odpowiedź z kluczem** aktualizuje pamięć elementu i dziennik, potem zapisuje stan (`Memory.answer` + `Journal.record` + `Store.save`).
- **Ekran wyniku** proponuje kolejny krok według planera („Dalej: powtórka (12)”, „Dalej: Rodzina · Nowe słowa II”).

## 5. Pamięć elementów (`Memory`)

### Model elementu (`Mem`)

| Pole | Znaczenie |
|---|---|
| `b` | pudełko 0–7 |
| `due` | termin następnej powtórki (ms) |
| `last` | czas ostatniej odpowiedzi |
| `n`, `bad` | liczba odpowiedzi i błędów |
| `lastOk` | czy ostatnia odpowiedź była poprawna |
| `f` | pierwsze spotkanie (ms); 0 = element z zapisu sprzed v2 |

### Oceny i reguły (`Memory.answer(st, key, grade, effort, now)`)

```
INTERVAL_DAYS = [0, 1, 2, 4, 7, 15, 30, 60]     (indeks = pudełko)
RECOGNITION_CAP = 2

AGAIN (błąd):            b = b / 2,  due = teraz,  bad++
HARD  (z trudem):        b = max(b, 1),  due = teraz + INTERVAL[b]           (bez awansu)
GOOD  (dobrze):          jeśli b == 0 albo od OSTATNIEJ ODPOWIEDZI minęła ≥ połowa INTERVAL[b]:
                             b = b + 1, ale nie wyżej niż limit
                         due = teraz + INTERVAL[b]
limit = RECOGNITION_CAP dla ćwiczeń rozpoznania na słowach i zdaniach, inaczej 7
```

| Skąd ocena | Ocena |
|---|---|
| poprawna odpowiedź | GOOD |
| literówka (odległość 1) przy wpisywaniu | HARD |
| poprawna druga próba po podpowiedzi | HARD |
| błąd (także druga próba) | AGAIN |

Skutki:
- **Rozpoznanie nie utrwala na długo.** Po pudełku 2 słowo wraca w powtórce jako ćwiczenie przypominania (patrz ćwiczenie adaptacyjne). Rozpoznanie nigdy nie obniża wyższego pudełka.
- **Pytania gramatyczne** są wyłączone z limitu, bo nie mają jeszcze ćwiczeń produkcyjnych.
- **Po błędzie** poprawna odpowiedź w tej samej lekcji nie przywraca pudełka (warunek liczony od ostatniej odpowiedzi).
- **Powtarzanie w jednej sesji** nie wydłuża przerwy.

`Memory.mark(st, key, ok, now)` to skrót (GOOD/AGAIN, przypomnienie). `Memory.seed(...)` dodaje element bez nadpisywania istniejącego (test poziomujący).

### Szacowanie przypomnienia

`recall = 2^(−Δ/h)`, gdzie Δ to dni od ostatniej odpowiedzi, a `h` to interwał pudełka (dla pudełka 0 wynosi 0,3 dnia).
Jeśli ostatnia odpowiedź była błędna, `recall = 0,05`. Na tej podstawie:

| Siła | Warunek | Paski w UI |
|---|---|---|
| 0 nowe | brak w pamięci | — |
| 1 do powtórki | p < 0,3 | 1 |
| 2 słabnie | p ≥ 0,3 | 2 |
| 3 dobre | p ≥ 0,5 | 3 |
| 4 mocne | p ≥ 0,75 | 4 |

### Dobór ćwiczenia do siły (`adaptive`)

| Pudełko | Słowo | Zdanie |
|---|---|---|
| 0–1 | obrazek / wybór | ułóż (2/3) / wybierz zdanie |
| 2–3 | wpisz / dyktando | ze słuchu / luka |
| 4+ | wpisz (2/3) / dyktando | mów / ze słuchu |

Pytania gramatyczne zawsze jako quiz.

## 6. Dziennik i metryki (`Journal`)

Każda odpowiedź z kluczem trafia do:
- **dziennika** `AppState.log` (ostatnie 1000 wpisów): klucz, kod ćwiczenia, ocena, czy była to zaległa powtórka, pudełko przed odpowiedzią, czas;
- **statystyk dziennych** `AppState.days` (90 dni): odpowiedzi, poprawne, zaległe powtórki i ich trafność, nowe elementy.

**Zaległa powtórka** = element był zaległy (`due ≤ teraz`), a od ostatniej odpowiedzi minęło co najmniej 6 godzin (nie ta sama sesja). Tylko takie odpowiedzi mierzą retencję.

| Metryka | Funkcja | Gdzie widać | Cel |
|---|---|---|---|
| Trafność w zaległych powtórkach (7 dni) | `Journal.reviewAccuracy` | Profil → „Skuteczność nauki” (od 10 powtórek) | **80–90%** |
| Nowe elementy dziś | `Journal.newToday` | Profil, planer, okno lekcji | ≤ limit |
| Trafność wszystkich odpowiedzi | `Journal.accuracy` | (do analiz) | — |

Profil podpowiada: poniżej 80% zmniejsz limit nowych elementów, powyżej 90% możesz go zwiększyć.

## 7. Planer dnia (`Planner`)

Ekran główny ma jedną kartę **„Ucz się”**, a ekran wyniku przycisk **„Dalej”**. Obie korzystają z `Planner.recommend`:

| Warunek (po kolei) | Propozycja |
|---|---|
| zaległych powtórek ≥ 12 (`REVIEW_FIRST`) | **Powtórka** |
| nowe elementy dziś ≥ limit (`newPerDay`, domyślnie 30; 15/30/50 w Profilu) | powtórka, jeśli coś czeka; inaczej **odpoczynek** (proponujemy trening słuchu) |
| jest następna lekcja na ścieżce | **Lekcja** (z informacją, ile powtórek trafi do rozgrzewki) |
| poziom ukończony | powtórka albo „poziom ukończony” |

Limit jest **miękki**: na ścieżce dalej można otworzyć każdą lekcję. Okno lekcji słownej pokazuje wtedy uwagę o limicie.
Mniejsza karta „Powtórka dnia” pojawia się, gdy coś czeka, ale mniej niż próg.

## 8. Sesje treningowe (`SessionKind`)

| Sesja | Dobór elementów |
|---|---|
| Powtórka dnia | do 12 zaległych elementów (najsłabsze najpierw), uzupełnione do 8 najsłabszymi; ćwiczenia adaptacyjne |
| Poprawa błędów | do 12 elementów z ostatnią błędną odpowiedzią, najświeższe najpierw |
| Trening słuchu | 10 kroków: na zmianę dyktando słowa i zdanie ze słuchu z rozpoczętych części |
| Trening mówienia | 8 zdań do powiedzenia, z poznanych (≥ 5) albo z rozpoczętych części |
| Gramatyka mieszana | 10 pytań z części z ukończoną lekcją gramatyki (przeplatanie) |
| Trening wymowy | 12 losowych par minimalnych |
| Test poziomujący | patrz niżej |

### Test poziomujący (`PlacementTest`)

- **Wyszukiwanie połówkowe** części startowej w przedziale `[0, liczba części]`.
- Jedna próba = jedna część, 2 pytania: znaczenie słowa i pytanie gramatyczne. Obie dobre odpowiedzi oznaczają, że uczeń zna część (szukamy dalej). Błąd oznacza, że nie zna (szukamy wcześniej, a drugie pytanie pomijamy).
- Przy 22 częściach to 5–6 prób, czyli maksymalnie ok. 12 pytań. Szansa „przejścia na zgadywanie” w jednej próbie wynosi ok. 8%.
- Wynik: lekcje części przed startową są oznaczane jako ukończone, a ich **słowa i pytania gramatyczne trafiają do pamięci** w pudełku 2,
  z terminami rozłożonymi na 14 dni (`seedKnown`). Powtórki szybko zweryfikują, czy uczeń naprawdę je zna.
- Odpowiedzi w teście nie zmieniają pamięci elementów i nie zabierają serc.

## 9. Grywalizacja i nawyk

| Element | Reguła | Kod |
|---|---|---|
| XP za lekcję | 10 (powtórzenie ukończonej: 5) + 5 za bezbłędną | `LessonController.finish` |
| XP za sesję | 10 + 5 za bezbłędną | jw. |
| XP za test poziomujący | 10 | jw. |
| Cel dzienny | domyślnie 20 XP; komunikat przy przekroczeniu | `Streak.addXp` |
| Seria dni | +1, gdy pierwsze XP dnia przypada dzień po poprzednim (**niezależnie od celu dziennego**) | `Streak.addXp` |
| Ochrona serii | +1 co 7 dni serii (maks. 2); przy starcie każdy opuszczony dzień zużywa jedną ochronę; gdy ochron za mało, seria spada do 0 | `Streak.roll`, `Streak.addXp` |
| Dzień | dzień lokalny z `nowMillis + tzOffsetMillis` | `Store.today` |

## 10. Kierunki rozwoju

Zrobione w v2: dziennik odpowiedzi, waga ćwiczenia (limit rozpoznania), oceny, planer, limit nowego materiału, test poziomujący z zasiewaniem, ochrona serii, przeplatanie gramatyki, tryb bez serc.

Następne, w kolejności opłacalności ([12-roadmapa](12-roadmapa-i-dlug.md#etap-8-lepsza-nauka-i-treść)):

1. **Gramatyka do produkcji**: oznaczenie elementów gramatycznych w zdaniach (treść), luki gramatyczne, „znajdź błąd”, przekształcenia. Potem limit rozpoznania obejmie też pytania gramatyczne.
2. **„Częsty błąd” jako powracające ćwiczenie** („Które zdanie jest poprawne?”), a nie jednorazowa karta.
3. **Historyjki najpierw ze słuchu**, tekst po odsłonięciu.
4. **Sprawdziany działów** i opanowanie części (próg siły elementów), zanim pojawi się „Teraz potrafisz…”.
5. **Pamięć osobno dla umiejętności** (rozpoznanie, przypomnienie, słuch, mowa), po przejściu na bazę danych.
6. **Rejestr błędów typowych dla Polaków** (przedimki, -s, czasy, fałszywi przyjaciele) i ćwiczenia celowane.
7. **FSRS** zamiast pudełek, po zebraniu dziennika ([ADR-0005](adr/0005-powtorki-system-pudelek.md)).
8. **Plany lekcji jako dane** zamiast list w kodzie; typy ćwiczeń jako `enum` zamiast napisów.
