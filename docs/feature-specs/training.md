# Feature spec: training

> Modules `:feature:training:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **Training screen:** loading, failed, empty (Create a Plan, Import a Plan); plan overview with this week's sessions and Edit Week, plan header with rationale, plan days, "Worth a look" problems.
- **Menu:** Exercise Library, Muscles This Week, Activity History, Follow Another Plan, New Plan (intake sheet), Import Plan.
- **Week editor sheet:** this or next week, the weekday each session falls on, "Back to Your Usual Week".
- **Day view:** Start Workout; start time (drives the reminder); exercise rows with swipe Swap/Remove and a menu for sets and reps, swap, move up/down, remove; Add Exercise (suggestions and search); tap opens the exercise sheet. Only the followed plan is editable. A 409 on an edit returns the newest version and shows a notice.
- **Activity history** with a sheet to log one after the fact. **Exercise library** with search and muscle filter. **Muscles screen** with the body map for this week.
- Workout reminders are rescheduled every time Training loads (`TrainingStore.swift`).
- **API:** plans list/create/get/activate, latest intake, training week get/set/reset/suggest, plan-day editing (start time, suggestions, add/swap/remove/move, prescription, replacements), activity list/log/delete.
- **Cache:** current plan, exercise library.


## iOS source files

Activity history and the log-activity sheet belong to this module, but their Swift files sit under `Training/Workout/`: read `K/khepri/Features/Training/Workout/ActivityHistoryScreen.swift` and `ActivityService.swift` (listed in `workout.md`). The workout session itself is the `workout` module.

| File | Lines |
|---|---|
| `K/khepri/Features/Training/DayView.swift` | 315 |
| `K/khepri/Features/Training/ExerciseLibrary.swift` | 136 |
| `K/khepri/Features/Training/IntakeSheet.swift` | 153 |
| `K/khepri/Features/Training/MusclesScreen.swift` | 66 |
| `K/khepri/Features/Training/TrainingScreen.swift` | 235 |
| `K/khepri/Features/Training/TrainingService.swift` | 267 |
| `K/khepri/Features/Training/TrainingStore.swift` | 211 |
| `K/khepri/Features/Training/WeekEditorSheet.swift` | 252 |
| `K/khepri/Features/Training/WeekSection.swift` | 116 |

## Where Android differs

- **Under the start time** stands what the phone will do about it, and nothing while reminders or notifications are off; iOS promises one then too. A reminder at the start time has its own words, not "0 minutes before".
- **Not yet:** dictating the goal of a new plan, as in the coach.
- **Exercise rows** have a visible menu (sets and reps, swap, move, remove) as well as the swipes; iOS has a touch-and-hold menu.
- **A plan with no number of weeks** (an imported one) says only its days a week. iOS says "0 weeks".
- **Offline** the plan, this week and the unfiltered library open from what is kept, with a line that says they may be old. A kept plan is not edited until the server has answered. The history and the heat of the muscles are never written to disk.
- **Week editor:** Save waits for the answer to the last change; a week that could not be read cannot be saved; Back to Your Usual Week looks at the week being edited; a held stepper asks once, for the number it stops on.
- **New plan:** the sheet stays until the plan is made, and a plan that failed scrolls to its reason. If the sheet goes all the same (a link, the app put away), the plan goes on in the account's scope and Training shows it.
- **Library:** the muscle filter is a chip under the search. **Muscles** shows a bar for the heat until the body map (Phase 5).
- **Activity:** the kinds stand under their category, and a distance that is not a number says so.
- **The account's time zone** (`AppTimeZone` on iOS) decides which day a session is on: `@AccountClock`. It is kept with the session, so a launch with no connection has it. A zone changed on the Account page is used from the next `/me`, as on iOS. The activity history and its sheet are in the phone's zone, also as on iOS.

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
