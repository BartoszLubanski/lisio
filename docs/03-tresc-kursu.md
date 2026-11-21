# 03. Treść kursu

Treść to najcenniejszy zasób projektu: 22 części A1 to ok. 220 słówek, 220 zdań, 140 pytań gramatycznych, 22 historyjki, 22 scenki i 6 grup par minimalnych.
Kod generuje z niej ćwiczenia, więc **jakość i spójność treści decyduje o jakości lekcji**.

## 1. Gdzie jest i jak trafia do aplikacji

- Plik: [`composeApp/src/commonMain/composeResources/files/a1.json`](../composeApp/src/commonMain/composeResources/files/a1.json)
- Wczytanie: `App.kt` → `Res.readBytes("files/a1.json")` → `Json { ignoreUnknownKeys = true }` → `Course`
- Modele: [`model/Course.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/model/Course.kt)
- Poziomy: lista `LEVELS` w `ui/AppController.kt`. Gotowy jest tylko A1 (`ready = true`), a `AppController.course` zwraca kurs tylko dla A1.

`ignoreUnknownKeys = true` oznacza, że **nowe pola w JSON nie psują starszej wersji aplikacji**. Na tym opiera się zgodność wstecz treści.

## 2. Schemat (stan obecny)

```
Course
├─ level: "A1"
├─ units: [CourseUnit]                 kolejność = kolejność na ścieżce
│  ├─ sec?: "A1.1 · Pierwsze kroki"    nagłówek działu, tylko w pierwszej części działu
│  ├─ title, desc, icon (emoji)
│  ├─ words: [Word]                    DOKŁADNIE 10 (lekcje dzielą je 5 + 5)
│  │  └─ en, pl, emoji?, alts?         alts = akceptowane warianty odpowiedzi (hi ↔ hello)
│  ├─ sent: [Sentence]                 10 zdań (lekcje biorą zakresy 0–3, 3–6, 5–9)
│  │  └─ en, pl
│  ├─ gram: Grammar
│  │  ├─ topic
│  │  ├─ cards: [GramCard]             3–4 karty: h (nagłówek), body (HTML), ex: [Sentence]
│  │  ├─ mist: { bad, good, why(HTML) }   częsty błąd
│  │  ├─ fun (HTML)                    ciekawostka; w Kotlinie pole `funFact` (fun to słowo kluczowe)
│  │  └─ quiz: [Quiz]                  6–7 pytań: q, o[0] = POPRAWNA, o[1..] = dystraktory, why (tekst)
│  ├─ story: Story
│  │  ├─ title, who: [{id, name, emoji, pitch}]   pitch = wysokość głosu lektora
│  │  ├─ lines: [{who, en, pl}]        6–8 linii
│  │  └─ q: [{at, q, o}]               at = numer linii (od 1), po której pada pytanie; o[0] poprawna
│  ├─ cando: [String]                  2 zdania „Potrafię…”, pokazywane po ukończeniu części
│  ├─ role?: { pl, ai, start }         scenka AI: opis po polsku, instrukcja dla AI po angielsku, pierwsza kwestia AI
│  └─ write?: { p, ex }                zadanie „Napisz o sobie”: polecenie po polsku + przykład
└─ pairs: [PairGroup]                  pary minimalne (trening wymowy)
   └─ sound, tip (HTML), pairs: [{a, b, aPl, bPl}]
```

### Konwencje, na których polega kod

| Konwencja | Dlaczego | Co się psuje, gdy złamiesz |
|---|---|---|
| `o[0]` to poprawna odpowiedź (quiz, pytania historyjki) | Kod tasuje opcje i porównuje z `o[0]` | Zła odpowiedź jest uznawana za dobrą |
| 10 słówek w części | `wordLesson` bierze `take(5)` / `drop(5)` | Nierówne lekcje, puste ćwiczenia |
| ≥ 4 słówka z `emoji` w części | Ćwiczenie „obrazek” potrzebuje 4 opcji | Zamiast obrazka pojawia się zwykły wybór |
| Zdania `sent` mają ≥ 7 pozycji | Lekcja II bierze `subList(3, 7)` | Mniej zdań w lekcji |
| `story.q[].at` mieści się w `1..lines.size` | Pytanie pojawia się po linii `at` | Pytanie nigdy się nie pokaże |
| `story.lines[].who` istnieje w `who[].id` | Dymek i głos lektora | Brak mówiącego |
| Słowa w `words[].en` bez interpunkcji | Porównanie po `normAnswer` | Odpowiedź nie przechodzi |
| Przedimki `a/an/the/to` na początku odpowiedzi są ignorowane | `normAnswer` je usuwa | — (to celowe) |
| Pierwsze słowo zdania wielką literą, tylko `.` `,` `!` `?` | `tokens()` usuwa tylko te znaki | Kafelki z dziwną interpunkcją |

### Dozwolony HTML w polach treści

Pola `body`, `mist.why`, `fun` i `tip` są renderowane przez `parseRich` ([`logic/Text.kt`](../composeApp/src/commonMain/kotlin/pl/lisio/app/logic/Text.kt)). Obsługiwane są tylko:

| Znacznik | Efekt |
|---|---|
| `<b>`, `<strong>` | pogrubienie (kolor akcentu) |
| `<s>` | przekreślenie (np. błędna forma) |
| `<br>` | nowa linia |
| `<table><tr><td>` | prosta tabela (atrybuty jak `class="gt"` są ignorowane) |
| `&amp; &lt; &gt; &nbsp; &quot;` | encje |

Inne znaczniki są **po cichu pomijane**. Pola `quiz[].why`, `cando` i wszystkie `pl`/`en` to zwykły tekst bez HTML.

## 3. Zasady redakcyjne

1. **Polski naturalny, nie tłumaczenie słowo w słowo.** `"pl": "Miło cię poznać."`, a nie „Miło spotkać ciebie.”
2. **Angielski brytyjski czy amerykański?** Lektor ma `en-US`. Słownictwo: tam, gdzie się różni, podajemy wariant amerykański, a brytyjski dodajemy w `alts` (np. `"en": "fall", "alts": ["autumn"]`). *Decyzja do potwierdzenia.*
3. **Dystraktory muszą być wiarygodne**: ta sama część mowy i podobna długość, ale jednoznacznie błędne.
4. **Każdy błąd ma „why”**: krótkie (1 zdanie), po polsku, wyjaśnia regułę, a nie tylko powtarza poprawną odpowiedź.
5. **Zdania używają słówek z tej i wcześniejszych części.** Nowe słowo w zdaniu bez wprowadzenia to błąd treści.
6. **Długość zdań na A1**: 3–8 słów. Historyjki: 6–8 linii, 2–3 pytania.
7. **Scenki AI (`role.ai`)** opisują postać, miejsce i cel rozmowy po angielsku, w 1–2 zdaniach. Bez instrukcji formatowania (te są w poleceniu systemowym, [06-ai](06-ai.md)).
8. **Treść dla młodszego odbiorcy**: bez alkoholu, przemocy i polityki. Imiona różnorodne, ale proste.

## 4. Docelowy model treści

### 4.1 Stabilne identyfikatory ([ADR-0004](adr/0004-stabilne-id-tresci.md))

Dziś postęp jest przypisany do **pozycji** w pliku (`w|A1|3|7`). Docelowo każdy element ma trwały `id`:

```json
{ "id": "a1.u04.family", "title": "Rodzina", ...,
  "words": [ { "id": "a1.w.mother", "en": "mother", "pl": "mama", "emoji": "👩" } ],
  "sent":  [ { "id": "a1.s.u04.01", "en": "This is my mother.", "pl": "To jest moja mama." } ],
  "gram": { "quiz": [ { "id": "a1.g.u04.01", "q": "...", "o": ["..."] } ] } }
```

Reguły ID:
- małe litery, cyfry, kropki i myślniki; **nigdy się nie zmienia** po wydaniu, nawet gdy zmienia się tekst,
- usunięty element nie oddaje swojego ID innemu,
- słowa mają ID niezależne od części (`a1.w.mother`), więc to samo słowo w dwóch częściach ma jedną pamięć,
- poprawka literówki zostawia ID; zmiana znaczenia (inne słowo) dostaje nowe ID.

Migracja: jednorazowe mapowanie `w|A1|<unit>|<idx>` → `id` na podstawie kolejności w obecnym `a1.json` ([05-dane](05-dane-i-stan.md#4-migracje)).

### 4.2 Metadane pakietu

```json
{ "schemaVersion": 2, "contentVersion": "2026.12.1", "language": "en", "uiLanguage": "pl",
  "level": "A1", "units": [...], "pairs": [...] }
```

- `schemaVersion`: kształt danych. Aplikacja odmawia wczytania wersji wyższej, niż zna, i pokazuje „zaktualizuj aplikację”.
- `contentVersion`: wersja treści, do diagnostyki i przyszłego pobierania pakietów.

### 4.3 Źródła treści a plik w aplikacji

Jeden plik o rozmiarze 112 KB jest trudny do przeglądania w diffach. Docelowo:

```
content/en-pl/a1/
├─ course.yaml            metadane, kolejność części, działy
├─ u01-greetings.yaml     jedna część = jeden plik
├─ ...
└─ pairs.yaml
```

Narzędzie `:tools:content` (albo prosty skrypt na start) **waliduje i scala** źródła do `composeResources/files/en-pl-a1.json`. Uruchamiamy je w CI.

### 4.4 Walidacja

Test w `commonTest` (krok 1 roadmapy, do zrobienia od razu) wczytuje każdy pakiet i sprawdza:

- wszystkie reguły z tabeli „Konwencje” powyżej,
- unikalność `id` w całym poziomie,
- `o` ma ≥ 2 elementy, bez duplikatów, i `o[0]` nie jest pusty,
- HTML tylko z dozwolonych znaczników, z domkniętymi `<b>` i `<s>`,
- brak podwójnych spacji i spacji przed interpunkcją,
- zdania mają tokeny, z których da się zbudować ćwiczenie „ułóż zdanie” (≥ 2 słowa),
- ostrzeżenia (nie błędy): słowo w zdaniu spoza słownika tej i wcześniejszych części, zdanie dłuższe niż 10 słów na A1.

### 4.5 Kolejne poziomy i rozmiar aplikacji

- A1 zostaje **w aplikacji** (działa od pierwszego uruchomienia, offline).
- A2+ można dołączyć do aplikacji (prościej) albo **pobierać jako pakiety** (mniejsza aplikacja, aktualizacje treści bez wydania). Pakiet pobrany ma sumę SHA-256 i jest buforowany lokalnie.
- Decyzję podejmujemy przy A2. Do ok. 1 MB treści na poziom dołączanie do aplikacji jest w pełni akceptowalne.

### 4.6 Grafiki i nagrania

Treść wskazuje grafikę po stałym ID (np. `"img": "a1.w.cat"`), a nie po adresie URL; emoji zostaje jako zapas. Grafiki A1 są w aplikacji (WebP albo wektor, ok. 2–5 MB). Kolejne poziomy to pakiety (JSON + grafiki + nagrania) z wersją i sumą kontrolną, pobierane z magazynu plików backendu przez CDN ([ADR-0011](adr/0011-backend-konta-synchronizacja.md)). Kolejność szukania: aplikacja → pobrany pakiet → emoji. Nigdy w bazie danych ani jako base64 w JSON.

## 5. Statystyki A1 (stan na 2026-11-21)

| Dział | Części |
|---|---|
| A1.1 · Pierwsze kroki | Powitania, O mnie, Liczby, Kolory, Rodzina, Jedzenie |
| A1.2 · Mój świat | Zwierzęta, W kawiarni, Dom, Szkoła, Ubrania, Ciało |
| A1.3 · Codzienność | Dni i miesiące, Czas, Mój dzień, Hobby i sport, Pogoda |
| A1.4 · W świecie | Miasto, Zakupy, Zawody, Podróże, Uczucia |

Każda część: 10 słówek, 10 zdań, 3–4 karty gramatyki, 6–7 pytań, historyjka (6–8 linii, 2–3 pytania), 2 can-do, scenka i zadanie pisemne.
Pary minimalne: 6 grup.
