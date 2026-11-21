# 09. Konwencje kodu i testy

## 1. Styl kodu

- **Kotlin official code style** (`kotlin.code.style=official` w `gradle.properties`). Formatowanie: Android Studio → *Reformat Code*.
  Docelowo ktlint albo Spotless w CI.
- **Język**: identyfikatory po angielsku; komentarze i KDoc po polsku (tak jak dziś); teksty UI po polsku, w zasobach ([08](08-ui-i-design-system.md#7-teksty-i-tłumaczenia)).
- **Długość linii**: do 140 znaków. Obecny kod ma dłuższe linie w Composable; łamiemy je przy okazji zmian.
- **Nazwy w modelu treści**: krótkie klucze JSON (`o`, `q`, `mist`, `sent`) zostają ze względu na rozmiar i zgodność, ale **w nowym kodzie Kotlin używamy opisowych nazw** i mapujemy przez `@SerialName`:
  ```kotlin
  @Serializable data class Quiz(@SerialName("q") val question: String, @SerialName("o") val options: List<String>, val why: String = "")
  ```
- **Słowa kluczowe Kotlina jako nazwy pól JSON** (`fun`, `in`, `is`, `object`) zawsze przez `@SerialName`. Tak powstał błąd kompilacji z polem `fun` → `funFact`.

## 2. Struktura pakietów

Obecna struktura jest opisana w [02-architektura](02-architektura.md#struktura). Docelowo:

```
pl.lisio.app
├─ di/                 AppGraph
├─ domain/
│  ├─ content/         modele domenowe treści (ItemId, Unit, Lesson…)
│  ├─ lesson/          LessonEngine, LessonPlanner, ExerciseKind, AnswerChecker
│  ├─ memory/          Scheduler, LeitnerScheduler, ItemMemory
│  └─ progress/        Gamification (XP, seria, cel)
├─ data/
│  ├─ content/         DTO JSON, BundledContentRepository
│  ├─ progress/        ProgressRepository, migracje
│  ├─ settings/
│  └─ ai/              AiRepository, ProxyAiRepository
├─ designsystem/       Theme, kolory, komponenty
├─ feature/
│  ├─ home/  lesson/  practice/  grammar/  words/  profile/  ai/
│     └─ XxxScreen.kt, XxxViewModel.kt, XxxUiState.kt
└─ platform/           interfejsy usług
```

## 3. Zasady pisania kodu

| Zasada | Dlaczego |
|---|---|
| **Nie łap `Exception` po cichu.** Dziś w kodzie jest 13 bloków `catch (Exception)`, wiele pustych. Łap konkretne wyjątki; jeśli musisz złapać wszystko, zaloguj (`println` w debug, docelowo `Logger`) i obsłuż stan | Ciche błędy ukryły np. potencjalną utratę postępu w `Store.load()` |
| **Nie łap `CancellationException`** w korutynach (przy `catch (e: Exception)` rzucaj ją dalej) | Inaczej anulowanie zakresu nie działa |
| **Czas tylko przez `PlatformServices.nowMillis()` / `Clock`**, nigdy `System.currentTimeMillis()` w kodzie wspólnym | Testowalność, spójność dni lokalnych |
| **Losowość przez wstrzyknięty `Random`** | Deterministyczne testy generatora lekcji |
| **`expect/actual` tylko dla rzeczy, które muszą być Composable albo stałe kompilacji**; usługi przez interfejsy | Łatwiejsze podróbki w testach |
| **Stan UI niemutowalny** w nowym kodzie (`data class` + `copy`, `StateFlow`) | [02](02-architektura.md#wzorzec-prezentacji-jednokierunkowy-przepływ-danych-udf) |
| **Bez logiki nauki w Composable.** Composable decyduje, *jak* pokazać; ViewModel i domena decydują, *co* | Testowalność reguł |
| **Typy zamiast napisów** (`enum`/`sealed`), np. `ExerciseKind.Pick` zamiast `"pick"` | Literówka = błąd kompilacji |
| **Publiczne API domeny ma KDoc** (1–2 zdania: co i po co) | Wiki nie zastąpi dokumentacji przy kodzie |

## 4. Testy

### Piramida

| Poziom | Co | Gdzie | Narzędzia | Cel pokrycia |
|---|---|---|---|---|
| Jednostkowe domeny | `Memory`/`Scheduler`, `normAnswer`, `speechScore`, `parseRich`, `ExerciseFactory`/`LessonPlanner`, `LessonEngine`, XP i seria | `commonTest` | `kotlin.test` | ≥ 80% linii domeny |
| Treść | walidacja każdego pakietu ([03](03-tresc-kursu.md#44-walidacja)) | `commonTest` | `kotlin.test` + wczytanie JSON | 100% pakietów |
| Migracje | zapisany JSON starej wersji → nowa | `commonTest` | `kotlin.test` | każda migracja |
| ViewModele | zdarzenie → stan | `commonTest` | `kotlinx-coroutines-test`, podróbki repozytoriów | kluczowe przepływy (lekcja, sesja) |
| UI | wybrane ekrany: lekcja, wynik | `androidInstrumentedTest` albo testy Compose Multiplatform | `compose.uiTest` | ścieżki krytyczne |
| Ręczne | iOS, mikrofon, powiadomienia, TTS | urządzenia | lista kontrolna z [10](10-build-i-wydanie.md#6-lista-kontrolna-wydania) | przed każdym wydaniem |

Obecnie (32 testy):
- [`LogicTest.kt`](../composeApp/src/commonTest/kotlin/pl/lisio/app/LogicTest.kt) (5): normalizacja, tokeny, ocena mowy, pudełka, parser HTML;
- [`EngineV2Test.kt`](../composeApp/src/commonTest/kotlin/pl/lisio/app/EngineV2Test.kt) (24): oceny i limit rozpoznania, zapis stanu (też w formacie sprzed v2), dziennik, seria i ochrona serii, planer, test poziomujący, nowe słowa i przeplatanie w generatorze (na sztucznym kursie);
- [`CourseContentTest.kt`](../composeApp/src/androidUnitTest/kotlin/pl/lisio/app/CourseContentTest.kt) (3, JVM): generator na prawdziwym `a1.json` (każda lekcja każdej części, 5 ziaren losowości; opcje zawierają poprawną odpowiedź), pytania testu poziomującego, sesje treningowe.

### Najważniejsze brakujące testy (w tej kolejności)

1. **Pełna walidacja schematu `a1.json`** (reguły z [03](03-tresc-kursu.md#44-walidacja)): unikalność, `story.q.at`, mówiący, dozwolony HTML.
2. **`LessonController`/`LessonEngine`**: serca, pierwsze spotkanie bez kary, powrót błędnego zadania, błędy miękkie, zakończenie, test poziomujący w lekcji. Dziś niemożliwe bez Compose; wymaga wydzielenia `LessonEngine` ([02](02-architektura.md#silnik-lekcji-jako-czysta-maszyna-stanów)).
3. **Granice doby i strefy czasowe** w `Streak` (zmiana czasu, podróż).

### Konwencje testów

- Nazwa testu opisuje zachowanie: `@Test fun wrongAnswerReturnsExerciseToEndOfQueue()`.
- Jeden test, jedno zachowanie; struktura *given / when / then* (komentarzami, jeśli test jest dłuższy niż 10 linii).
- Podróbki (`FakePlatformServices`, `FakeClock`, `InMemoryKeyValueStore`) w `commonTest/.../fakes/`, współdzielone.
- Bez `Thread.sleep` i bez prawdziwego czasu; czas przesuwamy ręcznie przez `FakeClock`.

Uruchomienie: `./gradlew :composeApp:testDebugUnitTest` (szczegóły środowiska w [10](10-build-i-wydanie.md)).

## 5. Git i przepływ pracy

> Projekt **nie jest jeszcze repozytorium git**. Pierwszy krok: `git init`, commit stanu obecnego, repozytorium prywatne na GitHubie.
> `.gitignore` jest gotowy (wyklucza `build/`, `.gradle/`, `local.properties`, `.idea/`, `.kotlin/`).
> Plik `LisAngielski-kmp.zip` w katalogu głównym to paczka źródłowa projektu: do usunięcia albo do archiwum poza repozytorium.

- **Gałęzie**: `main` zawsze się buduje i przechodzi testy. Praca na gałęziach `feat/…`, `fix/…`, `content/…`, `docs/…`, `refactor/…`.
- **Commity**: Conventional Commits po polsku albo angielsku, ale konsekwentnie, np. `feat(lesson): serca odnawiają się po powtórce`, `content(a1): poprawki w części Rodzina`, `fix(store): migracja nie zeruje postępu`.
- **Jeden commit = jedna logiczna zmiana.** Zmiany treści oddzielnie od zmian kodu.
- **Pull request** (nawet przy jednej osobie, bo uruchamia CI) z opisem: co, dlaczego, jak sprawdzone.

## 6. Definicja ukończenia (Definition of Done)

Zmiana jest gotowa, gdy:

- [ ] kompiluje się (`assembleDebug`) i przechodzą testy (`testDebugUnitTest`),
- [ ] nowa logika domeny ma testy,
- [ ] zmiana treści przechodzi walidację,
- [ ] zmiana kształtu zapisu ma migrację i test migracji,
- [ ] nowe teksty UI są w zasobach,
- [ ] sprawdzona ręcznie na Androidzie (emulator albo telefon); iOS, gdy dotyka kodu platformowego iOS,
- [ ] wiki i ADR zaktualizowane, jeśli zmiana unieważnia opis.
