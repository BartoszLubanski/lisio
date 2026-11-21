# 08. UI i design system

## 1. Charakter wizualny

- **Przyjazny i lekki**: dużo bieli, zaokrąglone karty (14–16 dp), żywe kolory części, emoji jako ikony.
- **Przyciski „3D”** z cieniem pod spodem, które przy naciśnięciu „wciskają się”.
- **Maskotka**: lis 🦊 (ekran ładowania, dymek `FoxBubble` z poleceniami).
- **Typografia**: systemowa (brak własnych fontów), mocne grubości (`Black`, `ExtraBold`) w nagłówkach i przyciskach.
- **Tylko jasny motyw** (`lightColorScheme`). Ciemny motyw to świadoma decyzja na później: wymaga przeglądu wszystkich kolorów tła kart.

## 2. Kolory (`object C`, [`ui/Theme.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Theme.kt))

| Rola | Token | Wartość | Zastosowanie |
|---|---|---|---|
| Główny | `Primary` / `PrimaryDark` / `PrimaryLight` | #7B61FF / #5A43D6 / #F0EDFF | przyciski, akcenty, pogrubienia w treści |
| Sukces | `Ok` / `OkDark` / `OkLight` | #2BB673 / #1E9358 / #D9FBE6 | poprawna odpowiedź, postęp |
| Błąd | `Bad` / `BadDark` / `BadLight` | #FF5A5F / #D63F44 / #FFE3E3 | błędna odpowiedź, serca |
| Tekst | `Text` / `Muted` | #33334A / #8A8AA3 | treść / opisy pomocnicze |
| Linie | `Line` | #E6E6EE | obramowania, nieaktywne |
| Nagroda | `Gold` / `GoldDark` / `Orange` | #FFC63A / #E0A315 / #FFB020 | XP, seria |
| Ciekawostka | `FunBg` / `FunBorder` | #FFF6DB / #FFE08A | ramka „💡 Ciekawostka” |
| Dodatkowe | `Teal`, `Blue`, `Pink`, `Soft` | | tagi typów ćwiczeń, tła |
| Części | `UnitColors[8]` | cykl 8 kolorów | kolor karty części na ścieżce |

> ⚠️ `Muted` (#8A8AA3) na białym ma kontrast ok. 3,4:1, czyli poniżej WCAG AA (4,5:1) dla zwykłego tekstu.
> Używać tylko do tekstu ≥ 18 sp pogrubionego albo przyciemnić (np. #6E6E88).

**Docelowo:** przenieść kolory do `MaterialTheme.colorScheme` + własnego `LisColors` przez `CompositionLocal`,
zamiast odwoływać się do `C.Xxx` bezpośrednio. To warunek ciemnego motywu.

## 3. Komponenty ([`ui/Components.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/ui/Components.kt))

| Komponent | Do czego |
|---|---|
| `Btn3D` | główny przycisk akcji (Sprawdź, Dalej, Zacznij) |
| `GhostBtn` | akcja drugorzędna |
| `OptionCard` | opcja odpowiedzi (stany: zwykła / zaznaczona / poprawna / błędna) |
| `ProgressBar` | postęp lekcji, cel dnia |
| `StrengthBars` | siła pamięci elementu (0–4 paski) |
| `Tag` | etykieta typu ćwiczenia nad zadaniem („🗣️ POWIEDZ NA GŁOS”) |
| `Title` | polecenie zadania |
| `RichText` | treść z dozwolonym HTML ([03](03-tresc-kursu.md#dozwolony-html-w-polach-treści)) |
| `SpeakerButton` | odtworzenie lektora |
| `FoxBubble` | dymek lisa z tekstem do przetłumaczenia |
| `Pill` | mała plakietka (liczniki) |
| `SectionCard` | karta sekcji na ekranach zakładek |
| `FunBox`, `ExampleList`, `OptionList`, `ListenButtons` | w `LessonScreen.kt`, używane też w `AiScreens.kt`; do przeniesienia do komponentów |

## 4. Mapa ekranów

```
App
├─ HomeScreen (zakładki na dolnym pasku)
│  ├─ 🏠 Nauka      karta „Ucz się” (planer dnia), ścieżka części i lekcji, poziomy, test poziomujący
│  ├─ 🏋️ Trening    sesje treningowe, scenki AI, „Napisz o sobie”, „dlaczego to działa”
│  ├─ 📘 Gramatyka  lista tematów → ReaderScreen
│  ├─ 📖 Słówka     słownik z siłą pamięci
│  └─ 🦊 Profil     statystyki, „Skuteczność nauki”, ustawienia (cel, limit nowych, serca), przypomnienia, klucz API, reset
├─ LessonScreen     krok lekcji + stopka (Sprawdź / informacja zwrotna / Dalej)
├─ DoneScreen       wynik: XP, trafność, czas, „Teraz potrafisz…”
├─ ReaderScreen     gramatyka części do czytania
├─ ChatScreen       scenka z AI
└─ WriteScreen      „Napisz o sobie” z poprawą AI
```

## 5. Zasady tworzenia UI

1. **Composable ekranu przyjmuje stan i zdarzenia**, a nie kontroler: `XxxScreen(state, onEvent)`. Dzięki temu działa `@Preview` (cel docelowy, patrz [02](02-architektura.md#wzorzec-prezentacji-jednokierunkowy-przepływ-danych-udf)).
2. **Nowy element wizualny używany w ≥ 2 miejscach** trafia do komponentów, a nie jest kopiowany.
3. **Odstępy** w siatce 2/4/8/12/16/18/26 dp, jak w obecnym kodzie. Nie wymyślamy nowych wartości bez potrzeby.
4. **Emoji jako ikony** są w porządku, ale zawsze z tekstem obok albo z opisem dostępności.
5. **Animacje** krótkie (150–300 ms) i nigdy nie blokują odpowiedzi.
6. **Dźwięk** zawsze można wyłączyć (ustawienia `sound`, `audio`).
7. **Każdy nowy ekran działa na szerokim oknie i z klawiaturą** (desktop i web, [§8](#8-duże-ekrany-klawiatura-i-web)).

## 6. Dostępność (obecnie brak, do zrobienia)

| Wymaganie | Stan | Działanie |
|---|---|---|
| Opisy dla czytników ekranu | brak `contentDescription`/`semantics` | dodać do przycisków z samym emoji (🔊, ✕, mikrofon) i do `OptionCard` (stan: zaznaczona/poprawna) |
| Skalowanie tekstu | rozmiary w `sp` ✅ | sprawdzić układ przy 200% |
| Kontrast | `Muted` za jasny | patrz wyżej |
| Cel dotyku ≥ 48 dp | do sprawdzenia | przegląd małych elementów (`MiniChip`, `Pill`) |
| Informacja nie tylko kolorem | poprawna/błędna odpowiedź ma ✓/✗ i tekst ✅ | utrzymać |

## 7. Teksty i tłumaczenia

Dziś ok. 170 linii z polskimi tekstami jest wpisanych bezpośrednio w kod (`ui/*.kt`).

**Zasada od teraz:** nowe teksty UI trafiają do `composeResources/values/strings.xml` i są używane przez `stringResource(Res.string.xxx)`.
Istniejące przenosimy przy okazji zmian w danym ekranie. Treść kursu zostaje w JSON, nie w `strings.xml`.

Nazewnictwo kluczy: `<ekran>_<element>[_<wariant>]`, np. `lesson_check`, `lesson_feedback_correct`, `profile_reminder_title`.
Liczby mnogie (dzień / dni) przez `pluralStringResource`, a nie przez `if` w kodzie (dziś: `LessonController.finish`).

## 8. Duże ekrany, klawiatura i web

Dotyczy desktopu i webu ([ADR-0010](adr/0010-platformy-docelowe.md)), a przy okazji tabletów.

| Zasada | Jak |
|---|---|
| Treść czytelna na szerokim oknie | kolumna treści wyśrodkowana, maks. ok. 600 dp szerokości; tło poza kolumną w kolorze `Soft` |
| Układ zależny od szerokości | klasy rozmiaru okna (kompaktowe < 600 dp, średnie, szerokie); na szerokim dolny pasek zakładek może przejść w boczny |
| Klawiatura w lekcji | Enter = „Sprawdź” / „Dalej”, klawisze 1–4 = wybór opcji, Esc = zamknij lekcję |
| Mysz | stan najechania (hover) na kartach opcji i przyciskach |
| Wstecz | Esc na desktopie, przycisk „wstecz” przeglądarki na webie (`PlatformBackHandler`) |
| Fonty na webie | Compose na webie rysuje na kanwie i nie korzysta z fontów przeglądarki. Od Compose 1.12 brakujące znaki (polskie litery, emoji) są doczytywane automatycznie; sprawdzić przy pierwszym uruchomieniu i ewentualnie dołączyć własny font |
| Rozmiar pobierania na webie | pierwsze wejście to kilka–kilkanaście MB; pokazać ekran ładowania z lisem |

Grafiki zamiast emoji ([03 §4.6](03-tresc-kursu.md#46-grafiki-i-nagrania)) dodatkowo ujednolicą wygląd między platformami, bo emoji różnią się między systemami.
