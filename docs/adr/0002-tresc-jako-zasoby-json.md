# 0002. Treść kursu jako pakiety JSON w zasobach aplikacji

- **Status:** Przyjęta
- **Data:** 2026-11-21 (spisane wstecznie)

## Kontekst

Kurs to setki słówek, zdań, pytań i historyjek. Treść zmienia się częściej niż kod i powinien ją móc edytować ktoś, kto nie programuje.
Aplikacja ma działać offline od pierwszego uruchomienia.

## Decyzja

- Jeden plik JSON na poziom (`composeResources/files/a1.json`), wczytywany przez Compose Resources i kotlinx.serialization.
- Kod **generuje** ćwiczenia z treści (dystraktory, kafelki, luki), więc treść opisuje *materiał*, a nie konkretne zadania.
- `ignoreUnknownKeys = true`, więc nowe pola nie psują starszych wersji aplikacji.
- Ewolucja (osobne ADR/zadania): stabilne ID ([ADR-0004](0004-stabilne-id-tresci.md)), `schemaVersion`, źródła per część w YAML scalane w buildzie, walidacja w CI ([03 §4](../03-tresc-kursu.md#4-docelowy-model-treści)).

## Konsekwencje

- ✅ Nowa część albo poziom bez zmian w logice; offline; łatwe diffy po rozbiciu na pliki.
- ✅ Generowanie ćwiczeń daje różnorodność przy małej ilości treści.
- ⚠️ Jakość ćwiczeń zależy od dyscypliny treści (konwencje z [03](../03-tresc-kursu.md#konwencje-na-których-polega-kod)), stąd konieczność walidacji.
- ⚠️ Aktualizacja treści wymaga wydania aplikacji (do czasu ewentualnych pobieranych pakietów).

## Rozważane alternatywy

| Opcja | Dlaczego nie (na teraz) |
|---|---|
| Treść w bazie SQLite dołączonej do aplikacji | trudniejsza edycja i przegląd zmian; korzyść wydajnościowa pomijalna przy 100 KB |
| CMS + pobieranie z serwera | wymaga backendu i działania online przy pierwszym uruchomieniu; rozważymy dla A2+ |
| Treść w kodzie Kotlin | miesza role autora i programisty; każda poprawka to kompilacja |
