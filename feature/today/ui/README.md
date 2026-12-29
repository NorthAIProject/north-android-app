# :feature:today:ui

The Today tab root (`TodayEntries` supplies it through `EntryInstaller.roots`): `TodayScreen`, `TodayViewModel`,
the header, stat grid, next-step card, the "Your week" card (`YourWeekCard`, once its recap is loaded; it opens `Sheet.Recap`), date toolbar (Next steps into future days, as iOS) and staleness line, then My
Day (`myday/`): the five-tile vitals strip (caffeine, energy, sunlight, screen, then a milestone or the streak), the
eight day cards (`DayCardKind`, iOS order) each opening `DayCardDetailSheet` (closed by state, it slides away before
it leaves, even when a drag takes it on the way), and the body card. The check-in tile, the streak sheet's Check in and a `check_in` next step open
`AppDestination.CheckInFlow`, the check-in sheet `:feature:checkins` draws. The sleep card and
sheet draw the hypnogram (`Hypnogram`, `SleepStages`). The fast sheet starts and ends fasts through
`TodayEvent.StartFast` / `StopFast`; `DaySheets` runs one write at a time, keeps it Running until the day has reloaded
(`RefreshRounds`), and keeps the open card in `SavedStateHandle` by its ordinal, beside the stepped-to day. A running
fast's clock ticks from the app clock (`FastMath`). `DayFormat`, `FastMath` and `SleepStages` hold the tested
`DayMath` port. Under the body card, `DayTimeline` (iOS `DayTimeline`: entries, the day's rules, the now line and the
sleep and fast bands, from `TimelineRows`; an entry with a link opens it through `TodayEvent.OpenLink`) and, once
loaded with anything in it, `TrendsSection` (a `TrendLineChart` card per series, then `RecentFasts`). Trends load live
in every refresh round (`TrendsHolder`), never stored; a failed load keeps what showed. 

The live cards (`today/LiveCards.kt`, drawn by `components/`) are kept by `CardsHolder`: they appear together, once all have
answered or after 2 s, a failed read keeps a card, an answer cancels a read that began before it, and a card takes one
answer at a time. `firstweek/` is the first week's review (`Sheet.FirstWeekReview`), which ends the week when it opens.
`body/` is the body sheet (`Sheet.Body`): it reads and writes today, whatever day is on screen, one write at a time in a
section.

Spec: `docs/feature-specs/today.md`. iOS: `K/khepri/Features/Today/TodayScreen.swift`, `TodayView.swift`,
`K/khepri/Features/Day/DayViews.swift`, `DayMath.swift`, `TrendsSection.swift`.
