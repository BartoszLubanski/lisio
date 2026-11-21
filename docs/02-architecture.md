# 02. Architektura

Ten dokument opisuje, **jak jest dziś**, **co w tym nie skaluje się** i **do czego dążymy**, wraz z kolejnością zmian.
Decyzje stojące za architekturą są w [ADR](adr/README.md).

---

## 1. Stan obecny

### Stos technologiczny

| Obszar | Technologia | Wersja |
|---|---|---|
| Język | Kotlin Multiplatform | 2.1.0 |
| UI | Compose Multiplatform (Material 3) | 1.7.3 |
| Serializacja | kotlinx.serialization (JSON) | 1.7.3 |
| Współbieżność | kotlinx.coroutines | 1.9.0 |
| HTTP | Ktor Client (OkHttp na Androidzie, Darwin na iOS) | 3.0.3 |
| Build | Gradle 8.10.2, AGP 8.7.3, katalog wersji `gradle/libs.versions.toml` | |
| Android | minSdk 26, targetSdk/compileSdk 35, JVM 17 | |
| iOS | iosX64, iosArm64, iosSimulatorArm64; statyczny framework `ComposeApp` | |
| Desktop (planowany) | `jvm("desktop")`, instalatory z `compose.desktop` | etap 2 |
| Web (planowany) | `wasmJs { browser() }`, Compose na Wasm (beta) | etap 4 |

Wersje Kotlina i Compose są kilka wydań za aktualnymi. Aktualizacja to pierwszy krok etapu 1 i warunek desktopu oraz webu ([ADR-0010](adr/0010-platformy-docelowe.md)).

Wersje są w [`gradle/libs.versions.toml`](../gradle/libs.versions.toml).

### Struktura

Jeden moduł Gradle `:composeApp`, ok. 3300 linii Kotlina.

```
composeApp/src/
├─ commonMain/
│  ├─ composeResources/files/a1.json      treść kursu A1 (ok. 112 KB)
│  └─ kotlin/pl/lisio/app/
│     ├─ App.kt                 wejście: wczytanie kursu, główny przełącznik ekranów, toast
│     ├─ model/Course.kt        modele treści (@Serializable)
│     ├─ data/AppState.kt       AppState (cały postęp) + Store (zapis, XP, seria)
│     ├─ logic/Exercises.kt     Ex (typy kroków) + ExerciseFactory (lekcje, sesje, test)
│     ├─ logic/Memory.kt        rozłożone powtórki (pudełka, oceny, limit rozpoznania)
│     ├─ logic/Journal.kt       dziennik odpowiedzi i metryki skuteczności
│     ├─ logic/Planner.kt       planer dnia („Ucz się”)
│     ├─ logic/Placement.kt     adaptacyjny test poziomujący
│     ├─ logic/Streak.kt        seria, cel dnia, ochrona serii
│     ├─ logic/Text.kt          normalizacja odpowiedzi, ocena mowy, parser HTML treści
│     ├─ ai/Claude.kt           klient Messages API + gotowe polecenia (Prompts)
│     ├─ platform/              interfejsy usług systemowych (PlatformServices, Tts, ...)
│     └─ ui/                    AppController, LessonController, ekrany, komponenty, motyw
├─ androidMain/                 MainActivity, AndroidServices, ReminderReceiver
├─ iosMain/                     MainViewController, IosServices
└─ commonTest/                  LogicTest
iosApp/iosApp/                  pliki Swift (bez projektu Xcode)
```

### Przepływ w uproszczeniu

```mermaid
flowchart TD
    MA[MainActivity / MainViewController] -->|PlatformServices| App
    App -->|Res.readBytes a1.json| Course
    App --> AC[AppController]
    AC --> Store[Store / AppState]
    AC --> AI[ClaudeClient]
    AC -->|startLesson / startSession| EF[ExerciseFactory]
    EF --> Mem[Memory]
    AC --> LC[LessonController]
    LC -->|mark| Mem
    LC -->|save, addXp| Store
    Screens[Ekrany Compose] -->|czytają i wołają| AC
    Screens --> LC
```

- **`AppController`** ([plik](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/AppController.kt)) spina wszystko: kurs, `Store`, klienta AI, usługi platformy, nawigację (`Screen`, `Tab`), toast, liczniki postępu i start lekcji.
- **`LessonController`** ([plik](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/LessonController.kt)) to silnik jednej lekcji: kolejka kroków, serca, powrót błędnych zadań, zapis do pamięci, XP i przejście na ekran wyniku.
- **Stan Compose** to pola `mutableStateOf` w kontrolerach. `Store.version` to licznik, który wymusza odświeżenie po zmianie `AppState`.
- **Nawigacja** to `sealed class Screen` w jednym `when` w `App.kt`, bez stosu ekranów.
- **DI** jest ręczne: `PlatformServices` trafia do `App()` z platformy, resztę tworzy `AppController`.

### Co jest dobre i zostaje

- ✅ **Cały kod wspólny**, a różnice platform są schowane za jednym interfejsem `PlatformServices` ([ADR-0003](adr/0003-uslugi-platformowe.md)).
- ✅ **Treść jako dane** (JSON), więc nowy poziom nie wymaga nowego kodu ([ADR-0002](adr/0002-tresc-jako-zasoby-json.md)).
- ✅ **Czysta logika w `logic/`**: `Memory`, `Text` i częściowo `ExerciseFactory` nie zależą od UI i dają się testować.
- ✅ **Wstrzykiwany czas** (`nowMillis()`, `tzOffsetMillis()`) i losowość (`Random` w `ExerciseFactory`), więc testy mogą być deterministyczne.
- ✅ **Prostota**: brak frameworków, które trzeba znać, żeby zrozumieć kod.

### Co nie skaluje się

| # | Problem | Skutek | Gdzie |
|---|---|---|---|
| A1 | **Klucze postępu oparte na pozycji** (`w\|A1\|3\|7` = 8. słowo 4. części) | Wstawienie lub przestawienie słowa w JSON przypisuje postęp do innego słowa | `Memory.keyWord`, `st.done` |
| A2 | **`AppController` robi wszystko** | Każdy ekran zależy od całej aplikacji. Trudno testować i robić podglądy (`@Preview`) | `ui/AppController.kt` |
| A3 | **Silnik lekcji zmieszany z UI i nawigacją** | `LessonController` ustawia `app.screen`, gra dźwięki, zapisuje stan. Reguł lekcji nie da się przetestować bez Compose | `ui/LessonController.kt` |
| A4 | **Mutowalny `AppState` + licznik `version`** | Zmiana pola bez `save()` nie odświeży UI. Brak atomowości i łatwo o niespójność | `data/AppState.kt` |
| A5 | **Zapis całego stanu jako jeden JSON przy każdej odpowiedzi** | Przy C1–C2 (tysiące elementów) zapis będzie wolny. Brak historii odpowiedzi | `Store.save()` |
| A6 | **Brak wersjonowania i migracji stanu** | Zmiana kształtu `AppState` może po cichu wyzerować postęp (`catch → AppState()`) | `Store.load()` |
| A7 | **Klucz API w aplikacji** | Nie do przyjęcia w sklepie ([06-ai](06-ai.md)); AI jest odłożone, więc w wydaniu ukrywamy je przełącznikiem | `ai/Claude.kt` |
| A11 | **Synchroniczny dostęp do danych** | SQLDelight w przeglądarce działa tylko asynchronicznie, więc obecny `Store` blokuje web | `data/AppState.kt` |
| A8 | **Teksty UI wpisane w kod** | Brak możliwości tłumaczenia. Trudniej o spójność | `ui/*.kt` |
| A9 | **Typy ćwiczeń jako napisy** (`"pick"`, `"mc"`, `"dict"`) | Literówka kompiluje się bez błędu | `ExerciseFactory.plans` |
| A10 | **Utrata stanu przy zabiciu procesu** | Android może zabić aplikację w tle i trwająca lekcja przepada | `App.kt` (`remember`) |

---

## 2. Architektura docelowa

### Zasada przewodnia

**Trzy warstwy i zależności tylko w dół.** Domena nie wie nic o Compose, platformie ani formacie zapisu.

```mermaid
flowchart TB
    subgraph presentation [Prezentacja: Compose]
        Screens[Ekrany: bezstanowe Composable] --> VM[ViewModel: UiState + onEvent]
    end
    subgraph domain [Domena: czysty Kotlin]
        Engine[LessonEngine]
        Planner[LessonPlanner]
        SRS[Scheduler: powtórki]
        Check[AnswerChecker]
        Rules[Gamification: XP, seria, cel]
    end
    subgraph data [Dane]
        CR[ContentRepository]
        PR[ProgressRepository]
        SR[SettingsRepository]
        AR[AiRepository]
    end
    subgraph platform [Platforma]
        PS[PlatformServices: Tts, SpeechInput, Reminders, Clock, Storage]
    end
    VM --> domain
    VM --> data
    domain --> data
    data --> PS
    AR -->|HTTPS| Proxy[(Serwer pośredniczący AI)]
```

### Warstwy i odpowiedzialności

| Warstwa | Pakiet | Zawiera | Nie może |
|---|---|---|---|
| **Domena** | `pl.lisio.app.domain` | Modele domenowe (`ItemId`, `ItemMemory`, `LessonPlan`, `Exercise`), `LessonEngine` (maszyna stanów lekcji), `LessonPlanner` (dzisiejsze `ExerciseFactory`), `Scheduler` (dzisiejsze `Memory`), `AnswerChecker`, reguły XP i serii | importować `androidx.compose.*`, `io.ktor.*`, `platform.*`; czytać zegara inaczej niż przez `Clock` |
| **Dane** | `pl.lisio.app.data` | Repozytoria (interfejs + implementacja), DTO treści (`@Serializable`), migracje stanu, klient AI | znać ekrany i ViewModele |
| **Prezentacja** | `pl.lisio.app.feature.<nazwa>` | `XxxScreen` (Composable), `XxxViewModel`, `XxxUiState`, `XxxEvent` | zawierać reguł nauki (np. ile XP za lekcję) |
| **Design system** | `pl.lisio.app.designsystem` | Motyw, kolory, typografia, komponenty (`Btn3D`, `OptionCard`, ...) | zależeć od funkcji aplikacji |
| **Platforma** | `pl.lisio.app.platform` + `androidMain`/`iosMain` | Interfejsy usług i ich implementacje | zawierać logiki aplikacji |
| **Kompozycja** | `pl.lisio.app.di` | `AppGraph`, czyli tworzenie i łączenie zależności | — |

### Wzorzec prezentacji: jednokierunkowy przepływ danych (UDF)

```kotlin
// feature/lesson/LessonViewModel.kt
data class LessonUiState(
    val step: ExerciseUi,
    val progress: Float,
    val hearts: Int,
    val feedback: FeedbackUi?,
)

sealed interface LessonEvent {
    data class Answer(val value: AnswerInput) : LessonEvent
    data object Continue : LessonEvent
    data object Quit : LessonEvent
}

class LessonViewModel(
    private val engine: LessonEngine,
    private val progress: ProgressRepository,
    private val effects: LessonEffects,      // dźwięk, lektor: wstrzykiwane, łatwe do podmiany w testach
) : ViewModel() {
    val state: StateFlow<LessonUiState> = ...
    fun onEvent(e: LessonEvent) { ... }
}

// feature/lesson/LessonScreen.kt
@Composable
fun LessonScreen(state: LessonUiState, onEvent: (LessonEvent) -> Unit) { ... }   // bez dostępu do AppController
```

- **Stan jest niemutowalny** (`data class` + `copy`). Źródłem prawdy jest `StateFlow` w ViewModelu albo `Flow` z repozytorium.
- **Composable dostają stan i lambdę**, a nie kontroler. Dzięki temu działają `@Preview` i testy UI na sztucznym stanie.
- **ViewModel** z `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose` (wersja KMP od JetBrains) przeżywa zmianę konfiguracji. Przy zabiciu procesu stan odtwarzamy z `SavedStateHandle` albo z repozytorium.
- **Efekty jednorazowe** (toast, nawigacja po lekcji) wysyłamy przez `Channel`/`SharedFlow`, a nie przez pole stanu.

### Silnik lekcji jako czysta maszyna stanów

```kotlin
// domain/lesson/LessonEngine.kt: zero Compose, zero platformy
class LessonEngine(plan: LessonPlan, private val rules: LessonRules) {
    fun current(): Exercise
    fun submit(result: AnswerResult): EngineUpdate   // zwraca: feedback, czy zabrać serce, czy powtórzyć zadanie
    fun next(): EngineState                            // Running | OutOfHearts | Finished(LessonOutcome)
}
```

`LessonOutcome` (XP, trafność, czas, lista odpowiedzi) trafia do `ProgressRepository` i `Gamification`.
Ekran wyniku dostaje gotowy obiekt. Dzięki temu całą logikę lekcji (serca, powtarzanie błędów, „miękkie” błędy w historyjkach, test poziomujący) testujemy jednostkowo.

### Nawigacja

Na obecną skalę wystarcza **własny, prosty stos tras**:

```kotlin
sealed interface Route { data object Home; data class Lesson(val ref: LessonRef); data class Done(val outcome: LessonOutcome); ... }
class Navigator { val stack: StateFlow<List<Route>>; fun push(r: Route); fun pop(); fun replace(r: Route) }
```

Na Navigation Compose (KMP) przechodzimy, gdy pojawią się linki głębokie, np. powiadomienie otwierające konkretną powtórkę albo link do scenki.

### Wstrzykiwanie zależności

Używamy **ręcznego korzenia kompozycji** (`AppGraph`), tworzonego raz na platformę:

```kotlin
class AppGraph(platform: PlatformServices) {
    val clock = platform.clock
    val content: ContentRepository = BundledContentRepository(...)
    val progress: ProgressRepository = ...
    val ai: AiRepository = ProxyAiRepository(...)
    fun lessonViewModel(ref: LessonRef) = LessonViewModel(...)
}
```

Koin rozważamy dopiero, gdy `AppGraph` przekroczy ok. 30 zależności albo dojdą moduły Gradle ([ADR-0007](adr/0007-stan-i-prezentacja.md)).

### Reguły zależności (do pilnowania w code review, później testem Konsist)

1. `domain` nie importuje niczego spoza `kotlin.*`, `kotlinx.coroutines.*`, `kotlinx.serialization.*` i `kotlinx.datetime.*`.
2. `feature.a` nie importuje `feature.b`. Wspólne rzeczy trafiają do `domain` albo `designsystem`.
3. Composable nie wołają repozytoriów ani usług platformy bezpośrednio, tylko przez ViewModel.
4. Nic poza `data` nie zna formatu JSON treści ani zapisu stanu.
5. Czas tylko przez `Clock`, losowość tylko przez wstrzyknięty `Random`.
6. **Repozytoria są asynchroniczne** (`suspend` / `Flow`), nawet jeśli dana platforma pozwala na dostęp synchroniczny, bo web na to nie pozwala ([ADR-0010](adr/0010-platformy-docelowe.md)).
7. **Biblioteki tylko z obsługą wszystkich celów** (Android, iOS, JVM, wasmJs). Bibliotekę dostępną na części platform chowamy za interfejsem i dostarczamy implementacje per platforma.
8. **Backend tylko za interfejsami** (`AuthRepository`, `SyncRepository`); dostawca jest wymienny ([ADR-0011](adr/0011-backend-konta-synchronizacja.md)).

---

## 3. Moduły Gradle: kiedy dzielić

**Teraz zostajemy przy jednym module** z pakietami jak wyżej. Podział na moduły kosztuje konfigurację i czas buildu, a przy 3–10 tys. linii nic nie daje.

Dzielimy, gdy zajdzie **którykolwiek** warunek: kod przekroczy ok. 15 tys. linii; build inkrementalny trwa ponad 30 s; dochodzi drugi konsument kodu (narzędzie do treści, serwer AI).
Desktop i web nie wymagają osobnych modułów: to kolejne cele tego samego modułu `:composeApp`.

Docelowy podział:

```
:composeApp            składanie aplikacji (Android, iOS, desktop, web), AppGraph
:core:domain           czysty Kotlin (KMP, bez Compose)
:core:data             repozytoria, zapis, migracje
:core:designsystem     motyw i komponenty
:core:content-model    DTO treści, wspólne z narzędziem walidacji
:core:ai-contract      DTO żądań i odpowiedzi AI, wspólne z serwerem
:feature:home  :feature:lesson  :feature:practice  :feature:ai  :feature:profile
:server                serwer pośredniczący AI (w przyszłości; albo funkcje serwerowe backendu)
:tools:content         CLI: walidacja i scalanie treści, raporty
```

---

## 4. Plan dojścia (kolejność ma znaczenie)

Każdy krok zostawia działającą aplikację. Szczegóły i statusy są w [12-roadmapa](12-roadmapa-i-dlug.md).

| Krok | Zmiana | Zamyka | Etap roadmapy |
|---|---|---|---|
| 1 | Git, CI, test walidujący treść | fundament | 0 |
| 2 | Aktualizacja Kotlina i Compose; AI ukryte przełącznikiem w wydaniu | A7 (na razie) | 1 |
| 3 | **Stabilne ID w treści + migracja kluczy postępu** ([ADR-0004](adr/0004-stabilne-id-tresci.md)) | A1 | 1 |
| 4 | `schemaVersion` w zapisie stanu + migracje | A6 | 1 |
| 5 | Cel desktop + `DesktopServices` + układ na szerokie okno | — | 2 |
| 6 | Wydzielenie `LessonEngine` z `LessonController` + testy | A3 | 3 |
| 7 | Repozytoria **asynchroniczne** zamiast bezpośredniego `Store`; niemutowalny stan + `StateFlow` | A4, A11 | 3 |
| 8 | ViewModele per ekran; ekrany bez `AppController`; `Navigator` | A2, A10 | 3 |
| 9 | SQLDelight + dziennik odpowiedzi ([ADR-0008](adr/0008-trwalosc-danych.md)) | A5 | 3 |
| 10 | Enumy typów ćwiczeń; teksty UI do zasobów | A8, A9 | 3 |
| 11 | Cel web + `WebServices` + wdrożenie strony | — | 4 |
| 12 | `AuthRepository` / `SyncRepository` i backend ([ADR-0011](adr/0011-backend-konta-synchronizacja.md)) | — | 5 |
| 13 | Serwer pośredniczący AI ([ADR-0006](adr/0006-serwer-posredniczacy-ai.md)) | A7 | 9 |

Kroki 3–4 robimy **przed** pierwszym wydaniem i przed synchronizacją, bo potem każda zmiana kluczy wymaga migracji danych prawdziwych użytkowników (także na serwerze).
