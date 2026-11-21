# 0007. Stan i prezentacja: ViewModel + StateFlow + UDF, ręczne DI

- **Status:** Proponowana
- **Data:** 2026-11-21

## Kontekst

Dziś `AppController` trzyma cały stan i nawigację, a ekrany dostają go bezpośrednio. `LessonController` miesza reguły lekcji z UI.
`AppState` jest mutowalny, a odświeżanie wymusza licznik `Store.version`. Przy rosnącej liczbie ekranów i funkcji rośnie koszt każdej
zmiany, nie da się robić `@Preview` i testować przepływów bez Compose. Android może też zabić proces w tle i trwająca lekcja przepada.

## Decyzja

1. **Jednokierunkowy przepływ danych**: ekran = `XxxScreen(state: XxxUiState, onEvent: (XxxEvent) -> Unit)`, bez dostępu do kontrolerów i repozytoriów.
2. **ViewModel per ekran** (`org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose`, wersja KMP), który wystawia `StateFlow<UiState>` i przyjmuje zdarzenia.
3. **Niemutowalny stan** (`data class` + `copy`); źródło prawdy to `Flow` z repozytoriów.
4. **Reguły nauki w domenie** (`LessonEngine`, `Gamification`), a nie w ViewModelu.
5. **Nawigacja**: własny `Navigator` ze stosem `Route`; Navigation Compose (KMP) dopiero przy linkach głębokich.
6. **DI ręczne**: `AppGraph` tworzony raz na platformę. Koin rozważamy powyżej ok. 30 zależności albo przy podziale na moduły.
7. Migracja **przyrostowa**, ekran po ekranie, zaczynając od lekcji ([02 §4](../02-architektura.md#4-plan-dojścia-kolejność-ma-znaczenie)).

## Konsekwencje

- ✅ Testy przepływów bez UI, `@Preview` dla ekranów, przeżywanie zmian konfiguracji, mniejszy zasięg zmian.
- ✅ Standardowy wzorzec z dokumentacją i przykładami w ekosystemie Androida.
- ⚠️ Więcej plików (State, Event, ViewModel na ekran) i trochę kodu „przekładającego”.
- ⚠️ Okres przejściowy, w którym współistnieją oba style.

## Rozważane alternatywy

| Opcja | Dlaczego nie |
|---|---|
| Zostawić `AppController` | koszt zmian rośnie z każdą funkcją; brak testów przepływów |
| MVI z biblioteką (Orbit, MVIKotlin) | dodatkowa abstrakcja i nauka; prosty UDF wystarcza |
| Decompose / Voyager | silne biblioteki, ale zmieniają cały model nawigacji i cyklu życia; niepotrzebne przy obecnej skali |
| Koin od razu | przy ok. 10 zależnościach ręczne DI jest prostsze i jawne |
