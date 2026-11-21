# 10. Build i wydanie

## 1. Środowisko

| Narzędzie | Wersja | Uwagi |
|---|---|---|
| Android Studio | Ladybug lub nowsze | z wbudowanym JDK (JBR) |
| JDK do Gradle | **17 albo 21** | Gradle 8.10.2 **nie działa z JDK 25** |
| Android SDK | platforma 35 | ścieżka w `local.properties` (`sdk.dir`), plik nie trafia do git |
| Xcode | 15+ (tylko Mac) | dla iOS |

### ⚠️ Pułapka: JAVA_HOME w terminalu

W systemie jest zainstalowana Java 25, której terminal używa domyślnie. Gradle 8.10.2 kończy wtedy pracę błędem
`What went wrong: 25.0.4.1`. Android Studio używa własnego JBR, więc tam problem nie występuje.
W terminalu (PowerShell) przed budowaniem ustaw:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
```

Rozwiązanie trwałe: w `gradle.properties` dodać `org.gradle.java.home=...` (lokalnie, nie commitować ścieżki)
albo ustawić `JAVA_HOME` w zmiennych środowiskowych użytkownika na JBR / JDK 21.

## 2. Najważniejsze komendy

| Cel | Komenda |
|---|---|
| Debug APK | `./gradlew :composeApp:assembleDebug` |
| Instalacja na podłączonym urządzeniu | `./gradlew :composeApp:installDebug` |
| Testy logiki (JVM) | `./gradlew :composeApp:testDebugUnitTest` |
| Sama kompilacja Kotlina (szybkie sprawdzenie) | `./gradlew :composeApp:compileDebugKotlinAndroid` |
| Release (AAB do Google Play) | `./gradlew :composeApp:bundleRelease` |
| Framework iOS (Mac) | `./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64` |
| Desktop: uruchomienie (po etapie 2) | `./gradlew :composeApp:run` |
| Desktop: testy na JVM (po etapie 2) | `./gradlew :composeApp:desktopTest` |
| Desktop: instalator dla bieżącego systemu (po etapie 2) | `./gradlew :composeApp:packageDistributionForCurrentOS` |
| Web: serwer deweloperski (po etapie 4) | `./gradlew :composeApp:wasmJsBrowserDevelopmentRun` |
| Web: wersja do wdrożenia (po etapie 4) | `./gradlew :composeApp:wasmJsBrowserDistribution` |

Na Windowsie targety iOS są wyłączone, a ostrzeżenie ukrywa `kotlin.native.ignoreDisabledTargets=true` w `gradle.properties`.
Nazwy zadań desktop i web pochodzą z wtyczek Kotlin i Compose; po dodaniu celów sprawdź je poleceniem `./gradlew :composeApp:tasks`.

## 3. Konfiguracja buildu

- Wersje bibliotek i wtyczek: tylko w [`gradle/libs.versions.toml`](../gradle/libs.versions.toml). Nie wpisujemy wersji w `build.gradle.kts`.
- `applicationId` / `namespace`: `pl.lisio.app`.
- Wersja aplikacji: `versionCode` i `versionName` w [`composeApp/build.gradle.kts`](../composeApp/build.gradle.kts).
  Zasada: `versionName = MAJOR.MINOR.PATCH`, a `versionCode` rośnie o 1 przy każdym wydaniu w sklepie (docelowo wyliczany z CI).
- Zasoby Compose: klasa `Res` w pakiecie `pl.lisio.app.resources`, generowana zawsze (`generateResClass = always`).

### Aktualizacje zależności

- Raz na kwartał przegląd wersji (Kotlin, Compose Multiplatform, AGP, Ktor). Zawsze **Kotlin i Compose Multiplatform razem**, według tabeli zgodności JetBrains.
- Aktualizacja to osobny commit/PR z pełnym testem ręcznym na Androidzie.
- `targetSdk` podnosimy przed terminem Google Play (zwykle co roku, w sierpniu).

## 4. Ciągła integracja (do utworzenia)

GitHub Actions, plik `.github/workflows/ci.yml`:

| Zadanie | Runner | Kroki |
|---|---|---|
| `android` | ubuntu-latest | JDK 17 → cache Gradle → `testDebugUnitTest` → `assembleDebug` → artefakt APK |
| `content` | ubuntu-latest | walidacja treści (część testów, docelowo osobne narzędzie) |
| `desktop` (etap 2) | ubuntu-latest | `desktopTest` → kompilacja; przy tagu wersji instalatory na runnerach Windows/macOS/Linux → GitHub Releases |
| `web` (etap 4) | ubuntu-latest | `wasmJsBrowserDistribution` → wdrożenie na GitHub Pages (gałąź `main`) |
| `ios` (później) | macos-latest | `linkDebugFrameworkIosSimulatorArm64` (+ build Xcode, gdy projekt będzie w repozytorium) |
| `release-android` (etap 6) | ubuntu-latest | przy tagu wersji: podpisany AAB → ścieżka testów w Google Play |

Wymagane przy PR do `main`: `android` i `content` na zielono (po dodaniu celów także `desktop` i `web`).

## 5. Podpisywanie i publikacja

### Android (Google Play)

1. Klucz uploadu w pliku `.jks` **poza repozytorium**; hasła w `~/.gradle/gradle.properties` albo w sekretach CI. Włączona usługa **Play App Signing**.
2. `buildTypes.release`: włączyć `isMinifyEnabled = true` + `isShrinkResources = true`, dodać reguły ProGuard dla kotlinx.serialization i Ktor, przetestować wersję release.
3. Ścieżki: *testy wewnętrzne* → *testy zamknięte* (wymagane dla nowych kont deweloperskich: co najmniej 12 testerów przez 14 dni, sprawdzić aktualne zasady) → *produkcja* (wdrożenie stopniowe 10% → 50% → 100%).
4. Formularze Play Console: Data safety, grupa docelowa i treści (jeśli dzieci, to Families Policy), klasyfikacja treści, polityka prywatności (URL).

### iOS (App Store)

1. Konto Apple Developer, identyfikator `pl.lisio.app`, certyfikaty i profile (automatyczne zarządzanie w Xcode).
2. Projekt Xcode w repozytorium (dziś go brak, patrz [07](07-platformy.md#3-ios)).
3. TestFlight → App Review. Opisy uprawnień w `Info.plist` są wymagane (mikrofon, rozpoznawanie mowy).
4. Formularz „App Privacy” (etykiety prywatności), a przy dzieciach kategoria Kids i jej wymagania.

### Desktop (GitHub Releases)

1. Instalatory z `compose.desktop` (`nativeDistributions`: msi, dmg, deb), budowane w CI na runnerze danego systemu przy tagu wersji.
2. Wersja instalatora zgodna z `versionName`.
3. Bez podpisu kodu system ostrzega przy instalacji (Windows SmartScreen, macOS Gatekeeper). Dla projektu portfolio to akceptowalne; opisać w README.

### Web (GitHub Pages)

1. Wersja produkcyjna (`wasmJsBrowserDistribution`) wdrażana przez CI przy każdym pushu na `main`.
2. Link „wypróbuj w przeglądarce” na górze README.
3. Strona ładowania (lis) na czas pobierania kilku–kilkunastu MB przy pierwszym wejściu.

## 6. Lista kontrolna wydania

**Blokery pierwszego wydania**
- [ ] Funkcje AI ukryte w wydaniu, pole klucza API niewidoczne ([06](06-ai.md), AI odłożone)
- [ ] Stabilne ID treści i migracja kluczy postępu ([ADR-0004](adr/0004-stabilne-id-tresci.md))
- [ ] `unlockAll` domyślnie `false` (tryb testowy wyłączony)
- [ ] Decyzja o grupie wiekowej (rekomendacja: 13+ / dorośli) i spełnione wymagania z niej wynikające ([01](01-wizja-i-zalozenia.md#dla-kogo))
- [ ] Jeśli są konta: usuwanie konta w aplikacji, dane w regionie UE ([ADR-0011](adr/0011-backend-konta-synchronizacja.md))
- [ ] Polityka prywatności opublikowana
- [ ] R8 włączony, wersja release przetestowana

**Przed każdym wydaniem**
- [ ] `versionCode` podniesiony, `versionName` zgodny z changelogiem
- [ ] CI zielone, testy jednostkowe i walidacja treści przechodzą
- [ ] Aktualizacja z poprzedniej wersji **zachowuje postęp** (zainstalować starą wersję, zrobić 2 lekcje, zaktualizować)
- [ ] Test ręczny: pierwsze uruchomienie, test poziomujący, lekcja każdego typu (0–5), powtórka dnia, brak serc, ekran wyniku
- [ ] Lektor, mikrofon (zgoda i odmowa), przypomnienie (włącz i odbierz), tryb bez dźwięku
- [ ] AI niewidoczne w wydaniu (dopóki AI jest odłożone)
- [ ] Desktop i web (gdy są): uruchomienie, lekcja z klawiatury, szerokie okno, zapis postępu po ponownym uruchomieniu
- [ ] Mały ekran (np. 360×640 dp) i duża czcionka systemowa
- [ ] Changelog dla użytkowników (po polsku, 2–4 punkty)
