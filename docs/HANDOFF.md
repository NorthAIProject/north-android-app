# Handoff: Android

> Written 2026-12-29, at `main` = `f3e63761`. This file is a snapshot: check `git log` and `docs/parity-checklist.md` for what changed since, and update it when you hand over again. This repo is public, so nothing private goes in here.

## Goal

The Android app does everything the iOS app does, on the same backend. `docs/parity-checklist.md` is the measure: 136 rows ticked, 81 open. A row is ticked only when a flow or test asserts it, so an open row is often built and unproven.

## Where it stands

- **Crew chat (E5) is built, proved and merged** (#46, 2027-01-01); plan and decisions in `docs/plans/phase-3-lane-e5-crew-chat.md`. In: the data, the live stream, the page with its sheets, the unread badges on the More tab, its row and each crew, and what was read staying readable with no connection. The full `check` passed in CI at `edd26c06`, and on that code `crew-chat`, `crews`, `waiting-links` and `waiting-link-consent` passed on `debug` and `minified`, Android 17 and 9. A review of the whole lane found seven things; all are fixed with tests, and the fixes were not reviewed again. Not done: a real phone, TalkBack, side by side with an iPhone. Known and left: turning the phone connects the stream again and reads the page once more. Push for crew messages, and no banner for the channel on screen, wait for B1.
- Crews (E4) is merged (#45, 2026-12-31); plan and decisions in `docs/plans/phase-3-lane-e4-crews.md`. In: the list, a new crew, joining from a link, and the board with its weekly challenge. A review of the whole lane followed and its fixes are in; they were not reviewed again. Passed on 2026-12-31 with the fixes: the full `./gradlew check` and CI; `crews` and `waiting-links` on `debug` and `minified`, Android 17 and 9; `friends` on both builds, Android 17, and on `minified`, Android 9; `smoke-sign-in` on `minified` and `ai-consent` on `debug`, Android 17. After one more small change to New Crew, `crews` again and the new `waiting-link-consent` on both builds, and `check-in-draft`, `awards` and `daily-loop` on `minified`, all Android 17. Not done: a real phone, TalkBack, side by side with an iPhone. The join question's wording and "1 person" are Android's own and wait for the owner's word. Known: if the server's answer to a join could not be read, the app would show an error although it joined; and an account that never answered the AI question may see a link's sheet for a moment at sign-in, until the server says so. Everything else is merged.
- Phase 3 (features in the app) is done except **finding friends (E3)**. The **Fitness screen (Lane C item 7)** is in, and reads Health Connect, see below.
- Phase 4 (push, reminders, widgets, share, Health Connect, speech): Health Connect is done, see below. The rest has not started: `core/notifications` and `core/speech` are empty.
- Phase 5 (3D figure and mascot) and Phase 6 (hardening, release) have not started.
- The backend contract is current: `core/api/contract.sha` is the head of `north-client`'s `main`.

Merged last: awards (#27), the Rumosol name and links (#28, #30), Today's live cards and the body sheet (#31), a midnight fix for those cards (#32), the new colours (#33, #35), the Fitness screen (#40), the Health Connect sync (#41, #42), Health Connect on Fitness, Today and in the wizard (#43), finished workouts to Health Connect with the background sync (#44), and Crews (#45).

### Tested, and not

- CI is green on `main` at `f3e63761`, with everything up to #35 (look at `gh run list --branch main` for later ones), which recorded the screenshots in the new colours.
- The whole Maestro suite last ran on 2026-12-29, Android 17 `debug`, before #28 to #33 reached the branch: 39 of 42 passed. The other three passed once `main` had the Rumosol name.
- With the new colours and the midnight fix, only the eight flows of #38 have run: `sign-up`, `meal-import`, `smoke-sign-in`, `decisions`, `coach-chat`, `awards`, `onboarding` and `plan-import`, on `debug` and `minified`, Android 17, and `minified`, Android 9. **Not run since:** the other 36, on any build or Android version.
- **Never done:** a real phone, TalkBack, and side by side with an iPhone.

## The Fitness screen (merged with #40, 2026-12-30)

Plan and decisions in `docs/plans/phase-3-lane-c7-fitness.md`. Built: the week card on Today, and the screen it opens. Both read `FitnessSource` (`:core:common`). `debug` and `minified` have made-up movement, only when launched with `demo-health`; `release` had no source then; H2, below, binds Health Connect in every build.

Proved by `fitness` and `daily-loop` on `debug` and `minified`, Android 17 and 9. The release APK was searched for the made-up movement: none, and `verifyReleaseManifest` now fails if its provider gets in. Not done: TalkBack on a real phone, and side by side with an iPhone.

## Health Connect (Track H; H1, H2 and H3 merged 2026-12-30)

Track H is three pull requests; plan and decisions of the first in `docs/plans/phase-4-track-h1-health-connect-sync.md`: `:core:health`, the sync and Settings → Health Connect. H2 connects the Fitness screen, Today's card and the wizard; H3 writes finished workouts and syncs in the background. **State:** the first is built: `:core:health` reads, sends and syncs, `SessionLifecycle` calls it, and Settings → Health Connect switches it on and off. The full `./gradlew check` passed on 2026-12-30, and `health-connect`, `health-connect-delete`, `settings` and `smoke-sign-in` on `debug` and `minified`, Android 17, with what the server holds compared value by value. On Android 9 `health-connect-missing` and `smoke-sign-in` passed on both and `settings` on `minified`; on `debug` it cannot there (`maestro/README.md`). A review followed, and its fixes (distance without the workouts permission, a ride two apps recorded, a read that never ends) have tests, but for one: two syncs that begin at once, whose window is too small to hit. The device flows and `check` passed again after them. The flows found that connect-client 1.1.0 cannot add up mindfulness, which had stopped every sync; it is fixed.

**H2 is merged** (#43, 2026-12-30); plan and decisions in `docs/plans/phase-4-track-h2-health-connect-screens.md`. Built: the source, bound in every build (the local ones use the made-up movement only when launched with `demo-health`); Connect, Sync and the synced row on Fitness; and the wizard, which asks on Android's own screen and switches the sync on only for a new yes. A review found six small things, all fixed (`e2a6f41f`), and the new tests fail without the fixes. On that code the full `./gradlew check` and CI passed, and so did `fitness-health-connect`, `onboarding-health`, `health-connect`, `fitness`, `daily-loop`, `onboarding` and `onboarding-resume` on `debug` and `minified`, Android 17, with what the server holds compared.

On `minified` these passed too: `onboarding`, `onboarding-resume`, `health-connect-missing`, `daily-loop` and `fitness` on Android 9; and on Android 17, now that Today shows the week card, `today-cards`, `first-week`, `body`, `my-day`, `quick-add`, `quick-coach`, `check-in-draft`, `offline-today`, `recap` and `smoke-sign-in`.

**H3 is merged** (#44, 2026-12-30); plan and decisions in `docs/plans/phase-4-track-h3-health-connect-write-and-background.md`. Built: the write, the hourly worker, the new permissions, and a row in Settings that says whether it also syncs with the app closed. The system now starts the process with nobody in front, hourly and after a restart of the phone; `docs/design.md` says what that asks of `SessionLifecycle`, and widgets and push will meet it next. A review followed and its fixes are in; they were not reviewed again. Passed: the full `./gradlew check` at `3cb2cf23`, and the tests, lint and builds the one later change touches; on `debug` and `minified`, Android 17, `workout-health`, `health-background` with `maestro/background-sync.sh` (also `refused`), `maestro/workout-return.sh`, `health-connect`, `health-connect-delete`, `fitness-health-connect`, `onboarding-health`, `workout`, `onboarding` and `smoke-sign-in`; and on Android 9 `health-connect-missing`, `workout`, `onboarding` and `smoke-sign-in`. Not done: a real phone, Android 14 to 16, TalkBack, side by side with an iPhone.

Open: a real phone with a real watch's data, and how long the first read takes there (39 calls and more per workout; 2 s on an idle emulator, many times that on a busy one). Before a release: the health permissions declaration in Play Console, which must also name saving workouts and reading in the background.

## Body fat range in Progress check (Lane C4b, `feat/body-fat`)

Plan and decisions in `docs/plans/phase-3-lane-c4b-body-fat.md`. **State (2027-01-02):** built, draft #53. In: the two-step form with the live line, faces hidden on the phone, the reading with its refusals, the result with the "weight at" slider, trends with scans, the lock on kept photos, and deleting every photo.

Local builds were paused on the machine it was written on, so CI alone compiled and tested it, and the screenshots were recorded there and looked at. `SessionLifecycle` closes the photo lock when the app leaves the screen.

Left: nothing ran on a device or an emulator, so the camera, face detection on a real photo, the biometric prompt, the recents screen, TalkBack and the rewritten flow `progress-check` are open. Photo reading is off in production and was never tried against a model from here. Before a release: the Play data safety form has to name the usage data ML Kit sends, and the face model adds to the download.

## Widgets (Track W1, `feat/widgets`)

Draft pull request #52. Plan and decisions in `docs/plans/phase-4-track-w1-widgets.md`, the trial in `docs/spikes/S12-widgets.md`.

**State (2027-01-01):** both widgets are built and proven on emulators: `maestro/widgets.sh` passes on `debug` and `minified`, Android 9 and 17. On `minified`, Android 17, two earlier runs failed at a tap, each at another one, while the Mac was overloaded. On a calmer Mac the same first tap, with the app's process ended, then worked ten times out of ten within 3 s, and the whole script passed. Run it when nothing else is busy; each failure now keeps its system log. The branch was reviewed as a whole and the fixes are in; they were not reviewed again. Merging needs the owner's yes.

To prove it: `maestro/run.sh <variant> widgets` signs in, then `maestro/widgets.sh <variant>` places both widgets and does what no flow can, such as tapping with the app's process ended. One app variant on the emulator at a time. `install`ing again takes placed widgets away.

- A widget's button is a class that Glance makes by its name, so `app/proguard-rules.pro` keeps those constructors. Without the rule a tap does nothing, in `minified` only.
- Before Android 13 the app's language is read from a file. Glance calls a widget on the main thread, so `inAppLanguage()` goes to another: `debug` crashes otherwise, on Android 9 only.
- Glance goes on drawing a widget for about a minute after a tap, and a redraw then does not ask again what there is to show: only a change of what is stored does. So what depends on the time alone (a lapsed mood, a day that is over) is also let go of in the store.
- A launcher can keep the resources of a version that was uninstalled, and then says "Problem loading widget" for the next. The script restarts it.
- Glance's progress bar has colours of its own before Android 12, so the water bar is drawn by hand.
- The session holds all sign-out cleaners, so a cleaner that needs the session takes a `Provider` of it.

## Workout reminders (Track R, merged with #51, 2027-01-01)

Plan and decisions in `docs/plans/phase-4-track-r-reminders.md`; what Android's alarms do in `docs/spikes/S6-alarms.md`. **State (2027-01-01):** built, reviewed and proven on emulators. Training tells `:core:notifications` what is planned after every load, edit and saved week; it keeps that on the phone, sets one alarm at a time and has `:app` show the reminder. Settings → Notifications has the switch and the lead time; the plan's day says what will happen.

Passed: the tests and screenshots of every module it touches. On emulators (Android 17 and 9, `debug` and `minified`) the flow `reminder` and `maestro/reminder.sh`: a restart, another zone, silence an hour before, the reminder on time and Start Workout, with the app never opened. On Android 17 also `settings`, `training`, `onboarding`, `workout` and `smoke-sign-in`; the last three, and those two on `debug`, ran before the review's fixes and not again.

Left: the three parity rows need a real phone. Worth a look there: how the reminder comes on a phone whose maker ends apps in the background, and without exact alarms after days of not opening the app.

## The Health Connect trial

Merged 2026-12-30 (#39). Plan in `docs/plans/phase-4-s4-health-connect.md`, result in `docs/spikes/S4-health-connect.md`. It passed on emulators: 90 days are readable with the history permission, and a worker reads in the background. On an early Android 14 there is no background read, and one returns nothing instead of failing, so a worker must check for the feature on every run. Throwaway code in `spikes/` and docs only. Track H can start from its decisions.

## Set up a laptop

The repos sit beside each other, and the paths in the docs rely on it:

```sh
mkdir north && cd north
gh repo clone NorthAIProject/north-android-app
gh repo clone NorthAIProject/north-client
gh repo clone NorthAIProject/north-web-app
gh repo clone NorthAIProject/north-ios north-ios-app/khepri
gh repo clone NorthAIProject/rumosol-brand marketing/assets/rumosol-orbit-kit
cd north-android-app && git config core.hooksPath .githooks
```

JDK 21 and the Android SDK are in the README. `./gradlew check` needs only this repo. Device flows also need Docker, Go, Python 3 and Maestro, and a local backend: follow "Run them" in `maestro/README.md`. No real key is needed for anything here, and none may be used.

Before starting, read `CLAUDE.md`, then `docs/feature-template.md`, then the module's file in `docs/feature-specs/`.

## Start here (2026-12-31)

**`docs/BACKLOG.md` lists what is left, what is taken and what comes next.** It is newer than the steps below. Crew chat (#46) and workout reminders (#51) are merged; Track W is under way: widgets first, then the share target and launcher shortcuts. Heart rate variability is done, so ignore what step 2 says is left.

The health seeder changed in #48: build and install it again on any emulator that has it. Two accounts that share a computer sign debug builds with different keys, so one cannot update the other's app on an emulator; use an emulator of your own.

## Next steps

In this order. Each is its own session and branch, with a task-level plan in `docs/plans/` first.

1. **Prove what is already built.** Done with #38, merged 2026-12-30. What it leaves needs a real device, an iPhone beside it, or a feature that is not built: the camera and the photo picker for a plan (`stub-ai.py` cannot read a photo of a plan).
2. **Health Connect behind the Fitness screen.** Done (Track H), see above. What is left: the backend accepts `health_connect`, but does not read `hrv_rmssd` yet: a small pull request in `north-client`.
3. **Crews: E5,** the chat, its live stream and the unread badges. Done with #46, see above. Push for crew messages waits for step 4.
4. **Push, reminders, widgets, share.** Push is blocked, see below. Reminders, widgets, the share target and shortcuts are not, and reminders are done with #51. S10 (check-in notification) has no result yet.

### Blocked outside this repo

Read on the `main` branches on 2026-12-29; details in `docs/backend-prerequisites.md`.

| Needs | State | Blocks |
|---|---|---|
| B1, FCM push in `north-client` | Not there: only `/devices/apns` | All push |
| B2, Apple's web sign-in in `north-client` | Not there: only Google's | Sign in with Apple |
| B3, B4, health and check-in sources | Done | |
| B3, reading `hrv_rmssd` beside `hrv_sdnn` in `north-client` | Done (`north-client` #205), proved 2026-12-31 by `health-connect` on `debug` and `minified`, Android 17. Not done: a real phone or watch | |
| B5, `assetlinks.json` in `north-web-app` | Not there | Verified app links, passkeys |
| B6 and the owner-only actions (Play Console, Firebase, Google and Apple ids) | Not checked | Google, Apple and passkey sign-in, push, release |

## Compare with iOS 1.0.6

`north-ios` #121 brought the new colours to iOS, with fixes Android has not been compared with: readable small and quiet text, the edge of the welcome screen's wash, the contrast of the tour's text, and the centred award page.

Found on 2026-12-29 by reading the code, not fixed: iOS draws the selected Sign In / Sign Up label in `signalText` (`LoginScreen.swift`), Android in `foreground` (`ModeSwitch.kt`), and iOS puts an icon in front of the sign-in banner's text, which `Banner.kt` does not. Fixing them records the login screenshots again. The other uses of `signalText` in `khepri/` match, except the crew messages, which Android does not have, and `CheckInPresentation.swift`, not looked at.

## Small things left on Today

- The test for the midnight fix was never seen to fail. Remove `cards.turnTo(today())` from `TodayViewModel.launchRefresh`, run `TodayLiveCardsTest`, expect ``at midnight yesterday's cards go and cannot be answered, though a refresh still hangs`` to fail, and put the line back.
- "Cards appear together" stays open until it is compared with iOS.
- A card's error goes at any refresh, not only its own.
- A first-week review shown from its fallback leaves "See your week" on Today until the next refresh.
- The body sheet says nothing when it cannot load offline and has no stored day.
- Any write in the app reads all five cards again, news and recovery included.
- The lighter-day card can show and then vanish when the coach's message arrives late.
- A soreness outside 1 to 3 reads as "Stiff".
- The title of `the sheet is about today, not the day on screen` claims more than it tests.

## What cost time, so it need not again

- **`workout` fails on a slow emulator.** The rest lasts 105 s and can end before the flow taps Skip Rest; the tap then opens the workout, and "Working" is never seen. Compare the times in `maestro.log` before suspecting the app.
- **A tap can land on the header.** An element half under Today's toolbar counts as visible, and the tap hits the bell. Scroll it clear first, as `today-cards.yaml` does for Undo.
- **"System UI isn't responding" covers the app** on a loaded machine: `adb shell settings put global hide_error_dialogs 1`. `run.sh` still reads the log for the app's own ANRs.
- **"Device not connected" from Maestro** with a healthy emulator: another one is listed as `offline`. Keep the ports of the ones you do not use out with `ADB_LOCAL_TRANSPORT_MAX_PORT`, set before the adb server starts.
- **Run one heavy thing at a time.** Gradle, an emulator and Xcode together run a laptop out of memory, and flows time out.
- **Health Connect totals are empty in a test** when the app that wrote the records was allowed by `adb shell pm grant`: allow it on Health Connect's own screen, on a new emulator. Records stay after their app is uninstalled, and so may its place on the list.
- **`khepri37b` still holds the trial's made-up health records** and both trial apps. Delete them before a flow that reads Health Connect.
- **An injected clock is not proven by a unit test** when only its qualifier is wrong (`Clock` against `@AccountClock`). Run the flow with the phone in another time zone.
- **A branch that changes a screen** from before #35 first merges `main` and records its screenshots again, or they fail in the old colours.
- **Wait for a pull request's check before merging.** #33 went in before its check ended and broke `main`.
- **CI cancels a run on `main`** when a newer merge arrives. Cancelled is not failed.

## Ground rules

- Your own branch and its draft pull request need no asking (`CLAUDE.md`, Handoff). Ask the owner before merging, releasing or deploying. Merging the web app or the infrastructure repo deploys to production.
- Tests and flows use stub servers and throwaway accounts, never real keys, real accounts or production.
- Blood pressure, sleep stages, health samples and trends are never written to disk, saved state included.
