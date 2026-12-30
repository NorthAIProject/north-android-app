# Phase 4, Track H3: Health Connect, finished workouts and the background sync

> Last of three pull requests of Track H, on branch `feat/health-connect-write`. Modules: `:core:health`, `:core:common`,
> `:feature:workout`, `:app`. iOS: `HealthWorkoutWriter` and `HealthBackgroundDelivery` in
> `K/khepri/Core/Health/HealthSync.swift`, `WorkoutSession.finish()`, `AppDelegate`, read at iOS `623f945`.
> What Health Connect does in the background: `docs/spikes/S4-health-connect.md`.

**Goal:** a workout finished in the app is in Health Connect, for the phone's other apps to see; and what a watch records
reaches the coach without the app being opened.

## Decisions

1. **Writing and reading in the background are not a `HealthKind`.** A kind is something that can be read. If they were
   one, allowing only the write would switch the sync on with nothing to read, and allowing either later would read 30
   days again. They are asked for on the same screen as the kinds, so somebody who connected before them sees "Allow New
   Health Data", as iOS does for `toShare`.
2. **The background is asked for only where Health Connect has it.** An early Android 14 does not (S4).
3. **A finished workout is written whether or not the sync is on,** as on iOS: it stays on the phone. All it needs is the
   permission. A discarded one is never written.
4. **What is written:** strength training, from its start to its end, pauses included, as iOS. Its start in milliseconds
   is its id for Health Connect, so writing it again leaves one.
5. **The server's end does not wait for the write.** The server times a stop to its own now, so waiting on Health Connect
   would count as training. iOS waits. The write gets ten seconds, and one that fails is let go: there is nothing the
   person could do about it, and the workout is on the server. Nothing else in the app waits for it either. It is not
   tried again after the process ends in the middle of it: iOS does not, and a second write could bring back a workout
   the person has deleted.
6. **The sync leaves out what this app wrote** (since H1), so nothing comes back. Fitness shows it, as iOS.
7. **The background sync is a periodic worker, once an hour,** with a connection and not on a low battery. iOS asks
   for once an hour too, and at once for workouts; Health Connect tells nobody when something is new. The system decides
   the moment, so the app promises none.
8. **A background run first asks whether anything changed** since the last sync: one call. If nothing did, it ends there
   and counts as a sync: the time moves, the counts stay those of the last one that sent. The mark to ask from is taken before each read, so what arrives during it is seen the next time.
   A mark that is too old, one taken when less was allowed, or no answer counts as "yes".
9. **Only the worker begins a read in the background.** `refresh()` stays for an app in front. A read begun in front may now end after the person has left, if the background is allowed.
10. **The work is there only while it can do something:** each sync that begins keeps it when the sync is on and the
    background is allowed, and otherwise cancels it. Stop, Stop and Delete, and any sign-out cancel it. A worker that
    finds the sync off or nothing allowed any more cancels itself; the next sync in front keeps it again. One that finds
    no account only skips its hour: a session that cannot be read yet looks the same as nobody signed in.
11. **A process the system started has no account yet.** The worker waits up to 30 s for the session to be read.
    It is also the first process nobody opened: a workout left under way, the awards and the photo leftovers now wait
    in `SessionLifecycle` until the app is first in front. Otherwise the hourly work would put an abandoned workout's
    notification back in the shade.
    Android also starts the process for the workout's service alone after a kill; there the service picks the workout up
    itself, so its rest still ends out loud.
12. **No retry after a failed run:** the next hour is one.
13. **`hilt-work` and WorkManager on demand.** The worker gets its parts injected. WorkManager starts when it is first
    needed, not at every launch.
14. **The page says whether it syncs with the app closed.** iOS needs no permission of its own for that; here it is a
    second question that is easily answered with no, and without the row nothing would tell.

## Review focus

- A run in the background without the feature or without the permission: nothing sent, the last sync unmoved.
- `refresh()` in a process the worker started, beside the worker's own sync.
- Stop, or a sign-out, while the worker runs.
- A write that never returns, while the workout ends on the server.
- Only the write allowed: the sync stays off.

## Tasks

### Task 1: The permissions

- [x] `WRITE_EXERCISE` and `READ_HEALTH_DATA_IN_BACKGROUND` in the manifest; `HealthManifestTest` holds them to the code.
- [x] `wanted()` names them, the background only where it exists. Neither counts as "anything allowed", and neither brings
  the 30 days back.
- [x] The page's footer says that finished workouts can be saved; "Allow New Health Data" says what it now is about. Four
  languages, screenshots.

### Task 2: The write

- [x] `HealthWorkouts` in `:core:common`, its writer in `:core:health`, and `FinishedWorkouts` on it.
- [x] Tests: written once with the right times and id; nothing without the permission, without Health Connect, or for an end
  that is not after its start; a refusal and no answer are let go; the server is told while a write hangs.

### Task 3: The background sync

- [x] The one sync at a time moves out of `HealthSync` into a class of its own, which the worker shares.
- [x] The mark, the worker, the schedule and its cancelling. Tests for the review focus, and for decisions 8 to 11.

### Task 4: Proof on a device, and closing

- [x] `workout-health`: a workout finished in the app is on Fitness as strength training, and once in Health Connect; the
  server holds it once, beside the two workouts of the seeded day.
- [x] The background: the app closed and its process ended, new data written, the worker run by the system, the rows on the
  server. On `minified` too. With the permission taken away: nothing sent.
- [x] The other health flows again: Health Connect's screen is two screens now.
- [x] A workout under way, `workout-return.sh`: after a kill the service comes back with it; after a restart of the
  phone the hourly work leaves it alone, and opening the app picks it up.
- [x] `./gradlew check`, spec, parity rows, handoff, README; a fresh review and its fixes.
- [ ] CI green on the last commit; the owner's yes to merge.

## For the owner

- Play Console: the health permissions declaration now also names writing workouts and reading in the background. The
  second one has its own question there.
- WorkManager adds `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` and `ACCESS_NETWORK_STATE` to the release manifest. None of them
  is asked of the person.
