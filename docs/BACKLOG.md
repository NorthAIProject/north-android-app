# Android backlog

What is left to match the iOS app, one line per piece of work. `docs/parity-checklist.md` has every row, `docs/HANDOFF.md` how the last work ended, and the plans the detail. This repo is public: no private details here.

**Rules for every session, on every computer**

- Run `git fetch`, then look at `gh pr list` and the branches. Don't take a line that has a branch on it.
- When you start, put your branch on the line and push it with a draft pull request, so others see it.
- Change the line when a step is finished, when it is blocked, and when it is merged.
- Write a task plan in `docs/plans/` before you build.

States: **Building**, **Next** (can start), **Proof** (built, not proven), **Blocked**, **Later**.

Written 2026-12-31 at `600db8c6`, and changed since with crew chat (#46) and workout reminders (#51): 155 rows ticked, 64 open. The numbers below add up to the 64.

## The work

| Work | Rows | State | Start with |
|---|---|---|---|
| Workout reminders (Track R) | 3 | **Proof**, built with #51 | A real phone; `HANDOFF.md` says what to look at |
| Widgets, share target, launcher shortcuts (Track W) | 5 | **Next** | A task plan; Track W in `plans/phase-4-system-integrations.md` |
| Finding friends (E3): contacts, phone number, Facebook | 3 | **Next** | A task plan; Lane E, items 2 and 3, in `plans/phase-3-feature-lanes.md` |
| Speech: dictation, spoken replies, the coach orb's voice, speaking a meal | 5 | **Next**, needs real phones | Trial S7 in `plans/phase-0-spikes.md` |
| Built, waiting for proof | 22 | **Proof** | The list below |
| Push notifications and their buttons (Track P) | 9 | **Blocked** by B1, no Android push in `north-client` | B1; trial S10 can be done before it |
| Google, Apple and passkey sign-in; verified invite links | 5 | **Blocked** by B2, B5 and B6 | `backend-prerequisites.md` |
| 3D emblem and mascot, body figure | 5 | **Later**, Phase 5 | `plans/phase-5-3d-and-brand.md` |
| Languages, large text, screen reader, reduced motion, themes, rotation | 6 | **Later**, Phase 6 | `plans/phase-6-hardening-release.md` |
| UI rules of 2027-01-02 (UIX-301 to UIX-307) | – | **Next** | The UI/UX audit at the end of this page; UIX-301 first |
| The one-time 90-day health backfill | 1 | **Owner decides.** On iOS it is only for installs older than it, so Android leaves it out | |

## Workout reminders

Trial S6 is done (`docs/spikes/S6-alarms.md`) and the task plan is `docs/plans/phase-4-track-r-reminders.md`; how far it is stands in `docs/HANDOFF.md`. It is built and proven on emulators. The three rows also need a real phone before they are ticked.

## Built, waiting for proof

| Needs | Rows |
|---|---|
| Side by side with an iPhone (13) | Tab bar hidden in a coach thread; Sign In / Sign Up switch; sign-in error banner; three-step tour; Today's cards appear together; next-step card; vitals strip; timeline and trends; coach header ring; ended reflection; coin flip on an unlocked award; order of the More tab; failed refresh and failed save (a test, over all screens) |
| A real phone (7) | App links open the app; what happens on return to the app (its unread count too); the health step and the notification step of onboarding; a coach reply and a new plan that go on while the app is away; the haptic when a rest ends |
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

## UI/UX audit (2027-01-02)

Measured against the UI rules in this repo's agent files (`bc26ff5f` on `main`). Code was read and public pages and stored screenshots were looked at; nothing was run on a phone. Order: what blocks use or access first, then what people see, then tokens. Where a rule and `docs/design.md` disagreed, the rule won and `docs/design.md` was changed, so until an item here is done the code is behind the document.

| Rule | Android |
| --- | --- |
| Tokens only | partly |
| No starter-kit look | pass |
| Stop boxing everything | pass |
| Cut badge and icon noise | pass |
| Typography discipline | **no** |
| Tight, specific copy | partly |
| No gratuitous gamification | pass |
| Contrast | partly |
| Native navigation | partly |
| Platform fidelity | partly |
| Safe areas and gestures | pass |
| Ergonomics and targets | pass |
| Font scale | partly |
| True dark mode | pass |
| Offline states | pass |
| Single framework era | pass |

**Not verified visually:**

- Only 13 of the 1,278 goldens were opened (11 at font scale 2, 2 dark); the rest were not looked at, and insights_content_2x is too tall to read in detail
- Font scale 2 together with dark on a whole screen: only design-system components and one medal sheet have that golden; no small-screen size
- TalkBack order and labels on a device (open in the backlog under Phase 6)
- Keyboard covering the focused field or the submit button
- Predictive back animation and edge-to-edge insets on a real phone
- Landscape and rotation

### UIX-301 · Set eyebrow labels in sentence case · M

Every label drawn with Eyebrow() is turned to capitals with 1.5 sp tracking, so Today, My Day, More, the workout and the award screen all carry small all-caps labels; at font scale 2 they wrap ("EXERCÍCIO 1 DE 2"). Rule: Typography discipline. Severity: visible.

**Evidence:** `core/designsystem/src/main/kotlin/com/fernandocorreia/khepri/core/designsystem/component/Eyebrow.kt:16`, `core/designsystem/src/main/kotlin/com/fernandocorreia/khepri/core/designsystem/theme/Type.kt:44`, `feature/checkins/ui/src/main/kotlin/com/fernandocorreia/khepri/feature/checkins/ui/components/CheckInReplyBubble.kt:64`, `core/ui/src/main/res/values/strings.xml:256`, `core/ui/src/main/kotlin/com/fernandocorreia/khepri/core/ui/GroupedList.kt:54`. 66 matches: `git grep -nP '(?<![\w.])Eyebrow\(' -- ':(glob)**/src/main/**/*.kt' ':!spikes' ':!core/designsystem' ':!*Preview*'`.

**Done when:** Eyebrow.kt no longer calls toUpperCase, the eyebrow style has no wide tracking, the all-caps strings (CARBS, PROTEIN, ENERGY, KG LIFTED, LB LIFTED, YOURS) are sentence case in every language, and the goldens are re-recorded.

### UIX-302 · Name the action on the onboarding "Continue" button and break up middot chains · S

Five onboarding steps share one Continue label, and summary lines join facts with middots, such as "Mood · Energy · 9:30 AM" on the Today check-in tile. Rule: Tight, specific copy. Severity: visible.

**Evidence:** `core/ui/src/main/res/values/strings.xml:367`, `feature/onboarding/ui/src/main/kotlin/com/fernandocorreia/khepri/feature/onboarding/ui/wizard/steps/FocusStep.kt:50`, `core/ui/src/main/res/values/strings.xml:1007`, `feature/today/ui/src/main/kotlin/com/fernandocorreia/khepri/feature/today/ui/components/StatGrid.kt:103`. 5 matches: `git grep -nP 'R\.string\.continue_text\b' -- ':(glob)**/src/main/**/*.kt' ':!spikes' ':!*Preview*'`.

**Done when:** The count is 0: each step button names what it does, and no string in values/strings.xml holds two middots.

### UIX-303 · Decide whether the first-run spotlight tour and the "Hold to ask" hint stay · OPEN, owner

After onboarding a three-step tour dims the screen and shows callout cards ("1 OF 3", Skip tour, Next), and the coach orb shows a "Hold to ask" hint beside it. The rules forbid tutorial tooltips and the owner has not listed the tour as an exception. Rule: Native navigation. Severity: tokens and consistency.

**Evidence:** `app/src/main/kotlin/com/fernandocorreia/khepri/shell/TourOverlay.kt:112`, `app/src/main/kotlin/com/fernandocorreia/khepri/shell/TourOverlay.kt:227`, `feature/coach/ui/src/main/kotlin/com/fernandocorreia/khepri/feature/coach/ui/quick/CoachOrb.kt:60`.

**Done when:** The owner has either listed the tour as an allowed exception in the rules, or it no longer starts by itself and the hint is gone; the tour goldens are re-recorded or removed.

### UIX-304 · Replace literal dp paddings with spacing tokens · M

Spacing tokens exist and are used 560 times, but 147 padding calls still pass literal dp values, including 3, 6, 7, 10 and 14 dp that are not on the 4 / 8 / 12 / 16 / 20 / 24 scale. Rule: Tokens only. Severity: tokens and consistency.

**Evidence:** `core/ui/src/main/kotlin/com/fernandocorreia/khepri/core/ui/MessageField.kt:72`, `core/ui/src/main/kotlin/com/fernandocorreia/khepri/core/ui/markdown/MarkdownBlockText.kt:109`, `core/ui/src/main/kotlin/com/fernandocorreia/khepri/core/ui/ChoiceMenu.kt:54`, `core/ui/src/main/kotlin/com/fernandocorreia/khepri/core/ui/Segment.kt:91`. 147 matches: `git grep -nP 'padding\([^)]*\b\d+\.dp' -- ':(glob)**/src/main/**/*.kt' ':!spikes' ':!*Preview*'`.

**Done when:** The count is 0 outside canvas drawing code: paddings read KhepriTheme.spacing, and a detekt rule rejects a literal dp in padding().

### UIX-305 · Let Back leave or cancel while the onboarding answers are being sent · S

While the wizard is sending its answers the BackHandler is enabled but does nothing, so system back (and the predictive back preview) is swallowed until the request ends. Rule: Platform fidelity. Severity: tokens and consistency.

**Evidence:** `feature/onboarding/ui/src/main/kotlin/com/fernandocorreia/khepri/feature/onboarding/ui/wizard/WizardScreen.kt:118`, `feature/onboarding/ui/src/main/kotlin/com/fernandocorreia/khepri/feature/onboarding/ui/wizard/WizardScreen.kt:119`.

**Done when:** With the request in flight, Back either cancels the send and returns to the step or leaves the app; it is never a no-op.

### UIX-306 · Build the Nudges and Pins rows lazily · S

The notifications list and the pinned-messages sheet emit every row inside a scrolling Column, so a long list is composed all at once. Rule: Font scale. Severity: tokens and consistency.

**Evidence:** `feature/today/ui/src/main/kotlin/com/fernandocorreia/khepri/feature/today/ui/nudges/NudgesScreen.kt:86`, `feature/crews/ui/src/main/kotlin/com/fernandocorreia/khepri/feature/crews/ui/chat/PinsSheet.kt:80`.

**Done when:** Both lists use LazyColumn items with stable keys, or the repository caps the list and the cap is stated beside the loop.

### UIX-307 · Make CI enforce the UI rules · M

Many goldens exist, but no main screen has one at font scale 2 in dark, and no test catches small targets, low contrast or missing labels. Rule: self-check. Severity: tokens and consistency.

**Done when:** Compose tests run the Accessibility Test Framework checks on every main screen in CI (target size, contrast, labels), each main screen has a golden at font scale 2 in dark, and a detekt rule refuses literal dp in `padding()`. Each exception names the element and the reason.

