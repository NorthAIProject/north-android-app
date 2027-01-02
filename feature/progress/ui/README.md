# :feature:progress:ui

The Progress tab: Insights is its root (`ProgressEntries` supplies it through `EntryInstaller.roots`), and every page
behind it. Goals is a section of More
and so are progress checks (`EntryInstaller.sections`); Horizon is a sheet.

- `insights/`: the summary with its range menu. The range is kept in `SavedStateHandle` and travels in the route of
  each page opened from it. Health and recovery load on their own, so a failure there leaves the summary.
- `page/`: `AnswerPage` and `AnswerScreen`, one request on one pushed page, and `PageLoads`, which joins, pulls and
  reloads the blocks of any page here.
- `metric/`, `areas/`, `consistency/`, `timeline/`, `activity/` (an activity's last twelve months), `lifted/` (an
  exercise over the window): the pages with an answer of their own.
- `area/`: one `AreaViewModel` for all ten areas and a file per page. The weight trend (Body), lifting (Training) and
  eating habits (Nutrition) are requests beside the page, which shows without them. A failed eating request shows
  nothing, as on iOS.
- `stats/`: `TrainingStatsScreen`, `TrainingStatsViewModel` and a file per section, in iOS's order. The month and
  week stepped to are kept in `SavedStateHandle`. `ShownWeek` picks the week of sets on screen and one scale for all weeks.
- `lift/`: `LiftStatsScreen` with the range picker, the marked line, the plan's changes and rep records, which are asked
  for only once opened.
- `goals/`: the list, one goal in `detail/` and the three forms in `form/`. A form opens filled from its route. What is
  changed stays pending until a read that began after it, and `GoalViewModel` drops one that began before. A goal
  deleted elsewhere is not kept on screen; while it is being deleted here, a read that misses it says nothing. `DayChoice` is a day that can be left out, for both forms that have one.
- `horizon/`: the forecast with its slider and what-ifs, one lift in `lift/`, and `HorizonShareCard`, the picture it is
  shared as: lifts only, always ranges, and never for a what-if.
- `check/`: the progress checks. `form/` is a new check in two steps; `MaskedPhotos` keeps the copy of each photo with its
  face hidden, made by the same code and with the same box as the one that is sent, and `CheckSender` reads once and saves. `result/` is one check,
  `trends/` how they move, with the scans. `ShownPhotos` is the only reader of kept photos: it asks `PhotoLock` first and
  drops them when it closes.
- `block/`: `BlockLoader` runs one block's requests. Each block loads, fails and retries on its own; a failed refresh
  keeps what is shown and says so in one line above the sections; `AppError.NotFound` on every block is one calm "on
  their way" state (`TrainingStatsUiState.isUnavailable`), on one block a calm line in it.
- `components/`: sections, chart keys, the stepper, units. Kilograms and centimetres convert here, by the units of the
  response and before rounding. `ruleWordsFit` drops the words of plan changes that would collide on a chart; the
  changes are always listed under it.

The server's sentences are shown as sent. Up and down are drawn alike: neither is good or bad.

Spec: `docs/feature-specs/progress.md`. iOS: `K/khepri/Features/Progress/TrainingStats*.swift`,
`TrainingBalanceSections.swift`, `BodyTrendSections.swift`.
