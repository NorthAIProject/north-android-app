# Phase 4, Track W1: the Today and Check-in widgets

> Branch `feat/widgets`. New feature `widgets` (`domain`, `data`, `ui`). iOS files: `K/Shared/Glance.swift`,
> `QuickCheckIn.swift`, `LogWaterIntent.swift`, and `TodayProvider.swift`, `TodayWidget.swift`, `CheckInWidget.swift` in
> `K/KhepriWidgets/`. The share target and the launcher shortcuts are W2, with a plan and a pull request of their own.

**Goal:** the next session, the check-in streak and today's water on the home screen; a glass of water in one tap and a
check-in in two, with the app closed.

**Three parity rows:** Today widget, log water in place; Check-in widget, two taps, and a half-made check-in expires; widgets
refresh after a finished workout.

## Global constraints

- Everything in the repo's `CLAUDE.md`. No feature depends on another: what the widgets show and do comes through interfaces
  in `:core:common`, answered by the features' data, as `CaptureGateway` and `PlannedSessions` are.
- The words are in the iOS widget catalog, so most strings exist. New ones go into `tools/strings-android.json` and the four
  `strings.xml` by hand.
- One new library, Jetpack Glance, named in `docs/design.md`. 1.2.0 is the newest stable (Google's Maven, 2026-08-26;
  Apache 2.0; no advisory in OSV, looked up 2027-01-01). It brings WorkManager and DataStore, which the app has.

## Decisions

1. **The widgets read through the app's own stores.** iOS's widget is another process and asks the server for everything.
   Here it is the app's process, so a refresh goes through today's and training's repositories: an open screen and the
   widget never disagree, and one answer serves both.
2. **A process started for a widget does not know yet who is signed in.** `SignedInState.account` is null while the session is
   being read, when it cannot be read, and when nobody is signed in. The widgets must not say "sign in" in the first two
   cases, so `:core:session` answers a new question, `SessionReading`: signed in, signed out, or unreadable, once it is
   known. A widget waits for it 30 s at most, as the health sync does, and until then keeps what it last drew.
3. **Signing out redraws the widgets at once,** whatever the reason, and forgets the held mood. The launcher goes on showing
   the last picture with the process dead, so a process that ended in the middle of a sign-out redraws at its next start.
4. **Yesterday's numbers are never shown as today's.** What is stored is drawn only if it was read on the account's current
   day. Otherwise, with no connection: "Rumosol could not be reached." The launcher keeps the last picture, so a delayed
   piece of work lets go of the stored day just after the account's midnight and draws them again. iOS has none and waits
   for its next refresh.
5. **On disk:** the streak, whether today is checked in, water and its target, the next session's name, day and time, and a
   finished one's name and length; the held mood for its ten minutes. Nothing of `CLAUDE.md`'s list. Today's answer and the plan are stored already.
6. **A day is the account's day,** for the water, the held mood's midnight and "TODAY" beside a session. iOS goes by the
   phone's, which files a check-in under another day than the one it was picked for when the two differ.
7. **Two taps never overwrite a check-in.** The filer asks first whether today has one, and then files nothing. It sends
   `source: widget`. It is written for any source, because the check-in notification (Track P) files the same way.
8. **A held mood lasts ten minutes, or to midnight.** The second tap checks it again, so a widget that was not redrawn in time
   files nothing and goes back to the mood. Glance has no timeline: a delayed piece of work redraws it when it expires.
9. **A failed tap says so.** iOS's button does nothing visible when the request fails. Here the widget shows that it did not
   save, on the widget that was tapped. A write is never retried by itself: a second try could log a second glass. The
   numbers are read again 15 s later, because the server can have saved it with only the answer lost. A check-in that did
   not save keeps its mood, so the same tap can be made again; iOS asks for the mood anew.
10. **A tap is held while it is being saved,** so a second tap on the same button does not log twice by accident. Two glasses
    are two taps with the first one answered in between. After 20 s without an answer it counts as not saved. The tap runs
    on `@ApplicationScope`: it can be what started the process, before anybody is known to be signed in.
11. **Refresh:** after any write that changes the day or the training, when the app is left, at midnight, and every 30 minutes
    by the widget's own update period, the shortest Android allows. Only while a widget is placed.
12. **Sizes:** small and medium, as on iOS, and the widget can be resized between them. Each is drawn for its exact size,
    because Glance's text cannot shrink by itself: it is measured, shrunk to fit, and never below its normal size or 9 dp. A
    low widget, or one with large text, leaves out the least important line; the glass button always stays. Text and
    colours follow the system's light and dark. Today starts four cells wide, because the button needs the width.
13. **When the training does not answer,** the streak, the check-in and the glass are shown all the same, with today's last
    known session or "Training did not load". iOS says "No plan yet" then, which is untrue.
14. **Other differences from iOS:** the start time follows the phone's 24 h setting; an account still in onboarding is asked
    to open the app to sign in.

## Who tells whom

| Interface in `:core:common` | Made by | Used by |
| --- | --- | --- |
| `SessionReading`: signed in, signed out, unreadable | `:core:session` | the widgets |
| `DayAtAGlance`: streak, checked in, water; log a glass | today's data | the widgets |
| `SessionAtAGlance`: the next one, or today's finished one with its length | training's data | the widgets |
| `QuickCheckIn`: files a mood and an energy from a named source, or says there is one | check-ins' data | the widgets, later the notification |

## Tasks

- [x] **1. A button that writes with the app closed (trial, before any design).** One plain widget whose button logs 250 ml.
  Android 9 and 17, `minified`, process killed: does the tap start the process, wait for the session and write once? Does
  Glance run with this app's WorkManager, which starts on demand with Hilt's factory? Does enqueuing work make the
  widgets update themselves in a loop? How can a flow place a widget: the system's pin request from a debug-only
  screen, or adb? What is found goes into `docs/spikes/S12-widgets.md`, and changes the decisions above if it must.
- [x] **2. `SessionReading`** in `:core:session`, with tests for a stored session, none, one that cannot be read, an account
  still in onboarding, and a sign-out.
- [x] **3. Domain.** `Glance` and what it shows, ported with iOS's tests; the held mood with its expiry; the refresh, the glass
  and the two taps as use cases.
- [x] **4. Data.** The three answers from today, training and check-ins; the finished session's length from the activity list
  and its recap; the held mood and the last glance, both cleared at sign-out.
- [x] **5. The Today widget,** small and medium, its message when signed out or not reached, previews in the picker. Pictures
  in light, dark, font scale 2.0 and pt-PT.
- [x] **6. The Check-in widget,** the same way.
- [x] **7. Refreshes** of decision 11, with a test for a finished workout.
- [x] **8. Proof on devices:** a flow, with a script for what Maestro cannot do, on Android 9 and 17, `debug` and `minified`: a
  glass with the app killed, counted once by the server; a check-in in two taps; a check-in already there is not
  overwritten; an expired mood; offline; signed out.
- [x] **9. Review** of the whole branch, its fixes, and the docs: settings of the parity rows, design 11.4, `HANDOFF.md`,
  `BACKLOG.md`. Of task 8, one tap on `minified`, Android 17, is still to be explained: see `HANDOFF.md`.

## Left for W2

The share target (text or one link, to Knowledge, to the Inbox with `source: share` and at most 4000 characters, or read and
logged after a preview) is a window of its own, outside the app's gates for a locked session, onboarding and the AI question;
logging calls the model, so it must respect the last one. The launcher's shortcuts are intents whose target package must be right
under `.debug` and `.minified` too.
