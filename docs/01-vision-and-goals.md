# 01. Wizja i założenia

## Po co jest Lisio

Lisio uczy angielskiego osoby mówiące po polsku. Robi to w krótkich, codziennych sesjach (5–10 minut), z naciskiem na:

- **trudności typowe dla Polaków**: pary dźwięków (ship/sheep, think/sink), typowe błędy („Good night” na powitanie),
  wyjaśnienia gramatyki odwołujące się do polskiego,
- **trwałe zapamiętywanie** przez rozłożone powtórki, a nie tylko „przerabianie” lekcji,
- **mówienie i słuchanie**, a nie tylko klikanie: lektor, dyktanda, mikrofon, rozmowy z AI.

## Cel projektu

**Lisio to projekt portfolio i projekt do nauki, a nie produkt komercyjny.** Mimo to robimy go tak, jakby był komercyjny,
bo właśnie tego chcemy się nauczyć i to pokazać:

- profesjonalne repozytorium (historia commitów, CI, testy, dokumentacja i decyzje architektoniczne),
- przemyślana architektura i kod gotowy na rozwój,
- prawdziwe wydanie (Google Play, później App Store) ze wszystkimi wymogami sklepów i RODO,
- cztery platformy z jednego kodu: Android, iOS, desktop, web ([ADR-0010](adr/0010-platformy-docelowe.md)),
- konto i synchronizacja postępu ([ADR-0011](adr/0011-backend-konta-synchronizacja.md)).

Konsekwencje:
- **Brak modelu biznesowego.** Nie projektujemy płatności ani reklam. Decyzje „biznesowe” (np. koszty usług) traktujemy jako ćwiczenie, a nie wymóg.
- **AI jest odłożone na przyszłość** ([ADR-0006](adr/0006-serwer-posredniczacy-ai.md)). Kod zostaje, ale w wydaniu funkcje AI są ukryte, dopóki nie wrócimy do nich jako osobnego etapu.
- **Priorytet mają rzeczy wartościowe w portfolio i edukacyjne** ([12-roadmapa](12-roadmapa-i-dlug.md)).

## Dla kogo

| Persona | Opis | Wpływ na produkt |
|---|---|---|
| **Nastolatek 13+** | Uczy się angielskiego w szkole i chce poćwiczyć w domu | Prosty język, emoji, grywalizacja |
| **Dorosły początkujący** | Wraca do angielskiego albo zaczyna od zera | Test poziomujący, praktyczne sytuacje (kawiarnia, lekarz, dworzec) |

> **Rekomendacja (do potwierdzenia przed wydaniem): grupa docelowa 13+ / dorośli.** Treść jest przyjazna i prosta, ale aplikacja
> nie jest kierowana do dzieci. Kierowanie do dzieci oznacza dodatkowe wymagania (Google Play Families Policy, Apple Kids Category,
> RODO art. 8, czyli zgoda rodzica poniżej 16 lat w Polsce), które w projekcie niekomercyjnym nic nie wnoszą, a mocno komplikują konta, analitykę i AI.
> Przy tej decyzji warto poprawić teksty sugerujące dziecko (np. polecenie skojarzeń AI mówi o „dziecku”).

## Zasady produktowe

1. **Offline przede wszystkim.** Cały kurs, powtórki i postęp działają bez internetu. Konto, synchronizacja i AI to dodatki, nie warunek.
2. **Krótko i codziennie.** Lekcja trwa 2–4 minuty. Cel dzienny i seria dni motywują do regularności, nie do maratonów.
3. **Błąd to informacja, nie kara.** Każdy błąd ma wyjaśnienie („why”), a błędne zadanie wraca na koniec lekcji.
4. **Po polsku, gdy uczymy; po angielsku, gdy ćwiczymy.** Instrukcje i wyjaśnienia są po polsku, materiał po angielsku.
5. **Treść oddzielona od kodu.** Nowy poziom to nowy plik treści, a nie nowy kod.
6. **Prywatność domyślnie.** Postęp zostaje na urządzeniu. Nie zbieramy danych osobowych bez wyraźnej potrzeby i zgody.

## Zakres

### Jest (MVP, poziom A1)
- 22 części A1 w 4 działach, każda ma 6 lekcji: gramatyka, nowe słowa I i II, zdania, powtórka, historyjka.
- 13 typów ćwiczeń: obrazek, wybór, wpisywanie, dyktando, wybór zdania, luka, układanie zdania (też ze słuchu), mówienie, pary, quiz gramatyczny, pytanie do historyjki, pary minimalne.
- Rozłożone powtórki, rozgrzewka przed lekcją, sesje treningowe (powtórka dnia, błędy, słuch, mówienie, gramatyka, wymowa).
- Test poziomujący, listy „Teraz potrafisz…” (can-do), XP, seria dni, cel dzienny, serca.
- Codzienne przypomnienia.
- AI (scenki z rozmową, poprawa tekstu „Napisz o sobie”, skojarzenia): **kod istnieje, ale funkcje są odłożone** i w wydaniu będą ukryte.

### W planie
- Desktop i web z tego samego kodu ([ADR-0010](adr/0010-platformy-docelowe.md)).
- Konto (opcjonalne) i synchronizacja postępu między urządzeniami ([ADR-0011](adr/0011-backend-konta-synchronizacja.md)).
- Grafiki zamiast emoji i pobierane pakiety treści ([03](03-tresc-kursu.md#46-grafiki-i-nagrania)).

### Nie robimy (na razie)
- Płatności, abonamentów i reklam (projekt niekomercyjny).
- Innych języków niż angielski i innych języków interfejsu niż polski (kod przygotowujemy na i18n, patrz [08](08-ui-i-design-system.md)).
- Rankingów i funkcji społecznościowych.

## Miary sukcesu (propozycja)

**Jakość projektu (portfolio)**

| Miara | Cel | Skąd dane |
|---|---|---|
| CI na zielono na `main` | zawsze | GitHub Actions |
| Pokrycie testami logiki domeny | ≥ 80% | raport pokrycia w CI |
| Platformy budowane w CI | Android, desktop, web (+ iOS na macOS) | CI |
| Działające demo w przeglądarce | link w README | GitHub Pages |
| Aplikacja w Google Play | testy zamknięte → produkcja | Play Console |
| Sesje bez awarii | ≥ 99,5% | raporty awarii (etap 5) |

**Skuteczność nauki**

| Miara | Cel | Skąd dane |
|---|---|---|
| Trafność odpowiedzi w zaległych powtórkach | 80–90% | dziennik odpowiedzi ([04](04-silnik-nauki.md)) |
| Średnia seria dni (testerzy) | ≥ 4 | lokalny stan |
| Ukończone części na użytkownika w 30 dni | ≥ 3 | lokalny stan / synchronizacja |

Trafność poniżej 80% oznacza za trudne powtórki, powyżej 90% za łatwe. To główny wskaźnik do strojenia algorytmu powtórek.

## Ograniczenia

- Jedna osoba rozwija projekt, więc architektura ma być **prosta i zrozumiała**, a nie „korporacyjna”. Każda warstwa abstrakcji musi się opłacać.
- Brak budżetu na płatne usługi: wybieramy darmowe plany (backend, hosting strony, CI). Płatne AI jest odłożone.
- iOS budujemy tylko na Macu. Rozwój odbywa się na Windowsie, więc iOS testujemy rzadziej.
- Web (Compose Multiplatform na Wasm) jest w becie, więc liczymy się z drobnymi problemami na tej platformie.
