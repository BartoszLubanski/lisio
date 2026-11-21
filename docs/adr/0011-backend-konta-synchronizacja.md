# 0011. Backend: konta i synchronizacja postępu

- **Status:** Proponowana (wybór dostawcy przy rozpoczęciu etapu „Konto i synchronizacja”)
- **Data:** 2026-11-21

## Kontekst

Chcemy, żeby uczeń mógł założyć konto, przenieść postęp na nowy telefon i uczyć się na kilku urządzeniach (także desktop i web, [ADR-0010](0010-platformy-docelowe.md)).
Projekt jest niekomercyjny (portfolio), ale ma działać „jak w produkcji”: bezpiecznie, zgodnie z RODO i wymaganiami sklepów.
Funkcje AI są odłożone ([ADR-0006](0006-serwer-posredniczacy-ai.md)), więc backend nie musi na razie hostować serwera AI.

## Decyzja

### Zasady niezależne od dostawcy

1. **Najpierw lokalnie (local-first).** Telefon jest źródłem prawdy (SQLDelight, [ADR-0008](0008-trwalosc-danych.md)), a nauka działa offline. Backend służy do kopii i synchronizacji.
2. **Backend za interfejsami** (`AuthRepository`, `SyncRepository`). Żaden ekran ani silnik nauki nie zna dostawcy.
3. **Konto opcjonalne.** Na start konto anonimowe, niewidoczne dla ucznia. Propozycja założenia prawdziwego konta pojawia się w dobrym momencie (np. po 3 dniach serii). Podpięcie Google, Apple albo e-maila (link bez hasła) **zachowuje postęp**.
4. **Synchronizacja paczkami** (po lekcji/sesji), a nie po każdej odpowiedzi:
   - dziennik odpowiedzi tylko się dopisuje, więc łączy się bez konfliktów,
   - przy pamięci elementu wygrywa nowsza odpowiedź (`last`),
   - ustawienia: wygrywa nowsza zmiana.
5. **Co trafia na serwer:** profil (poziom, cel, limit nowych elementów, grupa wiekowa), pamięć elementów (jeden rekord/dokument na poziom albo element), dziennik i statystyki dzienne, teksty „Napisz o sobie” (tylko za zgodą).
   **Co nie trafia:** treść kursu (pakiety plików + CDN), rozmowy z AI, sekrety.
6. **Grafiki i treść**: pakiety plików w magazynie plików dostawcy z CDN, odwołania po stałym ID ([03](../03-tresc-kursu.md)). A1 zostaje w aplikacji.
7. **Wymagania:** dane w regionie UE, usuwanie konta w aplikacji, polityka prywatności, „Zaloguj przez Apple” na iOS przy logowaniu Google, reguły dostępu „każdy widzi tylko swoje dane”.

### Dostawca: rekomendacja Supabase

| Kryterium | Supabase | Firebase |
|---|---|---|
| Klient Kotlin Multiplatform | `supabase-kt`, wspiera Android, Apple, JVM i wasmJs | brak oficjalnego; GitLive (społeczność) owija SDK Androida/iOS, a desktop przez nieoficjalny port SDK Androida |
| Model danych | Postgres (SQL): łatwa analiza dziennika nauki, relacje | Firestore (NoSQL): analiza przez eksport do BigQuery |
| Konta | anonimowe + łączenie tożsamości, OAuth, e-mail | anonimowe + łączenie, bardzo dojrzałe |
| Ochrona przed nadużyciami | RLS (reguły w bazie) | reguły + App Check (Play Integrity / App Attest) |
| Zdalna konfiguracja, A/B | brak wbudowanych (tabela konfiguracji albo zewnętrzna usługa) | Remote Config + A/B Testing |
| Raporty awarii | zewnętrzne (np. Sentry) | Crashlytics (tylko Android/iOS) |
| Funkcje serwerowe | Edge Functions (TypeScript/Deno) | Cloud Functions (wymagają planu płatnego Blaze) |
| Darmowy plan | jest; nieaktywne projekty bywają usypiane | jest; dzienne limity operacji |
| Wartość w portfolio | SQL, Postgres, RLS | ekosystem Google, bardzo popularny w ofertach Android |

**Rekomendacja:** **Supabase**, bo jako jedyny ma klienta na wszystkie cztery platformy, a baza SQL ułatwia analizę skuteczności nauki.
Firebase pozostaje dobrym wyborem, jeśli priorytetem byłyby Remote Config/A/B i Crashlytics albo gdyby desktop i web wypadły z planów.
Ostateczny wybór zapada przy starcie etapu ([12-roadmapa](../12-roadmapa-i-dlug.md)). Wtedy ten ADR zmienia status na „Przyjęta” z nazwą dostawcy.

## Konsekwencje

- ✅ Postęp nie ginie przy zmianie telefonu; nauka na kilku urządzeniach.
- ✅ Dzięki interfejsom zmiana dostawcy dotyka tylko warstwy danych.
- ⚠️ Synchronizacja i łączenie kont to najbardziej złożona część projektu (konflikty, offline, testy).
- ⚠️ Nowe obowiązki prawne (polityka prywatności, usuwanie konta, ewentualnie zgoda rodzica).
- ⚠️ Zależność od zewnętrznej usługi i jej darmowego planu.

## Rozważane alternatywy

| Opcja | Dlaczego nie (teraz) |
|---|---|
| Własny serwer (Ktor + Postgres) | najwięcej nauki backendu, ale też najwięcej pracy i utrzymania (hosting, bezpieczeństwo, kopie zapasowe) |
| Bez kont (tylko eksport/import pliku) | proste, ale bez synchronizacji między urządzeniami i mało „produkcyjne” |
| Google Play Games / iCloud | tylko jedna platforma |
