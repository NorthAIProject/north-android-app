# Phase 4, Track H2: Fitness, Today's card and the wizard on Health Connect

> Second of three pull requests of Track H, on branch `feat/health-connect-fitness`. It builds on H1
> (`phase-4-track-h1-health-connect-sync.md`), whose decisions and constraints hold here too. iOS files, read at
> `623f945`: `K/khepri/Features/Fitness/{FitnessData,FitnessStore,FitnessScreen,FitnessWeekCard}.swift`,
> `K/khepri/Features/Today/TodayView.swift`, `HealthStep` in `K/khepri/Features/Onboarding/Wizard/WizardSteps.swift`,
> `K/khepri/Core/Permissions/Permissions.swift`.
>
> **H3:** a finished workout is written to Health Connect; the background worker.

**Goal:** the Fitness screen and Today's week card show what Health Connect holds on this phone, before anything has
synced; Connect and Sync work from Fitness; a new account is asked in the wizard and its first sync follows by itself.

## Decisions

1. **The source lives in `:core:health`, and every build can reach it.** `release` binds it. The local builds bind the
   made-up one when a launch asked for it (`demo-health`), and Health Connect otherwise. Bound in `release` only, no
   device flow and no R8 run would ever touch it, since `maestro/run.sh` takes local builds alone.
2. **One rule for what was walked.** The source reads its days through `HealthReader`'s own totals, so the screen and the
   server cannot disagree on a day with a ride. Windows are iOS's: 14 days of steps and distance,
   30 days of workouts, 90 days of VO2 max.
3. **Only what is allowed is asked for,** and the read has the sync's two-minute limit. Nothing allowed is an empty
   snapshot, as on iOS; a refusal or no answer is an error, and what is on screen stays.
4. **Connect on Fitness asks and reads. It does not switch the sync on,** as on iOS: reading on the phone is not consent
   to send. `answered()` therefore says whether to switch on. Only Settings and the wizard do.
5. **With the sync on, Fitness asks for kinds of data added since,** as iOS does when the screen opens, once: what was
   asked is remembered whatever the answer.
6. **Sync on Fitness** sends if the sync is on and then reads again; off, it only reads, as iOS `syncIfEnabled`. A sync
   says `Day` and `Training` on the bus, which already reloads this page, so the page must not read twice.
7. **"Health Connect, synced ..." leads to Settings → Health Connect,** pushed on the same tab, so Back returns to Fitness.
   So does the card once nothing was allowed: Android may not show its screen a second time.
8. **A phone that could install Health Connect** (Android 9 to 13) shows the card with a way to that page, which offers the
   install. Today shows no week card there, as on iOS without Health, and that card is the only way to Fitness: so the
   install is met only when Health Connect goes away while Fitness is open. Otherwise Settings offers it.
9. **The wizard records the answer for its own user id.** `SignedInState.account` is null in an onboarding reached at
   launch, so nothing that goes by the account can keep it. The record is written under the id of the onboarding profile;
   when the wizard ends the account is set, and `SessionLifecycle` already begins a sync then. iOS sends during the
   wizard; here it follows a moment later. Someone sent back to the wizard while signed in changes no account by
   finishing it, so there the answer itself begins the sync.
10. **The wizard never stops at the health step.** No Health Connect on the phone, a refusal, or an answer that cannot be
    stored: it goes on. One Continue, no skip (5.1.1(iv)). An answer that arrives before the draft is read (the activity
    was recreated behind the system's screen) is kept, as the notification step does. If Android ends the whole process
    behind that screen the answer is lost: the answers were sent already, so the app opens on its tabs, with the sync off
    until Settings switches it on.
11. **In the wizard only a new yes counts.** Permissions belong to the app, not to an account: after somebody else used
    this phone they are still there, and with all of them allowed Android shows no screen. iOS switches the sync on all
    the same. Here it goes on only if something was allowed on that screen; otherwise it stays off, and Settings has the
    switch.
12. **An account's first sync tells the screens,** whoever began it. Today has loaded before it has sent anything. Later
    ones that begin as the app comes forward stay silent (H1's decision 11).
13. **Today reads one week, Fitness everything** (`FitnessSpan`). Each day, ride and workout is a question of its own to
    Health Connect, which limits how many an app may ask, and Today asks on every refresh.
14. **New kinds allowed from Fitness are sent at once** when the sync is on, as from Settings.

## Tasks

### Task 1: The source

- [x] `HealthReader` gives steps, on-foot distance, workouts with their own distance, and VO2 max for given windows.
- [x] Health Connect's workout types to `WorkoutKind`; an unknown one is `Other`, and is shown, though it is not sent.
- [x] `FitnessSource` on it; `release` and local bindings; tests with `FakeHealthRecords`: a ride taken off, nothing
  allowed, one kind allowed, a refusal, no answer. The day of 23 hours is in `HealthReaderTest`, on the same totals.

### Task 2: Fitness and Today

- [x] `answered(switchOn)`; the Connect card, the synced row, Sync in the bar; asking for new kinds.
- [x] Previews, screenshots (content, empty, no Health Connect, nothing allowed while it syncs, dark, 2.0, pt-PT), view
  model tests.
- [x] Today's card on the real source: shown when Health Connect is there, read again when the app comes forward.

### Task 3: The wizard

- [x] The step asks, records for the profile's id and goes on; tests for each way out in decision 10.

### Task 4: Proof on a device, and closing

- [x] Flow `fitness-health-connect`: the seeder's day, Connect, the figures on Fitness and on Today, and **no row on the
  server**, since Connect alone sends nothing. The rows after a sync are `health-connect`'s and `onboarding-health`'s.
- [ ] `onboarding` and `onboarding-resume` on Android 17 (everything is allowed beforehand there, so no screen and no
  sync): done. Android 9 (no Health Connect): not run. `onboarding-health`, done: a new account from a cold start allows, finishes, and its readings are on the server.
- [ ] `debug` and `minified`, `./gradlew check`, spec, parity row "Fitness screen from Health Connect", handoff; a fresh
  review and its fixes; CI green; ask before merging.
