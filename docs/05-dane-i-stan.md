# 05. Dane i stan

## 1. Co przechowujemy dziś

Cały postęp i ustawienia to jeden obiekt `AppState` ([`data/AppState.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/data/AppState.kt)),
zapisany jako JSON pod kluczem **`lisio-state-v1`** w magazynie klucz–wartość platformy:

| Platforma | Magazyn | Plik / domena |
|---|---|---|
| Android | `SharedPreferences` | `lisio` (tryb prywatny) |
| iOS | `NSUserDefaults.standardUserDefaults` | domyślna domena aplikacji |

### Pola `AppState`

| Grupa | Pola | Uwagi |
|---|---|---|
| Postęp | `level`, `done` (`"A1\|ui\|lesson"`), `mem` (pamięć elementów), `writes` (teksty „Napisz o sobie”), `placementDone` | `done` i `mem` mają klucze oparte na pozycji, patrz niżej |
| Statystyki | `xp`, `streak`, `lastDay`, `dayXp`, `dayIdx`, `lessons`, `sessions` | dni liczone jako `(nowMillis + tzOffset) / 86 400 000` |
| Ustawienia | `goal`, `audio`, `sound`, `speak`, `useMic`, `unlockAll`, `reminder`, `reminderHour`, `newPerDay` (limit nowych elementów, domyślnie 30), `hearts` (false = tryb bez serc) | |
| Nawyk | `freezes` (ochrony serii, maks. 2), `freezeUsed` (do jednorazowego komunikatu) | silnik v2 |
| Dziennik (silnik v2) | `log: List<Ans>` (ostatnie 1000 odpowiedzi), `days: Map<dzień, DayStat>` (90 dni) | ok. 70 KB przy pełnym dzienniku |
| Sekrety | `apiKey` | ⚠️ zwykły tekst, trafia do kopii zapasowej Androida (`allowBackup="true"`) |

`Mem` (pamięć elementu) ma od v2 pole `f`, czyli czas pierwszego spotkania. Elementy z wcześniejszego zapisu mają `f = 0`.
`Ans` (wpis dziennika): `k` klucz, `x` kod ćwiczenia, `g` ocena 0/1/2 (AGAIN/HARD/GOOD), `r` zaległa powtórka, `b` pudełko przed, `t` czas.
`DayStat`: `answers`, `good`, `reviews`, `reviewsOk`, `newItems`. Znaczenie metryk: [04 §6](04-silnik-nauki.md#6-dziennik-i-metryki-journal).

Wszystkie pola v2 mają wartości domyślne, więc zapis sprzed v2 wczytuje się bez migracji.

### Klucze pamięci

```
w|<poziom>|<część>|<indeks słowa>       np. w|A1|0|3   → 4. słowo 1. części
s|<poziom>|<część>|<indeks zdania>
g|<poziom>|<część>|<indeks pytania>
```

`Memory.parse` odrzuca klucze, które nie wskazują istniejącego elementu, więc usunięcie elementu nie wywraca aplikacji,
ale **wstawienie albo przestawienie elementu przypisuje postęp do innego elementu**. Dlatego zmieniamy na stabilne ID ([ADR-0004](adr/0004-stabilne-id-tresci.md)).

### Cykl zapisu

- `Store.save()` serializuje **cały** `AppState` i zapisuje go synchronicznie (Android: `apply()`, czyli zapis na dysk w tle).
- Zapis następuje po każdej odpowiedzi z kluczem, po zakończeniu lekcji i po zmianie ustawień.
- Po zapisie rośnie `Store.version`. Ekrany czytają tę wartość, żeby Compose je odświeżył.
- Błąd odczytu (uszkodzony JSON, niezgodny kształt) kończy się **cichym `AppState()`, czyli utratą postępu**.

## 2. Problemy i ryzyka

| Ryzyko | Prawdopodobieństwo | Skutek | Środek zaradczy |
|---|---|---|---|
| Zmiana kolejności treści psuje postęp | wysokie przy rozwoju treści | błędne powtórki | stabilne ID + migracja |
| Zmiana kształtu `AppState` zeruje postęp | średnie | utrata danych | `schemaVersion` + migracje + test na zapisanym JSON |
| Klucz API w kopii zapasowej / na zrootowanym telefonie | pewne przy obecnym projekcie | wyciek klucza, koszty | serwer pośredniczący; do tego czasu wyłączyć z kopii |
| Wolny zapis przy dużej liczbie elementów | niskie na A1, rośnie z poziomami i dziennikiem | przycięcia UI | baza danych, zapis przyrostowy |
| Krótka historia odpowiedzi | dziennik w stanie trzyma tylko 1000 wpisów | mało danych do strojenia FSRS | tabela `review_log` w bazie ([ADR-0008](adr/0008-trwalosc-danych.md)) |

## 3. Model docelowy

### Podział odpowiedzialności

| Repozytorium | Dane | Magazyn docelowy |
|---|---|---|
| `ContentRepository` | pakiety treści (tylko odczyt) | zasoby aplikacji, później pobrane pakiety w plikach |
| `ProgressRepository` | pamięć elementów, ukończone lekcje, dziennik odpowiedzi, teksty pisemne | **SQLDelight** (SQLite, KMP) |
| `StatsRepository` | XP, seria, cel dnia | SQLDelight (tabela `daily_stats`), XP liczone z dziennika |
| `SettingsRepository` | przełączniki, godzina przypomnienia, poziom | klucz–wartość (`multiplatform-settings` albo obecny `KeyValueStore`) |
| `SecretStore` | tokeny (np. instalacji dla serwera AI) | Android Keystore / iOS Keychain |

Repozytoria wystawiają `Flow`, więc UI odświeża się automatycznie i licznik `version` znika.

### Schemat bazy (szkic)

```sql
CREATE TABLE item_memory (
  item_id   TEXT NOT NULL PRIMARY KEY,   -- stabilne ID z treści, np. a1.w.mother
  box       INTEGER NOT NULL,
  due_at    INTEGER NOT NULL,            -- ms UTC
  last_at   INTEGER NOT NULL,
  reviews   INTEGER NOT NULL,
  lapses    INTEGER NOT NULL,
  last_ok   INTEGER                      -- 0/1/NULL
);
CREATE INDEX item_memory_due ON item_memory(due_at);

CREATE TABLE review_log (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  item_id    TEXT NOT NULL,
  exercise   TEXT NOT NULL,              -- ExerciseKind
  correct    INTEGER NOT NULL,
  answer_ms  INTEGER,                    -- czas odpowiedzi
  at         INTEGER NOT NULL,
  session_id TEXT NOT NULL
);

CREATE TABLE lesson_completion (
  lesson_id  TEXT NOT NULL,              -- np. a1.u04.family#2
  completed_at INTEGER NOT NULL,
  xp         INTEGER NOT NULL,
  accuracy   INTEGER NOT NULL,
  PRIMARY KEY (lesson_id, completed_at)
);

CREATE TABLE writing (
  unit_id TEXT NOT NULL PRIMARY KEY, text TEXT NOT NULL, updated_at INTEGER NOT NULL
);
```

`review_log` to źródło prawdy dla analityki i strojenia algorytmu. `item_memory` to jego „widok” liczony na bieżąco (można go odbudować z dziennika).

### Gotowość na synchronizację (bez jej budowania)

- Każda instalacja ma losowy `install_id` (UUID), zapisany przy pierwszym uruchomieniu.
- Wpisy dziennika są **tylko dopisywane** (append-only), więc łatwo je scalać między urządzeniami.
- Czas zawsze w ms UTC; dzień lokalny liczymy przy odczycie.

## 4. Migracje

### Zasady

1. Zapis stanu ma `schemaVersion: Int`. Brak pola oznacza wersję 1 (obecny `lisio-state-v1`).
2. Migracje to czyste funkcje `migrateVnToVn+1(json): json`, uruchamiane po kolei przy starcie, **przed** wczytaniem do modelu.
3. Przed migracją zapisujemy kopię surowego stanu (`lisio-state-backup-v<n>`). Kopię usuwamy po udanym starcie następnej wersji.
4. Błąd migracji **nie zeruje stanu po cichu**. Zostawiamy kopię, logujemy błąd i pokazujemy komunikat z możliwością kontynuacji.
5. Każda migracja ma test: zapisany przykładowy JSON starej wersji → oczekiwany wynik.

### Planowane migracje

| Z → do | Zmiana |
|---|---|
| 1 → 2 | klucze `w\|A1\|u\|i`, `s\|…`, `g\|…` → stabilne ID według kolejności w `a1.json` z dnia migracji (mapa zapisana w kodzie migracji); `done` → ID lekcji; `apiKey` usunięty po przejściu na serwer AI |
| 2 → 3 | przeniesienie z KV do SQLDelight (`item_memory`, `lesson_completion`, `writing`, dziennik `log` → `review_log`, `days` → `daily_stats`); ustawienia zostają w KV |

## 5. Prywatność danych lokalnych

- Dane ucznia **nie opuszczają urządzenia**. Wyjątek: teksty wysyłane do AI (scenki, „Napisz o sobie”) po świadomym użyciu funkcji.
- Kopia zapasowa Androida: do czasu usunięcia `apiKey` dodać `dataExtractionRules`/`fullBackupContent`, które wykluczają klucz, albo trzymać klucz poza `AppState`.
- „Resetuj postęp” (`Store.reset`) zostawia `unlockAll`, `goal` i `apiKey`. Po przejściu na serwer AI zostawia tylko ustawienia.
- Przed dodaniem analityki: decyzja o grupie wiekowej ([01-wizja](01-wizja-i-zalozenia.md)), polityka prywatności i formularz „Data safety” w Google Play.
