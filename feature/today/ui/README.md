# :feature:today:ui

The Today tab root (`TodayEntries` supplies it through `EntryInstaller.roots`): `TodayScreen`, `TodayViewModel`,
the header, stat grid, next-step card, date toolbar and staleness line, then My Day (`myday/`): the vitals strip, the
eight day cards (`DayCardKind`, iOS order) each opening `DayCardDetailSheet`, and the body card. The fast sheet starts
and ends fasts through `TodayEvent.StartFast` / `StopFast`; `DaySheets` keeps the open card in `SavedStateHandle` by its
ordinal. `DayFormat` holds the tested `DayMath` port. The sleep hypnogram, timeline, trends and body sheet come later.

Spec: `docs/feature-specs/today.md`. iOS: `K/khepri/Features/Today/TodayScreen.swift`, `TodayView.swift`,
`K/khepri/Features/Day/DayViews.swift`, `DayMath.swift`.
