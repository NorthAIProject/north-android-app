# :feature:reviews:ui

Screens, ViewModels, UiState, navigation entries (`ReviewsEntries`).

- `reports/`: the Reports section of More, with archived ones behind a toggle, and one report in `detail/`. A rating shows
  before the server has it. The text is drawn by `:core:ui` from a `MarkdownDocument`.
- `weekly/`: `Sheet.WeeklyReview`, a form of four steps kept in `SavedStateHandle` (`SavedWeek`). `RowDrag` moves the rows
  of a lazy list by a handle and scrolls while one is held at an edge.
- `recap/`: `Sheet.Recap`, 7 or 30 days. `RecapShareCard` is drawn apart from the screen by a `PictureTaker`
  (`:core:ui`), at one size whatever the phone, and handed out through `SharedPictures`.

Pages are `LivePage`s (`:core:ui`), held by their screen only: nothing here is stored.

Spec: `docs/feature-specs/reviews.md`.
