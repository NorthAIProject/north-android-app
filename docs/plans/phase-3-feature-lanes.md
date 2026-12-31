# Phase 3: feature lanes

**Goal:** every in-app feature, built to the frozen template. System integrations (push, widgets, health) are Phase 4; 3D is Phase 5.

**Spec:** `docs/design.md` section 10; `docs/feature-specs/<module>.md` per module; `docs/feature-template.md` (from Phase 2).

**Depends on:** Phase 2 complete, including the fixes from its Fable review (writes through `AccountWrites`, `AccountSnapshots`, the staleness reason, the account kept through `Locked`, the flow runner). Lanes are independent in code; the shared files below take turns.

**Status:** task lists. Before starting a lane, expand it to a task-level plan (format of `phase-1-foundation.md`): read every Swift file listed in the module's feature spec first.

## Before the lanes (from the Phase 2 review)

1. [x] **Shared helpers to `:core:ui`.** Move `dayLocale`, `wholeNumber`, `oneDecimal`, `timeOfDay`, `clockTime` and `ShrinkingText` out of `:feature:today:ui`, and move `StatGrid` and `CheckInSummary` to the clock's zone (goldens unchanged). Then add a detekt rule that fails `ZoneId.systemDefault()`, `LocalDate.now()` without a clock and `Locale.getDefault()` in feature code. One commit, before any lane starts. Done 2026-12-10: `dayLocale` became `appLocale`; `TodayUiState.zone` and `CheckInUiState.zone` carry the clock's zone (tests in a non-UTC zone prove it); detekt `UseAppClock` covers `feature/**` and `core/ui/**`, and also `Clock.systemDefaultZone()`. After Fable's review: `timeOfDay` uses the language's short style (iOS `time: .shortened`), shared by `StatGrid`, `CheckInSummary` and the sleep window; the timeline column and the staleness line keep the fixed `clockTime` (the staleness line is plain JVM code). `CheckInViewModel` re-reads the zone on every emission; screenshot tests pin the device default to Asia/Tokyo so a device-zone read changes a golden; `UseAppClock` also covers member imports, callable references, `now(zone)`, `Clock.systemUTC()`, `System.currentTimeMillis()`, `Calendar`, `Date()` and default-locale formatters.
2. [x] **Seeding inventory.** List, per lane, what its flows need on a new account that no API can create (past check-ins, briefings, plans, friends, crews) and add it to `maestro/new-account.py` up front, so lanes do not each grow the script.

   Done 2026-12-10 for everything a flow can verify today; corrected 2026-12-12 after Fable's review (runs and sleep through the API, a plan session today, days in the account's zone). Each option ran against the pinned backend and was read back through a GET; existing options seed as before (streak 7, consent granted, onboarded).

   | Lane | A flow needs | How | Option | Read back |
   |---|---|---|---|---|
   | All | a fresh, onboarded account | API | (default) | `/me` |
   | F | an account mid-onboarding | API, stop before `/onboarding` | `--not-onboarded` | `/me` `needsOnboarding: true` |
   | C, D | past check-ins | SQL (`/check-ins/today` only) | `--past-days N` | `/today` streak |
   | A, D | this morning's briefing | SQL (worker output) | `--briefing` | `/today` |
   | E | a friend who follows back | API as a second account (`+friend`, same password), handles, `/follows` both ways | `--friend` | `/social` followers and following |
   | E | a crew with two members | API, `/crews` then `/crews/join/{code}` as the friend | `--crew` (implies `--friend`) | `/crews` `memberCount: 2` |
   | E | somebody else's crew and invite, as links to open | API, a second account `Kai` with `/crews`; codes written beside the password file | `--links` | `/crews/join/{code}` names the crew |
   | B | an active training plan with a session today | API, `/training/import` with a draft (no model), days today, +2, +4 | `--plan` | `/training/plans` `active: true` |
   | C, B | weeks of weight and steps | API, `/health/samples` readings with past `startedAt` | `--history N` | `/insights/health`, `/day?date=` body |
   | C, B | past runs | API, `/calculator/biometrics` (calories), then `/health/samples` workouts (`endedAt`, an `externalId` unique across all accounts), as the iPhone syncs them | `--history N` | `/activity`, `/day?date=` workouts |
   | C, D | past sleep | API, `/capture/commit` sleep items with a `date` (`/care/sleep` is today only) | `--history N` | `/day?date=` sleep |

   Days are counted in the account's zone (Europe/London). Side effects a flow must expect: `--friend` unlocks `first_follower` and `--history` unlocks `workouts_1` (both in `/awards/unseen`); the inbox stays empty. Every sign-up, sign-in and password reset counts against the backend's 10 a minute per address, so a `--friend` flow spends three (two sign-ups and the app's sign-in).

   Open, added by the lane that first needs it, under the same read-back rule (SQL only for past-dated rows or server-job output, never a `generate*` call):

   - A: conversations with history, memories, decisions. Memories and decisions have write endpoints (`--decision` also writes the id to `<password-file>.decision`, for its link); a conversation needs the scripted stub (step 3) or rows. A9 ("AI is off") needs consent declined (`PUT /ai-consent` `declined`; a new account is undecided, not declined).
   - B: logged sets and lift history for the recap, lifting sections and lift detail (`POST /lifts/sets`, `POST /lifts/import/hevy`); a second plan that is not followed, for "only the followed plan is editable" (a second `/training/import`, then `/training/plans/{id}/activate` on the first).
   - C: weekly review and recap (`reports`, kinds other than `daily`), progress checks with photos (multipart), goals with milestones (API), and the cardio and recovery pages' `resting_heart_rate`, `hrv_sdnn` and `vo2max` samples (health sync).
   - D: past food logs (`/nutrition/log/*` is today only: SQL into `food_logs`), a meal plan (API), inbox items (API), nudges and the daily post (server jobs: SQL into `user_nudges`, `daily_posts`), journal entries (`/mind/journal`), knowledge notes (`POST /knowledge/notes`).
   - E: crew messages, reactions and pins (API as both accounts); data on the friend's account for the feed, leaderboard and profile workouts; a handle not yet followed and a crew code not yet joined (follow by handle, join by code); a crew challenge (`PUT /crews/{id}/challenge`); awards beyond the two above (derived from data; check which rows the award job reads).

3. **A scripted AI stub.** `maestro/stub-ai.py` answers one fixed note. Lane A needs scripted answers (streamed tokens, an `approval` event, an `error`, a stalled stream for resume): extend the stub as Lane A's step 0, before any coach screen.
4. **Turn-taking on shared files.** Lanes in parallel touch the same files: `core/navigation` routes and destinations, `tools/strings-android.json`, `docs/parity-checklist.md`, the version catalog, `maestro/new-account.py`. One lane at a time changes each, merged before the next starts; a lane never reformats a shared file.

## Per-module definition of done

Same for every module (also at the bottom of each feature spec):

- Every screen exists with loading, content, empty and failed states.
- The iOS tests named in the spec are ported.
- Screenshots recorded; a Maestro flow covers the main path; parity rows ticked; strings in four locales.
- Every write runs through `AccountWrites`; a test closes the screen mid-write and the write still lands.
- Every cached screen has a test for a cold offline open (stored content, staleness line) and one for `AppError.Storage` (content from memory, no "Offline").

### What counts as proof

- A parity row is ticked by a flow step or test that **asserts** the behaviour, not by a screenshot or a step that merely taps through it.
- Flows run through `maestro/run.sh` on **debug and `minified`**; a flow that kills the app is listed in `run.sh` so the second start is checked.
- A task is done when **CI** is green on its commit, not only the local gate.
- Rows tagged `S` (side-by-side with the iOS app) are checked once per lane, at its end, on a device beside an iPhone running the current App Store build, with screenshots of both in the lane's Done note.

## Lane A: coach

**Done 2026-12-16** (PR #5; plan `phase-3-lane-a-coach.md`; where it differs from iOS: `docs/feature-specs/coach.md`). Left open: dictation and spoken replies (Phase 4), the exercise sheet (Lane B), the More rows to Memories and Decisions and the coach style setting (Lane D), "Ask the coach about this" on the Daily Post (Lane D item 8 draws the post).

1. Conversation list: normal and reflection, swipe to delete, empty state, custom header with the animated ring (idle, listening, working, celebrating).
2. Thread: streamed reply on `SseClient` (`token`, `exercises`, `approval`, `error`, `done`; skip unknown events; ignore `status`), stop button, inline exercise cards, thumbs.
3. Tool approval card (`decideToolCalls`, generation client).
4. Attachments: picker (photo, PDF, docx, xlsx, csv, txt, json), 8 MB limit, multipart upload on the generation client.
5. Reply recovery: `awaitingResume` → `POST /resume`; keep the stream alive in the background (expedited work or a short foreground service). Port the reply-recovery and SSE-decoding tests.
6. Cache: conversation list and the last page of opened threads.
7. Coach orb on Today and the quick coach overlay (dictation arrives in Phase 4; until then the overlay takes typed input). No debug-only flag: `minified` is release code and must run the same flow, so the typed path ships, as iOS has it.
8. Memories. Decisions (list, new, outcome, single-decision deep link, calibration).
9. `AskCoach(draft)` and `Conversation(id)` destinations. "AI is off" view when consent is declined.

## Lane B: training, workout, planimport

1. Training screen: states, plan overview, week section, plan days, problems section, toolbar menu.
2. Week editor sheet. Plan intake sheet and `createPlan` (300 s, survives backgrounding).
3. Day view: start time, exercise rows with swipe and menu actions, add exercise picker, prescription sheet; 409 adopts the newer version and shows a notice. Only the followed plan is editable.
4. Exercise library, exercise sheet (`Exercise(slug)` destination), muscles screen (flat figure until Phase 5), activity history and log-activity sheet (a logged activity calls `ReviewPrompter.recordSuccess`).
5. Cache: current plan, exercise library.
6. **Workout engine** (`:feature:workout:domain`, pure Kotlin): port `WorkoutSession.swift` as a state machine with injected clock and delay. Port the iOS workout tests first, then implement.
7. Room: `workout_snapshot` (12-hour expiry), with the sets and whether the server has each. Failed sets: 2 s doubling to 60 s, 8 automatic tries; non-retryable refusals wait for foreground or finish.
8. Workout screen: full-screen entry, exercise art, set entry sheet, rest countdown (+15 s, Skip, heavy haptic), pause/resume, end options, recap with chart. A workout the server recorded calls `ReviewPrompter.recordSuccess` and `recordMilestone(once = "firstWorkout")`.
9. Restore after process death; resumed-workout full-screen entry at launch.
10. Foreground service and ongoing notification (per S8). Rest-over alert.
11. Plan import: source picker (camera, photo, file), parse (300 s multipart), draft review, commit. **Built 2026-12-22**, ahead of the lane (`docs/feature-specs/planimport.md`); its Maestro flow still has to run on a device. `import_partial` belongs to the Hevy lift import and goes with it.

**The Training tab** is drawn by `:feature:training:ui` since Lane B task 3; its empty state and menu open the import with `navigator.push(Sheet.PlanImport(PlanKind.Workout))`.

## Lane C: progress, reviews

Five pull requests: C1 Insights (items 1 and 2, `phase-3-lane-c1-insights.md`, built 2026-12-25; the awards card waits for Lane E and the Horizon row came with C3), C2 Goals (item 3, `phase-3-lane-c2-goals.md`, built 2026-12-25), C3 Horizon (item 4, `phase-3-lane-c3-horizon.md`, built 2026-12-25; its share card comes with the recap's in C5, through a small provider of the app's own like `CapturedPhotoProvider`, so no `FileProvider` is needed), C4 Progress check, C5 Weekly review, Recap and Reports.

1. `:core:charts`: the chart shapes the 14 iOS chart screens need (line with range band, bar, stacked bar, fan chart, sparkline, 12-week grid on Canvas).
2. Insights screen and range picker; areas; domain views (body, mind, progress, training, nutrition, sleep, cardio, patterns, timeline, coach, spend); metric detail; consistency page; stats pages; lifting sections.
3. Goals: list, detail with milestones and notes, form sheet; `Goal(id)` destination.
4. Horizon sheet with slider and range bars; lift detail; share card (Compose to bitmap, 4:5, always dark, FileProvider). Flat figure until Phase 5.
5. Progress check: photos (camera and picker), measurements, estimate and compare on the generation client, cadence, delete.
6. Weekly review flow (sheet). Recap (sheet) with share card and post to friends. Reports with markdown blocks, helpful, archive.
7. Fitness screen: build against an interface with a demo source; the Health Connect source arrives in Phase 4. Plan: `phase-3-lane-c7-fitness.md`, with the week card on Today that opens it. **Built 2026-12-30** with made-up movement in the local builds.

## Lane D: nutrition, check-ins (rest), wellbeing, settings

0. **Nutrition section taken over** from `:feature:planimport:ui` by `:feature:nutrition:ui`; the plan is `phase-3-lane-d-nutrition.md`. "Build with AI" (`K/khepri/Features/PlanImport/MealGenerateForm.swift`) belongs to it.
1. Nutrition: food log, log-food sheet, ingredients, meal plans and plan detail with all sheets, Body & Goal calculator. Speak-meal sheet takes typed text until Phase 4. **Items 0 and 1 done 2026-12-23** (PR #14); left open: "Describe what you ate" in Log Food, which comes with the capture composer (item 2).
2. Check-ins, the rest of iOS `CheckInsScreen` beyond Phase 2's today, streak headline and moment card: the week dots under the streak headline (`CheckInWeekDots`, Monday to Sunday, rest days as rings, a perfect week in ember); the Earlier list of past days, each with edit (swipe, the form in a sheet, Save Changes) and delete (swipe, destructive). Capture composer (parse, preview, commit). Inbox.
3. Quick Add sheet on Today (capture, water, caffeine, supplements, screen time, trackers).
4. Care, Mind (journal), Knowledge (search, note, file upload, re-read, document view with heading jumps).
5. More tab with all sections and the crew unread badge slot.
6. Settings sheet: account, coach (style, tone, AI provider and key sheet, AI data sharing), connections (Strava via Custom Tab returning to `khepri://fitness/strava`, agents with one-time token sheet, Telegram, calendar; the Health row is wired in Phase 4), app (language through the per-app locale API, appearance with pending-upload flag, notification settings, units, diets, export zip to the share sheet, acknowledgements), sign out, delete account.
7. Review prompt rules (port `ReviewPrompter` and its tests; Play In-App Review call). **Rules and the Settings switch done 2026-12-20** (D1, PR #7); the Play call waits for the owner's approval of the dependency.
8. Nudges bell and Daily Post. **Done 2026-12-24** (PR #18; plan `phase-3-lane-d-nudges-daily-post.md`).
9. Today's live cards (first week and its review, recovery, outreach, lighter day, goals, news) and the body sheet. **Done 2026-12-29** (plan `phase-3-lane-d-today-cards.md`). The fitness-week card came with the Fitness screen (Lane C item 7).

## Lane E: friends, crews

> Five pull requests: E1 Friends, leaderboard, profiles (items 1 and 4, `phase-3-lane-e1-friends.md`), E2 Awards (item 5), E3 finding people (items 2 and 3), E4 Crews and the challenge board (item 6 and half of 7), E5 crew chat (the rest of 7, 8, 9).

1. Friends: profile and leaderboard, feed with kudos, invite link share, handle editor, sharing toggles, follow by handle, lists with swipe actions; `Invite(code)` redemption with the persisted pending code.
2. Phone number verification and Facebook friends (shown only when the server says they are configured; Facebook via Custom Tab returning to `khepri://friends/facebook`).
3. Find contacts: `READ_CONTACTS`, normalise, SHA-256 on the device, send hashes only. Port the contact-matching and phone-number tests first.
4. Profiles: profile, workouts, awards, workout detail.
5. Awards: screen, detail sheet, monthly challenge card, coin medals on Canvas from `medals.json` (port the medal tests), unlock celebration full-screen entry.
6. Crews list, new crew, join by link (`CrewJoin(code)`). Any web page can fire a `khepri://` crew link and the code is kept for the next account, so joining by link always shows the crew and asks first (Phase 1 review).
7. Crew space: chat with channels, replies, reactions, edits, pins, mentions, report, mute; rules sheet before first post (`terms_required`); challenge board.
8. Room: `crew_pending_message` (clientId) and the relational message cache. Live stream with reconnect 1, 2, 5, 10 s; events trigger refetch only. Port the crew store and live-stream tests.
9. Unread counts and badges; `CrewChannel` destination, including the "already open" case.

## Lane F: rest of auth, onboarding, tour

Depends on backend B2, B5, B6 and spike S5.

1. Google sign-in with Credential Manager.
2. Passkey sign-in and registration with Credential Manager.
3. Apple sign-in: Custom Tab to `/auth/apple/start`, return on `khepri://auth/apple`, exchange the code.
4. **Done 2026-12-12** (PR #3; plan `phase-3-lane-f-onboarding.md`). Onboarding wizard, six steps, draft persistence, notification-permission primer (Android 13+), Health primer (the permission request itself is wired in Phase 4). Flat mascot until Phase 5. Finishing it must set `Session.onboarded` through the session (as a `/me` answer does), or the next launch with no connection shows `Failed` instead of the stored Today.
5. Guided tour overlay (Canvas cut-out from layout bounds) and "Show Me Around". **Overlay done 2026-12-12** (PR #4); the Settings row lands with Lane D (`GuidedTour.restart()` is ready).

## Done when

Every module meets the per-module definition of done, and `docs/parity-checklist.md` has only Phase 4 and Phase 5 rows open.
