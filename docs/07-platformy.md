# 07. Platformy (Android i iOS)

Kod wspólny rozmawia z systemem **tylko** przez interfejs `PlatformServices`
([`platform/Platform.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/platform/Platform.kt)).
Każda platforma dostarcza implementację i przekazuje ją do `App(platform)`.
Jedynym wyjątkiem jest `PlatformBackHandler`, zrobiony przez `expect/actual`, bo jest Composable.

## 1. Kontrakt `PlatformServices`

| Usługa | Interfejs | Zastosowanie |
|---|---|---|
| Lektor | `Tts`: `available`, `speak(text, slow, pitch)`, `stop()` | czytanie słów, zdań, historyjek (różne głosy przez `pitch`) |
| Rozpoznawanie mowy | `SpeechInput`: `available`, `listen(onResult)`, `cancel()` | ćwiczenie „Powiedz na głos”, trening mówienia |
| Magazyn | `KeyValueStore`: `getString`, `putString` | zapis `AppState` |
| Przypomnienia | `Reminders`: `available`, `schedule(hour, title, body)`, `cancel()` | codzienne powiadomienie |
| Dźwięk | `beep(ok)` | krótki sygnał po odpowiedzi |
| Czas | `nowMillis()`, `tzOffsetMillis()` | powtórki, seria dni |

**Zasada:** jeśli usługa nie jest dostępna, `available = false`, a kod wspólny przełącza ćwiczenie na wariant bez niej
(dyktando → wpisywanie, mówienie → samoocena / układanie). Aplikacja nigdy nie może się „zawiesić” na braku usługi.

## 2. Android

Kod: [`androidMain/`](../composeApp/src/androidMain/kotlin/pl/lisio/app/), manifest: [`AndroidManifest.xml`](../composeApp/src/androidMain/AndroidManifest.xml).

| Usługa | Implementacja | Uwagi |
|---|---|---|
| Lektor | `TextToSpeech`, `Locale.US` (zapasowo `UK`), tempo 0,95 / 0,55 | `available` zawsze `true`, nawet gdy brak danych głosu (do poprawy: zależnie od wyniku `setLanguage`) |
| Mowa | `SpeechRecognizer`, `en-US`, do 5 wyników | prośba o `RECORD_AUDIO` przy pierwszym użyciu przez `MainActivity.requestPermission` |
| Magazyn | `SharedPreferences("lisio")` | |
| Przypomnienia | `AlarmManager.setInexactRepeating` + `ReminderReceiver` → `NotificationCompat` (kanał `reminders`) | prośba o `POST_NOTIFICATIONS` (API 33+) |
| Dźwięk | `ToneGenerator` | |

### Uprawnienia

| Uprawnienie | Po co | Kiedy prosimy |
|---|---|---|
| `INTERNET` | AI | — (normalne) |
| `RECORD_AUDIO` | rozpoznawanie mowy | przy pierwszym naciśnięciu mikrofonu |
| `POST_NOTIFICATIONS` | przypomnienia (API 33+) | przy włączeniu przypomnień |

Sekcja `<queries>` deklaruje usługi TTS i rozpoznawania mowy, bo bez niej Android 11+ ich nie widzi.

### Znane braki Androida

| # | Problem | Rozwiązanie |
|---|---|---|
| 1 | **Przypomnienia znikają po restarcie telefonu** (alarmy `AlarmManager` nie przetrwają restartu) | odbiornik `BOOT_COMPLETED` odtwarzający alarm albo przejście na WorkManager (`PeriodicWorkRequest`) |
| 2 | `AndroidServices` trzyma referencję do `MainActivity` | dziś bezpieczne dzięki `configChanges` w manifeście; docelowo usługi na `applicationContext`, a prośby o uprawnienia przez osobny obiekt powiązany z aktywnością |
| 3 | Silnik TTS nigdy nie jest zamykany (`shutdown`) | zamknąć w `onDestroy` |
| 4 | `allowBackup="true"` obejmuje klucz API | reguły kopii zapasowej, patrz [05](05-dane-i-stan.md#5-prywatność-danych-lokalnych) |
| 5 | Wydanie bez R8 (`isMinifyEnabled = false`) | włączyć minifikację i reguły dla kotlinx.serialization i Ktor przed wydaniem |
| 6 | Ikona tymczasowa (wektor) | ikona adaptacyjna (foreground + background) i ikona monochromatyczna |

## 3. iOS

Kod: [`iosMain/`](../composeApp/src/iosMain/kotlin/pl/lisio/app/), Swift: [`iosApp/iosApp/`](../iosApp/iosApp/).

| Usługa | Implementacja | Uwagi |
|---|---|---|
| Lektor | `AVSpeechSynthesizer`, głos `en-US`, tempo 0,45 / 0,3 | |
| Mowa | **brak** (`available = false`) | ćwiczenia mówienia działają w trybie samooceny |
| Magazyn | `NSUserDefaults` | |
| Przypomnienia | `UNUserNotificationCenter`, `UNCalendarNotificationTrigger` (codziennie o pełnej godzinie) | prośba o zgodę przy włączeniu |
| Dźwięk | `AudioServicesPlaySystemSound` (1057 / 1053) | |
| Wstecz | brak (`PlatformBackHandler` pusty) | zamykanie przyciskiem ✕ w aplikacji |

### Uruchomienie (wymaga Maca)

W repozytorium **nie ma projektu Xcode**, są tylko pliki Swift. Procedura z [README](../README.md#uruchomienie--ios-wymaga-maca-z-xcode-15):
wygenerować pusty projekt KMP (kmp.jetbrains.com, „Share UI”), skopiować `iosApp` z `.xcodeproj`, podmienić pliki Swift, dodać wpisy z
[`Info.plist.additions.txt`](../iosApp/iosApp/Info.plist.additions.txt).
**Zadanie roadmapy:** dodać kompletny projekt Xcode do repozytorium, żeby iOS budował się powtarzalnie (i w CI na runnerze macOS).

### Znane braki iOS

| # | Problem | Rozwiązanie |
|---|---|---|
| 1 | Brak rozpoznawania mowy | `SFSpeechRecognizer` + `AVAudioEngine`, `en-US`; wpisy `NSMicrophoneUsageDescription` i `NSSpeechRecognitionUsageDescription` są już przygotowane |
| 2 | Brak gestu „wstecz” | przy aktualizacji Compose Multiplatform sprawdzić wsparcie gestu przesunięcia od krawędzi na iOS i wpiąć je w `PlatformBackHandler` |
| 3 | Brak projektu Xcode | jw. |
| 4 | Lektor nie sprawdza dostępności głosu `en-US` | sprawdzić `AVSpeechSynthesisVoice.voiceWithLanguage` ≠ null i ustawić `available` |

## 4. Desktop (planowany)

Etap 2 roadmapy, [ADR-0010](adr/0010-platformy-docelowe.md). Lektor: brak wspólnego API w Javie, więc polecenia systemu (Windows, `say` na macOS) albo nagrania z pakietów treści. Mowa: `available = false` (samoocena). Zapis: plik w katalogu użytkownika. Wstecz: Esc. Do tego układ na szerokie okno i skróty klawiszowe (Enter, 1–4).

## 5. Web (planowany)

Etap 4 roadmapy, [ADR-0010](adr/0010-platformy-docelowe.md). Lektor i mowa przez Web Speech API (rozpoznawanie głównie w Chrome). Zapis: localStorage albo SQLDelight w web workerze (tylko asynchronicznie). Fonty: polskie znaki i emoji doczytywane automatycznie od Compose 1.12. Wstecz: integracja z historią przeglądarki. Compose na Wasm jest w becie.

## 6. Dodawanie nowej usługi platformowej

Instrukcja krok po kroku jest w [11-poradniki](11-poradniki.md#nowa-usługa-platformowa). W skrócie:

1. interfejs w `platform/` (z `available`, jeśli usługa może nie istnieć),
2. pole w `PlatformServices`,
3. implementacje w `AndroidServices` i `IosServices` (choćby „niedostępna”),
4. sztuczna implementacja do testów (`FakePlatformServices` w `commonTest`),
5. wariant ćwiczenia bez usługi.

## 7. Kierunek docelowy

- **Rozbić `PlatformServices` na osobne interfejsy wstrzykiwane tam, gdzie są potrzebne** (`Tts` do ViewModelu lekcji, `Reminders` do profilu), a nie cały obiekt wszędzie.
- **`Clock`** jako osobny interfejs (`now(): Instant`, `timeZone(): TimeZone`) z `kotlinx-datetime`, zamiast `nowMillis` i `tzOffsetMillis`.
- **Uprawnienia jako stan**: `PermissionState` (nieznane / przyznane / odmówione / odmówione na stałe), żeby UI mógł pokazać „włącz mikrofon w ustawieniach”.
