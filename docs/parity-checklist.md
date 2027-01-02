# Parity checklist

One row per iOS screen or behaviour. Built from the iOS code inventory, not from `docs/ios/parity.md` (which is out of date). Tick a row when a Maestro flow or a recorded side-by-side check against the iOS app proves it.

**Ph** = phase that delivers the row. **How** = `M` Maestro flow, `U` unit or integration test, `D` real-device check, `S` side-by-side manual check.

Add a row when you find an iOS behaviour that is missing here; the Swift code is the authority.

## Root and shell

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Launching spinner, then the right phase | 1 | U |
| ☑ | Signed out shows login | 1 | M |
| ☑ | Failed phase shows Try Again and Sign Out | 1 | U |
| ☑ | Unreadable token shows a waiting screen and never signs out | 1 | U |
| ☑ | Onboarding phase shows the wizard | 3 | M |
| ☑ | AI consent gate covers everything until answered | 2 | M |
| ☑ | Declined consent: Coach tab shows "AI is off", orb hidden | 3 | M |
| ☑ | Five tabs, each keeps its own stack | 1 | M |
| ☑ | Re-selecting a tab pops to root and reloads | 1 | M |
| ☑ | More tab badge shows crew unread count | 3 | M |
| ☐ | Tab bar hidden in a coach thread and full-screen flows | 3 | S |
| ☑ | 401 signs out; workout snapshot kept for the same account | 3 | U |
| ☐ | Explicit sign-out clears everything and unregisters push | 4 | U |
| ☐ | On foreground: sync health, refresh unread and awards, retry sets | 4 | D |

Proved 2026-12-29 by tests: the phases and their screens by `SessionManagerTest` and `RootContentTest`; a rejected token by `SessionManagerTest`, and the workout it leaves for the same account by `DatabaseCleanerTest`, `RoomWorkoutStoreTest` and `WorkoutReturnTest`. The tabs by `smoke-sign-in` on `debug` and `minified`, Android 17, and `minified`, Android 9: Goals left open under More is there on return, and More again goes to its root. The reload is `TabHostTest`.

## Deep links and routing

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Every row of the link table in `docs/navigation.md` | 1 | U |
| ☐ | `khepri://`, `https://kheprios.com/app/…` and `https://rumosol.com/app/…` open the app | 1 | D |
| ☐ | `/i/<code>` and `/i/c/<code>` verified app links | 3 | D |
| ☑ | Link while signed out is held and replayed after sign-in | 1 | U |
| ☑ | Invite and crew-join codes survive sign-up and onboarding | 3 | M |
| ☑ | Unknown link falls back to the browser | 1 | U |
| ☑ | Same crew push tapped twice still lands | 3 | U |

Proved 2026-12-29 by `DeepLinkParserTest`, `NavigationStateTest`, `LinkIntentTest` and `QueuedNavigatorTest`. Codes that survive sign-up and onboarding proved 2026-12-31 by `waiting-links` on `debug` and `minified`, Android 17 and 9. A crew link tapped twice opens one space and lands on its channel each time: `CrewsNavigationTest`, 2026-12-31; push itself does not exist yet and will open the same link.

## Auth

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Email sign-in | 1 | M |
| ☑ | Email sign-up with strength meter and mismatch error | 1 | M |
| ☐ | Sign In / Sign Up switch animates, respects reduce motion | 1 | S |
| ☐ | Error banner announced, error haptic | 1 | S |
| ☑ | Forgot password sheet | 1 | M |
| ☐ | Google sign-in | 3 | D |
| ☐ | Passkey sign-in | 3 | D |
| ☐ | Create account with a passkey | 3 | D |
| ☐ | Sign in with Apple (web flow) for an iOS-created account | 3 | D |
| ☑ | Rate-limit (429) message | 1 | U |
| ☐ | 3D emblem on login, flat fallback | 5 | D |

Proved 2026-12-29 by `smoke-sign-in` and `sign-up` on `debug` and `minified`, Android 17, and `minified`, Android 9: a refused sign-in, the reset sheet and what it says once sent, a weak password, two that differ, and a new account in the wizard. The local backend sends no real email. The 429 is `AuthRepositoryImplTest` (read from the server) and `LoginScreenScreenshotTest` (said above the form).

## Onboarding and tour

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Six wizard steps in order | 3 | M |
| ☑ | Draft resumes after the app is quit | 3 | M |
| ☑ | Sign Out available in the wizard | 3 | M |
| ☐ | Health primer leads to the permission request | 4 | D |
| ☐ | Notification primer leads to the permission request | 3 | D |
| ☐ | 3D mascot on welcome, flat fallback | 5 | D |
| ☐ | Three-step tour with spotlight | 3 | S |
| ☑ | "Show Me Around" restarts the tour | 3 | M |

Proved 2026-12-12 by `onboarding` and `onboarding-resume` on `debug` and `minified`. Open: the notification primer needs a real device (the emulator dialog and the Robolectric cases pass); the Health step was proved 2026-12-30 by `onboarding-health` on `debug` and `minified`, Android 17: allowed on Android's own screen, and every reading on the server once the wizard ended; the 3D mascot for Phase 5 and the owner's art gate; the tour needs its side-by-side check with iOS. "Show Me Around" was proved 2026-12-29 by `onboarding`, from Settings. Invite and crew-join codes are Lane E.

## Today and My Day

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Header with date and coach briefing | 2 | M |
| ☐ | Cards appear together, at most 2 s wait | 2 | S |
| ☑ | Stat grid: streak, check-in, water, sleep | 2 | M |
| ☑ | Stat grid stacks at large font scale | 2 | U |
| ☐ | Next-step card with the one prominent button | 2 | S |
| ☑ | First-week card: day N of 7, Done, review from day 7 | 3 | M |
| ☑ | First-week review sheet | 3 | M |
| ☑ | Recovery card only with watch data | 3 | S |
| ☑ | Outreach card with answer buttons | 3 | M |
| ☑ | Lighter-day card: lighter or keep | 3 | M |
| ☑ | Your-week card opens Recap | 3 | M |
| ☑ | Fitness-week card opens Fitness | 3 | M |
| ☑ | Goals card | 3 | S |
| ☑ | News section only when the ticker is on | 3 | S |
| ☑ | Previous / next day and Today button | 2 | M |
| ☑ | Nudges bell sheet; nudge routes through the navigator | 3 | M |
| ☑ | Reload on pull, foreground, tab re-select, and after any write | 2 | M |
| ☐ | My Day vitals strip | 2 | S |
| ☑ | Eight day cards, each with its detail sheet | 2 | M |
| ☐ | Day timeline and trends chart | 2 | S |
| ☐ | Body card: heat or soreness, tap a muscle, soreness strip | 5 | D |
| ☑ | Body sheet: weight, height, soreness, target weight, blood pressure | 3 | M |
| ☑ | Quick Add: capture, water, caffeine, supplements, screen time, trackers | 3 | M |
| ☑ | Offline: cached Today with "Offline, showing HH:mm" (Android only) | 2 | M |

Today's live cards and the body sheet proved 2026-12-29 by `first-week`, `today-cards` and `body` on `debug` and `minified`, Android 17 and 9: the last day marked done, the review read and the week over; the coach's message answered and what that did; the day made lighter and put back; recovery, goals and headlines on the page; soreness, a target and a reading saved and on the card. The cards coming in together, a failed read, a double tap, an answer given elsewhere, midnight and the review rotated are covered by the ViewModel tests, so "Cards appear together" stays open for the side-by-side check. The fitness-week card proved 2026-12-30 by `fitness` on `debug` and `minified`, Android 17 and 9, with made-up movement: it opens Fitness, whose workouts, See all, steps, VO2 max and its note, and a new weight and goal are on the page. In a release build the card stays away until Health Connect is wired, so "Fitness screen from Health Connect" stays open.

## Coach

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Conversation list, reflection threads, swipe delete, empty state | 3 | M |
| ☐ | Header ring states | 3 | S |
| ☑ | Reply streams token by token; stop button | 3 | M |
| ☑ | Inline exercise cards open the exercise sheet | 3 | M |
| ☑ | Tool approval card approve / deny | 3 | M |
| ☑ | Thumbs up / down | 3 | M |
| ☑ | Attachments of each allowed type; 8 MB limit | 3 | M |
| ☐ | Reply interrupted by backgrounding is recovered | 3 | D |
| ☐ | Ended reflection thread | 3 | S |
| ☑ | Coach orb: tap opens Coach | 3 | M |
| ☐ | Coach orb: hold to dictate, spoken reply, "Open in chat" | 4 | D |
| ☑ | Memories: keep, discard, pin, exclude, edit, forget, add | 3 | M |
| ☑ | Decisions: list, new, outcome, single-decision link | 3 | M |
| ☑ | "Ask the coach about this" opens a draft, unsent | 3 | M |

Proved 2026-12-16 by `coach-chat`, `coach-approval`, `coach-attach`, `ai-off`, `quick-coach` and `memories` on `debug` and `minified`. Proved 2026-12-29: a reflection started from the header's menu and listed (`coach-chat`), and a link to one decision (`decisions`). Open: a reply that goes on while the app is away passes in `coach-chat` on the emulator and still needs a real device; the header ring and the ended reflection need their side-by-side check with iOS; the orb's voice is Phase 4; "Ask the coach about this" lives on the Daily Post and was proved with it, 2026-12-24. Attachments are Photo Library and Files: Take Photo waits for a `FileProvider` (see `docs/feature-specs/coach.md`).

## Training

Proved 2026-12-23 by `training`, `new-plan` and `plan-import` on `debug` and `minified`; the two `U` rows by `DayViewModelTest`, `TrainingRepositoryImplTest` and the screenshots of a day of another plan. Open: `new-plan` puts the app away while a plan is made and finds it on return, on the emulator; the long call still needs a real device. The body map is Phase 5.

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Empty state: Create a Plan, Import a Plan | 3 | M |
| ☑ | Plan overview: week, header with rationale, days, problems | 3 | M |
| ☑ | Menu: library, muscles, history, follow another, new, import | 3 | M |
| ☑ | Week editor: this/next week, weekdays, back to usual | 3 | M |
| ☐ | Plan intake and creation (long call survives backgrounding) | 3 | D |
| ☑ | Day view: start time | 3 | M |
| ☑ | Day view: swap, remove, move, sets and reps, add exercise | 3 | M |
| ☑ | Only the followed plan is editable | 3 | U |
| ☑ | 409 on edit adopts the newer version with a notice | 3 | U |
| ☑ | Exercise library search and muscle filter | 3 | M |
| ☑ | Exercise sheet from anywhere | 3 | M |
| ☐ | Muscles this week (body map) | 5 | D |
| ☑ | Activity history and log an activity | 3 | M |
| ☑ | Offline: cached plan and library (Android only) | 3 | M |

## Workout

Built 2026-12-23. `workout` passes on `debug` and `minified`, Android 17 and 9, and the notification and the rest alert were checked there with the screen off and after a crash (`docs/spikes/S8-workout-service.md`). The haptic waits for a phone that has one.

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Starts instantly without the network | 3 | U |
| ☑ | Joins the server session when it answers; notice when refused | 3 | U |
| ☑ | Joins a session already open on the account | 3 | U |
| ☑ | Set entry: weight, reps, kind, RIR, suggestion, last time | 3 | M |
| ☑ | Warm-up logged without advancing the plan | 3 | U |
| ☑ | Rest countdown, +15 s, Skip | 3 | M |
| ☐ | Heavy haptic when rest ends | 3 | D |
| ☑ | Pause and resume, including mid-rest | 3 | U |
| ☑ | Finish and Save, Discard, Keep Going | 3 | M |
| ☑ | Recap with chart; unsaved sets counted | 3 | M |
| ☑ | Failed sets retry 2 s → 60 s, 8 tries, then on foreground and finish | 3 | U |
| ☑ | Refused sets are not auto-retried | 3 | U |
| ☑ | Survives process death mid-rest; rest that ran out is over | 3 | D |
| ☑ | Snapshot discarded after 12 hours | 3 | U |
| ☑ | Ongoing notification with set x of y and countdown | 3 | D |
| ☑ | Rest-over alert when the app is in the background | 3 | D |
| ☑ | Finished workout written to Health Connect | 4 | D |
| ☑ | Widgets refresh after finish | 4 | D |

## Plan import

Built 2026-12-22 except the last two rows. `plan-import` passes on `debug` and `minified` (2026-12-23) with a workout plan from a file, reviewed and saved, and `meal-import` (2026-12-29) with a meal plan: refused until it has a carb type, added up again after a weight changed, and saved. The first row waits for the camera and the photo picker on a device. Build with AI is the `nutrition` flow.

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☐ | Import a workout plan from camera, photo, file | 3 | M |
| ☑ | Draft review and commit | 3 | M |
| ☑ | Import a meal plan; preview; commit | 3 | M |
| ☐ | Partial import message (Hevy lift import only, not a plan import) | 3 | M |
| ☑ | Build a meal plan with AI | 3 | M |

## Nutrition

The `nutrition` flow. Say a Meal takes typed text there; speaking it is Phase 4.

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Eaten today against the goal; delete an entry | 3 | M |
| ☑ | Log food by ingredient and grams; log a plan meal | 3 | M |
| ☑ | Ingredients list and new ingredient | 3 | M |
| ☑ | Meal plans and plan detail with all sheets | 3 | M |
| ☐ | Speak a meal | 4 | D |
| ☑ | Body & Goal calculator | 3 | M |

## Check-ins, capture, inbox

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Today's check-in form | 2 | M |
| ☑ | Celebration and coach reply bubble | 2 | M |
| ☑ | Streak headline, rest days in hand, moment card inside the streak section | 2 | M |
| ☑ | Half-filled check-in survives process death the same day | 2 | M |
| ☑ | Mood preset from a link | 2 | U |
| ☑ | Earlier list: past days with swipe edit and delete; week dots under the streak headline | 3 | M |
| ☑ | Check-in recorded with source `android` | 2 | U |
| ☑ | Capture: parse, preview, commit | 3 | M |
| ☑ | Inbox: add, file as suggested, file elsewhere, dismiss | 3 | M |

## Progress, fitness, horizon, progress check, goals

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Insights with range picker | 3 | M |
| ☑ | Areas by week; each domain view | 3 | M |
| ☑ | Metric detail | 3 | M |
| ☑ | Consistency 12-week grid | 3 | S |
| ☑ | Stats: sleep, cardio, cardio by kind, eating, patterns | 3 | M |
| ☑ | Lifting sections and exercise detail | 3 | M |
| ☑ | Training stats: what changed, plan and done, strength with a page per lift, sets, balance, weight and measurements | 3 | M |
| ☑ | Awards card | 3 | M |
| ☑ | Fitness screen from Health Connect | 4 | M |
| ☑ | Horizon: slider, range bars, what-ifs | 3 | M |
| ☐ | Horizon: body figure follows the slider | 5 | D |
| ☑ | Horizon lift detail | 3 | M |
| ☑ | Horizon share card | 3 | M |
| ☐ | Progress check: numbers, photos, compare, cadence, delete (proven before the two-step form, which has not run on a device) | 3 | M |
| ☐ | Progress check: body fat range, BMI, result, trends, scans | 3 | M |
| ☐ | Progress check: faces hidden before anything is sent; kept photos locked and hidden in recents | 3 | D |
| ☑ | Goals: list, detail, milestones, notes, status, form | 3 | M |

## Reviews

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Weekly review flow, four steps | 3 | M |
| ☑ | Recap 7 / 30 days; share card; post to friends | 3 | M |
| ☑ | Reports: list, detail from markdown, helpful, archive | 3 | M |

## Wellbeing

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Care: water with undo, sleep, habits, reminders, week chart | 3 | M |
| ☑ | Journal with mood trend | 3 | M |
| ☑ | Knowledge: search, note, file, re-read, document view | 3 | M |

## Friends, profiles, awards

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Profile, leaderboard, XP | 3 | M |
| ☑ | Feed with kudos, workout cards, awards | 3 | M |
| ☑ | Invite link share; redeem an invite | 3 | M |
| ☑ | Handle editor; sharing toggles | 3 | M |
| ☑ | Follow by handle; following, followers, blocked lists | 3 | M |
| ☐ | Find contacts: only hashes leave the phone | 3 | U |
| ☐ | Phone number verification (when configured) | 3 | S |
| ☐ | Facebook friends (when configured) | 3 | S |
| ☑ | Other people's profile, workouts, awards | 3 | M |
| ☑ | Awards screen, detail, monthly challenge | 3 | M |
| ☐ | Unlock celebration with coin flip | 3 | S |

Friends, the leaderboard and invite links proved 2026-12-26 by `friends` on `debug` and `minified`, Android 17 and 9: kudos kept by the server, a friend's workout and profile, a handle nobody has, an invite link tapped outside the app, and a board joined from the board. Sharing refusals, late answers and double taps are covered by the ViewModel tests. Crew-join codes wait for E4. Open: the side-by-side check with iOS.

Awards proved 2026-12-28 by `awards` and `friends` on `debug` and `minified`, Android 17, and `minified`, Android 9: one waiting at sign-in, there again after the app was stopped before Done and gone after it; a first workout celebrated once its summary is closed; View on Profile, the card on Progress, the awards screen and a sheet; a friend's coin in the feed and their whole list. The monthly challenge on the awards screen was added to `awards` 2026-12-29. Open: the celebration's coin flip, which no flow can see, beside iOS.

## Crews

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | Crews list, new crew, join by link | 3 | M |
| ☑ | Rules must be agreed before the first post | 3 | M |
| ☑ | Channels, messages, replies, reactions, edits, pins, mentions | 3 | M |
| ☑ | Report and mute | 3 | M |
| ☑ | Live updates; reconnect after a drop | 3 | D |
| ☑ | Pending message: retry or discard; no duplicates | 3 | U |
| ☑ | Challenge board; remove or block a member; leave | 3 | M |
| ☑ | Unread badges | 3 | M |
| ☑ | Offline: cached messages (Android only) | 3 | M |

The list, joining and the board proved 2026-12-31 by `crews` on `debug` and `minified`, Android 17 and 9: a link tapped before signing in asks, joins, and finds the crew open when tapped again; leaving; a challenge set by the owner; a member blocked, taken out, and still blocked in Friends; a new crew. Android asks before it joins; iOS joins at once. Open: side by side with an iPhone, and TalkBack.

The chat proved 2026-12-31 by `crew-chat` on `debug` and `minified`, Android 17 and 9, against the local backend with a second member who writes while the app is open: the rules before the first message, a message that arrives live, a reaction, a pin, a reply, an edit, a deletion, a report, the second channel, notifications and muting; without a connection a message that fails, one that was missed and comes in afterwards, sending again, and the chat and the list opened cold from disk. Mentions, discarding, and that no message is there twice: `MessageRulesTest`, `CrewChatScreenshotTest`, `ChannelStoreTest` and `CrewOutboxTest`. The badges: `TabBarScreenshotTest`, `SettingsFlowTest`, `CrewsViewModelTest` and `CrewPagesTest`. Open: a real phone, TalkBack, and side by side with an iPhone.

## Settings and More

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☐ | More tab sections in iOS order | 3 | S |
| ☑ | Account: name, time zone, use this phone's | 3 | M |
| ☑ | Coaching style and tone | 3 | M |
| ☑ | AI provider and own key | 3 | M |
| ☑ | AI data sharing | 3 | M |
| ☑ | Health Connect: toggle, sync now, stop, stop and delete | 4 | M |
| ☑ | Health Connect: kinds of data added since the person was asked | 4 | U |
| ☑ | Strava connect, sync, disconnect | 3 | D |
| ☑ | Agents: create with one-time token, revoke, activity | 3 | M |
| ☑ | Telegram link; calendar | 3 | M |
| ☑ | Language, applied to the whole app | 3 | M |
| ☑ | Appearance, saved to the account | 3 | M |
| ☑ | Every notification setting | 3 | M |
| ☑ | Units, diets | 3 | M |
| ☑ | Export as a zip | 3 | M |
| ☑ | Sign out with confirmation | 1 | M |
| ☑ | Delete account, type to confirm | 3 | M |
| ☑ | Review prompt rules (3 days, 24 h, 120 days) | 3 | U |
| ☑ | Daily post with kudos | 3 | M |

Sign-out proved 2026-12-19 by `smoke-sign-in` and `ai-consent` on `debug` and `minified` (Settings › Sign Out, through `maestro/common/sign-out.yaml`). More's rows are in iOS `MoreScreen` order with its icons, and Settings' root in iOS `SettingsScreen` order (Health waits for Phase 4); both wait for the side-by-side check. The More tab badge needs Lane E's crew unread count.

The Fitness screen and Today's week card on Health Connect proved 2026-12-30 by `fitness-health-connect` on `debug` and `minified`, Android 17, which also shows that Connect alone sends nothing. Open: a real phone with a real watch's data.

Health Connect proved 2026-12-30 by `health-connect` and `health-connect-delete` on `debug` and `minified`, Android 17: a day written by another app, everything allowed on Android's own screen, and what the server holds compared value by value after repeated syncs, after Stop Syncing and after Stop and Delete. The kinds added since need an app update to see on a device: `HealthSyncTest` ("new data is what the person was never asked about, not what they refused") and `HealthConnectViewModelTest`. Open: a real phone with a real watch's data.

Lane D1 proved 2026-12-20 by `settings` on `debug` and `minified`: from More, Coaching Style saves Socratic and Warm and reads both back from the server, the rating switch keeps its choice, and Delete Account takes the email typed back and signs out. Account, Notifications, Units and Diets are covered by their ViewModel and screen tests, including a refusal and a reload under unsaved edits. The review prompt's rules are iOS `ReviewPrompterTests`, all 16, in `ReviewPrompterTest`; the presenter that asks Play waits for the owner's approval of Play In-App Review (Lane D3), so nothing asks yet and the "Rate Khepri" link stays hidden, as iOS without a store ID.

The bell and the Daily Post proved 2026-12-24 by `nudges` and `daily-post` on `debug` and `minified`, Android 17 and 9: the count on Today, one notification marked read, one dismissed and one opened to its screen; kudos given and taken back, read again from the server after leaving; a question to the coach typed in and not sent. A refusal, a double tap and a change that ends after the screen is gone are covered by the ViewModel tests. Open: the side-by-side check with iOS.

## Push, reminders, widgets, share, shortcuts

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☐ | Device registered after sign-in, unregistered at sign-out | 4 | U |
| ☐ | Push tap opens the nudge and routes its link | 4 | D |
| ☐ | Check-in push: mood then energy, filed with the app killed | 4 | D |
| ☐ | Check-in push never overwrites today's existing check-in | 4 | U |
| ☐ | Coach lighter / missed answer buttons | 4 | D |
| ☐ | First-week Done button | 4 | D |
| ☐ | Crew message inline reply, stored once | 4 | D |
| ☐ | No banner for the crew channel on screen | 4 | D |
| ☐ | Workout reminders in the account time zone with lead time | 4 | D |
| ☐ | Reminders survive reboot and zone change | 4 | D |
| ☐ | Reminder Start Workout button | 4 | D |
| ☑ | Today widget; log water in place | 4 | D |
| ☑ | Check-in widget, two taps; half-made check-in expires | 4 | D |
| ☐ | Share to Khepri: Knowledge, Inbox, parse and log | 4 | D |
| ☐ | Launcher shortcuts | 4 | D |

The widgets proved 2027-01-01 by `maestro/widgets.sh` after the `widgets` flow, on `debug` and `minified`, Android 9 and 17 (the last of them on 2027-01-02), with the app's process ended before the first glass and the first mood: a glass logged once; a mood that lapses after ten minutes; a check-in made elsewhere not written over; two taps file one check-in; no connection, midnight, a workout finished today with its length, and signed out. That a lapsed mood files nothing: `WidgetActionsTest`. Open: a real phone, with its maker's launcher.

## Health and speech

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☑ | First sync 30 days; later 2-day overlap | 4 | U |
| ☐ | 90-day backfill once (on iOS only for installs older than it; left out here unless the owner wants it) | 4 | U |
| ☑ | Re-sending a day replaces it | 4 | M |
| ☑ | Background sync | 4 | D |
| ☐ | Dictation in all seven places | 4 | D |
| ☐ | Primer before the microphone prompt | 4 | D |
| ☐ | Coach replies read aloud; other audio ducks; mute | 4 | D |

The background sync proved 2026-12-30 by `maestro/background-sync.sh` after `health-background`, on `debug` and `minified`, Android 17: with the app's process ended, steps another app wrote reached the server without the app being opened, and without the background permission nothing was sent and the work took itself off the schedule. A finished workout proved the same day by `workout-health`, on both: another app reads it back from Health Connect as strength training, once, it shows on Fitness, and the server holds it once after a sync. Open: a real phone, where the system decides when the hourly work runs; Android 14 to 16; and side by side with an iPhone.

How far back a sync reads is asserted by `HealthSyncTest` ("the first sync reads thirty whole days, and each later one from two days before the last"). A day sent again replaces itself because it is always sent from its own midnight (`HealthPayloadTest`), the server's key; `health-connect` syncs one day four times and finds each reading once.

## Cross-cutting

| ☐ | Behaviour | Ph | How |
|---|---|---|---|
| ☐ | All strings in en, es, pt-PT, pt-BR | 6 | U |
| ☐ | Font scale 200% on every screen | 6 | S |
| ☐ | Screen reader labels on every control | 6 | S |
| ☐ | Reduce motion honoured everywhere | 6 | S |
| ☐ | Light, dark, system | 6 | S |
| ☐ | Rotation and process death keep state | 6 | D |
| ☐ | Failed refresh keeps content; failed save keeps the form | 3 | U |

## Not ported, on purpose

Screen Time report, Form Check, lock-screen widgets, Dynamic Island, Spotlight entities, Siri confirmation dialogs. See `docs/design.md` section 3.
