# Security policy

## Reporting a vulnerability

Please **do not open a public issue**. Report it privately:
[Security → Advisories → Report a vulnerability](https://github.com/BartoszLubanski/lisio/security/advisories/new).
Only the maintainer can read such a report.

Helpful details: what an attacker could do, the steps to reproduce it, the platform (Android, web, desktop) and the commit or the date
of the version. Use only your own test account, never the data of other people.

Lisio is a one-person project without a bug bounty. Reports are read and answered, but there is no guaranteed response time.

## Supported versions

Only the newest code on `main` and the [web version](https://bartoszlubanski.github.io/lisio/) built from it get fixes. There are no releases yet.

## What matters most

- Reading or changing the progress or the account of another person (rules of the database: [`firestore.rules`](firestore.rules)).
- Running foreign code in the app or on the web page.
- A secret in the repository or in a published build; a way to change a build or a published version.

**Not a vulnerability:** the Firebase web key in the code. It only names the project and is public in every web app that uses Firebase;
the data is guarded by the sign-in and the rules of the database.

What the app stores and where: [docs/05-data-and-state.md](docs/05-data-and-state.md).
