# UI flows

[Maestro](https://maestro.mobile.dev) flows run against an emulator and a local backend.
They are not part of `./gradlew check`. Run every flow on both `debug` and `minified` before a phase closes, and on `minified` on an API 28 emulator too, the oldest Android the app supports.

| Flow | Proves | Account |
|---|---|---|
| `smoke-sign-in` | Sign in, every tab drawn, Goals left open under More and there on return, More again back to its root, a link, sign out | Any |
| `sign-up` | The signed-out screen: a refused sign-in keeps the form, the reset sheet starts from the address typed and says the link was sent, Sign Up is held back by a weak password and by two that differ, then the new account reaches the wizard | Signs up its own, `new-` before the seeded address |
| `onboarding` | The first-run wizard: each step, the answers sent, the Health and notification primers, Android's own notification question, the three-step tour, and the tour again from Show Me Around in Settings | New, `--not-onboarded --consented` |
| `ai-consent` | The AI data sharing question: asked once, not dismissable | New |
| `daily-loop` | The coach's briefing and the stat grid; check in from Today's tile: celebration, the coach's note, Done, the tile is done without a refresh | New, `--past-days 6 --briefing` |
| `my-day` | Yesterday (its own timeline), tomorrow and back; a fast started and ended, read from its sheet; every card's sheet; the streak sheet to the check-in | New, `--consented --past-days 1` |
| `check-in-draft` | A half-filled check-in comes back after the system killed the app | New, `--consented` |
| `coach-chat` | The Coach tab: a swipe deletes a conversation, the empty list starts one, a reply with its exercise card (thumbs up, the card opens a sheet), Stop on a slow reply, the coach busy three times, a 20 s reply that ends while the app is away, then the list; a reflection started from the menu under New Chat | New, `--consented` |
| `quick-coach` | The orb on Today: a tap opens Coach, a hold opens the quick coach; a reply with its exercise card, a follow-up in the same conversation, Allow logs water and Today shows it under the overlay, Open in chat has the same messages | New, `--consented` |
| `memories` | Memories from `khepri://memories`: Keep files one proposal under Remembered and Discard drops the other, the row's menu sets Never and Always, the form adds one and edits it, Forget comes back with Undo, a forget left alone is gone on reopening | New, `--consented --memories` |
| `decisions` | Decisions from `khepri://decisions`: a decision opens on its own screen, its outcome and Yes are saved and the list and calibration line show them, a new one comes from the sheet, a swipe deletes one and Undo brings it back; `khepri://decisions/<id>` opens one over the list | New, `--consented --decision` |
| `goals` | Goals from `khepri://goals`: the one onboarding made is deleted; a new one is made on the empty page with an area and a deadline, given a milestone that is ticked off and renamed, a note with how far along, and Achieved, which moves it to Closed | New, `--consented` |
| `coach-approval` | A coach write: `water` asks, Allow logs it and "Logged 250 ml of water." follows; asked again, Not Now and "Okay, I won't log it." | New, `--consented` |
| `coach-attach` | Attachments through the system pickers: a photo from Photo Library and a text file from Files are uploaded and sent; a 9 MB file is refused ("That file is larger than 8 MB.") before anything is sent. `run.sh` pushes `maestro/fixtures/` and the large file first | New, `--consented`, local storage |
| `plan-import` | A workout plan imported from Training: a CSV picked in Files (the backend reads a sheet without the model), a day given its weekday, a changed name, Save, and the confirmation by name. `run.sh` pushes the CSV first | New, `--consented` |
| `meal-import` | A meal plan imported from Nutrition once there is a goal: a CSV picked in Files (read without the model), refused until it has a carb type, a weight changed and the day added up again, a changed name, Save, and the plan itself. `run.sh` pushes the CSV first | New, `--consented --biometrics` |
| `training` | The followed plan: next week changed and put back, a start time, new reps, an exercise swapped, moved, removed and added, the library searched and filtered, an activity recorded after the fact, the muscles, then a cold launch with no connection on the kept plan and library | New, `--consented --plan --biometrics` |
| `nutrition` | From More: a macro goal worked out, a plan with a meal said in a sentence, a portion over the day's fat refused by the easy plan and saved anyway in the advanced one, a food and the plan's meal logged; then the port of iOS `MealPlanUITests`: Build with AI refused, its answers there the next time, and a plan reviewed and saved; then the plan's settings, a day's own target, a new ingredient, and what was eaten deleted. `stub-ai.py` reads the sentence and makes the plan | New, `--consented --biometrics` |
| `insights` | The Progress tab: a longer window from the menu, Steps, Body with the weight trend, Training with lifting, Consistency, Sleep, Cardio and a year of running, Patterns, Timeline, Training Stats and Areas by Week, each opened and closed | New, `--consented --history 14 --past-days 6 --checked-in --plan --biometrics` |
| `horizon` | Horizon from `khepri://horizon`: its picture sent to the share sheet, the day moved along the slider and back to today, three weeks off asked for, a lift opened over the sheet with its chart and its Training Stats page over that, then Back to a sheet that kept its what-if | New, `--consented --history 25 --lifts 10 --plan` |
| `reports` | Reports from `khepri://reports`: one opened, rated and archived, then found again among the archived | New, `--consented --reports` |
| `weekly-review` | The weekly review from `khepri://weekly`: its report, a priority typed, a goal dragged to the end, a harder week, saved, and all of it there when it is opened again | New, `--consented --reports --goals` |
| `recap` | Your week on Today opens the recap: a week, then a month, its picture sent to the share sheet, and a post to friends that asks to share training first | New, `--consented --history 14 --past-days 4 --checked-in --private` |
| `progress-check` | Progress check from `khepri://progress-check`: a check that is due is saved with a photo from Photo Library, a weight typed in and a waist and hips estimated from the photo; the page shows all of them, the first and latest are compared, the reminder set, and the newer check deleted. `run.sh` pushes the photo and lets the device reach the local storage | New, `--consented --progress-check`, local storage, the backend's Anthropic client pointed at `stub-ai.py` |
| `check-ins` | From More: an earlier day changed, then deleted; in the Inbox something filed where the coach suggested with a swipe, something saved and filed in the journal, something else dismissed; then a food described in Log Food, checked and logged. `stub-ai.py` reads the sentence | New, `--consented --past-days 2 --inbox` |
| `quick-add` | From the "+" on Today, with the sheet open throughout: a sentence checked and logged, water by a preset and by an amount, a coffee, a supplement, screen time, a tracker added and marked done; then Today shows the water. `stub-ai.py` reads the sentence | New, `--consented` |
| `care` | From More: water by a button and by an amount, one of them undone, a night logged and changed, a habit added and marked done, a reminder added and switched off | New, `--consented` |
| `journal` | Mind, from More: an entry written with a mood | New, `--consented` |
| `nudges` | Today's bell with its count, and its sheet: a notification marked read, one dismissed, one opened to its screen, the count right each time | New, `--consented --nudges` |
| `first-week` | The last day of the first week: Done on Today's card, the review in its sheet, Build a habit to Care, and no card once the week is over | New, `--consented --first-week 7` |
| `today-cards` | Today on a low morning: recovery, the coach's message about a missed session answered Let It Go, the day made lighter (which earns a badge) and put back, goals and news | New, `--consented --plan --missed-session --low-morning --news --goals`, the backend started with `FEEDS_BASE_URL` |
| `body` | The body sheet from My Day: a sore lower back logged, cleared and logged again, a target weight and a blood pressure reading, all three on the card afterwards | New, `--consented --biometrics` |
| `fitness` | The week of movement on Today opens Fitness: the week, a run with its pace, steps and VO2 max with About; then a new weight and a goal from its Weight card, both on the card afterwards. The movement is made up: the flow launches the app with `demo-health`, which only the two local builds know | New, `--consented --biometrics` |
| `health-connect` | Settings, Health Connect: a day written by another app, everything allowed on Android's own screen, a first sync, Sync Now twice, stopped, on again without a second question, stopped; then its heart rate variability on Progress and on Cardio. `run.sh` then compares every reading and workout on the server with `fixtures/health-connect.txt`. Android 14 or later, with the seeder installed, see below | New, `--consented` |
| `health-connect-delete` | Cancel leaves the sync on; Stop and Delete Synced Data leaves nothing of Health Connect's but the workouts, and what an iPhone sent stays (`fixtures/health-connect-delete.txt`). As above | New, `--consented --history 3` |
| `fitness-health-connect` | Connect on Fitness asks on Android's own screen, and the seeded day shows; Sync with the sync off only reads. `run.sh` then checks that the server holds nothing. As `health-connect` | New, `--consented` |
| `onboarding-health` | Allowed in the wizard by a new account, the first sync begins by itself when it ends; compared as `health-connect` is. As `health-connect` | New, `--not-onboarded --consented` |
| `workout-health` | A workout finished in the app is in Health Connect: another app reads it back, once; it shows on Fitness; and after a sync the server holds it once, beside the two workouts of the seeded day. As `health-connect` | New, `--consented --plan --biometrics` |
| `health-background` | Leaves the app ready for `background-sync.sh`, see below; compared as `health-connect` is. As `health-connect` | New, `--consented` |
| `health-connect-missing` | Android 13 or earlier without the Health Connect app: the page offers to install it, there is no switch, and the button does not crash a phone that has no store either | New, `--consented` |
| `daily-post` | From More: kudos given to today's post and taken back, then a question to the coach with the post named in the composer | New, `--consented --daily-post` |
| `friends` | From More: a friend's workout and goal in Recent, kudos given and still there on a new screen, the coin of an award they earned and the sheet it opens, the workout, the friend's profile and their awards, a handle nobody has, an invite link opened from outside that connects its sender, then the leaderboard joined | New, `--consented --social` (three accounts) |
| `crews` | A crew's link tapped before signing in asks once there is a session, and joins; tapped twice more it finds the crew already open, on its chat. Out of it again without a word; in a crew of your own, a challenge set, a member blocked, taken out, and still blocked in Friends; then a new crew, opened as it is made | New, `--consented --crew --links` (three accounts) |
| `crew-chat` | The badges; the crew rules before a first message; one said by somebody else while the chat is open; a reaction, a pin, a reply, an edit, a deletion and a report; the other channel and what notifies; without a connection a message waits to be tried again, what was missed comes in once it is back, and a cold start still shows what was read | New, `--consented --chat` (two accounts) |
| `waiting-links` | A crew's link and a friend's, tapped before there is an account, outlive signing up, the app stopped at the first question, and the wizard; then the crew asks and the friend is connected. Signs up as `new-<the seeded one>` | New, `--links` (two accounts, and the one it makes) |
| `waiting-link-consent` | The AI question comes first when a crew's link was tapped before signing in, with nothing over it; the crew asks once it is answered | New, `--links` (two accounts) |
| `awards` | One earned elsewhere waits at sign-in, after the tour; it is there again after the app was stopped before Done, and gone after it. A first workout is celebrated once its summary is closed, View on Profile opens your own over Progress, whose card counts them, and `khepri://awards` lists them under this month's challenge | New, `--consented --plan --biometrics --friend --unseen-award` (two accounts) |
| `knowledge` | From More: a note written and read by the server without a pull, a Markdown file picked in Files, sent and read, a heading of its contents jumped to, a word of it searched, the note deleted. `run.sh` pushes the file first. Needs the worker | New, `--consented`, local storage |
| `workout` | The port of iOS `WorkoutUITests`: a plan's day started, a warm-up and sets logged, the rest made longer, read from the notification and skipped, a pause, the app stopped in the middle of a rest, and a finish with no connection that is saved once the app is back online | New, `--consented --plan --biometrics` |
| `reminder` | Leaves the app ready for `reminder.sh`, see below: a start time set on the plan's day in two days, and in Settings a reminder 30 minutes before; the page says that exact alarms are not allowed (Android 12 and later) | New, `--consented --plan --biometrics` |
| `widgets` | Leaves the app ready for `widgets.sh`, see below: signed in, with a session in the plan for today | New, `--consented --plan --biometrics` |
| `new-plan` | A plan built from the intake form with the app put away while it is being made: the days picked set the count, and Training shows the plan on return; then a second plan, and back to the first with Follow Another Plan. `stub-ai.py` makes the plan | New, `--consented` |
| `ai-off` | AI sharing declined: Coach shows AI is off with its review, Today has no orb | New, `--declined` |
| `offline-today` | A failed save stays in the form; a cold offline launch opens on the stored Today; a pull back online clears the line | New, `--consented` |
| `settings` | From More: Coaching Style saves Socratic and Warm and both are there when it is opened again; Dark is there after a restart; the rating switch keeps its choice; Delete Account is off until the email is typed, then deletes the account and lands on sign-in | New, `--consented` (deleted by the flow) |
| `language` | Settings, Language, on an English phone: Spanish is saved and the app switches on the spot, still speaks it after a cold start with no network, and English puts the phone's own back. Run it below Android 13 too, where AppCompat keeps the language instead of Android | New, `--consented` |
| `export` | Settings, Export My Data: the system file picker closed once without a place, an export with no network that leaves no file, the zip saved to Downloads, then one with no network over the same file, which stays whole (`run.sh` pulls and tests it) | New, `--consented` |

Steps several flows share are in `common/`. Every flow starts from a cleared app, so the guided tour comes up over the tabs the first time they show; `common/skip-tour.yaml` skips it, and a flow runs it before it looks for anything on the tabs (the tour hides them from the accessibility tree). A flow that kills the app skips the tour first, so the finished flag is on disk.

An award just earned comes up over the app and hides what is under it from Maestro. The seeds mark what they earned as seen (all but `--unseen-award`), and a flow whose step earns one runs `common/close-award.yaml` after it.

A flow that opens a pushed file runs `common/pick-file.yaml`: on Android 9 the picker of a new emulator opens on Recent, which lists only media.

The `health-connect` flows need the app that writes the made-up day: `cd spikes && ./gradlew :health-seeder:assembleDebug`, then install `health-seeder/build/outputs/apk/debug/health-seeder-debug.apk`. It deletes only what it wrote itself, over the last 32 days. Use an emulator with no other health data, or the readings will not match. `workout-health` and `workout` leave theirs there: on Fitness they push the seeded day down, and to the other variant they are another app's. Before `fitness-health-connect` and before changing variant, delete them with `python3 maestro/clear-health.py`, or on Health Connect's own page of the app.

`maestro/background-sync.sh <debug|minified>` checks the sync with the app closed, which no flow can: right after `health-background` has passed it ends the app's process, has the seeder write some steps, moves the device's clock on by an hour, and has the system run the work. The steps must reach the server without the app being opened. With `refused` as its second word the background permission is taken away first, and nothing may arrive. It needs a device whose clock can be set, such as an emulator.

`maestro/workout-return.sh <debug|minified>` checks what becomes of a workout under way when the system starts the app's process and nobody opens the app: right after `workout-health` it starts a workout, crashes the app, restarts the emulator and runs the hourly work. The workout's service must bring the workout back; the hourly work must not; opening the app must.

`maestro/reminder.sh <debug|minified>` checks the workout reminder with the app closed: right after `reminder` it ends the app's process, restarts the phone, takes it to another time zone and moves its clock on. An hour before the time nothing may be said; at the time the reminder must be there, with the account's hour and not the phone's; and Start Workout on it must start one. It needs an emulator, whose clock can be set.

`maestro/widgets.sh <debug|minified>` checks the home-screen widgets with the app closed: right after `widgets` it places both, ends the app's process before the first glass and the first mood, and compares what the server holds. A glass is logged once; a picked mood lapses; a check-in made elsewhere is not written over; two taps file one check-in; without a connection the widget says it did not save, and after midnight it does not show the old numbers; today's workout finished in the app is shown as done, with its length; signed out, it says so. It needs an emulator, whose clock can be set. A picture of each failure and the system log of that moment are kept in `build/maestro`.

`maestro/share.sh <debug|minified>` checks sharing into the app, over Android's own Settings: right after `widgets` it shares a page with the app's process ended, a text and a sentence, and compares what Knowledge, the Inbox and the food log hold on the server. Without a connection nothing is lost; without AI data sharing a sentence is not read, and the window leads to that page in the app's Settings; signed out, it says so. The backend needs `AI_CONSENT_REQUIRED=true`, as in production; its default is off. Pictures and logs as for `widgets.sh`; what both use is in `common/device.sh`.

`maestro/shortcuts.sh <debug|minified>` checks the launcher's shortcuts with a long press on the app's icon: right after `widgets`, with the app's process ended, Log Water logs one glass and leaves the home screen in front; Capture, Check In and Start Workout open their places; signed out there are none. It needs a launcher that lists all apps, as the emulator's does. Pictures and logs as for `widgets.sh`.

`settings` cannot pass on `debug` on an Android 9 emulator: that emulator shares its clipboard with the computer, its system writes to disk while the app copies a token, and StrictMode ends the debug build for it (`HostClipboardMonitor` in the log). Run `minified` there. Phones do not have that code.

## Run them

`maestro/run.sh <debug|minified> <flow>...` does steps 2 and 4 for each flow once the backend runs and the build is installed: it seeds a new account with the right options, runs the flow, and fails it on a StrictMode line, a crash or an ANR, or, for the flows that restart it (`check-in-draft`, `offline-today`, `onboarding-resume`, `settings`, `language`), when the app did not start a second time (the flow passed on a warm app). It refuses any build but the two local ones. `ADB`, `MAESTRO` and `MAESTRO_OUT` override the tools and the output folder (`build/maestro`).

By hand:

1. Start the backend at the pinned contract SHA (`core/api/contract.sha`) on port 8090, from its own worktree, not the working `north-client` checkout:

   ```sh
   git -C ../north-client worktree add --detach ../north-client-pinned "$(cat core/api/contract.sha)"
   (cd ../north-client-pinned && docker compose up -d postgres)
   A backend on another Postgres container (one of its own, say, while other work hammers the shared one) needs `KHEPRI_DB_CONTAINER=<name>` exported for `run.sh`: `new-account.py` writes past days straight into the database.
   maestro/stub-ai.py &
   ```

   Then run `./cmd/api` there with

   ```sh
   DATABASE_URL='postgres://north:north@localhost:5434/north?sslmode=disable'
   AI_PROVIDER_CHAIN=xai AI_PROVIDER_CHAIN_FREE=xai
   XAI_API_KEY=local XAI_BASE_URL=http://127.0.0.1:8099/v1
   ```

   - `stub-ai.py` stands in for the model. Without it the backend's fake provider answers the coach but not the check-in, and `daily-loop` has no note to find. New accounts are on the free chain, so set both. Most requests get one fixed note; a coach turn (streamed, offering tools) is scripted by a word in the person's message, each checked end to end through the backend on 2026-12-13:
     - `water`: the coach asks to run `log_water` (250 ml), so the app gets an `approval`; after Allow, `resume` streams "Logged 250 ml of water."; after Not Now, "Okay, I won't log it."
     - `squat`: a `status` line, three `token`s, then `exercises` with `goblet-squat` (the coach looked it up with `get_exercise`).
     - `slow`: a first sentence, 20 s of nothing, then the rest: for Stop and for leaving the app mid-reply.
     - `fail`: the provider answers 500 and the backend refuses the turn before streaming: `503` "The coach is busy right now. Try again in a moment." A stream the provider cuts short is not an error to the backend: it stores what arrived and sends `done`, so no script produces an `error` event (unit tests cover it).
   - Run `./cmd/worker` beside it with the same environment, except `METRICS_LISTEN_ADDR` and `PPROF_LISTEN_ADDR`, which are its own ports. It reads what is added to Knowledge: without it a document is "being read" for ever.
   - `coach-attach`, `knowledge` and `progress-check` upload, so the backend needs somewhere to store them. Without storage an upload is a 500. A local SeaweedFS does it: `docker run -d --name <name> -p 127.0.0.1:9100:8333 chrislusf/seaweedfs server -s3 -dir=/data`, then `curl -X PUT http://127.0.0.1:9100/north-media` to create the bucket, and start the backend with `STORAGE_ENDPOINT=http://127.0.0.1:9100 STORAGE_BUCKET=north-media STORAGE_REGION=us-east-1 STORAGE_USE_PATH_STYLE=true` and any `STORAGE_ACCESS_KEY` / `STORAGE_SECRET_KEY` (this SeaweedFS has no identities configured, so it checks none).
   - `progress-check` needs an Anthropic client, the only one Khepri sends body photos to: `ANTHROPIC_API_KEY=local ANTHROPIC_BASE_URL=http://127.0.0.1:8099 ANTHROPIC_FIRST=false`. The SDK reads the address from the environment; without it the photo would go to Anthropic. `stub-ai.py` answers it.
   - In development the backend refuses to start without `POSTHOG_API_KEY`. Give it a dummy key and point `POSTHOG_HOST` at a closed local port, so no events leave the machine.
   - `today-cards` needs news: start the backend with `FEEDS_BASE_URL=http://127.0.0.1:9`, a closed local port. Without it there is no news at all; with it, only what `--news` writes.
   - `share.sh` needs `AI_CONSENT_REQUIRED=true`: without it the backend never refuses to read a sentence.
   - `settings` expects Strava to be set up: start the backend with any `STRAVA_CLIENT_ID` and `STRAVA_CLIENT_SECRET`. The flow never opens strava.com.

2. Create a throwaway account for each run. A check-in and a consent answer cannot be taken back, so a used account fails the flow. The script generates the password into the file, never prints it, and refuses a host that is not local:

   ```sh
   maestro/new-account.py <throwaway-email> <password-file> --consented
   ```

   `--help` lists the other seeds (past check-ins, a briefing, an account mid-onboarding, a friend, a crew, a crew that talks, a training plan, weeks of history). The inventory of what each lane needs, and how each seed is created and read back, is in `docs/plans/phase-3-feature-lanes.md`. A new seed is added only after it has been read back through the API on the local backend. Use a new email for every account. The backend allows 10 sign-ups, sign-ins and password resets a minute from one address, and `--friend` spends two of them, `--social` three, and `--links` one more.

3. When another program holds port 8090, export `KHEPRI_API_PORT` (and start the backend with the same `PORT`) before building and before `run.sh`: the local builds and `new-account.py` both read it.

   Install a build that points at `10.0.2.2:8090`: `debug` (`com.fernandocorreia.khepri.debug`) or `minified` (`com.fernandocorreia.khepri.minified`, release code under R8). These builds declare `ACCESS_LOCAL_NETWORK`: from API 37 an app cannot reach a private address without it, and the connection times out silently. The flows grant it at launch; by hand, run `adb shell pm grant <app id> android.permission.ACCESS_LOCAL_NETWORK`.

   Install only that one build. With two apps claiming `khepri://`, the link step stops at Android's "Open with" chooser.

4. Run:

   ```sh
   adb logcat -c
   MAESTRO_CLI_NO_ANALYTICS=1 maestro test \
     -e APP_ID=com.fernandocorreia.khepri.minified -e SDK=<API level> \
     -e EMAIL=<throwaway-email> -e PASSWORD="$(cat <password-file>)" \
     -e INVITE="$(cat <password-file>.invite 2> /dev/null)" -e DECISION="$(cat <password-file>.decision 2> /dev/null)" \
     -e CHAT_URL="$(cat <password-file>.chat 2> /dev/null)" -e CHAT_TOKEN="$(cat <password-file>.chat-token 2> /dev/null)" \
     --test-output-dir <folder for screenshots> \
     maestro/flows/daily-loop.yaml
   adb logcat -d | grep -E 'StrictMode|FATAL EXCEPTION|ANR in com.fernando'   # expect nothing
   ```

Never commit credentials, and never point a flow at production.

## When a flow fails

- `offline-today` turns airplane mode on and off again, even when it fails. If Maestro itself was killed, run `adb shell cmd connectivity airplane-mode disable`.
- On a busy machine the emulator starves: a `start timeout` in logcat means Android gave up on the process before any app code ran. Check `uptime` and run again.
- `settings` on `debug` below Android 10 stops at the copied token: that emulator writes the host's clipboard to disk inside the call, which StrictMode ends the app for. Run it on `minified` there.
- "System UI isn't responding" after a cold boot is the emulator, not the app: `adb shell settings put global hide_error_dialogs 1`, wait a minute, run again.
- A StrictMode `LeakedClosableViolation` whose trace holds only `SurfaceControl.finalize` is the platform's, not the app's: seen once on API 37 at a load average of 70. Run again; one that names app code is a bug.
- A tile or card is one node for TalkBack, with its text in child nodes: match `text` with `childOf: { id: … }`. A scale's number reports `checked`, not `selected`.
- A sliver of a button counts as visible to `scrollUntilVisible`; add a `scroll`, or `centerElement: true`, before tapping something at the end of a list.
