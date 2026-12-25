# :feature:reviews:domain

Models, repository interfaces, use cases. Pure Kotlin.

- `Recap`: the last 7 or 30 days. A day is an `AreaDay` (`:core:model`): whether it had training, food and a check-in,
  never how much.
- `WeeklyReview` and `WeekDraft`, what the person chooses. A draft brought back is laid over the goals read again.
- `ReportSummary` and `Report`. `RateReport` emits nothing: only the report's own page shows the rating.

Spec: `docs/feature-specs/reviews.md`.
