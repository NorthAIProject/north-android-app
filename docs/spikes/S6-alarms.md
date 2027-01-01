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
