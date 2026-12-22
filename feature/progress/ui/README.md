# :feature:progress:ui

The Progress tab root (`ProgressEntries` supplies it through `EntryInstaller.roots`) and a page per lift
(`Route.LiftStats`). Training Stats only so far: the rest of Progress comes later in Phase 3, and Insights then takes
the tab's root.

- `stats/`: `TrainingStatsScreen`, `TrainingStatsViewModel` and a file per section, in iOS's order, then the weight
  trend and measurements (iOS keeps those on its Body page, which Android does not have). The month and week stepped
  to are kept in `SavedStateHandle`. `ShownWeek` picks the week of sets on screen and one scale for all weeks.
- `lift/`: `LiftStatsScreen` with the range picker, the marked line, the plan's changes and rep records, which are asked
  for only once opened.
- `block/`: `BlockLoader` runs one block's requests. Each block loads, fails and retries on its own; a failed refresh
  keeps what is shown and says so in one line above the sections; `AppError.NotFound` on every block is one calm "on
  their way" state (`TrainingStatsUiState.isUnavailable`), on one block a calm line in it.
- `components/`: sections, chart keys, the stepper, units. Kilograms and centimetres convert here, by the units of the
  response and before rounding. `ruleWordsFit` drops the words of plan changes that would collide on a chart; the
  changes are always listed under it.

The server's sentences are shown as sent. Up and down are drawn alike: neither is good or bad.

Spec: `docs/feature-specs/progress.md`. iOS: `K/khepri/Features/Progress/TrainingStats*.swift`,
`TrainingBalanceSections.swift`, `BodyTrendSections.swift`.
