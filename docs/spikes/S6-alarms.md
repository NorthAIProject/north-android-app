# S6: Alarms

- **Date:** 2027-01-01
- **Device / emulator, Android version:** emulator, Android 17 (API 37). Android 9 and a real phone: see Follow-ups.
- **Library versions used:** platform APIs only; the trial app `spikes/alarms`.

## Question

An alarm fires at the time in the account's zone after a restart and after a change of the phone's zone; measured drift without the exact-alarm permission. Fallback: windowed alarms.

## What was tried

The app stores a local time and a zone, works the instant out at each arming, and sets `RTC_WAKEUP` alarms with a broadcast `PendingIntent`. Each firing writes how late it was to a file. The phone was in Lisbon, the account in Tokyo, and the process was killed (`am kill`) before every firing.

1. What the system promises, read from `dumpsys alarm`, for 14 days of reminders set four ways.
2. The same four, left to fire on a phone that is awake.
3. Deep idle (`dumpsys deviceidle force-idle deep`), unplugged, screen off, the app in the `rare` bucket, without the permission.
4. The permission given and taken away with alarms pending.
5. The phone's zone changed with an alarm pending, with re-arming switched off.
6. A restart, then a change of zone.

## Result

**The permission is off by default,** so this is what most people have, a day or more ahead:

| Alarm | How late it may come | Deep idle |
| --- | --- | --- |
| `setExactAndAllowWhileIdle` | refused: `SecurityException` | |
| `setAndAllowWhileIdle` | 1 hour | comes at the very end of its window |
| `set` | 1 hour | held back |
| `setWindow`, 10 minutes | 10 minutes | held back |

- **Three quarters.** An inexact alarm may be late by three quarters of the wait, one hour at most. Twelve minutes ahead that is 9 minutes. S8 measured 22.5 s for a 30 s rest, which is the same rule and not a small constant.
- **Awake,** 12 minutes ahead: all three inexact ones came together, 4 min 15 s late, when something else woke the system.
- **Deep idle,** 12 minutes ahead: `setAndAllowWhileIdle` came 8 min 59.4 s late, the end of its window to the second. `setWindow` was put off to the next maintenance window and had not come 15 minutes after its time.
- **Given the permission,** the app hears `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` and can set the exact alarm at once.
- **Taken away,** the exact alarm is gone, the process is stopped, and the app hears nothing. An inexact alarm set beside it stays.
- **Another zone:** an alarm is an instant, so a change of the phone's zone does not move it. It came 7 ms late with no re-arming.
- **Restart, then another zone:** the boot broadcast came 10 s after the start and set the alarm again. It came 70 ms late.
- **An update** of the app keeps its alarms.
- **A ration.** The system gives an app so many inexact alarms an hour: 10 in the `working` bucket, 2 in `frequent`, 1 in `rare`, 1 a day in `restricted`, none for an app that was never used, and 7 through idle whatever the bucket (`dumpsys alarm`). In `rare`, a second one within the hour was put off by 41 minutes. An exact alarm with the permission is outside it: in deep idle, in `rare`, with the ration used, it came 76 ms late.
- **Aimed early.** Since the system says how late it may be, an inexact alarm can be aimed so that its *latest* moment is the right one, and one that comes early waits again. In deep idle, without the permission, 12 minutes ahead in the `working` bucket: woken 195 s early, aimed again, and then 55 ms late. The plain inexact alarm was 9 minutes late in the same place. Awake, 5 minutes ahead, it came 41 s early, which is close enough to remind.

## Decision

1. **Without the permission:** `setAndAllowWhileIdle`, aimed early as above. It waits again while the bucket has another alarm to give. With the ration used the next comes an hour after the first, which was aimed an hour ahead: if that is at most a third of the lead late, and five minutes, it waits for it; if not it reminds at once. So in `rare` (an app not opened for days) a reminder is a few minutes late when the first alarm came promptly, on time in deep idle, and up to 55 minutes early in between. That last case was worked out, not measured.
2. **With it:** the exact alarm, and the inexact one beside it, since a permission taken away removes the first and tells nobody.
3. **Before Android 12** the exact alarm alone: there is no permission to lose.
4. **One reminder at a time** is set, always from a schedule kept on the phone. It is set again at boot, when the permission is given, when the app starts and when the schedule changes. Not for a change of zone, and not after an update.
5. `USE_EXACT_ALARM` is for alarm clocks and calendars; the app asks for `SCHEDULE_EXACT_ALARM`, which the person gives on the system's page.

## Follow-ups

- **Android 9,** where the alarm is exact: shown by `maestro/reminder.sh`, which goes through a restart and another zone.
- **A real phone:** a phone maker's battery saver, a whole night, and a restart that nobody unlocks. The stored schedule can be read only after the first unlock, and so is the boot broadcast sent.
