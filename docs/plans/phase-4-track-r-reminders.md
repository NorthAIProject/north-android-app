# Phase 4, Track R: workout reminders

> Branch `feat/workout-reminders`, #51. Module: `:core:notifications` (empty until now). iOS files:
> `K/khepri/Core/Notifications/WorkoutReminders.swift`, `TrainingStore.swift` (`refreshWeek`, `WorkoutReminderSettings`),
> `WorkoutReminderSection` in `SettingsScreen.swift`, the start time section in `DayView.swift`, and
> `WorkoutReminderTests` and `WeekReminderTests` in `TrainingTests.swift`. What the alarms can do: `docs/spikes/S6-alarms.md`.

**Goal:** a person who gives a training day a start time is told shortly before it, in the account's time zone, with the app
closed, offline, after a restart and while travelling; a button on the reminder starts the workout.

**Three parity rows:** reminders in the account's zone with a lead time; they survive a restart and a change of zone; the
Start Workout button. Each also needs a real phone before it is ticked.

## Global constraints

- Everything in the repo's `CLAUDE.md`. No feature depends on another: training's data feeds the schedule, Settings and the
  day screen read the choice, and all three see only interfaces in `:core:common`.
- New strings go into `tools/strings-android.json` and the four `strings.xml` by hand. Most are there already, from the iOS
  catalog; those that say "iPhone" get an Android one.
- No new library. `USE_EXACT_ALARM` is never declared: Play keeps it for alarm clocks and calendars.

## Decisions

1. **The schedule is stored, and alarms are only ever set from it.** A cold start, a restart and a change of the setting need
   no network and no session. It holds dates, times, a focus, an exercise name, plan ids and the account's zone: nothing
   that `CLAUDE.md` keeps off the disk.
2. **Dated from the server's two weeks, else weekly from the plan,** as on iOS. A repeating system alarm is not used: the next
   week's is worked out when one has come. Each is a local time in the account's zone, turned into an instant at arming.
   A time the clocks skip moves forward with them, as `java.time` does.
3. **One reminder is armed at a time, the earliest.** When it has come the next one is armed. There is then one thing to
   cancel, and never a queue that disagrees with the store.
4. **Two alarms for that one reminder (S6):**
   - an **exact** one where the phone allows it: up to Android 11 always, later with the permission;
   - an **inexact** one from Android 12, beside it or alone, aimed so that the *latest* moment it may come is the reminder's. One that comes early waits
     again. It is the only one for most people, since the permission is off by default. It is also what is left when the
     permission is taken away, which cancels the exact alarm and tells the app nothing.
5. **The ration.** The system allows an app this many inexact alarms an hour: 10 in the `working` bucket, 2 in `frequent`, 1 in
   `rare`; one a day in `restricted`. An early one waits again while the bucket has another to give. With none left the next
   is held back until an hour after the first. That first one is aimed an hour before the reminder, so on most phones the
   next is due just after the moment: it waits for that when it is late by a third of the lead at most, and five minutes.
   Otherwise it reminds at once: early and true is better than after the start. The first device run found the plain rule
   ("none left, so remind") 59 minutes early. The second found that after a restart Android can count the
   app as never used, with no alarms at all: so a reminder no alarm was spent on, or more than an hour away, is always
   waited for. Where the exact alarm is allowed it simply waits, as that one is not rationed.
6. **The text is worked out when it is shown.** "Starts in 15 minutes" counts from now to the start, not from the setting, so
   a reminder that came early or late is still true. From one minute down it reads "Starting now." iOS writes it in advance
   and can, because its alarm is exact.
7. **Shown once, and never after the start.** The store keeps up to when reminders were dealt with. A phone that was off at
   the time reminds at boot if the session has not started, and stays quiet if it has (five minutes' grace, or "At the start
   time" could never be late). A new schedule never reminds of what was due before it, as on iOS.
8. **Signing out clears the schedule, the alarms and a reminder on screen, whatever the reason.** iOS leaves them pending, so a
   signed-out iPhone goes on naming the last person's workouts; not copied. On or off and the lead time are the phone's,
   and stay. The schedule is stored with its account, so one left by a process that ended in the middle of a sign-out goes
   at the next start.
9. **The permission is asked for where reminders are set, never by itself.** Settings shows a row "Remind at the exact minute"
   while the phone does not allow it; it opens the system's page. Without it most reminders still come within a minute of
   their time, and the row says when they do not. The plan said "ask once"; a system
   page nobody asked for, over a screen about something else, is worse.
10. **Notifications switched off:** turning the switch on asks for the permission. Refused, or blocked in the system, a line
    says so and opens the app's notification settings when tapped, never by itself. iOS says nothing there and the switch does
    nothing. The plan's day promises no reminder then; iOS does.
11. **Tap and button open links,** the ones iOS uses: `khepri://training/next[/start]` for a dated one, whose session may be any
    plan's, and `khepri://training/<plan>/<day>[/start]` for a weekly one. `DeepLinkParser` knows both, and the links open
    an activity directly: Android forbids a receiver to do it.
12. **Below Android 13 the app's language is not the process's,** so the reminder's text is read through a context with the app's
    own language. Times follow the phone's 24-hour setting.
13. **What sets the alarms again:** boot; the exact permission being given; the app coming forward, which covers a forced stop; a new
    schedule; the setting. Not a change of zone, which does not move an alarm, nor an update, which keeps them (S6).

## Who tells whom

| Interface in `:core:common` | Made by | Used by |
| --- | --- | --- |
| `WorkoutReminders`: `choice` (on, lead), `choose`, `follow(schedule)` | `:core:notifications` | Settings, the day screen, training's data |
| `ReminderAccess`: what the phone allows (notifications, exact alarms) | `:core:notifications` | Settings |
| `PlannedSessions.refresh()` | training's data | Settings, after a change that leaves reminders on (iOS reloads Training) |
| `ReminderNotice`, in `:core:notifications` | `:app`, which has the words and the activity: the module graph lets no `core` module but the UI ones see `:core:ui` | the keeper of the alarms |

Training's data follows the plan after every load, edit, followed plan and saved week (this one or the next). It reads next
week too, as iOS does; one that cannot be read is left out. Only what the server just said feeds the schedule, never what
was painted from disk. It runs on `@AccountScope`, the newest request replacing one still running, so no screen waits for it.

## Tasks

Each ends with its tests green, a commit and a push.

- [x] **1. Which reminder is next** (`Schedule`, plain Kotlin): dated and weekly sessions, lead, zone, midnight, `next(after)`,
      what is due now. Port `WorkoutReminderTests` and `WeekReminderTests`; add a day the clocks change, a phone in another
      zone, a week that repeats, two sessions in one week.
- [x] **2. When to wake** (`Waking`, plain Kotlin): where to aim the inexact alarm, whether to wait again or remind, by time
      left and ration. Test every wait from a minute to two weeks: with the system as late as it may be, never later than the
      reminder; woken as early as possible each time, never more alarms than the ration.
- [x] **3. The store:** schedule and dealt-with mark for the account, choice for the phone, in one DataStore file. A write for
      an account that has gone changes nothing; sign-out clears one and keeps the other.
- [x] **4. Alarms, receivers, notification:** Robolectric tests for both alarms, boot, permission given, process start, the texts
      in four languages, both links, no reminder when switched off or signed out.
      *Boot, process start and the permission were proven on a device instead, see 8.*
- [x] **5. Training feeds it:** loads, edits, follow, this week and next, a failed next week, no plan. Tests over the stub server.
- [x] **6. Settings:** "On this phone" with the switch, the lead menu, the two rows about permissions. Screenshots light, dark,
      font scale 2.0, pt-PT. It saves at once; the page's Save is for the server's settings.
- [x] **7. The day's footer:** the two iOS texts, in Android's words.
- [x] **8. Proof:** `maestro/reminder.sh`, after the `settings` or `training` flow's sign-in: a start time a few minutes ahead, the
      process ended, the phone in another zone; then again through a restart. It reads the notification from the system and
      presses Start Workout. On `debug` and `minified`, Android 17 and Android 9.
      *Passed on all four, 2027-01-01. The start time is two days ahead and the clock is moved, which is quicker and surer. By
      hand on Android 17, `minified`, with the process ended: allowing exact alarms adds the exact one at the very minute, and
      taking the permission away leaves the inexact one.*
- [x] **9. Close:** review, fixes, design 11.2 and `platform-integrations.md`, feature specs, parity rows (left open for a real
      phone), handoff and backlog.
