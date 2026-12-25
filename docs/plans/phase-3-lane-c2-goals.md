# Phase 3, Lane C2: Goals

**Goal:** More › Goals as iOS has it: the list, one goal with its milestones and notes, and the forms that change them.

**Branch:** `feat/phase-3-lane-c2-goals`, stacked on C1 (`feat/phase-3-lane-c1-insights`). Its pull request needs its own yes.

**iOS source (f6d0a21):** `khepri/Features/Goals/GoalsScreen.swift`, `GoalsService.swift`; tests `GoalsTests.swift`, `GoalsUITests.swift`.

**Server rules (pinned `internal/goals`):** title 1 to 200, motivation and success up to 1000, note 1 to 2000, progress 0 to 100; a goal's date earlier than yesterday is refused, also when an old goal is only renamed; a milestone's date may be any day. Create, update and status answer the whole goal; note and milestone calls answer one item; the deletes answer 204.

## Decisions

- Lives in `feature/progress` (package `goals` in each layer), as the feature spec lists it.
- The list is More's `goals` section; a goal is the existing `Route.Goal(id)`, which links already open over the list.
- Three sheets that survive process death: `Sheet.GoalForm`, `Sheet.GoalNote(goalId)`, `Sheet.EditMilestone`. A form is given what it starts from by its route, as `Sheet.LogSleep` is, so it opens filled without a second request.
- Every write runs through `AccountWrites` and emits `DataScope.Goals`; the list and the goal reload on it, so no screen hands another a callback.
- Nothing is cached on disk: iOS reads goals live. A failed refresh keeps what is shown.
- The area menu offers the server's six life domains, known to the app as `HabitArea` already is, plus the goal's own when it is another. So a goal opened by a link can be edited without the list. Names are translated; an unknown one shows as the server wrote it, capitalised.
- The first deadline offered is today in UTC, not in the phone's zone: the server compares the day's UTC midnight with 24 hours ago.
- A goal whose deadline has passed opens in the form with that date. Saving it sends it, and the server's reason ("That date has already passed.") shows in the form until the date is moved or switched off, as on iOS.
- The goal page counts the answers of its own writes, as `CareViewModel` does: a read that began before one is dropped. Once a delete is sent, a reload never replaces the page with a failure.

## Differences from iOS, on purpose

- A goal that could not be deleted stays open with the reason; iOS closes the page either way.
- A milestone row and the status are held while their change is on its way, so a second tap cannot undo the first.
- The status is a row of the page, not an entry of its menu, so a closed goal says that it is.
- What was typed as a new milestone stays when the server refuses it; iOS clears it.
- The goal's calendar does not offer days the server refuses.

## Tasks

- [x] **1. Domain and data.** `Goal`, `GoalDetail`, `Milestone`, `GoalNote`, `GoalStatus`, `GoalDraft`, `GoalRepository`; use cases `LoadGoals`, `LoadGoal`, `SaveGoal`, `ChangeGoal`; `GoalRepositoryImpl` and mappers. Tests: both golden files map; a deadline travels as `2026-12-06`, none sends none; unknown status and a day that does not parse are survived; each write calls its path and body, and emits once, only when it worked.
- [x] **2. List.** `GoalsViewModel`, `GoalsScreen`: Active and Closed, milestone bar, caption, empty state with Add a Goal, New Goal in the bar. Tests: split by status, refresh failure keeps the list, reload on `DataScope.Goals`.
- [x] **3. One goal.** `GoalViewModel`, `GoalScreen`: header, milestones (tick, add, edit, delete), notes, menu (edit, status, delete with a question). Tests: a delete refused stays, a new milestone refused comes back, a double tap, a goal that is gone, a 404 from the reload a delete causes never shows, a read older than a status change is dropped.
- [x] **4. Forms.** `DateDialog` in `:core:ui` takes an earliest day and future days (it only knows past ones), with its own test. `GoalFormScreen`, `GoalNoteScreen`, `MilestoneScreen` with ViewModels. Tests: Save disabled when blank, deadline off sends none, deadline on starts three months ahead, a past deadline shows the server's reason, the first day offered is today in UTC west of it, an unknown area is kept, refused save keeps the form, typed text survives process death.
- [x] **5. Pictures.** Loading, content, empty and failed for the list and the goal; the three forms; dark, font scale 2.0 and pt-PT.
- [ ] **6. Close.** Flow `maestro/flows/goals.yaml` (iOS `GoalsUITests`, goals half) on Android 17 and 9, both builds; feature spec, parity row, READMEs; full check, secret scan, push, CI, one review at the end.
