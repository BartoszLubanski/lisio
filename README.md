# Lisio 🦊 – nauka języków (Kotlin Multiplatform)

[![CI](https://github.com/BartoszLubanski/lisio/actions/workflows/ci.yml/badge.svg)](https://github.com/BartoszLubanski/lisio/actions/workflows/ci.yml)

Aplikacja do nauki języków – na start angielski (poziom A1) na **Androida i iOS** – Kotlin Multiplatform + Compose Multiplatform.
Wspólny jest cały kod logiki i interfejsu, a osobno dla każdego systemu tylko lektor, mikrofon, powiadomienia i zapis danych.

📚 **Dokumentacja projektu (architektura, treść, silnik nauki, AI, build, roadmapa): [`docs/`](docs/README.md)**

> Build z terminala wymaga JDK 17 lub 21 (Gradle 8.10 nie działa z JDK 25), np. JBR z Android Studio:
> `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`. Szczegóły: [docs/10-build-i-wydanie.md](docs/10-build-i-wydanie.md).

## Uruchomienie – Android
1. Zainstaluj **Android Studio** (Ladybug lub nowsze) z JDK 17.
2. *File → Open* → wybierz folder `Lisio`.
3. Poczekaj na synchronizację Gradle (pobierze Kotlin 2.1.0, Compose Multiplatform 1.7.3, AGP 8.7.3).
4. Wybierz konfigurację **composeApp** i uruchom na telefonie lub emulatorze (Android 8.0+).
5. Testy logiki: `./gradlew :composeApp:testDebugUnitTest`

## Uruchomienie – iOS (wymaga Maca z Xcode 15+)
W paczce są tylko pliki Swift (`iosApp/iosApp`). Najprościej:
1. Wygeneruj pusty projekt na <https://kmp.jetbrains.com> (Android + iOS, „Share UI”), nazwa **Lisio**.
2. Skopiuj z niego folder `iosApp` (z plikiem `.xcodeproj`) do tego projektu i podmień `ContentView.swift` / `iOSApp.swift` na nasze.
3. Dodaj wpisy z `iosApp/iosApp/Info.plist.additions.txt` do Info.plist.
4. Otwórz `iosApp/iosApp.xcodeproj` w Xcode i uruchom.

## Struktura
```
composeApp/src/
├─ commonMain/
│  ├─ composeResources/files/a1.json   ← cała treść kursu (słówka, zdania, gramatyka, historyjki, scenki…)
│  └─ kotlin/pl/lisio/app/
│     ├─ App.kt                 ← wejście: wczytanie kursu, nawigacja
│     ├─ model/Course.kt        ← modele treści (kotlinx.serialization)
│     ├─ data/AppState.kt       ← stan, zapis postępu, XP, seria
│     ├─ logic/Memory.kt        ← rozłożone powtórki (pudełka 0–7, interwały 1–60 dni)
│     ├─ logic/Exercises.kt     ← generator lekcji, sesji, rozgrzewki i testu poziomującego
│     ├─ logic/Text.kt          ← normalizacja odpowiedzi, ocena mowy, parser treści gramatyki
│     ├─ ai/Claude.kt           ← klient Claude API + polecenia (rozmowy, poprawa tekstów, skojarzenia)
│     ├─ platform/              ← interfejsy usług systemowych
│     └─ ui/                    ← ekrany Compose
├─ androidMain/   ← lektor, SpeechRecognizer, powiadomienia (AlarmManager), SharedPreferences
└─ iosMain/       ← AVSpeechSynthesizer, powiadomienia (UserNotifications), NSUserDefaults
```
Nowy poziom (np. A2) = nowy plik JSON w tym samym formacie + kilka zmian w `App.kt` i `ui/AppController.kt` – instrukcja: [docs/11-poradniki.md](docs/11-poradniki.md#nowy-poziom-np-a2).

## Co jest w aplikacji
**Przeniesione z wersji webowej:** 22 części A1 × 6 lekcji (gramatyka, 2× nowe słowa, zdania, powtórka, historyjka), 
13 typów ćwiczeń, serca, XP, seria dni, cel dzienny, zakładki Trening / Gramatyka / Słówka / Profil, tryb testowy.

**Nowe usprawnienia:**
| | Funkcja | Gdzie |
|---|---|---|
| 1 | 💬 **Rozmowy z AI w scenkach** – 22 scenki (kawiarnia, lekarz, dworzec…), AI poprawia błędy po polsku, na końcu ocena | Trening, baner części |
| 2 | 🎤 **Sprawdzanie wymowy mikrofonem** w ćwiczeniu „Powiedz na głos” (Android) | lekcje „Zdania”, „Powtórka”, Trening mówienia |
| 2 | 👂 **Trening wymowy** – pary słów trudne dla Polaków (ship/sheep, think/sink, west/vest…) z poradami | Trening |
| 3 | ✍️ **Napisz o sobie** – zadanie w każdej części; z AI: poprawiona wersja + wyjaśnienie błędów | Trening |
| 4 | 🎯 **Test poziomujący** i listy **„Teraz potrafisz…”** po ukończeniu części | ekran główny, Profil, koniec części |
| 5 | 🔥 **Rozgrzewka** – 3 elementy do powtórki przed każdą lekcją słowną | automatycznie |
| 6 | 🧠 **Skojarzenia od AI** – przycisk „Pomóż mi zapamiętać” po błędzie w słówku | panel błędu |
| + | ⏰ **Codzienne przypomnienia** o wybranej godzinie | Profil |

## AI – ważne
Klucz API Claude wpisuje się w Profilu i zostaje tylko na urządzeniu – to wystarcza do testów.
**Przed publikacją w sklepie** trzeba postawić mały serwer pośredniczący (np. Ktor / Cloudflare Worker),
który trzyma klucz, a aplikacja woła serwer zamiast `api.anthropic.com`. Klucza nie wolno wbudowywać w aplikację.
Model ustawiony w `ai/Claude.kt` (`MODEL`).

## Do zrobienia
- iOS: rozpoznawanie mowy (SFSpeechRecognizer) – na razie samoocena.
- Serwer pośredniczący dla AI.
- Własna ikona aplikacji (teraz prosta ikona wektorowa).
- Treści A2+.
