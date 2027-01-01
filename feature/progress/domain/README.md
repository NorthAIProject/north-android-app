# :feature:progress:domain

Models, repository interfaces, use cases. Pure Kotlin.

Insights, training stats, goals, Horizon and progress checks (spec: `docs/feature-specs/progress.md`). Semantics: `DOMAIN.md` ("Training stats") in `north-client`.

`InsightsRepository` holds the tab's summary, health, recovery, one metric, the areas by week, consistency and the
timeline; `AreaPageRepository` the page of each `InsightsArea` (one sealed `AreaPage`), eating, lifting and an
activity's year. A range is the server's own key (`week`, `month`...). A value the server sends as zero for "none" is
null here, except an estimated one-rep max, which stays zero and is drawn as a dash.

`GoalRepository` holds the goals. `SaveGoal`, `ChangeGoal` and `DeleteGoal` emit `DataScope.Goals`,
and the page reads the goal again: most changes answer with less than the whole of it.

`TrainingStatsRepository` has one call per block (`strength`, `repRecords`, `body`, `balance`, `plan`, `changes`), each
its own `Outcome`, so blocks load and fail on their own; rep records are asked for a lift at a time. One use case per
call (`LoadStrengthStats`, `LoadRepRecords`, `LoadBodyStats`, `LoadTrainingBalance`, `LoadPlanAdherence`,
`LoadMonthlyChanges`) and `StepMonth`, which never offers a month after the injected `Clock`'s.

The display rules live on the models:

- `LiftHistory.showsLine`: two points when the lift is ready, six when it needs data (a once-a-week lift has history
  but too few recent sessions for a status).
- `TrainingBalance.defaultWeek`: the last finished week; the last week in the list is always the running one.
- `MuscleDose.band`: only when planned is above zero; `isOutsidePlan` when the plan gives the muscle nothing.
- `PlanAdherence.judgedWeeks`: the running week is never judged and a week with nothing planned is `Empty`, never
  short.
- `WeeklyLoad.usualWeeks`: the baseline stops at the last finished week.

Wire strings are open: a status, state, family, direction, position, unit or revision kind this build does not know
maps to `Other`, `None` or the metric default, never to a failure. Values stay in kg and cm; the screen converts.

Progress checks: `liveFigures` is the one place that repeats the server's maths, for the line under the form, and
`LiveFiguresTest` holds it to `core/api/contract/vectors/composition_vectors.json`. `hideFace` paints the box over a face,
`FaceFinder` looks for one on the phone, and `PhotoLock` says whether kept photos may be read at all.
