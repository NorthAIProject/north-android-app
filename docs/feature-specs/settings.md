# Feature spec: settings

> Modules `:feature:settings:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What to build


- **More tab:** top section (Plan the Week, Horizon), Growth (Daily Post, Goals, Check-ins, Progress check, Reports, Memories, Knowledge, Awards, Friends, Crews, Inbox), Life (Nutrition, Care, Mind, Decisions), Settings. iOS shows Settings as a sheet with its own stack; here its pages are routes pushed on More (`Route.Settings`, `Route.SettingsPage`), because a sheet shows only its top entry and some pages belong to other features.
- **Settings:** Account (name, time zone, "use this phone's"); Coach (coaching style with dictation, tone, AI provider with bring-your-own-key, AI data sharing); Connections (Health Connect: toggle, sync now, allow new data types, stop or stop-and-delete; Strava OAuth connect/sync/disconnect; Agents: create with one-time token sheet, revoke, activity log; Telegram link; Calendar); App (language, appearance, notifications, units, diets, Body & Goal, export as a zip to the share sheet, Show Me Around, review rows, Discord link, acknowledgements); Sign Out with confirmation; Delete Account (type to confirm).
- **Notifications settings:** missed check-in, goal deadlines, training reminders, coach activity, "let my coach message me first", "lighten a session when recovery is low", daily briefing and hour, weekly report, stats digest, evening reflection and hour, quiet hours, on-device workout reminders and lead time, progress-photo cadence.
- **Review prompt** (`Review/`): after successes on 3 different days, never in the first 24 hours, at most once per 120 days, switchable in Settings.
- **Pattern:** load, edit, save with a toolbar save action and inline error rows.
- **API:** settings profile, preferences, notifications, AI, connections, activity, Telegram, diets, calendar; Strava; account export and delete.
- **Tests to port:** review prompter, appearance, language.



## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/Account/ExportRow.swift` | 49 |
| `K/khepri/Features/More/MoreScreen.swift` | 269 |
| `K/khepri/Features/Review/ReviewPrompter.swift` | 115 |
| `K/khepri/Features/Review/ReviewPromptPresenter.swift` | 53 |
| `K/khepri/Features/Review/ReviewSettingsRows.swift` | 19 |
| `K/khepri/Features/Settings/Acknowledgements.swift` | 19 |
| `K/khepri/Features/Settings/AppearancePicker.swift` | 32 |
| `K/khepri/Features/Settings/ConnectionSettings.swift` | 554 |
| `K/khepri/Features/Settings/FitnessSettings.swift` | 252 |
| `K/khepri/Features/Settings/SettingsScreen.swift` | 613 |
| `K/khepri/Features/Settings/SettingsService.swift` | 149 |

## Where Android differs

Lane D1 (2026-12-20, PR #7):

- **Settings is pages pushed on More**, not a sheet with its own stack. Each page owns its Save; a page that saves as it changes (Units, Diets) runs one save at a time on the account's scope.
- **Notifications:** the hours and the stats digest are drop-down menus anchored at the row's value; quiet hours use Material's time dialog, which can switch to typing; the steppers are one adjustable element for TalkBack and repeat while held. A reload keeps unsaved edits. Which picker is open is not kept across process death.
- **Delete Account** is a bottom sheet; it signs out inside the same write, so closing the sheet mid-delete still ends signed out.
- **Review prompt:** the record lives in the device's own DataStore file (iOS `UserDefaults`) and stays at sign-out; a prompt that was due is let go. The Play In-App Review presenter and the "Rate Khepri" link wait for the owner's approval of the dependency, so nothing asks yet.
- **Delete Account:** the keyboard's Done only hides the keyboard; only the Delete button deletes.

Lane D2:

- **AI provider:**
  - The key sheet asks for a base URL only for a provider the server marks `requiresBaseUrl` (Hermes), and Save waits for it there; for the others the server keeps no base URL, so none is sent. iOS shows the field for every provider.
  - Picking another provider than the one in use starts its model and base URL empty, so one provider's model is never sent to another; iOS carries the model over.
  - A refusal shows the server's reason under the field it names (`api_key`, `model`, `base_url`) and moves focus there; iOS shows only the general message. A key of spaces keeps Save off.
  - The sheet loads the settings itself, and holds still (no swipe, tap outside or Back) while a save runs. After a save the page loads again rather than taking the save's answer, and says so if that load fails.
  - Each provider's note shows under its name. "Not supported" uses the theme's ember for iOS's orange.
  - The key field is masked with a password keyboard and tells autofill it holds nothing to fill or save, so the phone does not offer to keep it as the Khepri sign-in. The sheet is not restored after process death: the key is never written to saved state. The generated request type would print the key in its `toString`; nothing logs it.
- **AI Assistants:**
  - Revoke is in each agent's overflow menu and a TalkBack action on the row (iOS: swipe). The agent leaves the list once the server confirms.
  - Connect an Agent and its token are one sheet in two steps. Creating, then the token until Copy Token, hold the sheet (no swipe, tap outside or Back), as iOS holds the token; Done always closes. The sheet is not restored after process death: the token is never written to saved state, and the UI state's `toString` leaves it out.
  - The token and the setup snippet (which can embed the token) go on the clipboard marked sensitive, so the system's copy preview hides them. The snippet has its own Copy; iOS relies on text selection. The endpoint, connector URL and message are selectable as on iOS; the token and the snippet are not, because the selection toolbar's own Copy would leave them unmarked.
  - A link that opens another tab leaves the sheet, and an uncopied token, waiting on More; iOS keeps the sheet over the new tab. A link that opens something on More itself still replaces it.
  - The examples show once the list has loaded (iOS shows them during the load). The message is always the template: the pinned contract has no server message.
  - An agent kind this build does not know shows the server's `kindLabel`; an activity outcome it does not know shows no outcome. Each call reads "Agent · Dec 20, 2026 at 9:00 AM" (iOS `.abbreviated` date, `.shortened` time).
- **Telegram:** the code issued on a visit is held in memory and survives the reloads when the page comes back to the front. A refused Link or Disconnect shows under the page.
- **Calendar:** a blank token is sent absent, as iOS; the token is cleared after a connection and its field opts out of autofill. Disconnect shows the form at once instead of reloading.
- **Strava:**
  - Its sign-in opens in an Auth Tab (`androidx.browser`), Android's counterpart of iOS's authentication session. A browser without Auth Tab shows a Custom Tab, and `khepri://fitness/strava?result=…` then comes back as a link to this page. That link only picks the message: whether Strava is connected is always read from the server, since any app can open the link.
  - "Strava was not connected.", "That took too long…" and "Strava did not connect…" stay until the next action, and only while the server says Strava is not connected. On iOS the reload that follows clears them at once.
  - A sign-in address that arrives after the person left the page is dropped, so no browser opens unasked when they come back. Connect waits while a sign-in is opening.
  - Going Home during the sign-in and coming back by the app's icon closes it, with no message: the icon clears what sits over the app's one activity (`singleTask`, which the deep links need), as confirmed on the emulator on 2026-12-22. Coming back through Recents keeps it. iOS keeps its session either way. The page then offers Connect again.
  - The sign-in is sent to the default browser by name, so the Strava app cannot take the address.
  - The link back never replaces a form or a secret More still shows (a new agent's token, an AI key), and it is dropped when someone else signs in next.
  - A connection the server could not read (`unavailable`) offers no Connect, as the web; iOS ignores the field.
  - After Sync Now or Disconnect the page shows the server's status, or what the action did if that cannot be read. It also reloads when it comes to the front, and by pulling down as on iOS.
  - The footer says Health Connect where iOS says Apple Health.
- **Appearance:**
  - A choice the account did not take is kept with the account that made it and sent the next time that one signs in, unless someone else's choice replaced it on this phone in between. iOS sends it to whoever signs in next.
  - It is marked unsent as it is made, not when the save fails, so closing the app or signing out during the save does not lose it.
  - A sign-in that stops at onboarding does not read the account's choice until the wizard is done; iOS reads it in the wizard too.
  - The launch screen stays up until the stored choice is read, so the first frame is already right. The launch screen itself is iOS's `LaunchBackground`, light or dark as the phone is, since Android draws it before the app runs.
  - A profile whose coaching tone this build does not know cannot be sent back whole: the choice stays on the phone and the row asks for a tone first.
- **Language:**
  - The app switches as soon as the account holds the new language; iOS switches the next time it is opened. Screens that listen for changes reload then, since the server writes in the account's language; an open conversation stays as it was written.
  - The account's language wins, as iOS: one picked for Khepri in Android's own settings (Android 13 and up) is replaced at the next launch.
  - On a phone that already speaks the account's language the app sets none of its own, so an English (UK) or Spanish (Mexico) phone keeps its region's dates and numbers. On any other phone they follow the language picked; iOS keeps the phone's region then too.
  - A sign-in that stops at onboarding does not read the account's language until the wizard is done, as with the appearance.
  - Below Android 13 AppCompat stores the language in a small file that it reads, and writes, on the main thread as the activity starts; `MainActivity.attachBaseContext` lets only that past StrictMode.
- **Export:**
  - The place is picked first (Android's own file picker, "khepri-export.zip") and the zip is streamed straight there; the row then says it is saved. iOS prepares a temporary file, then offers the share sheet.
  - It goes on when Settings is left; signing out ends it. An export that does not end well deletes the document it was given, so no empty file or half archive is left (a provider that does not say a new document is empty may keep it); one picked to replace an earlier export leaves that as it was until the new archive arrives.
  - A dropped connection is not retried: each request counts against the export limit. Leaving Settings and coming back shows the row as new while an export runs, as iOS.
- **Health Connect** (iOS Apple Health):
  - Switching it on opens Health Connect's own screen, and it goes on only if something was allowed there. iOS cannot know what was allowed and goes on either way. If everything is taken away later the page says where to allow it again.
  - Without Health Connect on the phone (Android 13 and earlier) the page offers to install it; where there can be none it says so.
  - The first sync reads 30 days with today; iOS begins one day earlier. Health Connect stops 30 days before the first permission, in the middle of a day.
  - Distance needs the workouts permission too, since Health Connect keeps one distance for every sport and a ride must be taken off it.
  - The sync also runs about once an hour with the app closed, if the person allowed that; iOS is woken by Apple Health. The system decides when, so the page promises no time, only whether it is allowed ("Sync with Rumosol Closed"), which iOS has no need to say.
  - "Allow New Health Data" is about more than reading: saving workouts and the background are asked for with the kinds.
  - A failed read says that Health Connect did not answer. iOS shows the system's own words.
- **Workout reminders** ("On this phone") are saved at once, as on iOS, not by the page's Save. Switching them on with notifications off asks for the permission and opens nothing else. Android adds a row while notifications are off, which asks for them or opens the system's settings, and one while exact alarms are not allowed, which opens the system's page for them.
- **Not yet:** dictation in Coaching Style.

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
