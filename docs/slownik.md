# Słownik pojęć

Wspólny język projektu. W kodzie używamy nazw z kolumny „W kodzie”, a w UI i rozmowie nazw polskich.

| Pojęcie | W kodzie | Znaczenie |
|---|---|---|
| **Poziom** | `level`, `LEVELS` | Poziom CEFR (A1–C2). Jeden poziom = jeden pakiet treści |
| **Dział** | `CourseUnit.sec` | Grupa części na ścieżce, np. „A1.2 · Mój świat” |
| **Część** | `CourseUnit`, `ui` (indeks) | Tematyczna jednostka kursu („Rodzina”), ma 6 lekcji |
| **Lekcja** | `lesson` (0–5) | Jedna z 6 lekcji części: gramatyka, nowe słowa I i II, zdania, powtórka, historyjka |
| **Sesja (treningowa)** | `SessionKind` | Ćwiczenia spoza ścieżki: powtórka dnia, błędy, słuch, mówienie, gramatyka, wymowa |
| **Krok** | `Ex` | Pojedynczy element lekcji: ćwiczenie albo karta do przeczytania |
| **Ćwiczenie** | `Ex.Pick`, `Ex.Type`, … | Krok sprawdzający odpowiedź |
| **Karta** | `Ex.GCard`, `GMist`, `GFun`, `SLine` | Krok tylko do przeczytania (`isCard`) |
| **Element (pamięci)** | klucz `w\|…`, `s\|…`, `g\|…` | Słowo, zdanie albo pytanie gramatyczne, którego zapamiętanie śledzimy |
| **Pudełko** | `Mem.b` | Poziom utrwalenia elementu 0–7. Wyższe pudełko = dłuższa przerwa do powtórki |
| **Ocena odpowiedzi** | `Grade` | AGAIN (błąd), HARD (poprawnie z trudem: literówka, druga próba), GOOD (poprawnie) |
| **Rozpoznanie / przypomnienie** | `Effort`, `Ex.effort` | Wybór z podanych opcji / samodzielne odtworzenie (wpisz, dyktando, ułóż, mów) |
| **Limit rozpoznania** | `Memory.RECOGNITION_CAP` | Samo rozpoznanie podnosi słowo lub zdanie najwyżej do pudełka 2 |
| **Pierwsze spotkanie (pretest)** | `Feedback.firstTime` | Odpowiedź na słowo bez historii; błąd to zgadywanie, więc nie zabiera serca |
| **Druga szansa** | `hint` w `TypeEx`/`BuildEx` | Podpowiedź i jeszcze jedna próba przy prawie dobrej odpowiedzi |
| **Zaległa powtórka** | `AnswerOutcome.wasReview` | Odpowiedź na element, którego termin minął, co najmniej 6 h po poprzedniej odpowiedzi; mierzy retencję |
| **Dziennik odpowiedzi** | `AppState.log`, `Journal` | Ostatnie 1000 odpowiedzi + statystyki dzienne (`AppState.days`) |
| **Trafność w powtórkach** | `Journal.reviewAccuracy` | Odsetek dobrych odpowiedzi na zaległe powtórki z 7 dni; cel 80–90% |
| **Planer dnia** | `Planner`, `Plan` | Wybiera następny krok: powtórka → lekcja, z limitem nowego materiału |
| **Limit nowych elementów** | `AppState.newPerDay` | Miękki dzienny limit nowych słów, zdań i pytań (15/30/50) |
| **Ochrona serii** | `AppState.freezes`, `Streak` | Zdobywana co 7 dni serii (maks. 2); ratuje serię za opuszczony dzień |
| **Tryb bez serc** | `AppState.hearts = false` | Błędy nie zabierają serc i nie przerywają lekcji |
| **Termin powtórki** | `Mem.due` | Chwila, od której element jest „do powtórki” |
| **Siła** | `Memory.strength` | 0–4, wyliczana z prawdopodobieństwa przypomnienia; paski w słowniku |
| **Rozgrzewka** | `ExerciseFactory.warmUp` | Do 3 zaległych powtórek z innych części na początku lekcji słownej |
| **Ćwiczenie adaptacyjne** | `ExerciseFactory.adaptive` | Typ ćwiczenia dobrany do pudełka elementu (rozpoznanie → przypomnienie) |
| **Serca** | `LessonController.hearts` | 5 na lekcję; twardy błąd zabiera serce |
| **Błąd miękki** | `submit(soft = true)` | Błąd, który nie zabiera serca, a zadanie nie wraca (mowa, historyjka) |
| **XP** | `AppState.xp` | Punkty doświadczenia za lekcje i sesje |
| **Cel dzienny** | `AppState.goal` | Liczba XP do zdobycia dziennie (domyślnie 20) |
| **Seria** | `AppState.streak` | Liczba kolejnych dni z co najmniej jedną ukończoną lekcją lub sesją |
| **Test poziomujący** | `SessionKind.PLACEMENT`, `PlacementTest` | Wyszukiwanie połówkowe części startowej (ok. 10–12 pytań); pominięte części trafiają do powtórek |
| **Can-do** („Teraz potrafisz…”) | `CourseUnit.cando` | Umiejętności po ukończeniu części, w stylu deskryptorów CEFR |
| **Scenka** | `CourseUnit.role`, `ChatScreen` | Rozmowa z AI w określonej sytuacji |
| **Napisz o sobie** | `CourseUnit.write`, `WriteScreen` | Krótkie zadanie pisemne, opcjonalnie poprawiane przez AI |
| **Skojarzenie** | `Prompts.mnemonic` | Generowany przez AI sposób na zapamiętanie słowa |
| **Pary minimalne** | `Course.pairs` | Pary słów różniące się jednym dźwiękiem (ship/sheep), do treningu wymowy |
| **Tryb testowy** | `AppState.unlockAll` | Wszystkie lekcje odblokowane (dla autora i testów) |
| **Usługi platformowe** | `PlatformServices` | Lektor, mowa, zapis, przypomnienia, dźwięk, czas, dostarczane przez Android/iOS |
| **Pakiet treści** | `Course` (plik JSON) | Treść jednego poziomu |
| **Stabilne ID** | (docelowo) `id` | Trwały identyfikator elementu treści, niezależny od jego pozycji ([ADR-0004](adr/0004-stabilne-id-tresci.md)) |
| **Serwer pośredniczący** | (docelowo) `:server` | Serwer Lisio, który trzyma klucz API i polecenia ([ADR-0006](adr/0006-serwer-posredniczacy-ai.md)) |
| **CEFR** | — | Europejski system opisu kształcenia językowego, poziomy A1–C2 |
