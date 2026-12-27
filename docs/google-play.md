# Google Play: answers and store texts

What to type into the Play Console. Checked on 2026-12-26 in Google's help pages, which are linked below; look at them again before the first upload.
Building and signing are in [10](10-build-and-release.md#android-google-play).

> **Rule:** a change of what leaves the device, of the permissions or of the target group changes this page in the same pull request.

## 1. What only the maintainer can do

- Create the developer account, the upload key and its passwords, and upload the bundle.
- Confirm the age groups in the form (section 3).
- Run the closed test: new personal accounts need [at least 12 testers for 14 days in a row](https://support.google.com/googleplay/android-developer/answer/14151465).

## 2. Data safety

The [form](https://support.google.com/googleplay/android-developer/answer/10787469) is needed for closed, open and production tracks, not for internal testing. It asks for a
privacy policy even when nothing is collected. "Collected" means sent off the device by the app or its libraries.

**A release without accounts** (today: `release` shows neither accounts nor AI):

| Question | Answer |
|---|---|
| Does the app collect or share user data? | No. The app and its libraries send nothing |
| Privacy policy | needed; a short one is enough: progress stays on the device, Android backup, the speech service (#221) |

The policy also names two things done by the system, not by the app: the backup of the phone and the speech service, which gets the recording when the learner answers aloud
([05](05-data-and-state.md#5-local-data-privacy)). Google's page does not say whether they belong in the form. We read it as "no": the app never has the recording, only the recognised text.

**A release with accounts** (after #221):

| Data type | Collected | Optional | Purpose |
|---|---|---|---|
| Personal info → Email address | yes | yes, without an account nothing is sent | Account management |
| Personal info → User IDs | yes | yes | Account management |
| App activity → Other actions (progress, results, settings) | yes | yes | App functionality |
| App activity → Other user-generated content (own texts, wrong answers) | no, they stay on the device | | |

Shared with others: no (Firebase works for the app as a service provider). Encrypted in transit: yes. The learner can ask for deletion: yes, in the app and on the page from #221.

## 3. App content

| Declaration | Answer |
|---|---|
| Ads | no |
| Advertising ID | not used; the app has no `AD_ID` permission |
| App access | everything works without signing in. With accounts: signing in is optional |
| [Target audience](https://support.google.com/googleplay/android-developer/answer/9867159) | 16–17, 18 and over: accounts are for people from 16 ([01](01-vision-and-goals.md#who-it-is-for)). In some countries people under 18 count as children, and then the Families Policy applies; check it when the form is filled in |
| Content rating | category: education. No violence, sex, drugs, gambling, purchases or contact between users. The English course teaches the word "wine", so answer the question about alcohol with a mention |
| News, health, finance, government | no |

Permissions and why they are there: `INTERNET` (account and AI, both hidden in releases), `RECORD_AUDIO` (saying answers aloud; everything can be done without it),
`POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED` (the daily reminder, only after the learner switches it on).

## 4. Store texts

[Limits](https://support.google.com/googleplay/android-developer/answer/9859152): name 30 characters, short description 80, full description 4,000. The short description has
[no emoji and no call to action](https://support.google.com/googleplay/android-developer/answer/9866151). The numbers of units and words change with the courses.

### Polish

- **Name:** Lisio: angielski i hiszpański
- **Short description:** Krótkie lekcje angielskiego i hiszpańskiego od zera, bez reklam i bez internetu
- **Full description:**

```
Lisio to kursy angielskiego i hiszpańskiego od zera, przygotowane dla osób, które mówią po polsku.

• Angielski A1 i A2: 96 części tematycznych, ponad 1100 słów, testy sekcji i egzamin końcowy na każdym poziomie.
• Hiszpański A1 (wersja beta, tekstów nie sprawdził jeszcze nikt, kto dobrze zna ten język): 48 części tematycznych, ponad 530 słów, testy sekcji i egzamin końcowy.

Każda część to sześć krótkich lekcji: gramatyka po polsku, nowe słowa z obrazkami, słuchanie, układanie zdań, pisanie i mówienie.

Jak uczy Lisio
• Powtórki wracają wtedy, gdy słowo zaczyna uciekać z pamięci.
• Osobno liczy się rozpoznawanie, pisanie, rozumienie ze słuchu i mówienie.
• Typowe błędy osób mówiących po polsku mają własne wyjaśnienia i ćwiczenia.
• Test poziomujący pozwala zacząć od właściwego miejsca.
• Dzienny cel, seria dni i przypomnienie, jeśli chcesz.

Bez reklam, bez zakupów i bez zakładania konta. Lekcje działają bez internetu. Czytanie na głos i sprawdzanie wymowy korzystają z głosów i rozpoznawania mowy w telefonie; zadania ze słuchu i z mówieniem można odłożyć na później.

Lisio to projekt niekomercyjny, a jego kod jest publicznie dostępny.
```

### English

The courses are explained in Polish, so the text says it first.

- **Name:** Lisio: English and Spanish
- **Short description:** Short English and Spanish lessons for people who speak Polish. No ads
- **Full description:**

```
Lisio teaches English and Spanish from the beginning to people who speak Polish. If you speak English, you can try the beginning of a Polish course: the whole app is then in English (beta, 3 units so far).

• English A1 and A2: 96 units, more than 1100 words, section tests and a final exam at each level.
• Spanish A1 (beta: nobody who knows Spanish well has checked the texts yet): 48 units, more than 530 words, section tests and a final exam.

Every unit has six short lessons: grammar, new words with pictures, listening, building sentences, writing and speaking.

How Lisio teaches
• Reviews come back when a word starts to fade.
• Recognising, writing, hearing and saying a word are remembered separately.
• Mistakes typical for Polish speakers have their own explanations and exercises.
• A placement test finds the right place to start.
• A daily goal, a streak and a reminder, if you want one.

No ads, no purchases, no account. Lessons work offline. Reading aloud and checking pronunciation use the voices and the speech recognition of the phone; listening and speaking tasks can be put off.

Lisio is a non-commercial project, and its code is public.
```

## 5. Pictures

| Picture | Requirement | State |
|---|---|---|
| Icon | PNG 512 × 512, up to 1 MB | ⬜ |
| Feature graphic | JPEG or PNG without transparency, 1024 × 500 | ⬜ |
| Phone screenshots | 2 to 8; at least four of 1080 × 1920 to be recommended by the store | ⬜ (the tests can draw them, see [09](09-conventions-and-testing.md)) |
