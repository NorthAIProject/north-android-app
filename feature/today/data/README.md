# :feature:today:data

DTO mappers, Room entities and DAOs, repository implementations, Hilt module.

Today and the days behind My Day, cache first: `TodayRepositoryImpl` stores `GET /today` and today's and yesterday's `GET /day` per account (stripped of blood pressure and sleep stages), keeps every fetched day in memory with its sleep stages, all through `AccountSnapshots` (`:core:database`), which writes only while the account that asked is signed in. `trends()` (`GET /day/trends`) is live only: never written to disk or memory; a series under a key this build does not know is left out. 
`TodayCardsRepositoryImpl` (first week, outreach, lighter day, recovery, news) and `BodyRepositoryImpl` (soreness, target weight, blood pressure) are live only: nothing they read is stored. Goals come with the stored `GET /today`.

Spec: `docs/feature-specs/today.md`.
