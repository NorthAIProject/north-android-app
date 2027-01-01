# :feature:progress:data

DTO mappers, repository implementations, Hilt module. Nothing is cached.

`InsightsRepositoryImpl` and `AreaPageRepositoryImpl` read `/insights*`, `/stats/*` and `/lifts/stats`; their mappers are
tested against the `insights-*`, `stats_*` and `lift_stats` goldens. Icons, verdicts, states and units are open strings.

`GoalRepositoryImpl` calls `/goals*`; a day travels as `YYYY-MM-DD`, and one that cannot be read is no day.

`TrainingStatsRepositoryImpl` reads `GET /training-stats/strength`, `/strength/{liftKey}/rep-records`, `/body`,
`/balance` (8 weeks), `/plan` (12 weeks) and `/changes` through the generated `TrainingStatsApi`. It holds no state and
this module does not depend on `:core:database`: trends are never on disk (design 6.5), so every open asks the server.
A 404 is `AppError.NotFound` like any other error. The mappers in `remote/` are tested against every
`trainingstats_*` golden; a month that is not `YYYY-MM` is `InvalidResponse`.

`ProgressCheckRepositoryImpl` and `BodyScanRepositoryImpl` keep nothing. Photos go out as copies made in memory
(`MaskedPhotoCopies`), with the face already hidden; `MlKitFaceDetection` runs on the phone with the model in the app.
