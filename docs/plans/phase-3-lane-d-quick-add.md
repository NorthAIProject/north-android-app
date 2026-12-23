# Phase 3, Lane D: Quick Add Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The "+" on Today: a sheet where anything of the day is one or two taps away, at iOS parity.

**Architecture:** In `:feature:today`, as iOS keeps it with My Day. `Sheet.QuickAdd` has its own ViewModel. Each tap is one write through `AccountWrites` and announces `DataScope.Day`, which already reloads Today and the day. The sentence box is the `CaptureComposer` of `:core:ui` that Log Food uses.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated `CareApi`, `CaffeineApi`, `SupplementsApi`, `ScreenTimeApi`, `TrackersApi`), Maestro. No new dependency.

**Spec:** `docs/feature-specs/today.md` and iOS `Day/DaySheets.swift` (`QuickAddSheet`), `Day/DayActions.swift`, `Day/AmountField.swift`, `Day/DayMath.swift` (the presets), read at `f6d0a21`. Also `docs/plans/phase-3-feature-lanes.md` Lane D item 3.

Branch `feat/phase-3-lane-d-quick-add`, stacked on `feat/phase-3-lane-d-checkins`.

## Global Constraints

- Everything in the repo's `CLAUDE.md`.
- The sheet stays open after a write, so several things can go in at once.
- Bounds, from iOS and the server: water 1 to 5000 ml, caffeine 1 to 1000 mg, supplements 1 to 20, screen time 0 to 24 h in steps of 5 minutes.
- Presets are sent by key (`espresso`, `omega3`), never by their translated name.
- Everything logged is for now, also when another day is on screen, as iOS.
- `CareApi` is provided in `SharedApiModule`: Care (item 4) uses it too.

## Decisions

1. **What was logged is said.** iOS only shows failures, so a tap on "250 ml" looks as if nothing happened until the sheet is closed. Android answers in a line under the section, "250 ml · Logged", or why it was not, which stays until the next thing is added there. TalkBack speaks it, and a haptic marks it.
2. **One write at a time per section.** A second tap on the same section waits for the first to be answered, so a double tap logs once; other sections stay usable.
3. **What was typed goes only once it is saved.** iOS clears the amount and the tracker's name before the answer, and a failure loses them.
4. **Screen time:** the steppers start from what the day already has, because saving replaces it (iOS starts from zero). The footer says where Android keeps it (Digital Wellbeing in Settings), an Android-only string. Reading it (`PACKAGE_USAGE_STATS`, a special access the person grants in Settings, and a Play declaration) is an owner decision and is not in this lane.
5. **The links under More** close the sheet and open the destination, as iOS. Sleep opens the `care` section, which is a placeholder until item 4.

## Review Focus

- A double tap on "250 ml" on a slow connection: one drink (Task 1, `a double tap logs one drink`).
- A failure with an amount typed: the amount stays and the reason is shown (Task 1, `a refused amount stays typed`).
- "0", "5001", "abc", and digits of another script in the amount: Add stays off for the first three and reads the last (Task 1, `an amount reads within its bounds`).
- A write that lands after the sheet was closed: Today still reloads (Task 1, `a write outlives the sheet`).
- A tracker marked done twice, or deleted elsewhere: the day is read again and the row is right (Task 2, `a tracker done is named, and one gone elsewhere has the list read again`).

---

### Task 1: Amounts

**Files:** domain `model/DayEntry.kt`, `repository/DayLogRepository.kt`, `usecase/LogToDay.kt`; data `repository/DayLogRepositoryImpl.kt`, `di/TodayDataModule.kt`, `core/network/.../SharedApiModule.kt`; ui `quickadd/{QuickAddUiState,QuickAddViewModel,QuickAddScreen,AmountSections}.kt`; `core/navigation` `Sheet.QuickAdd`; `components/DateToolbar.kt` ("+", tag `day-add`).

**Interfaces produced:**
- `sealed interface DayEntry { Water(ml); Caffeine(preset); CaffeineAmount(mg, name); Supplement(preset, count); ScreenTime(minutes); NewTracker(name, lastDone); TrackerDone(id) }`
- `interface DayLogRepository { suspend fun log(entry: DayEntry): Outcome<Unit> }`
- `class LogToDay { suspend operator fun invoke(entry: DayEntry): Outcome<Unit> }`, through `AccountWrites`, `DataScope.Day` on `Ok`.
- `DayAmounts.typed(text: String, range: IntRange): Int?`, with the range of each amount

- [x] Failing tests: the four of Review Focus above; `each entry sends what iOS sends` (data, one request per entry against the contract).
- [x] Sections in iOS's order: Log anything (the composer), Water (250, 330, 500 ml and another amount), Caffeine (five presets with their mg, another amount with a name), Supplements (which, how many, Log), Screen time today (hours, minutes, Save).
- [x] Screenshots: the sheet at the top and scrolled, one just logged, one refused; dark, font scale 2.0, pt-PT.

### Task 2: Trackers and links

**Files:** ui `quickadd/TrackerSection.kt`.

**Interfaces consumed:** `LogToDay`, `ObserveDay` (today's `milestones`).

- [x] Failing tests: `a tracker done is named, and one gone elsewhere has the list read again`; `a new tracker needs a name, and was last done today unless told`; `a link closes the sheet first`.
- [x] "Months since": each tracker with Done today; a name, a date up to today (the Material date picker), Add tracker. More: Food, Check-in, Sleep, Workout.
- [x] Typed text, the count, the times and the date survive process death.

### Task 3: Close the lane

- [x] `maestro/flows/quick-add.yaml`: water by preset and by amount, coffee, a supplement, screen time, a tracker added and marked done, a sentence logged; Today's water tile shows the total. Both builds, API 37 and 28; then the whole flow suite.
- [x] Parity row, `docs/feature-specs/today.md` (what differs), Fable's review and its fixes, PR.
