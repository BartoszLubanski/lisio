# 13. Research: effective learning and how competitors do it

Collected on 2026-11-21. This document is **the basis for the learning engine decisions** ([04](04-learning-engine.md), [ADR-0009](adr/0009-learning-engine-v2.md)).
Each finding comes with the strength of its evidence. Many popular claims about language learning rest on small studies
or company materials, so we separate what is solid from what is only promising.

**Evidence legend:** 🟢 solid (meta-analyses, many replications) · 🟡 promising (single studies, mixed results) · ⚪ company data / no independent verification.

---

## 1. Learning science: findings and what we do with them

| # | Finding | Evidence | What Lisio does |
|---|---|---|---|
| 1 | **Practice testing (retrieval) and distributed practice** are the two most effective of the ten techniques reviewed; they work at every age and for different test types | 🟢 Dunlosky et al. 2013 | The core of the app: tasks instead of reading, reviews at growing intervals (already in place) |
| 2 | **Recall has a bigger effect than recognition**, but multiple-choice tests also work | 🟢/🟡 Rowland 2014 (recall > recognition); Adesope 2017 (choice at least as effective) | Recognition (choice) is valuable at the start, but **recognition alone must not consolidate an item**: a box cap for choice exercises |
| 3 | **Direction matters**: EN→PL is more efficient per minute and for beginners; PL→EN gives bigger gains in productive skill. Mixing is best | 🟡 review of flashcard direction studies (results depend on level and test type) | EN→PL first (picture, meaning choice), then PL→EN (type, build, speak). Adaptive exercises already do this |
| 4 | **Guessing before learning with immediate feedback** (pretesting) improves retention, also for word–picture pairs as in apps | 🟡→🟢 a series of pretesting studies; Chua and Pan 2026 (4 experiments, word–picture pairs) | The first encounter with a word may be a guess. **A mistake on the first encounter costs no heart**, and the feedback shows the word, meaning and pronunciation |
| 5 | **One encounter is not enough.** Recognition needs many encounters (estimates around 8–12 in text), productive use even more | 🟡 Webb 2007 and later (exact numbers disputed, the recognition/use gap is consistent) | A word comes back in different forms: lesson, warm-up, reviews, sentences, stories |
| 6 | **Optimal difficulty around 85% accuracy** | 🟡 Wilson et al. 2019 (theoretical model and simple tasks; transfer to schooling is speculative) | Target accuracy on reviews: **80–90%**. The main tuning metric (computed from the answer log) |
| 7 | **"Hint, then correct yourself" feedback** (prompts) has larger effects than just giving the correct form (recasts); younger learners benefit more | 🟡 Lyster and Saito 2010 (15 classroom studies; result debated) | **Second chance**: for an almost correct answer, a hint and one more attempt before showing the solution |
| 8 | **Interleaving topics** helps grammar; results for vocabulary are mixed | 🟡 e.g. Pan and Lovelett 2019, studies on relative clauses | Grammar questions from earlier units in the "Review" lesson and the "Mixed grammar" session |
| 9 | **Lots of comprehensible input.** While reading or listening, learners pick up some 13–17% of new words incidentally; comfortable comprehension needs 95–98% known words in a text | 🟢 meta-analysis by Webb, Uchihara, Yanagisawa (24 studies); Nation 2006; van Zeeland and Schmitt 2013 | Content: more short texts and dialogues built from known words (content roadmap) |
| 10 | **Automatic speech recognition with feedback** improves pronunciation (medium effect), more for beginners | 🟡 Ngo and Chen 2023 (g = 0.69, 15 studies); CAPT meta-analyses (medium effect, low-quality studies) | Microphone in speaking exercises (Android), minimal pairs practice; speech on iOS is a priority |
| 11 | **Modern spaced repetition algorithms (FSRS) predict memory better than SM-2**, but need answer history for tuning | 🟢 the open-spaced-repetition benchmark (thousands of Anki collections) | **We collect the answer log now**; we keep the box system, FSRS later ([ADR-0005](adr/0005-spaced-repetition-box-system.md)) |
| 12 | **Gamification has small to medium effects**; the effect on knowledge is stable, on motivation less so | 🟡 Sailer and Homner 2020 (g ≈ 0.49 knowledge, 0.36 motivation; small sample) | Gamification supports the method but does not replace it: XP, goal and streak yes, but never at the expense of learning |
| 13 | **Habit**: the streak is strongly linked to returning, and "slack" (streak freezes) motivates more than rigid rules. Separating the daily goal from the streak improved retention | ⚪ Duolingo data (a 7-day streak → 2.4× more likely to return; streak freezes +0.38% daily actives; separating goal and streak +3.3% D14 retention) | **Streak freezes** (earned every 7 days, max 2). The streak counts any completed lesson, not reaching the goal (already the case) |

### What we do not use, despite its popularity

- **The keyword mnemonic** has low utility for general use in Dunlosky's review.
  AI mnemonics stay as an on-demand extra after a mistake, not as the main method.
- **Rereading and highlighting** have low utility, so grammar cards are short and followed by tasks right away.

---

## 2. Competitors: what they do and what we learn

| App | How it teaches (per sources) | Evidence | What we take | What we do not take |
|---|---|---|---|---|
| **Duolingo** | The Birdbrain model predicts whether a learner will answer correctly, and a session generator builds the lesson for the learner. Reviews follow the half-life regression model. Path, streak, streak freezes. In 2025 hearts were replaced by "energy" (on mobile), criticized by users | 🟢 publications on HLR (Settles and Meeder 2016); ⚪ personalization effects (+12% engagement); 🟡 efficacy study (reading and listening comparable to 4 university semesters, authors from Duolingo, no speaking) | Session planner (a simple version of the generator), recall estimate, streak freezes, word–picture guessing | "Energy": it limits practice, and therefore learning. It serves monetization, not teaching |
| **Babbel** | Lessons with dialogues and explanations, a "Review Manager" with 6 memory levels; dialogues in reviews ("Audio Recap") | ⚪ company descriptions and reviews | Review in the context of a dialogue (stories); the company itself notes that spaced repetition is a memorization tool, not a teaching tool | — |
| **Busuu** | Study plan (goal, minutes per day, target date), "Smart Review", corrections from a native speaker community, CEFR-aligned courses | ⚪ company-funded efficacy studies without a control group | Daily plan and goal; writing feedback (from AI instead of a community) | Claims like "a CEFR level in 20 hours" without a control group |
| **Memrise** | Vocabulary reviews, native speaker recordings, AI chat (MemBot) with corrections | ⚪ | Level-appropriate AI conversations (we already have role-plays) | — |
| **Lingvist** | Words in frequency order, adaptive flashcards in sentences, an initial test | ⚪ | A placement test at the start, frequency order when creating content | Learning words "in a vacuum" (reviewers' criticism) |
| **Clozemaster** | Gap-fill sentences ordered by the frequency of the missing word, mass exposure | ⚪ | Gap fills in sentences, more sentences (input) | — |
| **ELSA Speak / Speak** | Focus on speaking and AI pronunciation scoring | ⚪ (supported by general ASR meta-analyses, 🟡) | Speaking as a regular part of lessons | — |
| **Anki** | Flashcards with the FSRS algorithm, a daily limit of new cards | 🟢 (algorithm benchmark) | **Daily limit of new material**, answer grades (Again/Hard/Good) | Manual flashcard creation, no teaching |

**Polish market:** 2026 rankings agree on Duolingo as number one. The most important criterion they mention is often whether an app makes you speak.
Lisio's opportunity: **teaching Poles with their typical mistakes in mind**, with speaking and AI conversations in small, practical role-plays.

---

## 3. Synthesis: principles of Lisio's learning engine

1. **Recall first, new material second.** The planner sends the learner to due reviews before suggesting new material and keeps a daily limit of new items.
2. **Recognition opens, recall consolidates.** Choice exercises lift a word or sentence to box 2 at most. Only typing, building, dictation and speaking go higher.
3. **The first encounter with a word is a safe guess.** A mistake on a new word costs no heart. The feedback teaches (word, meaning, pronunciation).
4. **Hint first, solution second.** An almost correct answer gets a hint and a second chance. A correct second attempt counts as "hard" (no promotion).
5. **Three answer grades**: wrong (step back), hard (no promotion), good (promotion if at least half the interval has passed).
6. **Measure before changing.** Answer log and daily statistics: accuracy on due reviews (target 80–90%), new items per day.
7. **Interleave grammar** from earlier units.
8. **The placement test uses binary search** (question pairs per unit), and words from skipped units go into reviews to quickly verify the learner knows them.
9. **Habit with slack**: streak freezes instead of punishing a single missed day.

Added since then: a memory per skill, grammar production, stories heard first, section tests and exams, a register of mistakes typical for Poles.
What is left and why: [12](12-roadmap-and-tech-debt.md#stage-8-better-learning-and-content) (more and longer texts in every unit, FSRS).

---

## Sources

**Learning science**
- Dunlosky et al. 2013, *Improving Students' Learning With Effective Learning Techniques*: [APS](https://www.psychologicalscience.org/news/releases/which-study-strategies-make-the-grade.html), [AFT](https://www.aft.org/ae/fall2013/dunlosky)
- Wilson, Shenhav, Straccia, Cohen 2019, *The Eighty Five Percent Rule for Optimal Learning*: [PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC6831579), [University of Arizona](https://news.arizona.edu/news/learning-optimized-when-we-fail-15-time)
- Rowland 2014, testing effect meta-analysis: [PubMed](https://pubmed.ncbi.nlm.nih.gov/25150680/); review of classroom studies (incl. Adesope 2017): [Frontiers](https://www.frontiersin.org/articles/10.3389/feduc.2019.00005)
- Flashcard direction (receptive/productive): [Cambridge](https://www.cambridge.org/core/product/159EE50F4B8835207764FB1B11077F29), [J-STAGE](https://www.jstage.jst.go.jp/article/katejournal/30/0/30_11/_article)
- Number of word encounters (Webb 2007 and discussion): [Cambridge](https://cambridge.org/core/services/aop-cambridge-core/content/view/38C4DF9E3600B6FF3F37B7D37E8D9786/S0272263117000109a.pdf/contextual_word_learning_during_reading_in_a_second_language.pdf), [Frontiers](https://public-pages-files-2025.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2016.01396/xml)
- Pretesting: [Chua and Pan 2026](https://sc-pan.github.io/pdf/CP_2026.pdf), [PubMed 2021](https://pubmed.ncbi.nlm.nih.gov/33793291/)
- Corrective feedback (Lyster and Saito 2010): [Cambridge](https://www.cambridge.org/core/product/4999EE1C8379B2BF026B148EAF373CA1)
- Interleaving in L2: [Pan and Lovelett 2019](https://sc-pan.github.io/pdf/PLPR_2019.pdf), [SSLA](https://www.cambridge.org/core/journals/studies-in-second-language-acquisition/article/dynamic-interplay-between-practice-type-and-practice-schedule-in-a-second-language/C01D682D82EDBD00AF29965FCA57BAF3)
- Vocabulary from reading and listening (meta-analysis): [SSLA](https://cambridge.org/core/journals/studies-in-second-language-acquisition/article/learning-vocabulary-through-reading-listening-and-viewing/415CF118C5A114BB2D9C3B79B9656AFF)
- Speech recognition in pronunciation training: [Ngo and Chen 2023](https://www.cambridge.org/core/journals/recall/article/effectiveness-of-automatic-speech-recognition-in-eslefl-pronunciation-a-metaanalysis/A915444CF252B61D14961D2FE733822D), [CAPT review 2024](https://resolve-he.cambridge.org/core/journals/recall/article/computerassisted-pronunciation-training-a-systematic-review/71E786F7DFC99727837909FDED7A2320)
- FSRS and SM-2: [benchmark](https://expertium.github.io/Benchmark.html), [Anki FAQ](https://faqs.ankiweb.net/what-spaced-repetition-algorithm)
- Gamification (Sailer and Homner 2020): [Springer](https://link.springer.com/article/10.1007/s10648-019-09498-w)

**Competitors**
- Duolingo: [Birdbrain](https://blog.duolingo.com/learning-how-to-help-you-learn-introducing-birdbrain), [IEEE Spectrum](https://spectrum.ieee.org/duolingo), [HLR (ACL 2016)](https://preview.aclanthology.org/fix_video/P16-1174.pdf), [energy instead of hearts](https://www.classcentral.com/report/duolingo-breaks-hearts-for-energy/), [streak](https://blog.duolingo.com/how-duolingo-streak-builds-habit), [streak freeze](https://blog.duolingo.com/improving-the-streak), [Lenny's Newsletter](https://www.lennysnewsletter.com/p/behind-the-product-duolingo-streaks), [efficacy study](https://experts.nau.edu/en/publications/evaluating-the-reading-and-listening-outcomes-of-beginning-level-/)
- Babbel: [how it works](https://www.babbel.com/how-babbel-works), [spaced repetition](https://www.babbel.com/spaced-repetition-language-learning), [FAQ](https://support.babbel.com/hc/en-gb/articles/360037496932-Memorising-vocabulary)
- Busuu: [courses](https://www.busuu.com/en/it-works/courses), [2021 study](https://blog.busuu.com/2021-busuu-efficacy-study/), [review](https://macaron.im/playbook/reviews/busuu-review)
- Lingvist: [FluentU review](https://www.fluentu.com/blog/lingvist-review/); Clozemaster: [about](https://www.clozemaster.com/about)
- Memrise, ELSA, Speak: [2026 overview](https://dupple.com/learn/best-ai-language-learning-tools)
- Polish market: [Univext 2026](https://univext.com/pl/blog/206/najlepsze-aplikacje-nauka-angielskiego-2026), [Komorkomat](https://komorkomat.pl/?p=28849)
