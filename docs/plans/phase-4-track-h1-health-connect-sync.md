# Phase 4, Track H1: Health Connect, the sync and its Settings page

> First of three pull requests of Track H, on branch `feat/health-connect-sync`, stacked on `feat/fitness-screen` (#40).
> Module: `:core:health` (empty until now). iOS files: `K/khepri/Core/Health/*.swift`, `HealthSettings` in
> `K/khepri/Features/Settings/FitnessSettings.swift`, `K/khepriTests/HealthTests.swift`, read at iOS `623f945`.
> What Health Connect can deliver, and every metric's fate: `docs/spikes/S4-health-connect.md`.
>
> **H2:** the Fitness screen and Today's card read Health Connect, with Connect and Sync; the wizard's primer leads to the
> request. **H3:** a finished workout is written to Health Connect; the background worker.

**Goal:** a person switches Health Connect on in Settings, and their movement, sleep, heart, food, weight and workouts reach
the server as Apple Health's do from an iPhone; each time the app comes forward it catches up; they can stop, or stop and
delete.

## What the server does (read at the pinned SHA)

- `POST /health/samples` and `DELETE /health/samples` both mean **`apple_health` when no source is given**. Left out, an
  upload would write over the person's iPhone readings and a delete would remove them.
- A batch with no readings and no workouts is a 422. A batch is 1 MiB at most; it is stored whole or not at all.
- A reading replaces the same source's reading of the same metric and `startedAt`. A workout is known by its
  `externalId`, and one that Strava sent already is recognised by its time.
- Readings are free text by metric: an unknown name is stored and not shown. `hrv_rmssd` was one until `north-client` #205.

## Global constraints

- Everything in the repo's `CLAUDE.md`. No health value is ever written to disk, saved state or a log. What is kept: on or
  off, when the last sync was and its two counts, and which kinds of data were asked for and were read.
- `connect-client` 1.1.0 and nothing newer, with Guava raised to 33.8.0. `connect-testing` has only alphas: not used.
- `getSdkStatus` is asked before the client is made: on Android 9 to 13 without the app every call throws.
- Do not run `tools/convert_strings.py`. New strings go into `tools/strings-android.json` and the four `strings.xml`.

## Decisions

1. **What the features see is `HealthConnection` in `:core:common`,** plain Kotlin. No `feature:x:ui` may reach `:core:api`,
   so none can depend on `:core:health`. The system's permission screen is opened by `rememberHealthAsk` in `:core:ui`,
   beside `rememberSignInTab`, so `:core:ui` and `:core:health` are the only modules with `connect-client`.
2. **The state belongs to the account,** in its own file, keyed by user id. iOS keeps it for the device: there a second
   account would sync on the first one's yes and skip its first 30 days. A person's own sign-out clears the whole file; a
   session that expired keeps it, so signing in again goes on. A write lands only while its account is still the one signed
   in, checked inside the write.
3. **On only when something was allowed.** iOS cannot know and switches on regardless. Health Connect says what was
   granted: with nothing, the switch stays off and a line says where to allow it, which matters because Android stops
   showing the request after two refusals.
4. **"New data" is what this build reads and this account was never asked for,** as HealthKit's own answer. A refused kind
   is not new.
5. **How far back a sync reads:** 30 days the first time, today being one of them, then from two days before the last. iOS
   goes one day further; Health Connect stops 30 days before the moment it was allowed, so that day would arrive cut short. A kind of data allowed since
   the last sync brings the 30 days back, or its past would never arrive; iOS has that gap. **No 90 days:** on iOS they are
   for installs older than the workouts' heart rate, and a new iPhone never reads them. Android has no such installs, so
   the history permission is not asked for either. The owner may still want the longer past.
6. **A read counts only if the app was in front from its first call to its last.** In the background an early Android 14
   answers with nothing instead of failing (S4). A reading the app left half way is thrown away: nothing is sent and the
   last sync does not move. "In front" is the process's importance, which S4 measured, asked before and after the read:
   `ProcessLifecycleOwner` says "stopped" 700 ms late. Someone who leaves and is back before the read ends is not
   noticed; on an early Android 14 what was asked in between stays empty until those days are read again. H3 adds "or allowed in the background".
7. **A refused or unreadable kind never fails the others:** only what was granted is asked for. A read that throws ends the
   sync with an error, and the last sync does not move.
8. **A sync with nothing to send still counts as a sync,** without a request: the page then says it was just now. With
   everything taken away in Health Connect it does not: the last sync stays where it was and the page says where to allow it.
9. **Totals are Health Connect's own, never added up by hand** (S4's decision 7), but for mindfulness, which the library
   cannot ask for. Adding records up counts a step twice when
   a phone and a watch both recorded it. The likely cause of the empty totals S4 saw is a writer allowed by `adb`; that is
   not proven, so it is one of the pull request's decisions to look at.
10. **Distance** is the day's total less what sessions on wheels, in water, on snow and on machines covered that day, never
    below zero. A session over midnight gives each day its part. What is taken off is asked of all apps, as the day is, so a
    ride that two apps recorded goes once. Without the workouts permission no distance is sent: a ride could be in it. A
    day with nothing left on foot sends nothing, as iOS: the server would count a zero as a day in every average. So a day
    sent before its only ride arrived keeps the ride as walked.
11. **A sync the person asked for says `DataScope.Day`,** so Today reloads. The one that runs when the app comes forward says
    nothing, as on iOS: Today is loading at that moment anyway. (Changed by H2: an account's first one does.) It says `Training` too, for the activity history, and Stop
    and Delete says `Day`.
12. **The page's footer leaves out what is not true yet:** "Workouts you finish are saved to Health Connect" until H3, and
    HRV until the server reads `hrv_rmssd` (it does since `north-client` #205, and the footer names it). Neither
    the write nor the background permission is in the manifest before H3.
13. **The sync runs on `@AccountScope`,** whoever asked for it, and only while somebody is signed in: iOS hangs it on the
    tabs, not on the process.
14. **The privacy policy** opens from Health Connect's own screens through a small activity in `:core:health`, which sends
    the browser to `https://kheprios.com/privacy`. Without it Android 14 and later refuse the request.

## Review focus

- A request without `source`, a delete without `?source=` (Task 3, asserted on the wire).
- Account B after account A on one phone; a sign-out in the middle of a sync (Task 4).
- The app leaves the screen in the middle of a read (Task 4).
- A 23-hour and a 25-hour day; a night over midnight; a session over midnight (Task 2).
- Two syncs at once: one read, one upload, both callers get the answer (Task 4).
- The manifest asks for exactly what the code reads (Task 1).

---

### Task 1: The library, the permissions and the ports

**Files:** `gradle/libs.versions.toml`, `core/health/build.gradle.kts` and its manifest, `settings.gradle.kts`,
`core/ui/build.gradle.kts`; `core/common/.../HealthConnection.kt`; `core/health/.../HealthKind.kt`,
`HealthPrivacyActivity.kt`; `core/ui/.../HealthAsk.kt`.

**Produces:**
- `enum HealthAvailability { Available, NeedsInstall, Unavailable }`, `HealthSyncReport(at, readings, workouts)`,
  `HealthLink(enabled, lastSync)`, `HealthAccess(anythingAllowed, hasNewKinds)`,
  `enum HealthSyncEnd { Done, Off, NothingAllowed, Interrupted }`
- `interface HealthConnection`: `availability`, `link: Flow<HealthLink>`, `suspend access()`, `wanted(): Set<String>`,
  `suspend answered(): Outcome<Boolean>`, `suspend sync(): Outcome<HealthSyncEnd>`, `refresh()`, `suspend stop()`,
  `suspend stopAndDelete()`. `wanted()` leaves mindfulness out on a phone without it
- `rememberHealthAsk(onAnswer: () -> Unit): (Set<String>) -> Unit`, `rememberHealthSettings(): () -> Unit`,
  `rememberHealthInstall(): () -> Unit`; each does nothing when no app can open it

- [x] Test first: the merged manifest declares exactly the health permissions `HealthKind` lists, and the two ways to the
  privacy policy resolve.
- [x] `:app:dependencies`: Guava is 33.8.0 on the release classpath; the vulnerability check on the app's own list.

### Task 2: From records to a snapshot

**Files:** `core/health/.../read/{HealthRecords,HealthConnectRecords,HealthReader,HealthSnapshot,Nights}.kt`

`HealthRecords` is an internal interface over the client, in plain types, so everything above it is tested without Android.
`HealthConnectRecords` is the only class that names a Health Connect record.

- [x] Port `SleepNightsTests` and the stage cases of `MyDayHealthTests`. Add: `a 25-hour day is read from midnight to
  midnight`, `a session with no stages counts whole`, `a ride's distance is not walked`, `a ride over midnight leaves each
  day its part`, `only what was granted is asked for`, `the app's own workout is left out`, `the day's last weighing wins`.
- [x] On the emulator: how many calls 30 days take, and how long. A sync is all or nothing, so if it is more than two
  seconds it goes week by week, newest first. **Measured 2026-12-30:** 39 calls, and one or two more per workout. On
  `minified` 1.9 s from Health Connect's screen closing to the rows on the server, and 7 s while a full build ran beside
  it; `debug` 2.6 s, and 8.7 s beside a build. It stays one read: a person who leaves before it ends has it read again
  the next time they come. Measure again on a real phone with a watch's data before the first release.

### Task 3: What is sent

**Files:** `core/health/.../send/{HealthPayload,ActivityCodes,HealthUploader}.kt`

- [x] Port `HealthPayloadTests`, `HealthActivityMappingTests` and `MyDayHealthPhaseTwoTests`. HRV goes as `hrv_rmssd`, and a
  test says `hrv_sdnn` never does. Blood oxygen is a percentage already.
- [x] Against a stub server: every batch of a 2,010-reading sync carries `"source":"health_connect"`; the delete is
  `DELETE /health/samples?source=health_connect`; nothing to send makes no request.

### Task 4: The sync

**Files:** `core/health/.../sync/{HealthSync,HealthTransfer,HealthSyncStore,InFront}.kt`, `di/HealthModule.kt`; `SessionLifecycle.kt`

- [x] Port `HealthSyncTests`. Add: `a second sync joins the first`, `leaving the app during the read sends nothing and does
  not move the last sync`, `a failed upload does not move it`, `a kind allowed later brings its 30 days`, `another account
  starts from nothing`, `signing out clears it, an expired session does not`, `a sync that outlives its account writes
  nothing`, `nothing allowed keeps it off`, `everything taken away in Health Connect is not a sync`.
- [x] `SessionLifecycle.onStart` syncs, and so does a sign-in, when it is on.

### Task 5: Settings → Health Connect

**Files:** `Route.kt` (`SettingsPageId.HealthConnect`), `SettingsScreen.kt`, `SettingsEntries.kt`,
`connections/{HealthConnectPage,HealthConnectViewModel}.kt`, icon, strings.

- [x] First under Connections, as iOS. The switch, last sync, Sync Now, the footer; Allow New Health Data; Choose What
  Rumosol Reads, which opens Health Connect; on Android 9 to 13 without the app, Install Health Connect; where there is
  none, one line. On, but with nothing allowed any more: the line that says where to allow it.
- [x] Switching off asks: Stop Syncing, Stop and Delete Synced Data, Cancel. A failed delete leaves it on and says why.
- [x] ViewModel tests; screenshots for on, off, new data, nothing allowed, not installed, unavailable, failed; dark, font
  scale 2.0, pt-PT.

### Task 6: Proof on a device, and closing

- [x] `spikes/health-seeder` also writes the kinds S4 never saw work: active energy, resting heart rate, VO2 max, water,
  food, blood pressure, floors, breathing, blood oxygen, mindfulness, weight.
- [x] New emulator `khepri37h` (Android 17), never `khepri37b`. The seeder is allowed on Health Connect's own screen. Flow
  `health-connect`: Settings, the switch, both system screens answered by their text, the last sync, then the rows in the
  server's database per metric and source; Sync Now twice leaves the same number of rows; Stop; on again; Stop and Delete
  leaves none, and an `apple_health` row seeded beside them stays. (Android shows one screen, not two: the second is for the past and
  the background, which H1 does not ask for.)
- [x] Android 9: the page offers the install and nothing crashes. `settings` and `smoke-sign-in` again, `debug` and
  `minified`, both Androids. (`settings` on `debug` cannot pass on an Android 9 emulator: `maestro/README.md`.)
- [x] If Maestro cannot drive the system screens reliably, the parity row stays open and the handoff says so.
- [x] `./gradlew check`, READMEs, spec, parity rows, handoff; a fresh review and its fixes; draft pull request, CI green, ask
  before merging. (#41 was merged before the review's fixes; they are #42.)

## For the owner

- Play Console: the health permissions declaration, with every type in the manifest, before any release that has them.
- Backend: done, `north-client` #205 reads `hrv_rmssd`.
