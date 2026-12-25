# Feature spec: reviews

> Modules `:feature:reviews:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **Weekly review (built, a sheet):** The Week, Priorities, Goals in Order, Training.
- **Recap (built, a sheet, opened from Today's "Your week" card):** 7 or 30 days, totals against the previous period, stacked day bars, share card image, "post to friends".
- **Reports (built, a section of More):** weekly reports and morning briefings rendered from markdown blocks; rate helpful; archive.
- **API:** weekly review/focus, recap get/share, reports list/get/archive/rate.


## Where the weekly review differs from iOS

- Back goes to the step before; iOS closes the sheet with any swipe. Here a swipe or a tap outside does not close it past
  the first step or with something chosen and not saved.
- What was typed and chosen survives the app being stopped by the system. The goals are read again: gone ones are dropped
  and new ones come last.
- A goal's handle has Move Up and Move Down for TalkBack.

## Where the recap differs from iOS

- A period that failed to load says so in place of the other period's numbers.
- The text goes beside the picture for apps that take both, as on iOS; it goes alone when no picture could be drawn.
- Numbers and dates on the picture follow the app's language.

## Where Reports differs from iOS

- A notification or link to one report opens it over the list; iOS stops at the list.
- A rating shows at once and is put back if the server refuses it; iOS waits for the answer.
- TalkBack says that a report is archived; iOS only draws the icon.

## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/Recap/PeriodRecapService.swift` | 135 |
| `K/khepri/Features/Recap/RecapBars.swift` | 126 |
| `K/khepri/Features/Recap/RecapScreen.swift` | 228 |
| `K/khepri/Features/Recap/RecapShareCard.swift` | 97 |
| `K/khepri/Features/Recap/YourWeekCard.swift` | 54 |
| `K/khepri/Features/Reports/ReportsScreen.swift` | 354 |
| `K/khepri/Features/Weekly/WeeklyReviewFlow.swift` | 222 |
| `K/khepri/Features/Weekly/WeeklyService.swift` | 91 |

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
