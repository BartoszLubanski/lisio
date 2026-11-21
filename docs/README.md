# Wiki projektu Lisio 🦊

Dokumentacja techniczna i produktowa aplikacji **Lisio**, czyli aplikacji do nauki angielskiego dla osób mówiących po polsku.
Lisio jest napisane w Kotlin Multiplatform z Compose Multiplatform: dziś Android i iOS, w planie desktop i web ([ADR-0010](adr/0010-platformy-docelowe.md)).

To **projekt portfolio i projekt do nauki**, robiony według standardów komercyjnych: repozytorium, CI, testy, architektura, prawdziwe wydanie ([01](01-wizja-i-zalozenia.md#cel-projektu)).

Wiki opisuje **stan obecny** (co jest w kodzie dziś) i **stan docelowy** (jak chcemy, żeby projekt wyglądał, gdy urośnie).
Przy każdej rozbieżności podajemy, w którym etapie roadmapy ją zamykamy.

## Spis treści

| # | Dokument | Kiedy czytać |
|---|---|---|
| 01 | [Wizja i założenia](01-wizja-i-zalozenia.md) | Na start. Dla kogo, po co, czego nie robimy |
| 02 | [Architektura](02-architektura.md) | Przed każdą większą zmianą w kodzie |
| 03 | [Treść kursu](03-tresc-kursu.md) | Przy dodawaniu i edycji lekcji, słówek, poziomów |
| 04 | [Silnik nauki](04-silnik-nauki.md) | Przy zmianach w ćwiczeniach, powtórkach, XP |
| 05 | [Dane i stan](05-dane-i-stan.md) | Przy zmianach w zapisie postępu i ustawień |
| 06 | [AI (Claude)](06-ai.md) | Gdy wrócimy do AI (dziś odłożone) |
| 07 | [Platformy](07-platformy.md) | Przy lektorze, mikrofonie, powiadomieniach, iOS, desktopie i webie |
| 08 | [UI i design system](08-ui-i-design-system.md) | Przy nowych ekranach i komponentach |
| 09 | [Konwencje kodu i testy](09-konwencje-i-testy.md) | Zawsze, przed pierwszym commitem |
| 10 | [Build i wydanie](10-build-i-wydanie.md) | Konfiguracja środowiska, CI, publikacja w sklepach |
| 11 | [Poradniki](11-poradniki.md) | Instrukcje krok po kroku: nowa część, nowe ćwiczenie, nowy ekran |
| 12 | [Roadmapa i dług techniczny](12-roadmapa-i-dlug.md) | Planowanie pracy |
| 13 | [Badania: skuteczna nauka i konkurencja](13-badania.md) | Przed zmianami w metodzie nauczania |
| – | [Słownik pojęć](slownik.md) | Gdy nie wiesz, czym jest „część”, „pudełko” albo „rozgrzewka” |
| – | [Decyzje architektoniczne (ADR)](adr/README.md) | Dlaczego coś jest zrobione tak, a nie inaczej |

## Projekt w jednym akapicie

Cała logika i cały interfejs są we wspólnym kodzie (`composeApp/src/commonMain`). Platformy dostarczają tylko
lektora, rozpoznawanie mowy, zapis danych i powiadomienia przez interfejs `PlatformServices`.
Treść kursu to plik JSON w zasobach aplikacji (dziś tylko poziom A1: 22 części po 6 lekcji).
Postęp ucznia jest zapisywany lokalnie na urządzeniu. Powtórki działają w systemie pudełek (Leitner), z ocenami odpowiedzi,
limitem dla samego rozpoznawania i planerem dnia, który kieruje najpierw do powtórek (silnik nauki v2, [ADR-0009](adr/0009-silnik-nauki-v2.md)).
Funkcje AI (scenki, poprawa tekstów, skojarzenia) wołają Claude API. Są **odłożone na przyszłość** i w wydaniu będą ukryte. Aplikacja działa w pełni offline.
W planie jest opcjonalne konto i synchronizacja postępu między urządzeniami ([ADR-0011](adr/0011-backend-konta-synchronizacja.md)).

## Stan projektu (2026-11-21)

- ✅ Android: kompiluje się i działa (`assembleDebug`), 32 testy przechodzą.
- ✅ Silnik nauki v2 ([04](04-silnik-nauki.md)).
- ⚠️ iOS: kod Kotlin gotowy, ale w repozytorium nie ma projektu Xcode ([07-platformy](07-platformy.md#3-ios)).
- ⏳ Desktop i web: zaplanowane (etapy 2 i 4 roadmapy); najpierw aktualizacja Kotlina i Compose.
- ⏸️ AI: odłożone. Do czasu powrotu do AI funkcje w wydaniu będą ukryte ([06-ai](06-ai.md)).
- ⚠️ Projekt nie jest jeszcze repozytorium git. To pierwszy krok roadmapy ([12-roadmapa](12-roadmapa-i-dlug.md)).
- ⚠️ Tryb testowy (wszystkie lekcje odblokowane) jest domyślnie włączony.

## Zasady utrzymania wiki

1. Zmiana w kodzie, która unieważnia zdanie w wiki, aktualizuje wiki **w tym samym commicie**.
2. Decyzję architektoniczną (nowa biblioteka, nowy moduł, zmiana sposobu zapisu danych) zapisujemy jako ADR w [`adr/`](adr/README.md).
3. Linki do kodu podajemy względnie (`../composeApp/...`), żeby działały w IDE i na GitHubie.
4. Piszemy po polsku. Nazwy z kodu zostawiamy w oryginale (`LessonController`, `AppState`).
