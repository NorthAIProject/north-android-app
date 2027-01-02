# Feature spec: progress

> Modules `:feature:progress:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **Insights (built, the Progress tab's root):** range picker, awards card (drawn by the friends feature through `EntryInstaller.headers`), "N of M on track", recovery today, areas (By Week → Areas; each score → domain view for body, mind, progress, training, nutrition, sleep, cardio, patterns, timeline, coach, spend), Worth Watching and health metrics → metric detail, highlights, a link to Horizon, the 12-week consistency grid and the stats pages (sleep, cardio, cardio by kind, eating, patterns). Lifting sections with exercise detail.
- **Training Stats (built, a page of Insights):** what changed by month, planned and done sessions, strength per lift, sets against the plan, balance, sets per week. A lift opens `Route.LiftStats`: Month, 3 Months or Year, records and plan changes marked, and rep records asked for when opened. The weight trend and measurements of the same API are on the Body page, as on iOS. The lift page links to the same lift's forecast.
- **Fitness:** week, workouts, weight, steps and VO2 max trends read directly from Health Connect on the phone. Built against `FitnessSource`, see `docs/plans/phase-3-lane-c7-fitness.md`. Where Android differs: "min active" is the time in workouts, since Health Connect has no exercise minutes; a weight or a movement that did not load says so with Try Again, and is not called missing; no Sync or Connect button until Track H.
- **Horizon (built, a sheet; the figure comes in Phase 5):** a slider from today to 12 weeks out, how tired each muscle would be, each forecast as a range bar, what-ifs, a lighter week worth considering, and what is missing when there is too little to forecast. A lift opens `Route.HorizonLift` over the sheet: fan chart, track record, last form check and how earlier forecasts landed. Opened from More, Insights, Today's body card, `khepri://horizon` and a lift's Training Stats page. The share card is an image at 4:5.
- **Progress check (built):** numbers and then front/side/back photos, camera, faces hidden on the phone, a body fat range from a tape, photos (300 s) or both, BMI, waist to height, lean mass and the "weight at" slider on a page per check, trends with scans, a lock on kept photos, reminder cadence, first-vs-latest comparison (300 s), delete one check or every photo.
- **Goals (built, a section of More):** list, detail (milestones add/edit/re-date/delete, progress notes, status, delete), goal form sheet.
- **API:** insights (14), stats (5), training stats (6, built), horizon (3, built), progress checks and scans (11, built), goals and milestones (11), `getXP`.
- 14 screens use charts; build them on `:core:charts`.
- **Tests to port:** Horizon, progress check.


## Where Insights differs from iOS

- Another window, or another kind in the Timeline, that fails to load shows the failed state with Try Again and keeps the
  menu; iOS keeps the old window's numbers under the new one's name.
- A kind the Timeline's window holds no more falls back to everything.
- A night with no log is a gap in Hours Slept; iOS draws it as zero.
- Calories round to the nearest one; iOS cuts the decimals.
- A page that failed offers Try Again; iOS shows only the words.
- The kinds in the Timeline's menu have no icons.
- A donut's names are marked with their colours in the rows under it; iOS writes them twice.
- Numbers, times and the habit's weekday follow the app's language; iOS writes some with a point whatever the language.
- Sentences that name Apple Health name Health Connect.

## Where Fitness differs from iOS

- Connect asks for permission and reads, as on iOS, and does not switch the sync on. Settings and the wizard do.
- Once nothing was allowed, the card leads to Settings → Health Connect: Android may not show its screen a second time.
- When Health Connect goes away while the screen is open, the card offers to install it.
- A read that failed, or that the app made from the background, says so. iOS says nothing and leaves what was on screen.

## Where Goals differs from iOS

- The status is a row of the goal's page, with its name; iOS keeps it in the menu, so a closed goal does not say so there.
- A link opens the goal as a page over the list; iOS opens a sheet.
- A goal that could not be deleted stays open with the reason; iOS closes its page either way.
- A goal deleted elsewhere leaves its open page with "did not load"; iOS keeps showing it.
- A milestone, the status and the goal wait for the server's answer to a change before they take another.
- A new milestone the server refused stays in its field; iOS clears it.
- The deadline's calendar begins at the first day the server takes, today in UTC.
- The areas come with the app, plus the goal's own; iOS reads them with the list, and offers only Personal without it.
- Area names are translated. "Active" and "by 6 Dec" have words of their own: in Spanish and Portuguese iOS shows the
  plural of the section's title for the first and "de" (written by) for the second.

## Where Horizon differs from iOS

- Until Phase 5 brings the body figure, its muscles are rows of name and bar, in one order whatever the day.
- A what-if that fails says so and goes back to the one the forecast on screen answers; iOS leaves its chip lit over
  numbers that do not follow it.
- The first day ahead reads "Tomorrow" and the seventh "In 7 days"; iOS says "In 1 days" and "In 1 weeks".
- "Back to Today" stands under the slider, so the slider never moves while it is dragged.
- A forecast's range stands under its name, so a row keeps its height as the day moves; iOS sets it beside the name.
- A range whose ends round to the same number shows that one number on any day; iOS does so only today.
- A lift left alone for more than twelve weeks draws all its history; iOS draws an empty chart.
- A lift's page covers the sheet, and Back brings the sheet up again; iOS pushes it inside the sheet.
- TalkBack reads the fan chart as the range every four weeks; iOS offers VoiceOver's audio graph.

## Where the progress check differs from iOS

- **The form survives process death.** The camera often costs a phone the app behind it, so what was typed, the date and the
  chosen photos come back. The photos wait in the app's own cache folder, never the gallery, and go when the check is saved
  or the form is left. One left by a process that ended goes at the first launch a day later. Where each face is hidden,
  and a range that was read and not saved yet, come back too, so photos are never read twice for one check.
- **Faces are hidden on the phone**, in every pose and before anything is sent. The form shows a copy made the same way as
  the one it sends. ML Kit looks for the face; where it finds none the box starts where a head usually is, and the form
  says to place it.
- **The face box moves only once it is held**, so a swipe that starts on it scrolls the page and uncovers nothing. The
  buttons under the photo move it without a finger on it.
- **Kept photos are behind the phone's lock.** Until it is opened none is fetched, and it closes when the app leaves the
  screen. The pages with photos are blank in the recents screen.
- **Always a range.** The server's numbers are shown; only the line under the form works them out, and it is held to the
  server's `composition_vectors.json` in metric and imperial. A trend breaks where the way of measuring changed.
- **Back goes from the photos to the numbers, then leaves the form**, as Cancel does from either. Both ask first when
  something was typed or chosen. A swipe or a tap outside does not close it then.
- **No number is asked for before the account's units are known.** When nobody can tell them the form says so, with a way
  to ask again; it never falls back to kilograms.
- **Today is the server's to say.** The date is sent only when another day was picked.
- **A photo link lasts two hours.** On a screen left open for longer the photo is asked for once more, with a new link.
- **Body photos are never on disk otherwise.** The page reads them again each time; nothing of this section is cached.
- **The comparison section hides** when there is nothing to show and no provider may read photos. iOS keeps its
  heading and a line that says to compare, with no button to do it.
- **One case saves twice, as on iOS after a lost answer:** the app is left while a check is being saved, Android ends it
  once the save is done, and the form comes back with its numbers (not its photos). The server takes two checks on one
  day, so only an idempotency key there can prevent it.
- **The pose "Back" has its own word.** The iOS catalogue shares one with the button that goes back, so iOS reads "Voltar"
  and "Atrás" under a photo of a back.

## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/Fitness/DemoFitnessSource.swift` | 31 |
| `K/khepri/Features/Fitness/FitnessData.swift` | 306 |
| `K/khepri/Features/Fitness/FitnessScreen.swift` | 392 |
| `K/khepri/Features/Fitness/FitnessStore.swift` | 100 |
| `K/khepri/Features/Fitness/FitnessWeekCard.swift` | 122 |
| `K/khepri/Features/Goals/GoalsScreen.swift` | 514 |
| `K/khepri/Features/Goals/GoalsService.swift` | 128 |
| `K/khepri/Features/Horizon/HorizonLift.swift` | 88 |
| `K/khepri/Features/Horizon/HorizonLiftDetailScreen.swift` | 250 |
| `K/khepri/Features/Horizon/HorizonModel.swift` | 177 |
| `K/khepri/Features/Horizon/HorizonScreen.swift` | 441 |
| `K/khepri/Features/Horizon/HorizonService.swift` | 47 |
| `K/khepri/Features/Horizon/HorizonShareCard.swift` | 132 |
| `K/khepri/Features/Horizon/HorizonStore.swift` | 70 |
| `K/khepri/Features/Progress/ActivityKindPage.swift` | 204 |
| `K/khepri/Features/Progress/AreasScreen.swift` | 113 |
| `K/khepri/Features/Progress/ConsistencyPage.swift` | 148 |
| `K/khepri/Features/Progress/InsightsDomainService.swift` | 99 |
| `K/khepri/Features/Progress/InsightsDomainView.swift` | 601 |
| `K/khepri/Features/Progress/InsightsScreen.swift` | 369 |
| `K/khepri/Features/Progress/InsightsService.swift` | 82 |
| `K/khepri/Features/Progress/LiftingSections.swift` | 204 |
| `K/khepri/Features/Progress/MetricDetailView.swift` | 155 |
| `K/khepri/Features/Progress/RecoveryViews.swift` | 79 |
| `K/khepri/Features/Progress/StatsViews.swift` | 508 |
| `K/khepri/Features/Progress/BodyTrendSections.swift` | 141 |
| `K/khepri/Features/Progress/TrainingBalanceSections.swift` | 255 |
| `K/khepri/Features/Progress/TrainingStatsLiftScreen.swift` | 208 |
| `K/khepri/Features/Progress/TrainingStatsParts.swift` | 222 |
| `K/khepri/Features/Progress/TrainingStatsScreen.swift` | 299 |
| `K/khepri/Features/Progress/TrainingStatsService.swift` | 109 |
| `K/khepri/Features/Progress/TrainingStatsStore.swift` | 152 |
| `K/khepri/Features/ProgressCheck/NewProgressCheckSheet.swift` | 287 |
| `K/khepri/Features/ProgressCheck/ProgressCheckDraft.swift` | 170 |
| `K/khepri/Features/ProgressCheck/ProgressCheckScreen.swift` | 209 |
| `K/khepri/Features/ProgressCheck/ProgressCheckService.swift` | 113 |
| `K/khepri/Features/ProgressCheck/ProgressCheckStore.swift` | 85 |
| `K/khepri/Features/ProgressCheck/ProgressComparisonSection.swift` | 66 |

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
