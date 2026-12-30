# Feature spec: today

> Modules `:feature:today:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **Today is one scrolling column**, in this order: date eyebrow and coach briefing; first-week card ("Day N of 7", Done, review from day 7); stat grid (streak, check-in, water, sleep); next-step card with the one prominent button; recovery card (only with watch data); outreach card (coach speaking first, answer buttons); lighter-day card (take today lighter at about 60% of sets, or keep the plan); your-week card (opens Recap); fitness-week card (opens Fitness); My Day dashboard; goals card; "Recently" timeline while My Day loads; news headlines (only if the ticker is on).
- **Toolbar:** previous/next day and Today, nudges bell (sheet; each nudge routes through the navigator), "+" Quick Add.
- **Loading:** cards appear together, after at most 2 seconds of waiting.
- **My Day** (`Day/DayViews.swift`, `DayStore`) is embedded in Today, not a screen: vitals strip; eight cards (fast, food, water, activity, sleep, workouts, nutrients, streak), each opening a detail sheet; body card (3D figure, training heat or soreness, tap a muscle → Muscle destination, soreness strip, link to Horizon); body sheet (weight, height, soreness, target weight, blood pressure); day timeline; trends (charts).
- **Quick Add** (`Day/DaySheets.swift`): "Log anything" (capture), water presets, caffeine presets or custom mg, supplements, screen time, "months since" trackers, links out (Sleep opens Care, in `:feature:wellbeing`).
- **Coach orb** bottom-trailing: tap opens Coach; hold dictates into the quick coach overlay (in the coach module).
- **Daily post:** one AI-written post a day, kudos, "Ask the coach about this" (AskCoach).
- **API:** `getToday`, lighter day get/choose, first-week get/done/finish, outreach today/answer, `getNews`, `getDay`, `getDayTrends`, `getBodyMap`, `getBodyCurrent`, soreness get/history/set/clear, `logCaffeine`, fasting start/stop, `logSupplement`, `setScreenTime`, trackers create/done, `recordBloodPressure`, `setTargetWeight`, `logWater`, nudges list/open/read/dismiss, daily posts + kudos.
- **Cache:** Today, and the day for today and yesterday.


## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/DailyPost/DailyPostScreen.swift` | 150 |
| `K/khepri/Features/DailyPost/DailyPostService.swift` | 60 |
| `K/khepri/Features/Day/AmountField.swift` | 37 |
| `K/khepri/Features/Day/BodyMapView.swift` | 407 |
| `K/khepri/Features/Day/BodyShell.swift` | 186 |
| `K/khepri/Features/Day/DayActions.swift` | 71 |
| `K/khepri/Features/Day/DayMath.swift` | 246 |
| `K/khepri/Features/Day/DaySheets.swift` | 235 |
| `K/khepri/Features/Day/DayStore.swift` | 142 |
| `K/khepri/Features/Day/DayViews.swift` | 765 |
| `K/khepri/Features/Day/ScreenTimeReport.swift` | 67 |
| `K/khepri/Features/Day/SorenessFigure.swift` | 88 |
| `K/khepri/Features/Day/TrendsSection.swift` | 97 |
| `K/khepri/Features/Nudges/NudgesBell.swift` | 120 |
| `K/khepri/Features/Today/FirstWeekCard.swift` | 157 |
| `K/khepri/Features/Today/FirstWeekReview.swift` | 111 |
| `K/khepri/Features/Today/LighterDayCard.swift` | 150 |
| `K/khepri/Features/Today/NewsSection.swift` | 50 |
| `K/khepri/Features/Today/OutreachCard.swift` | 125 |
| `K/khepri/Features/Today/TodayScreen.swift` | 134 |
| `K/khepri/Features/Today/TodayView.swift` | 420 |

## Quick Add: where Android differs from iOS

- **It says what was logged.** A line under each section, "250 ml · Logged" or the reason it was refused, spoken by TalkBack, with a haptic. iOS shows only failures.
- **One write at a time in a section**, so a double tap logs once. The other sections stay usable, and the sheet waits for a write before it closes.
- **What was typed goes only once it is saved.** iOS clears it before the answer.
- **Screen time starts from what the day has**, because saving replaces it, and Save waits until the day has been read. It is typed: iOS reads its own Screen Time, and reading Android's needs a special access (`PACKAGE_USAGE_STATS`) that the owner has not decided on.
- **What is typed and chosen survives process death**, except a screen time from a day that is over.
- **Past midnight the sheet turns to the new day.**
- **"Last done" goes back to today** after a tracker is added. iOS keeps the date picked before.

## The bell and the Daily Post: where Android differs from iOS

- **The toolbar's buttons stay put when the day changes.** On another day the title "Today" becomes the way back, and the date has the line under it, where it is never cut. On iOS "Today" joins the arrows; here that put it where the back arrow had been, so a second quick tap undid the first.
- **The bell counts again when the server takes a change**, which can be after the sheet has closed.
- **An unread notification says so to TalkBack.** On iOS only the dot does.
- **A notification's row has a visible menu** (Mark Read, Dismiss) as well as the swipes.
- **One change at a time**, so a double tap opens a notification once. One that is gone (dismissed on the web) leaves the list; iOS shows an error and keeps the row.
- **A link this build cannot place leaves the sheet open**, with the notification read.
- **Kudos end on the last tap**, even if the screen is left. Quick taps send one request at a time; on iOS two can land in either order. A refusal takes back only this person's kudos, so a count read meanwhile stays.
- **Kudos are a thumbs-up:** Material has no clapping hands.
- **A Daily Post that fails to load has Try Again.** iOS has only the pull.

## The cards and the body sheet: where Android differs from iOS

- **The stored page does not wait for the live cards.** The first week, recovery, the coach's message, the lighter day and news come in together once all have answered, or after 2 seconds. iOS stores no page and holds only the cards too.
- **A failed read keeps a card**, and a new day takes the old day's cards away before it reads, so yesterday's message cannot be answered.
- **One answer at a time on a card**, so a double tap answers once. An answer the server refuses is said on the card, which is read again.
- **Only the server's sentence explains a low morning.** iOS also words the numbers itself, for servers older than the one deployed.
- **The body sheet says what was logged** under each section, as Quick Add does, spoken by TalkBack.
- **Clear is a button on a sore area's row.** On iOS it is a swipe.
- **Save Target waits until the target is changed**, so one that was not read yet is never cleared. iOS saves the field as it is.
- **The region and the target survive process death; a blood pressure being entered does not,** because a reading is never written to disk.
- **The body sheet is about the account's today**, the day the server files under, which can differ from the phone's while travelling. The rest of Today shows the phone's day, as iOS does.
- **The fitness-week card** follows Your Week and opens Fitness. It is there whenever the phone has Health Connect, and empty until the first read. A phone that still has to install it shows no card, as iOS without Health.
- **Left out for now:** the 3D figure, the soreness strip and a tap on a muscle (Phase 5), and "Recently" (iOS shows it only while the day loads; here the stored day is there instead).

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
