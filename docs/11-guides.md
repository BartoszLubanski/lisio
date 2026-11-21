# 11. Poradniki

Instrukcje krok po kroku dla najczęstszych zmian. Opisują **stan obecny kodu**. Po refaktoryzacji z [02](02-architektura.md#4-plan-dojścia-kolejność-ma-znaczenie) zaktualizuj odpowiedni poradnik.

---

## Nowa część kursu (w istniejącym poziomie)

1. Otwórz [`a1.json`](../composeApp/src/commonMain/composeResources/files/a1.json) i dodaj obiekt do `units` w odpowiednim miejscu.
   - ⚠️ **Dopóki nie ma stabilnych ID** ([ADR-0004](adr/0004-stabilne-id-tresci.md)): dodawaj nowe części **tylko na końcu**. Wstawienie w środek przesuwa indeksy kolejnych części i miesza postęp użytkowników (`w|A1|<część>|…`).
2. Wypełnij wszystkie pola według schematu z [03-tresc-kursu](03-tresc-kursu.md#2-schemat-stan-obecny): 10 słów (≥ 4 z emoji), 10 zdań, 3–4 karty, błąd, ciekawostka, 6–7 pytań (`o[0]` poprawna), historyjka, 2 can-do, scenka i zadanie pisemne.
3. Jeśli część zaczyna nowy dział, ustaw `sec`.
4. Sprawdź reguły redakcyjne ([03 §3](03-tresc-kursu.md#3-zasady-redakcyjne)).
5. Uruchom testy (gdy będzie test walidacji treści, wyłapie błędy strukturalne).
6. Uruchom aplikację z trybem testowym i przejdź **wszystkie 6 lekcji** nowej części. Zwróć uwagę na kafelki w „ułóż zdanie” i luki w „uzupełnij”, bo są generowane automatycznie.

## Poprawka w istniejącej treści

- **Literówka / lepsze tłumaczenie**: zmień tekst, kolejności nie ruszaj. Postęp zostaje.
- **Zamiana słowa na inne**: dziś postęp starego słowa przejdzie na nowe (ten sam indeks). Na A1 przed wydaniem to akceptowalne; po wydaniu tylko ze stabilnymi ID.
- **Usunięcie elementu**: dziś przesuwa indeksy kolejnych elementów w części. Zamiast usuwać, podmień treść.

## Nowy poziom (np. A2)

Dziś wymaga to kilku zmian w kodzie, bo aplikacja zakłada jeden kurs:

1. Dodaj plik `composeResources/files/a2.json` w tym samym formacie, z `"level": "A2"`.
2. `App.kt`: wczytaj kursy do mapy `Map<String, Course>` zamiast jednego `course` (np. leniwie, przy zmianie poziomu).
3. `AppController`: przyjmij mapę kursów; `course` zwraca `courses[st.level]`; `factory()` używa bieżącego kursu (dziś domyślnie `courseA1`).
4. `LEVELS`: ustaw `ready = true` dla nowego poziomu.
5. Sprawdź teksty zakładające A1 (np. „Znasz cały poziom A1!” w `LessonController.finish`).
6. Klucze pamięci i ukończenia zawierają poziom (`w|A2|…`, `A2|…`), więc postęp poziomów jest rozdzielony bez zmian.

Docelowo zajmie się tym `ContentRepository` ([03 §4.5](03-tresc-kursu.md#45-kolejne-poziomy-i-rozmiar-aplikacji)).

## Nowy typ ćwiczenia

Przykład: „Wybierz, czego brakuje na obrazku”.

1. **Model**: dodaj klasę do `sealed class Ex` w [`logic/Exercises.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/logic/Exercises.kt). Jeśli ćwiczenie sprawdza wiedzę o elemencie, nadpisz `key` (klucz pamięci) i `tag`.
   Dopisz gałąź w `Ex.code` (kod do dziennika) i, jeśli to ćwiczenie przypominania, w `Ex.effort` (domyślnie rozpoznanie, czyli limit pudełka 2, [04 §5](04-silnik-nauki.md#5-pamięć-elementów-memory)).
2. **Generowanie**: w `ExerciseFactory` dodaj gałąź tworzącą ćwiczenie (np. nowy kod w `word()`/`sentence()`) i użyj go w planie lekcji (`plans`) albo w `adaptive()`.
   Pamiętaj o wariancie zastępczym, gdy brakuje danych albo usługi (jak `pick` → `mc` bez emoji).
3. **Widok**: w [`ui/LessonScreen.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/LessonScreen.kt) dodaj gałąź w `ExerciseView` (`when (ex)`) i Composable `XxxEx(app, lc, ex, footer, locked)`.
   - Ustaw `footer.onCheck` i wołaj `lc.submit(ok, answer = …, why = …)`.
   - Poprawnie, ale z trudem (literówka, druga próba) → `grade = Grade.HARD`.
   - Prawie dobrze przy pierwszej próbie → rozważ drugą szansę (podpowiedź zamiast `submit`), jak w `TypeEx`/`BuildEx`.
   - Błąd niewynikający z niewiedzy → `soft = true`.
   - Jeśli ćwiczenie ma lektora przy starcie, dodaj gałąź w bloku automatycznego odtwarzania (`is Ex.Mc -> tts.speak(...)`).
4. **Test**: przypadek w teście generatora (ćwiczenie powstaje, opcje zawierają poprawną odpowiedź).
5. **Wiki**: dopisz wiersz w [04 §3](04-silnik-nauki.md#3-typy-kroków-ex).

## Nowy ekran

1. Dodaj trasę do `sealed class Screen` w [`ui/AppController.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/AppController.kt) (z parametrami, np. `data class Quiz(val unit: Int)`).
2. Dodaj gałąź w `Root()` w [`App.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/App.kt).
3. Utwórz `XxxScreen` w nowym pliku w `ui/`. Przejście: `app.screen = Screen.Xxx(...)`, powrót: `app.goHome()`.
4. Przycisk „wstecz” na Androidzie działa automatycznie (`PlatformBackHandler` wraca do `Home`).
5. **Zalecane już teraz** (przygotowanie pod [02 §2](02-architektura.md#2-architektura-docelowa)): niech `XxxScreen` przyjmuje stan i lambdy, a nie `AppController`.
   Owiń go cienkim `XxxRoute(app)`, który mapuje `app` na stan. Wtedy możesz zrobić `@Preview`.

## Nowa usługa platformowa

Przykład: wibracje po odpowiedzi.

1. Interfejs w [`platform/Platform.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/platform/Platform.kt):
   ```kotlin
   interface Haptics { val available: Boolean; fun success(); fun error() }
   ```
2. Pole `val haptics: Haptics` w `PlatformServices`.
3. Android: implementacja w [`AndroidServices.kt`](../composeApp/src/androidMain/kotlin/pl/lisio/app/AndroidServices.kt) (`Vibrator`/`VibratorManager`, uprawnienie `VIBRATE` w manifeście).
4. iOS: implementacja w [`IosServices.kt`](../composeApp/src/iosMain/kotlin/pl/lisio/app/IosServices.kt) (`UINotificationFeedbackGenerator`) albo `object : Haptics { override val available = false … }`.
5. Użycie w kodzie wspólnym zawsze z `if (platform.haptics.available && st.<ustawienie>)` i ustawieniem do wyłączenia w Profilu.
6. Dopisz usługę do tabeli w [07 §1](07-platformy.md#1-kontrakt-platformservices).

## Nowe polecenie AI

Dziś (bez serwera):

1. Funkcja w `object Prompts` w [`ai/Claude.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ai/Claude.kt) zwracająca polecenie systemowe. Zasady w [06 §5](06-ai.md#5-zasady-pisania-poleceń).
2. Wywołanie w ekranie: `scope.launch { try { app.ai.send(Prompts.xxx(...), listOf(ChatMsg("user", tekst)), maxTokens) } catch (e: AiException) { … } }`.
3. Zawsze sprawdź `app.ai.configured` i pokaż podpowiedź, gdy klucza brak.
4. Dodaj 5–10 przypadków do zestawu ewaluacyjnego ([06 §6](06-ai.md#6-ewaluacja)).

Po wdrożeniu serwera polecenie dodaje się na serwerze jako nowy endpoint, a aplikacja dostaje tylko metodę w `AiRepository`.

## Zmiana kształtu zapisanego stanu (`AppState`)

1. **Nowe pole z wartością domyślną**: bezpieczne, bo `ignoreUnknownKeys` i wartości domyślne obsłużą stary zapis.
2. **Zmiana nazwy, typu albo znaczenia pola**: wymaga migracji ([05 §4](05-dane-i-stan.md#4-migracje)). Do czasu wprowadzenia `schemaVersion` **nie rób takich zmian**, bo `Store.load()` przy błędzie po cichu zeruje stan.
3. Dopisz test: zapisany JSON starej wersji wczytuje się poprawnie.
