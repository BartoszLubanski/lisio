# 0006. Serwer pośredniczący dla AI

- **Status:** Odłożona (2026-11-21). Funkcje AI rozwijamy w przyszłości; do tego czasu w wydaniu są ukryte przełącznikiem funkcji, więc serwer przestał być warunkiem publikacji ([12-roadmapa](../12-roadmapa-i-dlug.md))
- **Data:** 2026-11-21

## Kontekst

Aplikacja woła Claude API bezpośrednio, a klucz wpisuje użytkownik. Zwykły użytkownik nie ma klucza.
Wbudowanie klucza w aplikację oznacza jego wyciek, bo każdy plik APK/IPA da się rozpakować. Nie ma też limitów kosztów
ani możliwości zmiany poleceń bez wydania aplikacji. Szczegóły w [06-ai](../06-ai.md).

## Decyzja

1. Własny, mały serwer HTTP, który trzyma klucz API w sekretach i jako jedyny rozmawia z Claude API.
2. Aplikacja wysyła **intencję** (`/v1/roleplay/turn`, `/v1/writing/feedback`, `/v1/mnemonic`, …) z ID części, a nie gotowe polecenie.
3. Polecenia, wybór modelu i parametry (`effort`, `max_tokens`) są na serwerze, wersjonowane.
4. Serwer używa **oficjalnego SDK Anthropic**. Technologia do wyboru przy wdrożeniu:
   - **Ktor (JVM) + Java SDK**: ten sam język, wspólne DTO z aplikacją (`:core:ai-contract`), hosting np. na Cloud Run / Fly.io;
   - **Cloudflare Workers + TypeScript SDK**: bez utrzymania serwera, płatność za użycie, wbudowane limity i KV.
5. Uwierzytelnienie anonimowe: token instalacji + Play Integrity / App Attest. Limity dzienne na instalację i globalny budżet.
6. Serwer nie przechowuje treści rozmów, loguje tylko metadane.

## Konsekwencje

- ✅ Klucz bezpieczny, koszty pod kontrolą, polecenia zmieniane bez wydania aplikacji, możliwość strumieniowania i structured outputs.
- ✅ Miejsce na przyszłe funkcje serwerowe (konta, synchronizacja, pakiety treści).
- ⚠️ Nowy element do utrzymania i monitorowania (dostępność, koszty, aktualizacje).
- ⚠️ Funkcje AI wymagają internetu i działającego serwera; aplikacja musi łagodnie obsłużyć brak serwera.
- ⚠️ Koszty AI ponosi projekt, więc potrzebna decyzja o modelu biznesowym przy większej skali.

## Rozważane alternatywy

| Opcja | Dlaczego nie |
|---|---|
| Klucz wbudowany w aplikację (zaszyfrowany/zaciemniony) | i tak do wyciągnięcia; brak limitów |
| Klucz użytkownika (stan obecny) | nikt poza testerami go nie ma; sklepy mogą zakwestionować |
| Gotowe „proxy AI” od dostawców BaaS | zależność od zewnętrznej usługi i jej modelu kosztów; mniej kontroli nad poleceniami i limitami. Do rozważenia, jeśli okaże się tańsze w utrzymaniu |
| Model na urządzeniu | jakość poprawek i rozmów niewystarczająca na małych modelach; rozmiar aplikacji |
