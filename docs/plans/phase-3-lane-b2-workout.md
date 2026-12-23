# Phase 3, Lane B2: Workout Implementation Plan

**Goal:** a training day done set by set, with rest between, that never waits for the network and survives the app being killed.

**Architecture:** one engine (`WorkoutSession`, pure Kotlin) holds the workout and publishes one immutable state. Everything outside it is a port: the server's timer, the sets, the suggestions, the snapshot, the ongoing notification, the rest alert. A holder in the account's scope owns the engine, so the screen can come and go.

**Tech stack:** as the other features. No new dependency.

**Spec:** `docs/feature-specs/workout.md` and the Swift files it lists, read in full at iOS `f6d0a21`; `docs/design.md` 10.6. `docs/feature-template.md` for how a feature is built.

## Global constraints

- Those of `phase-3-lane-b-training.md`.
- A set is sent with its own id (`clientId`), the same on every try. `kind` is left out for a work set and `rir` when it was not said.
- Weight ≥ 0 kg, reps ≥ 1, reps in reserve 0–10 (0–5 offered, 5 reads "5+").
- The server's times and the snapshot keep full precision.

## Decisions

1. **The plan day comes through core.** `feature:workout` cannot see `feature:training`, so `:core:common` gets `WorkoutDays` (`suspend fun day(planId, dayIndex, weekday): Outcome<WorkoutDay>`), its models in `:core:model`, bound in `:feature:training:data`. It answers from the plan on screen or the kept one, so a workout starts with no connection. A session borrowed from another plan is not kept: with no connection it says it could not be loaded, with Try Again, and nothing starts. It gives this week's sets; an exercise the plan gives no sets is done once, and one this week drops is left out (iOS `forWorkout`).
2. **Units come through core** the same way: `AccountUnits` (`imperial: Flow<Boolean?>` and `refresh()`), bound in `:feature:settings:data`, from what is kept when offline.
3. **One workout at a time, owned by the account.** `WorkoutHolder` (`@Singleton`, registers a `SignOutCleaner`) keeps the engine in `@AccountScope`. The screen's ViewModel only reads it, so a rotation or a killed activity changes nothing. Starting while one is under way opens the one under way.
4. **One thread.** The engine runs on the main dispatcher (injected), as iOS runs on the main actor. Its public functions return at once; slow work is launched inside.
5. **The snapshot is one Room row**, `workout_snapshot(account, version, savedAt, json)`, written after every change through one writer that keeps the newest. A new set is written before it is sent: a kill between the two must not leave a set on the server that the phone does not know, which would be done again and could not be discarded. The state of each set (pending, saved with the server's id, failed) is part of it, as on iOS, so there is no `set_outbox` table: what iOS cannot save by the end it counts as unsaved. `docs/design.md` 6.5, ADR 0003 and `phase-3-feature-lanes.md` item 7 name that table and change in the same commit.
6. **Sign-out.** An explicit one clears the workout. After a 401 the row stays with its account id and is dropped if another account signs in (`docs/design.md` 6.6). `DatabaseCleaner` empties every table for every reason today; it keeps this one for `Unauthorized`. The same account finds its workout at its next sign-in, not only at a launch.
7. **Rest ends by the clock.** The engine keeps the moment it ends. Its own timer ends it while the app runs; on a return or a restore a rest that has passed is over.
8. **The ongoing notification and the rest alert** follow spike S8 (`docs/spikes/S8-workout-service.md`): a `health` foreground service, and an exact alarm that needs no permission. The workout is whole without them, when notifications are off or the service may not start.
9. **Health Connect and widgets** are Phase 4: `finish` calls a port that does nothing yet.
10. **Starting is asked, never restored.** `Route.Workout` means "the workout under way" and names no day. It is saved with the back stack, so it must not start anything by itself: Start Workout opens `AppDestination.PlanWorkout`, which pushes it with a `ScreenAsk.BeginWorkout` that is taken once (`docs/design.md` section 8). A restored route shows the workout the holder has; with none (it was finished, discarded, or is too old) it closes itself. Otherwise a kill on the summary would start a second workout and a second timer. There is one workout, so there is one screen of it: a tab that has it shows it.
11. **Back** asks what End asks. It never drops a workout.
12. **An end is owed until the server answers.** The server times one open session per account and never expires it, so one left open would take the next workout for its own and time it from the old start. The end of a workout is therefore written to its own table, `session_to_end`, before the workout's row is cleared, and tried again at launch, on each return to the app and before the next start. A session that is owed an end is never joined. The server times a stop to its own clock, so an end more than ten minutes late cancels the session and records the workout with its real start and length instead; that the session is gone and the record still missing is written down too. When the server never answered the start, the end is owed without a session: one that started with the workout is found and ended, and with none the workout is recorded as a whole. "Already finished" is looked up, not taken for a refusal.

    Three limits. A workout recorded as a whole names no plan day (`POST /activity/log` takes none), so only the plan day of the weekday it was done on is ticked. Signing out on purpose cancels the timer first, but with no connection the session stays open, as on iOS. A session someone left open elsewhere is joined however old it is, as on iOS.

## Review focus

- The process dies between a set being sent and its answer: the set goes again with the same id, and is there once.
- Paused in the middle of a rest, killed, reopened later: still paused, with the rest that was left.
- The server never answered `start`, and the app restarts: it joins an open session and never starts a new one.
- A second tap on Log Set, on Finish, or on both: one set, one finish.
- A whole workout with no connection: every step works, and the summary says what was not saved.
- The process dies on the summary, or the snapshot is too old, and the route is restored: it closes, and no timer starts.
- Signed out, or into another account, in the middle: nothing of the first account's workout is shown or sent.

## Tasks

### Task 1: The engine

**Files:** `feature/workout/domain/.../{model,session}/*`; `:core:model` (`WorkoutDay`, `WorkoutExercise`), `:core:common` (`WorkoutDays`).

**Produces:** `WorkoutSession(day | snapshot, ports, clock, scope)` with `state: StateFlow<WorkoutState>` and `start`, `completeSet(entry)`, `endRest`, `extendRest(seconds)`, `pause`, `resume`, `finish`, `discard`, `retryFailedSets`; `WorkoutState` with the derived values of `WorkoutSession+Derived.swift`; `LiftMath`; `SetKind`; `WorkoutSnapshot`; the ports `WorkoutTimer`, `LiftSets`, `NextSets`, `WorkoutSnapshots`, `WorkoutPresence`, `RestAlerts`, `FinishedWorkouts`.

- [x] Port by name `WorkoutSessionTests` (12), `SetRetryTests`, `WorkoutSnapshotTests` (all but the file ones), `WorkoutRestNotificationTests`, and the `LiftMath` tests that cover the workout; add the review-focus lines above.
- [x] Implement. Backoff 2 s doubling to 60 s, 8 automatic tries; what is worth retrying: no connection, 408, 429, 5xx.
- [x] Gate, scan, commit.

### Task 2: Server and snapshot

**Files:** `feature/workout/data/...`; `core/database/.../workout/*` with migration 1 → 2; `WorkoutDays` in training data; `AccountUnits` in settings data; `WorkoutHolder` and its cleaner in the domain.

- [x] The six timer calls, sets log and delete, last lifts, next sets, recap, each against its golden body or a body built from the spec, and the requests against the schema.
- [x] The snapshot round-trips with every set and its server id; one unreadable, of another version or older than 12 hours is deleted; a 401 and then the same account, a 401 and then another, and an explicit sign-out, as in decision 6; a set is in the row before its request leaves. The migration is tested from version 1.
- [x] Gate, scan, commit.

### Task 3: The screens

**Files:** `feature/workout/ui/...`; `Route.Workout`; sheet `Sheet.SetEntry`.

- [x] In progress: notice, "exercise N of M", moving time, the drawing (still while resting), the prescription and cue, How To, Done · Set N or Finish Workout, Rest with +15s and Skip Rest, next, the sets done. A success haptic per set and a heavy one when rest ends.
- [x] Set entry: kind, weight by 2.5 kg or 5 lb or typed, Bodyweight, reps 1–100, reps in reserve, "Suggested" and "Last time". The typed weight accepts a comma. The form survives process death.
- [x] End: Finish and Save, Discard Workout, Keep Going, with "n of m sets done".
- [x] Summary: time, sets, weight lifted, calories; the recap (the server's when it answers, else the phone's) with its chart; unsaved sets; Done and See Progress. A workout the server completed calls `ReviewPrompter.recordSuccess` and `recordMilestone(once = "firstWorkout")`; closing emits `DataScope.Training`. Port `WorkoutRecapTests`.
- [x] A workout left by a killed app opens full screen at the next launch, and at the next sign-in of its account. A restored route with no workout and no ask closes itself.
- [x] Gate, scan, commit.

### Task 4: Outside the app (spike S8)

- [x] Write `docs/spikes/S8-workout-service.md` from the current Android documentation and a run on API 28 and 37: the foreground service type for a workout with no sensors and what Play asks for it; whether the notification's countdown needs the process; how the rest alert fires in Doze and with which permission; the live update of Android 16.
- [x] Ongoing notification: exercise, set x of y, the rest running down or the moving time; opens the workout; a leftover one is removed at launch.
- [x] Rest over: "Next set: …", only when notifications are already allowed and the app is not in front; one at a time.
- [x] Gate, scan, commit.

Built (2026-12-23): `WorkoutService`, `ServicePresence`, `RestAlarm`, `OngoingWorkout` and `WorkoutNotifications` in `feature/workout/ui/.../outside`, and the link `khepri://workout`. The device flow found three faults no test had: a first weight typed as 20 became 200, the keyboard closed on the first digit, and a set sent after a failed end had lost its session. Each now has a test or a line in the flow.

### Task 5: Close B2

- [x] `maestro/flows/workout.yaml`, the port of `WorkoutUITests`, plus a kill in the middle of a rest and a workout with no connection. `debug` and `minified`, API 37 and 28.
- [x] Parity rows, the spec's "Where Android differs", Fable's review and its fixes, PR.

Closed (2026-12-23). The flow passes on `debug` and `minified`, Android 17 and 9, and so does a workout done with no connection at all. Fable's review of Tasks 3 and 4 found six faults, all fixed (decision 12, S8). Two more came from the devices alone: on Android 9 most exercise drawings lost lines, and on Android 17, whose clock is finer than the database's, an end owed was not found again. Left for a phone in the hand: the haptic, and a rest with the screen off.
