# 12. Roadmapa i dług techniczny

Rozmiary: **S** to do pół dnia, **M** 1–3 dni, **L** ponad 3 dni. Statusy: ⬜ do zrobienia · 🟨 w toku · ✅ zrobione.

**Kierunek (2026-11-21):** Lisio to projekt portfolio, robiony według standardów komercyjnych ([01](01-wizja-i-zalozenia.md#cel-projektu)).
Priorytet mają rzeczy, które pokazują rzemiosło: repozytorium i CI, architektura, testy, cztery platformy ([ADR-0010](adr/0010-platformy-docelowe.md)),
konto i synchronizacja ([ADR-0011](adr/0011-backend-konta-synchronizacja.md)), prawdziwe wydanie. **AI jest odłożone** na koniec ([ADR-0006](adr/0006-serwer-posredniczacy-ai.md)).

| Etap | Cel | Dlaczego w tej kolejności |
|---|---|---|
| 0 | Fundamenty: git, publiczne repozytorium, CI | pierwsze, co zobaczy rekruter; historia commitów od początku |
| 0.5 | Silnik nauki v2 ✅ | — |
| 1 | Aktualizacja bibliotek i bezpieczeństwo danych | warunek desktopu i webu; stabilne ID przed jakimkolwiek wydaniem i synchronizacją |
| 2 | Desktop | tani, przyspiesza pracę, wymusza porządek w kodzie platformowym |
| 3 | Architektura i lokalna baza | najmocniejszy punkt portfolio; asynchroniczne repozytoria potrzebne pod web |
| 4 | Web | demo „wypróbuj w przeglądarce” w README |
| 5 | Konto i synchronizacja | backend, offline + synchronizacja |
| 6 | Wydanie Android | pełny proces publikacji |
| 7 | iOS | wymaga Maca |
| 8 | Lepsza nauka i treść | rozwój metody i materiału |
| 9 | AI (przyszłość) | po ustabilizowaniu reszty |

Testy wewnętrzne w Google Play można uruchomić w dowolnym momencie po etapie 1, niezależnie od kolejności.

## Etap 0: Fundamenty

| Zadanie | Rozmiar | Status |
|---|---|---|
| `git init`, pierwszy commit, **publiczne** repozytorium na GitHubie; usunąć z katalogu `LisAngielski-kmp.zip` | S | ⬜ |
| README jako wizytówka: zrzuty ekranu/GIF, opis architektury w 5 zdaniach, jak uruchomić, odnośnik do wiki | S | ⬜ |
| Aktualizacja README (nieaktualna ścieżka pakietu, uwaga „nie był kompilowany”) | S | ✅ |
| Stała konfiguracja JDK dla terminala ([10 §1](10-build-i-wydanie.md#1-środowisko)) | S | ⬜ |
| CI: testy + `assembleDebug` na każdy PR ([10 §4](10-build-i-wydanie.md#4-ciągła-integracja-do-utworzenia)) | S | ⬜ |
| Test walidujący `a1.json` ([03 §4.4](03-tresc-kursu.md#44-walidacja)): jest test generatora na prawdziwej treści (`CourseContentTest`), brakuje pełnej walidacji schematu | M | 🟨 |
| Testy `ExerciseFactory` z `Random(seed)` dla wszystkich części i lekcji (`CourseContentTest`) | M | ✅ |

## Etap 0.5: Silnik nauki v2 ✅ (2026-11-21)

Na podstawie [13-badania](13-badania.md), decyzja [ADR-0009](adr/0009-silnik-nauki-v2.md), opis [04](04-silnik-nauki.md).

| Zadanie | Status |
|---|---|
| Oceny AGAIN / HARD / GOOD; awans liczony od ostatniej odpowiedzi | ✅ |
| Limit rozpoznania (wybór → maks. pudełko 2 dla słów i zdań) | ✅ |
| Obrazek odwrócony: EN → obraz, opcje to same emoji | ✅ |
| Pierwsze spotkanie ze słowem bez kary + etykieta „✨ NOWE SŁOWO”, zawsze rozpoznanie | ✅ |
| Druga szansa z podpowiedzią (wpisywanie, układanie zdania) | ✅ |
| Dziennik odpowiedzi + statystyki dzienne + „Skuteczność nauki” w Profilu | ✅ |
| Planer dnia „Ucz się” + „Dalej” na ekranie wyniku + miękki limit nowych elementów | ✅ |
| Adaptacyjny test poziomujący + zasiewanie powtórek | ✅ |
| Ochrona serii | ✅ |
| Przeplatanie gramatyki w lekcji „Powtórka” | ✅ |
| Tryb bez serc | ✅ |
| 27 nowych testów (`EngineV2Test`, `CourseContentTest`) | ✅ |
| Sprawdzenie ręczne na urządzeniu: karta „Ucz się”, obrazek EN → obraz, pierwsze spotkanie bez kary, Profil ✅ (emulator); druga szansa, test poziomujący, „Dalej” na ekranie wyniku, ochrona serii ⬜ | 🟨 |

## Etap 1: Aktualizacja bibliotek i bezpieczeństwo danych

| Zadanie | Rozmiar | Status |
|---|---|---|
| Aktualizacja Kotlina, Compose Multiplatform, AGP i Gradle do aktualnych, zgodnych wersji (Compose 1.7.3 → 1.12+) | M | ⬜ |
| Przełącznik funkcji AI: w wydaniu ukryte (np. tylko w buildzie debug), pole klucza API niewidoczne | S | ⬜ |
| Stabilne ID w treści ([ADR-0004](adr/0004-stabilne-id-tresci.md)): skrypt nadający ID w `a1.json` | M | ⬜ |
| `schemaVersion` w zapisie + mechanizm migracji + kopia przed migracją ([05 §4](05-dane-i-stan.md#4-migracje)) | M | ⬜ |
| Migracja 1→2: klucze pozycyjne → ID | M | ⬜ |
| `Store.load()` nie zeruje stanu po cichu | S | ⬜ |

## Etap 2: Desktop ([ADR-0010](adr/0010-platformy-docelowe.md), [07 §4](07-platformy.md#4-desktop-planowany))

| Zadanie | Rozmiar | Status |
|---|---|---|
| Cel `jvm("desktop")`, zestaw źródeł `desktopMain`, okno aplikacji | S | ⬜ |
| `DesktopServices`: zapis w pliku, lektor (polecenia systemu albo brak), `stt.available = false`, dźwięk | M | ⬜ |
| `actual PlatformBackHandler` (Esc) | S | ⬜ |
| Układ na szerokie okno (treść wyśrodkowana, maks. szerokość) + skróty klawiszowe (Enter, 1–4) | M | ⬜ |
| Testy logiki uruchamiane na celu desktop (szybciej niż Android) | S | ⬜ |
| Instalatory (`compose.desktop`: msi/dmg/deb) i wydanie w GitHub Releases z CI | M | ⬜ |

## Etap 3: Architektura i lokalna baza ([02 §4](02-architektura.md#4-plan-dojścia-kolejność-ma-znaczenie))

| Zadanie | Rozmiar | Status |
|---|---|---|
| `LessonEngine` (czysta domena) wydzielony z `LessonController` + testy | M | ⬜ |
| Repozytoria **asynchroniczne** (`suspend`/`Flow`) + niemutowalny stan + `StateFlow` zamiast `Store.version` | L | ⬜ |
| ViewModele per ekran; ekrany bez `AppController`; `Navigator` | L | ⬜ |
| SQLDelight (Android, iOS, JVM, web); dziennik odpowiedzi do tabeli `review_log` ([ADR-0008](adr/0008-trwalosc-danych.md)) | L | ⬜ |
| `enum ExerciseKind` zamiast napisów | S | ⬜ |
| Teksty UI do `strings.xml` | M | ⬜ |
| `kotlinx-datetime` + `Clock` | S | ⬜ |

## Etap 4: Web ([ADR-0010](adr/0010-platformy-docelowe.md), [07 §5](07-platformy.md#5-web-planowany))

| Zadanie | Rozmiar | Status |
|---|---|---|
| Cel `wasmJs { browser() }`, zestaw źródeł `wasmJsMain`, strona startowa | S | ⬜ |
| `WebServices`: lektor i mowa przez Web Speech API, zapis w localStorage / SQLDelight w web workerze | M | ⬜ |
| Sprawdzenie fontów: polskie znaki i emoji (automatyczne doczytywanie od Compose 1.12) | S | ⬜ |
| Integracja z przyciskiem „wstecz” przeglądarki | S | ⬜ |
| Wdrożenie na GitHub Pages z CI + link „wypróbuj w przeglądarce” w README | S | ⬜ |

## Etap 5: Konto i synchronizacja ([ADR-0011](adr/0011-backend-konta-synchronizacja.md))

| Zadanie | Rozmiar | Status |
|---|---|---|
| Wybór dostawcy (rekomendacja: Supabase) i zmiana statusu ADR-0011 | S | ⬜ |
| `AuthRepository`: konto anonimowe przy starcie, później łączenie z Google / Apple / e-mailem | M | ⬜ |
| `SyncRepository`: synchronizacja paczkami (dziennik dopisywany, pamięć: nowsza wygrywa) + testy konfliktów | L | ⬜ |
| Usuwanie konta w aplikacji, polityka prywatności, dane w regionie UE | M | ⬜ |
| Raporty awarii (Sentry albo Crashlytics) | S | ⬜ |

## Etap 6: Wydanie Android

| Zadanie | Rozmiar | Status |
|---|---|---|
| **Decyzja: grupa wiekowa.** Rekomendacja: 13+ / dorośli ([01](01-wizja-i-zalozenia.md#dla-kogo)) | S | ⬜ |
| `unlockAll = false` domyślnie; tryb testowy tylko w buildzie debug | S | ⬜ |
| Przypomnienia po restarcie telefonu ([07 §2](07-platformy.md#znane-braki-androida)) | S | ⬜ |
| R8 + test wersji release | S | ⬜ |
| Ikona, zrzuty ekranu, opis w sklepie, polityka prywatności, formularz Data safety | M | ⬜ |
| Dostępność: opisy przycisków, kontrast `Muted` ([08 §6](08-ui-i-design-system.md#6-dostępność-obecnie-brak-do-zrobienia)) | M | ⬜ |
| Automatyczne wydawanie z CI (podpisany AAB → ścieżka testów w Google Play) | M | ⬜ |
| Testy zamknięte w Google Play → produkcja | — | ⬜ |

## Etap 7: iOS

| Zadanie | Rozmiar | Status |
|---|---|---|
| Projekt Xcode w repozytorium + build w CI (macOS) | M | ⬜ |
| Rozpoznawanie mowy (`SFSpeechRecognizer`) | M | ⬜ |
| Gest „wstecz” | S | ⬜ |
| TestFlight → App Store | M | ⬜ |

## Etap 8: Lepsza nauka i treść

| Zadanie | Rozmiar | Status |
|---|---|---|
| Waga ćwiczenia (rozpoznanie a przypomnienie) w aktualizacji pamięci | S | ✅ (v2) |
| Limit nowych elementów dziennie | S | ✅ (v2) |
| Interfejs `Scheduler`; eksperyment z FSRS (na danych z dziennika) | M | ⬜ |
| Limit długości powtórki po dłuższej przerwie (lawina zaległości) | S | ⬜ |
| Gramatyka do produkcji: oznaczenia w zdaniach (treść) + luki gramatyczne, „znajdź błąd”, przekształcenia | L | ⬜ |
| „Częsty błąd” jako powracające ćwiczenie | S | ⬜ |
| Historyjki najpierw ze słuchu (tekst po odsłonięciu) | S | ⬜ |
| Sprawdziany działów i opanowanie części przed „Teraz potrafisz…” | M | ⬜ |
| Pamięć osobno dla umiejętności (rozpoznanie, przypomnienie, słuch, mowa) | L | ⬜ |
| Rejestr błędów typowych dla Polaków + ćwiczenia celowane | L | ⬜ |
| Grafiki zamiast emoji (odwołania po ID, emoji jako zapas; A1 w aplikacji) ([03](03-tresc-kursu.md#46-grafiki-i-nagrania)) | M + grafiki | ⬜ |
| Pakiety treści do pobrania (JSON + grafiki + nagrania, wersja i suma kontrolna) | M | ⬜ |
| Więcej krótkich tekstów i dialogów ze znanych słów (input) | L (treść) | ⬜ |
| Źródła treści per część (YAML) + narzędzie scalające | M | ⬜ |
| Poziom A2 | L (treść) | ⬜ |

## Etap 9: AI (przyszłość)

Opis stanu i planu: [06-ai](06-ai.md).

| Zadanie | Rozmiar | Status |
|---|---|---|
| Szybka poprawka: `effort: low`, obsługa `stop_reason`, wykluczenie klucza z kopii zapasowej | S | ⬜ |
| XP za AI tylko raz na zadanie (dziś można je nabijać powtarzaniem) | S | ⬜ |
| Serwer pośredniczący (funkcje serwerowe wybranego backendu), token instalacji, limity ([ADR-0006](adr/0006-serwer-posredniczacy-ai.md)) | L | ⬜ |
| `AiRepository` w aplikacji, usunięcie pola klucza API | M | ⬜ |
| Reguły bezpieczeństwa w poleceniach + zestaw ewaluacyjny | M | ⬜ |
| Odpowiedzi strukturalne (ocena, poprawki, **oznaczenia błędów**) + natywne UI poprawek | M | ⬜ |
| Błędy wykryte przez AI trafiają do powtórek i rejestru błędów (AI ↔ silnik nauki) | M | ⬜ |
| Strumieniowanie scenek | M | ⬜ |

## Później / do decyzji

- Ciemny motyw.
- Analityka produktowa (po decyzji o grupie wiekowej i prywatności).
- Panel rodzica / nauczyciela (wymaga backendu z etapu 5).

---

## Rejestr długu technicznego

Każda pozycja ma właściciela w etapie roadmapy. Nowy dług dopisujemy tutaj, a nie w komentarzach `TODO` rozsianych po kodzie.

| # | Dług | Miejsce w kodzie | Ryzyko | Etap |
|---|---|---|---|---|
| D1 | Klucze postępu oparte na pozycji | `logic/Memory.kt` (`keyWord`…), `ui/AppController.kt` (`isDone`) | 🔴 utrata/pomieszanie postępu | 1 |
| D2 | Cichy reset stanu przy błędzie odczytu | `data/AppState.kt` → `Store.load()` | 🔴 utrata postępu | 1 |
| D20 | Przestarzałe wersje Kotlina i Compose (1.7.3 przy dostępnych 1.12+) | `gradle/libs.versions.toml` | 🟠 blokuje web (emoji), brak poprawek | 1 |
| D3 | Klucz API w aplikacji, w kopii zapasowej | `ai/Claude.kt`, `AppState.apiKey`, `AndroidManifest.xml` (`allowBackup`) | 🟠 po ukryciu AI w wydaniu tylko w debug | 1 (ukrycie), 9 |
| D4 | Brak obsługi `stop_reason`; mały `max_tokens` przy domyślnym myśleniu modelu | `ai/Claude.kt` (`send`) | 🟡 (AI odłożone) | 9 |
| D22 | XP za AI można nabijać powtarzaniem („Sprawdź z AI”, ocena scenki) | `ui/AiScreens.kt` | 🟡 (AI odłożone) | 9 |
| D7 | `AppController` jako obiekt-bóg; ekrany zależne od niego | `ui/AppController.kt`, wszystkie `ui/*Screen.kt` | 🟠 koszt zmian | 3 |
| D8 | Logika lekcji zmieszana z UI i nawigacją | `ui/LessonController.kt` | 🟠 brak testów reguł | 3 |
| D9 | Mutowalny stan + licznik `version` | `data/AppState.kt` | 🟡 błędy odświeżania | 3 |
| D21 | Dostęp do danych synchroniczny (blokuje SQLDelight w przeglądarce) | `data/AppState.kt` (`Store`) | 🟠 blokuje web | 3 |
| D10 | Typy ćwiczeń jako napisy | `logic/Exercises.kt` (`plans`, `word()`, `sentence()`) | 🟡 | 3 |
| D11 | Teksty UI w kodzie | `ui/*.kt` (ok. 170 linii) | 🟡 brak i18n | 3 |
| D15 | Silnik TTS nie jest zamykany; usługi trzymają `Activity` | `AndroidServices.kt`, `MainActivity.kt` | 🟡 | 3 |
| D17 | Dziennik odpowiedzi tylko w `AppState` (1000 wpisów, zapis całości przy każdej odpowiedzi) | `data/AppState.kt`, `logic/Journal.kt` | 🟡 krótka historia, koszt zapisu | 3 |
| D18 | Komponenty współdzielone w pliku ekranu (`FunBox`, `OptionList`…) | `ui/LessonScreen.kt` | 🟡 | 3 |
| D5 | Tryb testowy domyślnie włączony | `AppState.unlockAll = true` | 🟠 brak progresji dla użytkowników | 6 |
| D6 | Przypomnienia nie przetrwają restartu telefonu | `AndroidServices.kt` (`AndroidReminders`) | 🟠 | 6 |
| D14 | `Tts.available` na Androidzie zawsze `true` | `AndroidServices.kt` (`AndroidTts`) | 🟡 | 6 |
| D16 | Brak dostępności (opisy, kontrast) | `ui/Components.kt`, `ui/Theme.kt` | 🟠 sklepy, użytkownicy | 6 |
| D13 | Brak projektu Xcode | `iosApp/` | 🟠 iOS nie do zbudowania bez ręcznej pracy | 7 |
| D12 | 13 bloków `catch (Exception)`, wiele pustych | cały projekt | 🟡 ukryte błędy | na bieżąco |
| D19 | Dawne pudełka zdobyte w v1 samym rozpoznaniem zostają (wyrównają się w powtórkach) | `AppState.mem` | 🟡 chwilowo zawyżona siła u testerów | — |
