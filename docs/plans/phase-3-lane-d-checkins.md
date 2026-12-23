# Phase 3, Lane D: Check-ins, Capture and Inbox Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The rest of Check-ins at iOS parity (the week's dots, the Earlier list with edit and delete), the capture composer in Log Food, and the Inbox.

**Architecture:** Everything lives in `:feature:checkins`, as `docs/feature-specs/checkins.md` says. The composer is drawn inside other features' sheets (Log Food now, Quick Add with item 3), and no feature sees another, so its UI and state holder are in `:core:ui` over a `CaptureGateway` in `:core:common` that `:feature:checkins:data` implements, the way `ExerciseCatalog` works.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated `CheckInsApi`, `CaptureApi`, `InboxApi`), Maestro. No new dependency.

**Spec:** `docs/feature-specs/checkins.md` and the Swift files it lists, read at iOS `f6d0a21`. Also `docs/plans/phase-3-feature-lanes.md` Lane D item 2.

Branch `feat/phase-3-lane-d-checkins`, stacked on `feat/phase-3-lane-d-nutrition`.

## Global Constraints

- Everything in the repo's `CLAUDE.md`; in particular: no feature sees another, no device clock or zone in features, strings in four languages, screens never blank on a failed save or refresh.
- Nothing captured is written until the person taps Log: the reading is the model's guess.
- An item the server gave a `problem` can never be chosen or sent.
- Check-ins, captures and inbox items are never written to disk (`docs/design.md` 6.5), except text being typed, in `SavedStateHandle`.
- Writes run through `AccountWrites`. A check-in emits `DataScope.Day`; a capture `Day` and `Nutrition`; filing to a goal `Goals`.
- A check-in is sent with `source: android` when it is created here; an edit sends what iOS sends, this app's source.

## Decisions

1. **A captured item goes back as it came.** The reading keeps the server's own items inside the gateway's implementation, and the app chooses by row, as iOS does. `CaptureItem` in `:core:model` has only what is drawn. `:core:model` cannot see the generated types, a payload mapped field by field is one more thing to keep in step with the contract, and JSON posted past `CommitRequestDto` would skip the request checks.
2. **Log Food stays open when part of a capture was not saved**, with "Logged 2, 1 could not be saved". iOS closes it, and that line is never seen.
3. **Deleting a day asks nothing**, as iOS: it is a swipe or a menu row, both named Delete. Rows also have a visible menu, as in Nutrition.
4. **An earlier day's form is its own sheet**, `Sheet.EditCheckIn(id)`, with its own ViewModel over the form today's check-in already draws. What was typed survives process death; it has no day stamp, because it is filed under the day it was opened for.
5. **The list is read once.** `GET /check-ins` carries today, the streak, the week and the recent days, so `TodayCheckIns` becomes `CheckIns` with `recent` and `week`; there is no second call.
6. **Dictation** in the composer is Phase 4, as in coach.
7. **The Inbox's own share target** ("Save to Inbox" from another app) is Phase 4 with the other system surfaces. Here items are typed.

## Review Focus

- A capture logged twice by a double tap, or after a slow first answer: one commit (Task 3, `log is sent once`).
- Editing an earlier day that was deleted elsewhere: 404 says why, and the list reloads behind it (Task 2, `an edit of a day that is gone keeps what was typed`).
- Two identical readings ("250 ml", "250 ml") are two drinks: unticking one leaves the other (Task 3, `two identical items are chosen apart`).
- A suggestion that names a goal which is no longer active: File as Suggested still sends it, and a refusal is shown on the row's page (Task 4, `a refused filing keeps the item`).
- An inbox item with no suggestion yet: it can still be filed by hand, and says the coach is looking (Task 4, screenshot `inbox_waiting`).

---

### Task 1: The week's dots

**Files:** `feature/checkins/domain/.../model/CheckInStreak.kt`, `feature/checkins/data/.../remote/CheckInMappers.kt`, `feature/checkins/ui/.../components/{CheckInWeekDots,CheckInStreakSection}.kt`.

**Interfaces produced:** `CheckInStreak` gains `week: List<CheckInDayState>` and `perfectWeek: Boolean`; `enum class CheckInDayState { Checked, Rest, Today, Upcoming, None }`.

- [ ] Failing tests: `a state this build does not know reads as none`; `the list carries the whole run` (both from iOS `CheckInRewardTests`).
- [ ] Map the week; draw seven dots only when there are seven days, a perfect week in ember with "Perfect week so far"; one spoken line, "3 of 7 days checked in this week".
- [ ] Screenshots: a mixed week, a perfect week, dark, font scale 2.0, pt-PT.

### Task 2: Earlier days

**Files:** domain `CheckInRepository` (`update(id, form)`, `delete(id)`), `usecase/{UpdateCheckIn,DeleteCheckIn}.kt`; ui `earlier/{EditCheckInViewModel,EditCheckInScreen}.kt`, `today/CheckInScreen.kt`; `core/navigation` `Sheet.EditCheckIn(id)`. `ActionRow` and `ActionMenu` move from `:feature:nutrition:ui` to `:core:ui` in a commit of their own.

**Interfaces consumed:** the form sections and `CheckInDraft` of today's check-in. **Produced:** `CheckIns(today, recent, streak)`.

- [ ] Failing tests: `today is not repeated under Earlier`; `an earlier day is saved under its own id and the day reloads`; `an edit of a day that is gone keeps what was typed`; `a delete that fails keeps the day and says why`; `what was typed comes back after process death`.
- [ ] The section "Earlier": each day's summary titled with its weekday and date, a menu and swipes for Edit and Delete; the edit sheet with Cancel and Save Changes.
- [ ] Screenshots: the list, the sheet, a failed save; the usual variants.

### Task 3: The capture composer

**Files:** `core/model/.../Capture.kt`; `core/common/.../CaptureGateway.kt`; `core/ui/.../capture/{CaptureDraft,CaptureComposer}.kt`; `feature/checkins/data/.../CaptureGatewayImpl.kt`; `feature/nutrition/ui/.../log/{LogFoodViewModel,LogFoodScreen}.kt`.

**Interfaces produced:**
- `CaptureItem(kind, source, uncertain, problem)`, `CaptureOutcome(written, failed)`.
- `interface CaptureReading { val items: List<CaptureItem>; val unparsed: List<String> }`: the implementation also holds the items as the server sent them.
- `interface CaptureGateway { suspend fun parse(text: String): Outcome<CaptureReading>; suspend fun commit(reading: CaptureReading, rows: List<Int>): Outcome<CaptureOutcome> }`. The implementation commits through `AccountWrites` and emits `Day` and `Nutrition` itself, so a sheet closed during a commit does not cancel it.
- `class CaptureDraft(gateway, scope, saved, onLogged: (CaptureOutcome) -> Unit)` with `state: StateFlow<CaptureUiState>` and `onEvent(CaptureEvent)`.

- [ ] Failing tests, from iOS `CaptureTests`: `writable items start chosen and problems do not`; `commit sends only chosen writable items`; `an item with a problem is never sent`; `nothing chosen logs nothing`; `review needs text`; `the summary mentions failures`. New: `two identical items are chosen apart`; `log is sent once`; `an item goes back as it came` (data, against the contract's schema).
- [ ] "Describe what you ate" in Log Food, shown while nothing is searched for or picked. The sheet closes when all of it was saved.
- [ ] Screenshots: empty, reading, read with a problem and an unsure item, not understood, partly saved.

### Task 4: The Inbox

**Files:** domain `model/InboxItem.kt`, `repository/InboxRepository.kt`, `usecase/InboxWrites.kt`; data `repository/InboxRepositoryImpl.kt`; ui `inbox/{InboxViewModel,InboxScreen,InboxUiState}.kt`; `navigation/CheckInsEntries.kt` (section `inbox`).

**Interfaces consumed:** `LoadCheckInGoals`, `ActionRow` (Task 2).

- [ ] Failing tests: `an item is added, and what was typed goes only then`; `an item is filed as suggested with its goal and title`; `it is filed elsewhere by hand`; `a refused filing keeps the item`; `dismiss sends no filing`.
- [ ] The field with "Save to Inbox"; the title with how many wait; each item with its suggestion and why; swipe to file as suggested or to dismiss, and a menu with every place; "Which goal?" lists the active ones.
- [ ] Screenshots: `inbox`, `inbox_waiting`, `inbox_empty`, `inbox_failed`, `inbox_goals`.

### Task 5: Close the lane

- [ ] `maestro/stub-ai.py` reads a capture (the shape comes from the backend's prompt at the pin).
- [ ] `maestro/flows/check-ins.yaml`: an earlier day seeded by `new-account.py`, edited, then deleted; a meal described in Log Food and logged; an inbox item added, filed to the journal, another dismissed. Both builds, API 37 and 28; then the whole flow suite.
- [ ] Parity rows, `docs/feature-specs/checkins.md` (what differs), Fable's review and its fixes, PR.
