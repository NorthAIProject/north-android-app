# S12: a widget that writes with the app closed

- **Date:** 2027-01-01
- **Device / emulator, Android version:** emulators, Android 17 (API 37) and Android 9 (API 28), `minified`
- **Library versions used:** Jetpack Glance 1.2.0, WorkManager and Hilt as in `gradle/libs.versions.toml`

## Question

Does a tap on a widget start the app's process, wait for the session and write once? Does Glance run with this app's
WorkManager, which starts on demand with Hilt's factory? Does enqueuing work make the widgets update themselves in a loop?
How can a flow place a widget?

## What was tried

One plain widget with a button that logs 250 ml through `LogToDay`, in a `minified` build against the local backend. The glasses
were counted in the server's table, before and after each tap. The process was ended with `am kill`, or with `kill -9` as root
when Android still held it as recent, and was checked to be gone before the cold tap.

## Result

Pass. Each tap logged one glass, never two:

| | Android 17 | Android 9 |
| --- | --- | --- |
| App open behind the home screen | 0.05 s | 0.08 s |
| Process gone: the session is known after | 0.03 s | 0.05 s |
| Process gone: the server has the glass after | 0.55 s | 0.08 s |

The times run from the callback's first line, on an idle emulator with the server on the same computer.


- **R8 took away the constructor of the button's callback.** Glance makes it by reflection, and its own rule keeps the class
  only; strict R8 no longer takes that to cover the constructor. Every tap then failed with a line in the log and nothing on
  screen, in a minified build alone. `app/proguard-rules.pro` keeps it now.
- Glance's sessions run on WorkManager as the app sets it up. Nothing had to be added.
- `onUpdate` came twice when the widget was placed, and not again after work was enqueued. Glance keeps one piece of work
  waiting for ten years, so WorkManager never goes from some work to none, which is what made older widgets loop.
- A flow places a widget by asking the launcher: an activity in the local builds alone (`PlaceWidgetActivity`) makes the request and
  Maestro or `adb` accepts it. `verifyReleaseManifest` fails if it gets into a release. Android 17 puts the widget on the next free
  home page, so a script has to look for it.

## Decision

Task 1 of `docs/plans/phase-4-track-w1-widgets.md` passes. A button runs an `ActionCallback`. The write itself runs outside the
receiver, which waits for it 8 s at most: Android takes an app for hung when a receiver is slower than ten seconds, or sixty
for a broadcast without priority, and Glance does not say which a tap is.

## Follow-ups

None for the backend. The plan's decisions stand.
