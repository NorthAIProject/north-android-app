# :feature:today:domain

Models, repository interfaces, use cases. Pure Kotlin.

`Today`, `Day` and their cards (timeline entries and the day's markers), `DayTrends`; `TodayRepository`; observe and refresh use cases, `LoadDayTrends`, and `StartFast`/`StopFast`, which reload the day screens. 
`TodayCards.kt` holds the live cards (`FirstWeek`, `Outreach`, `LighterDay`, `News`; `Recovery` is in `:core:model`), read and answered through `TodayCardsRepository`; `BodyEntry.kt` and `BodyRepository` are the writes of the body sheet. The writes run through `AccountWrites`.

Spec: `docs/feature-specs/today.md`.
