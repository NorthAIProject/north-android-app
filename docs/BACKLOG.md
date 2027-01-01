# Android backlog

What is left to match the iOS app, one line per piece of work. `docs/parity-checklist.md` has every row, `docs/HANDOFF.md` how the last work ended, and the plans the detail. This repo is public: no private details here.

**Rules for every session, on every computer**

- Run `git fetch`, then look at `gh pr list` and the branches. Don't take a line that has a branch on it.
- When you start, put your branch on the line and push it with a draft pull request, so others see it.
- Change the line when a step is finished, when it is blocked, and when it is merged.
- Write a task plan in `docs/plans/` before you build.

States: **Building**, **Next** (can start), **Proof** (built, not proven), **Blocked**, **Later**.

Written 2026-12-31 at `600db8c6`: 146 rows ticked, 73 open. The numbers below add up to the 73.

## The work

| Work | Rows | State | Start with |
|---|---|---|---|
| Crew chat (E5): channels, live updates, unread badges | 9 | **Building**, `feat/crew-chat`, #46. Taken | Its plan, on that branch |
| Workout reminders (Track R) | 3 | **Building**, `feat/workout-reminders`. Taken | Trial S6, below |
| Widgets, share target, launcher shortcuts (Track W) | 5 | **Next** | A task plan; Track W in `plans/phase-4-system-integrations.md` |
| Finding friends (E3): contacts, phone number, Facebook | 3 | **Next** | A task plan; Lane E, items 2 and 3, in `plans/phase-3-feature-lanes.md` |
| Speech: dictation, spoken replies, the coach orb's voice, speaking a meal | 5 | **Next**, needs real phones | Trial S7 in `plans/phase-0-spikes.md` |
| Built, waiting for proof | 22 | **Proof** | The list below |
| Push notifications and their buttons (Track P) | 9 | **Blocked** by B1, no Android push in `north-client` | B1; trial S10 can be done before it |
| Google, Apple and passkey sign-in; verified invite links | 5 | **Blocked** by B2, B5 and B6 | `backend-prerequisites.md` |
| 3D emblem and mascot, body figure | 5 | **Later**, Phase 5 | `plans/phase-5-3d-and-brand.md` |
| Languages, large text, screen reader, reduced motion, themes, rotation | 6 | **Later**, Phase 6 | `plans/phase-6-hardening-release.md` |
| The one-time 90-day health backfill | 1 | **Owner decides.** On iOS it is only for installs older than it, so Android leaves it out | |

## Next: workout reminders

Nothing is built. First the trial, because the design depends on it:

1. **Trial S6** (`plans/phase-0-spikes.md`), throwaway code in `spikes/`. Set an exact alarm for a time in a zone other than the phone's. Check that it still fires at that time after a restart and after a change of the phone's zone. Then take the exact-alarm permission away and measure how late a windowed alarm is.
2. Write the result in `docs/spikes/S6-alarms.md`, from `TEMPLATE.md`.
3. Write the task plan for Track R, then build it. The rules are in `platform-integrations.md`, 11.2: the account's time zone, up to 14 dated reminders, and a lead time that may cross midnight.

The iOS code is `K/khepri/Core/Notifications/WorkoutReminders.swift`; port its tests. An emulator is enough for the trial and the build. The three rows also need a real phone before they are ticked.

## Built, waiting for proof

| Needs | Rows |
|---|---|
| Side by side with an iPhone (13) | Tab bar hidden in a coach thread; Sign In / Sign Up switch; sign-in error banner; three-step tour; Today's cards appear together; next-step card; vitals strip; timeline and trends; coach header ring; ended reflection; coin flip on an unlocked award; order of the More tab; failed refresh and failed save (a test, over all screens) |
| A real phone (7) | App links open the app; what happens on return to the app (its unread count comes with crew chat); the health step and the notification step of onboarding; a coach reply and a new plan that go on while the app is away; the haptic when a rest ends |
| Something else (2) | Importing a plan from the camera or a photo: `stub-ai.py` cannot read a photo of a plan. The partial-import message: iOS has it only for the Hevy import |

Two differences from iOS on the sign-in screen are known and not fixed: see "Compare with iOS 1.0.6" in the handoff.

## Heart rate variability: done, what is still open

Merged on 2026-12-31: `north-client` #205, #47 and #48. Apple and Health Connect measure it differently (SDNN and RMSSD), so the backend shows one of the two for a period and never mixes them. The `health-connect` flow proves it on `debug` and `minified`, Android 17, with made-up data:

| Settings | Progress | The metric | Cardio |
|---|---|---|---|
| ![Settings, Health Connect, with HRV in the footer](screenshots/hrv-2026-12-31/health-connect.webp) | ![Progress with heart rate variability at 42 ms](screenshots/hrv-2026-12-31/hrv-insights.webp) | ![The heart rate variability page with one day in its chart](screenshots/hrv-2026-12-31/hrv-metric.webp) | ![Cardio with HRV at 42 ms](screenshots/hrv-2026-12-31/hrv-cardio.webp) |

Not done:

- A real phone with a real watch's data. The same check is open for the rest of Health Connect.
- Android 14 to 16.
- The other flows that use the health seeder, since #48 changed what it clears: `fitness-health-connect`, `onboarding-health`, `health-background`, `health-connect-delete` and `workout-health`. Install the new seeder first.
