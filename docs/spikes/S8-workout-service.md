# S8: Workout service

- **Date:** 2026-12-23
- **Device / emulator, Android version:** emulators, Android 17 (API 37) and Android 9 (API 28). No physical phone yet.
- **Library versions used:** platform APIs only; a throwaway probe app, then the product code.

## Question

Foreground service type accepted for a workout with no sensors; Android 16 live update tried. Fallback: a plain ongoing notification.

## What was tried

1. The current documentation on foreground service types, Play's declaration, exact alarms and live updates.
2. A probe app that ends a rest after 30 s or 180 s with the screen off, with and without a foreground service, through each kind of alarm, with idle forced by `dumpsys deviceidle force-idle light|deep`.
3. The probe's process killed with `kill -9` in both setups.
4. The same on the finished app: a 90 s rest in light and deep idle, the process crashed in the middle of a rest, and `maestro/flows/workout.yaml`.

## Result

**The type is `health`.** Its use case is exercise trackers, it has no time limit, and it needs `FOREGROUND_SERVICE_HEALTH` plus one of several permissions. The only one of those that asks the person nothing and reads no health data is `HIGH_SAMPLING_RATE_SENSORS`: granted at install, and never used here. The system accepts the start with it. Whether **Play** accepts the declaration is known only after its review.

**How late the rest ends**, Android 17, screen off:

| App | Alarm | Light idle | Deep idle |
| --- | --- | --- | --- |
| Foreground service | exact, to a listener | 9 ms (180 s: 7 ms) | did not fire within 55 s |
| Foreground service | none, a delay in the process | 0 ms | 36 ms |
| No service | exact, to a listener | 9 ms | did not fire within 55 s |
| No service | inexact, while idle | 22.5 s | 22.5 s |
| No service | exact, while idle, with the alarm permission | 4 ms | 9 ms |

- An exact alarm to a listener needs no permission, but only a running app has one. The permission for the other kind is off by default, and Play keeps `USE_EXACT_ALARM` for alarm clocks, timers and calendars.
- Android 17 adds a listener alarm that fires while idle (`setExactAndAllowWhileIdle`). With it the app's own alert came in deep idle.
- An emulator does not suspend its CPU, so the in-process delay proves less than it seems to. Deep idle needs a phone left still, unplugged and with the screen off for far longer than a rest; light idle does not.

**A killed process.** The notification of an app with no service stays, and its countdown runs on, because the system draws it. Nothing ends the rest, though, and the time runs past zero. A foreground service's notification goes with the process; a sticky service was started again within 5 to 21 s, and put it back.

**The finished app**, on both versions: the alert came at the end of a 90 s rest in light and in deep idle, and went away on return. After a crash in the middle of a rest the process came back by itself, with the workout and its rest, and on Android 9 the alert was seen to follow (on Android 17 only the rest coming back was checked).

**Live update.** Android 17 marks the notification `PROMOTED_ONGOING`. It takes `POST_PROMOTED_NOTIFICATIONS`, the extra `android.requestPromotedOngoing`, a title, a standard style and no colour.

## Decision

- `WorkoutService`, type `health`, sticky. It goes foreground first on every start and stops itself once no workout is under way.
- The rest ends twice over, and only the first counts: by an exact alarm to a listener (the while-idle one from API 37) and by a delay in the process. Either one rings, and stops the other: a delay stands still while the phone sleeps, and would otherwise end the next rest.
- Where the service may not start, the notification stands alone.
- Two channels: a silent one for the workout, a loud one for "Rest over". The channel makes the sound, since Android 17 silences sound an app plays from the background.
- Notification permission is never asked for in the middle of a workout.

## Follow-ups

- **Owner:** declare the `health` type in Play Console (App content), with a description, what happens if it is stopped, and a video of a workout being recorded. The review can take weeks. If Play refuses it, the fallback is the plain notification: remove the service and its permissions, and the rest alert depends on the app staying alive.
- Check a rest with the screen off on a physical phone, and on one from a maker that stops background apps.
