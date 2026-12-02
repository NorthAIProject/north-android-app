# :feature:today:ui

The Today tab root (`TodayEntries` supplies it through `EntryInstaller.roots`): `TodayScreen`, `TodayViewModel`,
the header, stat grid, next-step card, date toolbar (Next steps into future days, as iOS) and staleness line, then My
Day (`myday/`): the five-tile vitals strip (caffeine, energy, sunlight, screen, then a milestone or the streak), the
eight day cards (`DayCardKind`, iOS order) each opening `DayCardDetailSheet`, and the body card. The sleep card and
sheet draw the hypnogram (`Hypnogram`, `SleepStages`). The fast sheet starts and ends fasts through
`TodayEvent.StartFast` / `StopFast`; `DaySheets` runs one write at a time, keeps it Running until the day has reloaded
(`RefreshRounds`), and keeps the open card in `SavedStateHandle` by its ordinal, beside the stepped-to day. A running
fast's clock ticks from the app clock (`FastMath`). `DayFormat`, `FastMath` and `SleepStages` hold the tested
`DayMath` port. The timeline, trends and body sheet come later.

Spec: `docs/feature-specs/today.md`. iOS: `K/khepri/Features/Today/TodayScreen.swift`, `TodayView.swift`,
`K/khepri/Features/Day/DayViews.swift`, `DayMath.swift`.
