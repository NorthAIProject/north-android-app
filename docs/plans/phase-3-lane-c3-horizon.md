# Phase 3, Lane C3: Horizon

Branch `feat/phase-3-lane-c3-horizon`, from C2 (`feat/phase-3-lane-c2-goals`).

**Goal:** the Horizon sheet and a lift's page in it: where training is heading, as ranges, day by day for twelve weeks.

iOS: `HorizonScreen.swift`, `HorizonStore.swift`, `HorizonModel.swift`, `HorizonLift.swift`, `HorizonLiftDetailScreen.swift`,
`HorizonShareCard.swift`. Server: `internal/horizon/api.go` at the pin.

## Server rules

- Every label is an open string; a status other than `ready` is not ready. `now` is absent when insufficient.
- Points start at day 0, daily to 14, then weekly to 84, and may stop early. A frame's day has a point only within reach.
- `skipWeeks` is clamped to 0..4; the answer carries the what-if it was computed for.
- An unknown lift is a 404. A key is the slug or the name in lower case, so it is escaped in the path.

## Decisions

- Lives in `feature/progress` (package `horizon` in each layer). `Sheet.Horizon` exists already and More has its row.
- The lift's page opens over the sheet as `Route.HorizonLift(key, name, linksToStats)`; Training Stats' lift page opens it
  too, and neither offers the way back to the other, as on iOS.
- A page over a sheet covers it and Back brings the sheet up as it was (`BottomSheetSceneTest`). The same sheet asked for
  again closes the page over it. After process death the sheet under a page comes back with it; a sheet on top does not.
- One `HorizonViewModel` for the sheet: the answer, the what-if, the frame. A newer what-if replaces one still loading,
  and the day looked at survives it. The what-if and the frame are in `SavedStateHandle`; the forecast is not stored.
- A what-if that fails keeps the forecast on screen, says so, and goes back to the what-if that forecast answers; iOS keeps
  the chip lit over numbers that do not follow it.
- The body figure waits for Phase 5. Until then the muscles are rows of name and bar, most tired first, under the slider,
  for the day looked at; the figure's note stands above them. `muscleName` moves from training to `:core:ui`.
- Workout already provides `HorizonApi`: it moves to `SharedApiModule`.
- The slider has a step per frame. TalkBack reads the day, not a percentage. Each step ticks (`SegmentTick`).
- A range bar is drawn in `components/`; TalkBack reads the row as one sentence, with the range.
- The fan chart is a new `FanChart` in `:core:charts`: a dated line up to today, a band after it, today marked. Its
  description gives the range every four weeks; the summary over it names the last value and the furthest range.
- The share card is the last task. It needs a `FileProvider`, which the owner has not approved yet; without it C3 ships
  without Share and the row stays open in the parity checklist.

## Tasks

- [x] **1. Domain and data.** Models, `HorizonRepository`, `LoadHorizon`, `LoadHorizonLift`; mappers against
  `horizon.golden.json` and `horizon-insufficient.golden.json`. `RangeBar` arithmetic (`bar(at)`), `rows` of the card.
- [x] **2. The sheet.** ViewModel, slider, muscles, range rows, what-ifs, lighter week, low data; states.
- [x] **3. The lift's page and `FanChart`.** Links both ways with Training Stats; Insights' More gains its Horizon row.
- [ ] **4. Share card**, if approved.
- [x] **5. Screenshots, a `horizon` flow, docs, gate, review.**
