# Phase 3, Lane B: Training and Workout Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Training tab at iOS parity (plan, week, day editing, intake, exercise library and sheet, muscles, activity history), then the guided workout.

**Architecture:** `:feature:training` (domain, data, ui) per `docs/feature-template.md`. The followed plan, the week and every edit live in one account-bound repository (iOS `TrainingStore`), because the tab, a day over it and three sheets show the same plan from separate stack entries. Exercises are looked up through one interface in core, because coach and workout draw them too and no feature may see another.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated `TrainingApi`, `ExercisesApi`, `ActivityApi`, `DayApi`), Room snapshots, Maestro. No new dependency.

**Spec:** `docs/feature-specs/training.md`, `workout.md` and the Swift files they list, read at iOS `origin/main` (`f6d0a21`). `MarkDoneSheet.swift` is newer than the spec and belongs here. Also `docs/plans/phase-3-feature-lanes.md` Lane B and `docs/design.md` 10.6 and 10.7.

Branch `feat/phase-3-lane-b-training`. Two PRs:
- **B1:** the Training tab without the workout itself (Tasks 1–8, below).
- **B2:** the workout engine, screen, restore and service (`phase-3-feature-lanes.md` items 6–10). Its tasks are written after B1, from `WorkoutSession.swift` read in full.

## Global Constraints

- Everything in the repo's `CLAUDE.md`; in particular: no feature sees another, no `LocalDate.now()` or device zone in features, strings in four languages, screens never blank on a failed save or refresh.
- Only the followed plan is editable. Every edit names the version on screen and answers with a new version, or a 409 whose body is the newest one.
- Weekdays travel as the server's English names and are never translated on the way back.
- Edits and week changes run through `AccountWrites` and emit `DataScope.Training`.

## Decisions

1. **Exercise lookup in core.** `ExerciseCatalog` in `:core:common` (`suspend fun exercise(slug): Outcome<ExerciseDetail>`), models in `:core:model`, bound in `:feature:training:data`, with an in-memory cache (the catalog is not account data, so it needs no `SignOutCleaner`; suppress the detekt rule with that reason). Coach's own lookup is replaced by it.
2. **Drawing.** `ExerciseArt` in `:core:ui` (beside `LocalReduceMotion`) parses each frame with Compose's own `PathParser` (even-odd fill). iOS's `SVGPath.swift` is not ported.
3. **Edit controls.** iOS uses swipe and touch-and-hold. Here a row has swipe (Swap, Remove) and an overflow button with the same menu, which TalkBack can reach. Remove acts at once, as iOS.
4. **`Start Workout`** pushes `Route.Workout`, which shows the placeholder until B2.
5. **Muscles** lists the regions with their heat as a bar. The figure comes with Phase 5.
6. **Reminders** are Phase 4. The repository exposes the plan and this week, and `nextWeek()` for them; the start-time footer says nothing about a reminder until they exist.
7. **Dictation** in the intake is Phase 4, as in coach.

## Review Focus

- A day opened from the week, then edited: the entry still names the old version and must show the new one (Task 2, `a day opened before an edit shows the edit`).
- An edit answered 409: the newest plan is shown with the notice, and nothing the person sees disappears (Task 2).
- The week cannot be read but the plan can: the tab shows the plan's own days (Task 2, `a week that fails leaves the plan`).
- Plan creation finishing after the sheet was left, or the app was put away: the plan is still shown (Task 6).
- An imported plan with blank sets, reps or rest: no "0 ×" anywhere (Task 2).

---

### Task 1: Exercises: lookup, drawing, sheet

**Files:** `core/model/.../ExerciseDetail.kt`, `core/common/.../ExerciseCatalog.kt`, `core/ui/.../ExerciseArt.kt`; create the three `feature/training` modules; `feature/training/ui/.../exercise/{ExerciseScreen,ExerciseViewModel,ExerciseUiState}.kt`; modify coach's `ExerciseCardRow.kt` and its lookup.

**Interfaces produced:** `ExerciseDetail(slug, name, category, equipment, difficulty, instructions, primaryMuscles, secondaryMuscles, videoUrl, art: ExerciseArtwork?)`; `ExerciseArtwork(size: Int, frames: List<String>, credit: String)`; `ExerciseCatalog.exercise(slug)`; `@Composable ExerciseArt(art: ExerciseArtwork?, modifier, playing: Boolean = true)`.

- [x] Tests first: a frame that does not parse is dropped and the others stay; no usable frame gives the fallback figure; reduce motion or `playing = false` shows frame 0; the index at time t is `(t / 900 ms) % frames`; a second lookup of a slug makes no call; a failed one is asked again.
- [x] `Sheet.Exercise`: loading, failed with Try Again, content (art with play and pause on tap, credit, three tags, Works, How to only when written, the video link). A `Sheet.Muscle(id)` opens the library filtered (Task 7).
- [x] Coach's card draws the art. Screenshots for both.
- [x] Gate, scan, commit.

### Task 2: Domain and data

**Files:** `feature/training/domain/.../model/*.kt`, `repository/TrainingRepository.kt`, use cases; `feature/training/data/.../remote/*Mappers.kt`, `repository/TrainingRepositoryImpl.kt`; `core/network/.../ApiCall.kt` (+ test).

**Interfaces produced:**
- `TrainingRepository`: `observe(): Flow<Cached<Training>?>`, `refresh()`, `loadPlan(id)`, `follow(id)`, `edit(version, PlanEdit): Outcome<Boolean>`. `WeekRepository`: `nextWeek()`, `suggest`, `save`, `reset`. `IntakeRepository`: `latest()`, `create(intake)`. `ExerciseFinder`: `suggestions`, `replacements`, `search(query, muscle)`. The first three share one `TrainingShelf`.
- `Training(plan, week, otherPlans, otherDetails, replacedBy, notice, isEditing)` with `allPlans`, `detail(planId)`, `isFollowed(planId)`, `scheduled(planId, dayIndex, weekday)`; `Plan`, `PlanDay`, `PlanExercise`, `PlanSummary`, `Week(custom, sessions, next)`, `WeekSession`, `DayStatus`, `WeekRequest`, `TrainingNotice`.
- `sealed interface PlanEdit`: `StartTime(day, time)`, `Add(day, slug)`, `Swap(day, index, slug)`, `Remove(day, index)`, `Move(day, index, up)`, `Prescribe(day, index, sets, reps, restSeconds)`.

A 409 needed nothing new in `:core:network`: `AppError.Conflict.newerVersionJson` already carries the newest plan. `TrainingApi` is provided once, by `SharedApiModule`, because plan import calls it too.

- [x] Port `TrainingStoreTests`, `TrainingWeekStoreTests` and `DayStatusTests` by name, and `MarkDoneTests` against `WeekSession.canMarkDone(clock)` and `asDone(minutes, clock)`; the reminder tests stay for Phase 4.
- [x] Add: a week that fails leaves the plan (and the week already shown); a second edit while one runs is not sent; an edit that made no new version replaces nothing; a load that began before an edit does not bring the old version back; sign-out clears what is held; the plan is painted from the snapshot before the server answers. The four prescription cases (`3 × 8-12`, `3 sets`, `8-12 reps`, not set) are text, so they are tested with the row in Task 4.
- [x] Implement. The plan, the other plans and this week are one snapshot, so what is painted first is never two plans' halves; a plan is never edited from the snapshot alone (edits wait for a load). Next week is read only by its editor: iOS reads it on every load for reminders, which are Phase 4.
- [x] Gate, scan, commit.

### Task 3: The Training tab

**Files:** `feature/training/ui/.../root/*`, `navigation/TrainingEntries.kt`; delete `AppTab.Training` from `PlanImportEntries.roots`; `maestro/flows/{smoke-sign-in,plan-import}.yaml`.

- [x] States: loading, failed, empty (Create a Plan, Import a Plan), content (notice, This Week, plan header, days, Worth a look), pull to refresh, `tourAnchor(TourStep.Training)`. Reloads on `DataScope.Training` and on return to the foreground.
- [x] Menu: Exercise Library, Muscles This Week, Activity History, Follow Another Plan (only with other plans), New Plan, Import Plan.
- [x] Take `ScreenAsk.NextWorkout(start)`: the week's next session, else the plan's next day; with `start` and something to train, `Route.Workout` over it (`ScreenAsk.StartWorkout` stays for a day opened by its number). It waits up to 3 s for the newest plan, then uses the stored one; leaving the tab gives up.
- [x] New routes: `Route.PlanSession(planId, dayIndex, weekday)`, `Route.ExerciseLibrary(muscle)`, `Route.Muscles`, `Route.ActivityHistory`, `Route.Workout`, and the sheets the later tasks name. All restore after process death.
- [x] Row at font scale 1.5 and over: the facts go under the text. Screenshots per the definition of done.
- [x] Gate, scan, commit.

Reviewed by Fable (Tasks 1 to 3): a week that fails right after a launch no longer wipes the stored one; an edit that answers late does not undo a plan followed meanwhile; a week saved before anything was read loads the rest; the golden plan, list and week are read through the real client; the recipe for a stale write is in the feature template.

### Task 4: A day, and its edits

**Files:** `feature/training/ui/.../day/*`, `picker/*`; sheets `Sheet.ExercisePicker(planId, day, index?)`, `Sheet.Prescription(planId, day, index)`, `Sheet.MarkDone(date)`.

- [x] Start Workout; Completed or Mark as Done from the week; start time (switch and time picker; a new one starts at the plan's most used time, else 07:00); rows; Add Exercise; the read-only day of another plan with its footer; "This day is no longer in the plan".
- [x] Picker: suggestions, then search after 250 ms; a pick closes the sheet and edits. Prescription: 1–12 sets, reps text required, rest 0–600 s by 15. Mark as Done: 5–300 min by 5, starts at 60.
- [x] Tests: each edit sends the version on screen; the picker for a swap asks for replacements; search cancels the search before it.
- [x] Gate, scan, commit.

### Task 5: The week editor

**Files:** `feature/training/ui/.../week/*`; `Sheet.WeekEditor`.

- [x] This or next week; day count 0–7; the seven chips (a trained day cannot be dropped); Sessions From when there are several plans, with the matching plans; a session per day; Back to Your Usual Week; Save.
- [x] Every change asks for a suggestion; an older answer never replaces a newer one. Weekdays are sent in week order. Tests for `weekRequest(...)` with a count, with days, and with pinned sessions, and for the out-of-order answer.
- [x] Gate, scan, commit.

Where it differs from iOS: Save waits for the answer to the last change, so what is saved is what is on screen; a week that could not be read cannot be saved (iOS would save a rest week); Back to Your Usual Week looks at the week being edited, not always this one; a held stepper button asks once, for the number it stops on.

### Task 6: A new plan

**Files:** `feature/training/ui/.../intake/*`; `Sheet.NewPlan` (`survivesProcessDeath`).

- [x] The iOS form, prefilled from the latest intake without replacing what was typed meanwhile. Picked weekdays set the count and disable its stepper.
- [x] `create` runs in `AccountWrites` under a `BackgroundGrace` named for it, with the sheet held; the plan it answers is shown even if the sheet has gone. A failure keeps the form.
- [x] Gate, scan, commit.

The form is kept across process death, answer by answer. A failed plan scrolls to its reason, which iOS leaves under the last question.

### Task 7: Library, muscles, activity

**Files:** `feature/training/ui/.../{library,muscles,activity}/*`; `Sheet.LogActivity`.

- [x] Library with search and the 15 muscle keys, opened filtered from `Sheet.Muscle` and Muscles; the unfiltered first page is a snapshot.
- [x] Muscles: the last 7 days by region, hottest first, each opening the library.
- [x] Activity history (recent, empty, Log Activity) and the sheet: kind by category, start not in the future, 1–600 min, optional distance accepting a comma. A logged activity calls `ReviewPrompter.recordSuccess` and emits `DataScope.Training`.
- [x] Gate, scan, commit.

Where it differs from iOS: the muscle filter is a chip under the search, which says what is shown; Muscles has a bar for the heat until the figure comes; the kinds of activity stand under their category, and a distance that is not a number says so. The history and the heat are held in memory only.

### Task 8: Close B1

- [x] The account's time zone. iOS counts a training day in the zone of the account (`AppTimeZone`, from `/me`), and so does the server; here `canMarkDone`, `asDone` and the "still this week" test read the phone's. The session keeps `user.timezone` next to the account, for launches with no connection too, and training reads its days in it.
- [ ] `maestro/flows/training.yaml`, the port of `TrainingUITests`: start time, a swap, the library; seeded by `run.sh`. On `debug` and `minified`, API 37 and 28.
- [ ] Parity rows, `docs/feature-specs/training.md` (what differs), Fable's review and its fixes, PR.

Reviewed by Fable (Tasks 4 to 8): a day opened from the week shows the newest version after the app was killed or the plan was edited elsewhere (it showed the old one, not editable); a suggestion that failed puts every choice back, so Save sends the week on screen; the kinds of activity can be read again; a stored week that is over is not shown as this one; timed minutes round as on iOS.

The workout is planned in `phase-3-lane-b2-workout.md`.
