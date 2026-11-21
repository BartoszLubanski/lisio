# 13. Badania: jak skutecznie uczyć i jak robi to konkurencja

Zebrane 2026-11-21. Ten dokument jest **podstawą decyzji o silniku nauki** ([04](04-silnik-nauki.md), [ADR-0009](adr/0009-silnik-nauki-v2.md)).
Przy każdym wniosku podajemy siłę dowodów. Wiele popularnych twierdzeń o nauce języków opiera się na małych badaniach
albo materiałach firm, więc rozróżniamy, co jest solidne, a co tylko obiecujące.

**Legenda siły dowodów:** 🟢 solidne (metaanalizy, wiele replikacji) · 🟡 obiecujące (pojedyncze badania, wyniki mieszane) · ⚪ dane firm / brak niezależnej weryfikacji.

---

## 1. Nauka o uczeniu się: wnioski i co z nich robimy

| # | Wniosek | Dowody | Co robimy w Lisio |
|---|---|---|---|
| 1 | **Testowanie się (przypominanie) i rozkładanie nauki w czasie** to dwie najskuteczniejsze techniki z dziesięciu ocenianych; działają w każdym wieku i dla różnych typów testów | 🟢 Dunlosky i in. 2013 | Rdzeń aplikacji: zadania zamiast czytania, powtórki w rosnących odstępach (już jest) |
| 2 | **Przypominanie daje większy efekt niż rozpoznawanie**, ale testy wyboru też działają | 🟢/🟡 Rowland 2014 (przypominanie > rozpoznawanie); Adesope 2017 (wybór co najmniej równie skuteczny) | Rozpoznawanie (wybór) jest wartościowe na start, ale **samo rozpoznanie nie może utrwalić elementu**: limit pudełka dla ćwiczeń wyboru |
| 3 | **Kierunek ćwiczenia ma znaczenie**: EN→PL jest skuteczniejszy na minutę i dla początkujących; PL→EN daje większy przyrost umiejętności czynnej. Najlepiej mieszać | 🟡 przegląd badań nad kierunkiem fiszek (wyniki zależne od poziomu i rodzaju testu) | Na początku EN→PL (obrazek, wybór znaczenia), potem PL→EN (wpisz, ułóż, powiedz). Ćwiczenie adaptacyjne już tak dobiera |
| 4 | **Zgadywanie przed nauką z natychmiastową informacją zwrotną** (pretesting) poprawia zapamiętanie, także w parach słowo–obrazek jak w aplikacjach | 🟡→🟢 seria badań nad pretestingiem; Chua i Pan 2026 (4 eksperymenty, pary słowo–obraz) | Pierwsze spotkanie ze słowem może być zgadywaniem. **Błąd przy pierwszym spotkaniu nie kosztuje serca**, a informacja zwrotna pokazuje słowo, znaczenie i wymowę |
| 5 | **Jedno spotkanie to za mało.** Rozpoznanie wymaga wielu spotkań (szacunki ok. 8–12 w tekście), a czynne użycie jeszcze więcej | 🟡 Webb 2007 i późniejsze (konkretne liczby sporne, różnica rozpoznanie/użycie spójna) | Słowo wraca w różnych formach: lekcja, rozgrzewka, powtórki, zdania, historyjki |
| 6 | **Optymalna trudność ok. 85% trafień** | 🟡 Wilson i in. 2019 (model teoretyczny i proste zadania; przenoszenie na szkołę to spekulacja) | Cel trafności w powtórkach: **80–90%**. To główna metryka strojenia (liczona z dziennika odpowiedzi) |
| 7 | **Informacja zwrotna typu „podpowiedź, popraw sam”** (prompt) daje większe efekty niż samo podanie poprawnej formy (recast); młodsi uczniowie korzystają z niej bardziej | 🟡 Lyster i Saito 2010 (15 badań w klasie; wynik dyskutowany) | **Druga szansa**: przy prawie dobrej odpowiedzi podpowiedź i jeszcze jedna próba, zanim pokażemy rozwiązanie |
| 8 | **Przeplatanie tematów** pomaga w gramatyce; w słownictwie wyniki są mieszane | 🟡 m.in. Pan i Lovelett 2019, badania nad zdaniami względnymi | Pytania gramatyczne z wcześniejszych części w lekcji „Powtórka” i w sesji „Gramatyka mieszana” |
| 9 | **Dużo zrozumiałego materiału (input).** Przy czytaniu lub słuchaniu uczeń przyswaja przy okazji kilkanaście procent nowych słów; do swobodnego rozumienia potrzeba 95–98% znanych słów w tekście | 🟢 metaanaliza Webb, Uchihara, Yanagisawa (24 badania); Nation 2006; van Zeeland i Schmitt 2013 | Treść: więcej krótkich tekstów i dialogów ze znanych słów (roadmapa treści) |
| 10 | **Automatyczne rozpoznawanie mowy z informacją zwrotną** poprawia wymowę (efekt średni), bardziej u początkujących | 🟡 Ngo i Chen 2023 (g = 0,69, 15 badań); metaanalizy CAPT (efekt średni, badania niskiej jakości) | Mikrofon w ćwiczeniach mówienia (Android), trening par minimalnych; mowa na iOS jest priorytetem |
| 11 | **Nowoczesne algorytmy powtórek (FSRS) przewidują pamięć lepiej niż SM-2**, ale potrzebują historii odpowiedzi do strojenia | 🟢 otwarty benchmark open-spaced-repetition (tysiące kolekcji Anki) | **Zbieramy dziennik odpowiedzi już teraz**; zostajemy przy systemie pudełek, FSRS później ([ADR-0005](adr/0005-powtorki-system-pudelek.md)) |
| 12 | **Grywalizacja ma małe do średnich efekty**; efekt na wiedzę stabilny, na motywację mniej | 🟡 Sailer i Homner 2020 (g ≈ 0,49 wiedza, 0,36 motywacja; mała próba) | Grywalizacja wspiera metodę, ale jej nie zastępuje: XP, cel, seria tak, ale nie kosztem nauki |
| 13 | **Nawyk**: seria dni silnie wiąże się z powrotami, a „luz” (ochrona serii) motywuje bardziej niż sztywne reguły. Oddzielenie celu dziennego od serii poprawiło retencję | ⚪ dane Duolingo (seria 7 dni → 2,4× większa szansa powrotu; ochrona serii +0,38% aktywnych dziennie; oddzielenie celu od serii +3,3% retencji D14) | **Ochrona serii** (zdobywana co 7 dni, maks. 2). Seria liczy się od dowolnej ukończonej lekcji, a nie od osiągnięcia celu (już tak jest) |

### Czego nie stosujemy, mimo popularności

- **Metoda słów-kluczy (keyword mnemonic)** ma w przeglądzie Dunlosky'ego niską użyteczność w ogólnym zastosowaniu.
  Skojarzenia od AI zostają jako dodatek na żądanie po błędzie, a nie jako metoda główna.
- **Ponowne czytanie i podkreślanie** mają niską użyteczność, więc karty gramatyki są krótkie i od razu po nich są zadania.

---

## 2. Konkurencja: co robią i czego się uczymy

| Aplikacja | Jak uczy (wg źródeł) | Siła dowodów | Co bierzemy | Czego nie bierzemy |
|---|---|---|---|---|
| **Duolingo** | Model Birdbrain przewiduje, czy uczeń odpowie dobrze, a generator sesji układa lekcję pod ucznia. Powtórki według modelu „half-life regression”. Ścieżka, seria, ochrona serii. W 2025 serca zastąpiła „energia” (na mobile), krytykowana przez użytkowników | 🟢 publikacje o HLR (Settles i Meeder 2016); ⚪ efekty personalizacji (+12% zaangażowania); 🟡 badanie efektywności (czytanie i słuchanie porównywalne z 4 semestrami uczelni, autorzy z Duolingo, brak mówienia) | Planer sesji (prosta wersja generatora), szacowanie przypomnienia, ochrona serii, zgadywanie ze słowem i obrazkiem | „Energia”: ogranicza ćwiczenia, a więc naukę. Służy monetyzacji, nie dydaktyce |
| **Babbel** | Lekcje z dialogami i wyjaśnieniami, „Review Manager” z 6 poziomami pamięci; dialogi w powtórkach („Audio Recap”) | ⚪ opisy firmy i recenzje | Powtórka w kontekście dialogu (historyjki); sama firma zastrzega, że powtórki to narzędzie zapamiętywania, a nie nauczania | — |
| **Busuu** | Plan nauki (cel, minuty dziennie, data osiągnięcia), „Smart Review”, poprawki od społeczności native speakerów, kursy zgodne z CEFR | ⚪ badania efektywności finansowane przez firmę, bez grupy kontrolnej | Plan dnia i cel; poprawki tekstów (u nas przez AI zamiast społeczności) | Twierdzenia typu „poziom CEFR w 20 godzin” bez kontroli |
| **Memrise** | Powtórki słownictwa, nagrania native speakerów, czat z AI (MemBot) z poprawkami | ⚪ | Rozmowy z AI dopasowane do poziomu (już mamy scenki) | — |
| **Lingvist** | Słowa w kolejności częstości, adaptacyjne fiszki w zdaniach, test na start | ⚪ | Test poziomujący na start, kolejność według częstości przy tworzeniu treści | Nauka słów „w próżni” (krytyka recenzentów) |
| **Clozemaster** | Zdania z luką, uporządkowane według częstości brakującego słowa, masowa ekspozycja | ⚪ | Luki w zdaniach, więcej zdań (input) | — |
| **ELSA Speak / Speak** | Nacisk na mówienie i ocenę wymowy przez AI | ⚪ (przy wsparciu ogólnych metaanaliz ASR, 🟡) | Mówienie jako stały element lekcji | — |
| **Anki** | Fiszki z algorytmem FSRS, limit nowych kart dziennie | 🟢 (benchmark algorytmu) | **Limit nowego materiału dziennie**, oceny odpowiedzi (Again/Hard/Good) | Ręczne tworzenie fiszek, brak dydaktyki |

**Rynek polski:** zestawienia na 2026 rok zgodnie stawiają na pierwszym miejscu Duolingo. Jako najważniejsze kryterium wymieniają często to, czy aplikacja zmusza do mówienia.
Szansa Lisio: **uczy Polaków z myślą o ich typowych błędach**, z mówieniem i rozmowami z AI w małych, praktycznych scenkach.

---

## 3. Synteza: zasady silnika nauki Lisio

1. **Najpierw przypomnienie, potem nowe.** Planer kieruje do zaległych powtórek, zanim zaproponuje nowy materiał, i pilnuje limitu nowych elementów dziennie.
2. **Rozpoznanie otwiera, przypomnienie utrwala.** Ćwiczenia wyboru mogą podnieść słowo albo zdanie najwyżej do pudełka 2. Wyżej prowadzi tylko wpisywanie, układanie, dyktando i mówienie.
3. **Pierwsze spotkanie ze słowem to bezpieczne zgadywanie.** Błąd przy nowym słowie nie zabiera serca. Informacja zwrotna uczy (słowo, znaczenie, wymowa).
4. **Najpierw podpowiedź, potem rozwiązanie.** Prawie dobra odpowiedź dostaje podpowiedź i drugą szansę. Poprawna za drugim razem liczy się jako „z trudem” (bez awansu).
5. **Trzy oceny odpowiedzi**: błąd (cofnięcie), z trudem (bez awansu), dobrze (awans, jeśli minęła połowa przerwy).
6. **Mierzymy, zanim zmienimy.** Dziennik odpowiedzi i dzienne statystyki: trafność w zaległych powtórkach (cel 80–90%), nowe elementy dziennie.
7. **Przeplatamy gramatykę** z wcześniejszych części.
8. **Test poziomujący szuka połówkowo** (pary pytań na część), a słowa z pominiętych części trafiają do powtórek, żeby szybko zweryfikować, czy uczeń je zna.
9. **Nawyk z luzem**: ochrona serii zamiast kary za jeden opuszczony dzień.

Co zostaje na później i dlaczego: [12-roadmapa](12-roadmapa-i-dlug.md#etap-8-lepsza-nauka-i-treść)
(pamięć osobno dla każdej umiejętności, gramatyka do produkcji, więcej tekstów, historyjki najpierw ze słuchu, sprawdziany działów, FSRS, rejestr błędów typowych dla Polaków).

---

## Źródła

**Nauka o uczeniu się**
- Dunlosky i in. 2013, *Improving Students' Learning With Effective Learning Techniques*: [APS](https://www.psychologicalscience.org/news/releases/which-study-strategies-make-the-grade.html), [AFT](https://www.aft.org/ae/fall2013/dunlosky)
- Wilson, Shenhav, Straccia, Cohen 2019, *The Eighty Five Percent Rule for Optimal Learning*: [PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC6831579), [University of Arizona](https://news.arizona.edu/news/learning-optimized-when-we-fail-15-time)
- Rowland 2014, metaanaliza efektu testowania: [PubMed](https://pubmed.ncbi.nlm.nih.gov/25150680/); przegląd badań w klasie (m.in. Adesope 2017): [Frontiers](https://www.frontiersin.org/articles/10.3389/feduc.2019.00005)
- Kierunek fiszek (receptywny/produktywny): [Cambridge](https://www.cambridge.org/core/product/159EE50F4B8835207764FB1B11077F29), [J-STAGE](https://www.jstage.jst.go.jp/article/katejournal/30/0/30_11/_article)
- Liczba spotkań ze słowem (Webb 2007 i dyskusja): [Cambridge](https://cambridge.org/core/services/aop-cambridge-core/content/view/38C4DF9E3600B6FF3F37B7D37E8D9786/S0272263117000109a.pdf/contextual_word_learning_during_reading_in_a_second_language.pdf), [Frontiers](https://public-pages-files-2025.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2016.01396/xml)
- Pretesting: [Chua i Pan 2026](https://sc-pan.github.io/pdf/CP_2026.pdf), [PubMed 2021](https://pubmed.ncbi.nlm.nih.gov/33793291/)
- Informacja zwrotna (Lyster i Saito 2010): [Cambridge](https://www.cambridge.org/core/product/4999EE1C8379B2BF026B148EAF373CA1)
- Przeplatanie w L2: [Pan i Lovelett 2019](https://sc-pan.github.io/pdf/PLPR_2019.pdf), [SSLA](https://www.cambridge.org/core/journals/studies-in-second-language-acquisition/article/dynamic-interplay-between-practice-type-and-practice-schedule-in-a-second-language/C01D682D82EDBD00AF29965FCA57BAF3)
- Słownictwo z czytania i słuchania (metaanaliza): [SSLA](https://cambridge.org/core/journals/studies-in-second-language-acquisition/article/learning-vocabulary-through-reading-listening-and-viewing/415CF118C5A114BB2D9C3B79B9656AFF)
- Rozpoznawanie mowy w nauce wymowy: [Ngo i Chen 2023](https://www.cambridge.org/core/journals/recall/article/effectiveness-of-automatic-speech-recognition-in-eslefl-pronunciation-a-metaanalysis/A915444CF252B61D14961D2FE733822D), [przegląd CAPT 2024](https://resolve-he.cambridge.org/core/journals/recall/article/computerassisted-pronunciation-training-a-systematic-review/71E786F7DFC99727837909FDED7A2320)
- FSRS i SM-2: [benchmark](https://expertium.github.io/Benchmark.html), [Anki FAQ](https://faqs.ankiweb.net/what-spaced-repetition-algorithm)
- Grywalizacja (Sailer i Homner 2020): [Springer](https://link.springer.com/article/10.1007/s10648-019-09498-w)

**Konkurencja**
- Duolingo: [Birdbrain](https://blog.duolingo.com/learning-how-to-help-you-learn-introducing-birdbrain), [IEEE Spectrum](https://spectrum.ieee.org/duolingo), [HLR (ACL 2016)](https://preview.aclanthology.org/fix_video/P16-1174.pdf), [energia zamiast serc](https://www.classcentral.com/report/duolingo-breaks-hearts-for-energy/), [seria](https://blog.duolingo.com/how-duolingo-streak-builds-habit), [ochrona serii](https://blog.duolingo.com/improving-the-streak), [Lenny's Newsletter](https://www.lennysnewsletter.com/p/behind-the-product-duolingo-streaks), [badanie efektywności](https://experts.nau.edu/en/publications/evaluating-the-reading-and-listening-outcomes-of-beginning-level-/)
- Babbel: [jak działa](https://www.babbel.com/how-babbel-works), [powtórki](https://www.babbel.com/spaced-repetition-language-learning), [FAQ](https://support.babbel.com/hc/en-gb/articles/360037496932-Memorising-vocabulary)
- Busuu: [kursy](https://www.busuu.com/en/it-works/courses), [badanie 2021](https://blog.busuu.com/2021-busuu-efficacy-study/), [recenzja](https://macaron.im/playbook/reviews/busuu-review)
- Lingvist: [recenzja FluentU](https://www.fluentu.com/blog/lingvist-review/); Clozemaster: [o aplikacji](https://www.clozemaster.com/about)
- Memrise, ELSA, Speak: [zestawienie 2026](https://dupple.com/learn/best-ai-language-learning-tools)
- Rynek polski: [Univext 2026](https://univext.com/pl/blog/206/najlepsze-aplikacje-nauka-angielskiego-2026), [Komorkomat](https://komorkomat.pl/?p=28849)
