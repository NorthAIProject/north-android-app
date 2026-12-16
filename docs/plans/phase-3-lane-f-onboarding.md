# Phase 3, Lane F: Onboarding Wizard and Guided Tour Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** a new account goes through iOS's six-step wizard instead of the onboarding placeholder, then gets the three-step guided tour over the tabs.

**Architecture:** `:core:session` learns the account's display name from the `/me` it already asks, and a new `OnboardingGateway` (implemented by `SessionManager`) gives the wizard that profile and two calls: answers saved, wizard done. A new `:feature:onboarding` (domain, data, ui) holds the wizard: a per-user draft on disk, the `POST /onboarding` submit through `AccountWrites`, and the six screens. The tour is a state machine and anchor registry in `:core:navigation` (so feature screens can mark anchors), drawn by an overlay over the whole `MainTabs` scaffold in `:app`.

**Tech Stack:** Phase 2's stack. No new dependency: `activity-compose` (already in the catalog) is added to `:feature:onboarding:ui` for `BackHandler` and the permission launcher.

**Spec:** `docs/feature-specs/onboarding.md`; `docs/plans/phase-3-feature-lanes.md` Lane F items 4 and 5; rows under "Onboarding and tour" and "Onboarding phase shows the wizard" in `docs/parity-checklist.md`. iOS is the source of truth (`K/` = `../north-ios-app/khepri`): `K/khepri/Features/Onboarding/Wizard/WizardModel.swift`, `WizardView.swift`, `WizardSteps.swift`, `K/khepri/Shell/GuidedTour.swift`, `TourSpotlight.swift`, tests in `K/khepriTests/ShellTests.swift` (`WizardTests`, `GuidedTourTests`).

**Branch:** `feat/phase-3-lane-f-onboarding`, stacked on `feat/phase-2-reference-slice` (PR #2 stays Phase 2 plus prep). Its own draft PR once Task 1 is pushed.

## Owner gates

1. **Mascot art.** iOS's welcome shows `KhepriMascotIdle` (a raster in `NorthKit/.../Brand.xcassets`). Copying it into this public repo publishes brand art. Until the owner says yes, the welcome step draws `KhepriEmblem` (already public); the parity row "3D mascot on welcome, flat fallback" is Phase 5 either way. No task waits on this.

## Facts checked against the pinned backend (2026-12-10)

- `POST /onboarding` (`OnboardingApi.completeOnboarding`) is idempotent: an onboarded account comes back unchanged (`internal/onboarding/service.go` `Complete`). A Continue retried after a lost answer is safe.
- Field error keys: `focus_areas`, `coaching_style` (missing preset, custom under 8 or over 1000 characters), `goal_title` (empty or over 200). `AppError.FieldValidation.fields` carries them as sent.
- `AccountWrites` never reads `SignedInState.account`, so the submit works in an Onboarding reached at launch (where `account` is null).
- `verifyReleaseManifest` forbids only `ACCESS_LOCAL_NETWORK` and cleartext; `POST_NOTIFICATIONS` is allowed.
- The response's `threadId` (the coach's first conversation) is not used until Lane A.

## Fixed interfaces

```kotlin
// :core:model
data class AccountProfile(val userId: String, val displayName: String)

// :core:common, a new OnboardingGateway (SessionManager implements it; SessionGateway keeps only signedIn, so the auth fakes do not change)
fun onboardingProfile(): AccountProfile?   // the /me answer that put the app in Onboarding; null in any other phase and once sign-out has begun
suspend fun answersSaved(userId: String)   // server has the answers: Session.onboarded = true (stored), phase unchanged; ignored unless Onboarding and userId is the session's
suspend fun onboardingDone(userId: String) // last wizard step: Session.onboarded = true, phase SignedIn, account = session.userId; same guard

// :core:session
interface SessionRemote { suspend fun account(): Outcome<AccountCheck>; suspend fun logout(): Outcome<Unit> }
data class AccountCheck(val onboarded: Boolean, val profile: AccountProfile)   // replaces onboardingComplete()

// :feature:onboarding:domain
enum class WizardStep { Welcome, FocusAreas, CoachingStyle, FirstGoal, Health, Notifications }
enum class FocusArea(val wire: String) { Fitness("fitness"), Health("health"), Work("work"), Learning("learning"), Personal("personal") }
enum class CoachingStyle(val wire: String) { Direct("direct"), Supportive("supportive"), Socratic("socratic"), Custom("custom") }
data class WizardDraft(val step: WizardStep = WizardStep.Welcome, val focusAreas: List<FocusArea> = emptyList(),
    val coachingStyle: CoachingStyle? = null, val customStyle: String = "", val goal: String = "", val submitted: Boolean = false)
// focusAreas is a List<FocusArea> in the order picked (Fable, Task 2): the server files the first goal under areas[0], as iOS sends them
interface OnboardingRepository {
    suspend fun draft(userId: String): WizardDraft?
    suspend fun saveDraft(userId: String, draft: WizardDraft)
    suspend fun clearDraft(userId: String)
    suspend fun submit(draft: WizardDraft): Outcome<Unit>
}

// :core:navigation, tour
enum class TourStep(val tab: AppTab) { Today(AppTab.Today), Coach(AppTab.Coach), Training(AppTab.Training) }
interface TourFlagStore { suspend fun finished(): Boolean; suspend fun setFinished(value: Boolean) }
class GuidedTour(store: TourFlagStore, scope: CoroutineScope) {
    val current: StateFlow<TourStep?>      // null: not running
    val progress: Pair<Int, Int>?          // (n, 3) for "n of 3"
    fun startIfNeeded(); fun advance(); fun skip(); fun restart()
}
fun Modifier.tourAnchor(step: TourStep): Modifier   // reports bounds in window coordinates; removed on dispose
```

## Global Constraints

- Everything in `CLAUDE.md` and `docs/feature-template.md`; the module graph rule (ui never reaches data, `:core:api`, `:core:network`, `:core:session`).
- Copy is iOS's, through `tools/convert_strings.py`; Android-only copy (Health Connect wording) goes in `tools/strings-android.json` in en, es, pt-PT and pt-BR. No em dashes.
- Primers have exactly one button, Continue. No skip, no "Not Now", no "Allow" label (App Review 5.1.1(iv), memory of the 1.0 rejection; Android keeps the same rule).
- The draft key is per user (`wizard.draft.<userId>`), on disk, cleared by a `SignOutCleaner` (iOS keeps it after sign-out; Android clears it because the device may be shared. Record in the feature spec).
- The tour's finished flag is per device and survives sign-out (iOS `guidedTour.finished` in `UserDefaults`).
- No blocking disk read on the main thread (StrictMode fails `maestro/run.sh`).
- Screens show nothing for `AppError.SignedOut`.

## Review Focus

1. **Killed on the Health step, next launch offline.** The server has the answers, so `Session.onboarded` is already true and the app opens on the tabs offline; the primers are skipped, as iOS does when `/me` says onboarded. Test in `SessionManagerTest` (Task 1).
2. **Relaunch mid-wizard.** The first frame drawn is the saved step, never Welcome then a jump. The screen draws only its background until the draft is read (Task 3).
3. **Continue tapped twice, or after a lost answer.** One request in flight; a second tap does nothing; a failed submit stays on the goal step with the server's message and Continue enabled (Task 3).
4. **The tour over something else.** It never starts or draws under the consent gate, a sheet or a full-screen route, and the content under it takes no touch and no TalkBack focus (Task 5).
5. **A submitted draft left on disk.** A draft with `submitted = true` while the server says onboarding is needed (the account was sent back) starts over at Welcome rather than resuming at Health with answers the server no longer has (Task 3).

---

### Task 1: Session seam

**Files:**
- Create: `core/model/src/main/kotlin/com/fernandocorreia/khepri/core/model/AccountProfile.kt`.
- Create: `core/common/.../OnboardingGateway.kt`.
- Modify: `core/session/.../SessionRemote.kt`, `core/session/.../SessionManager.kt`, `core/session/.../di/SessionModule.kt`.
- Test: `core/session/src/test/.../SessionManagerTest.kt`, new `SessionRemoteImplTest.kt` (MockWebServer on `me.golden.json`; an empty display name stays empty).

**Interfaces:** Produces `AccountProfile`, `AccountCheck`, `SessionRemote.account()`, `OnboardingGateway.onboardingProfile()`, `answersSaved()`, `onboardingDone()` as fixed above.

- [x] **Step 1:** Tests in `SessionManagerTest`:
  - `onboarding keeps the profile the server sent`: remote answers `AccountCheck(false, AccountProfile("u1", "Alex"))` → phase `Onboarding`, `onboardingProfile() == AccountProfile("u1", "Alex")`.
  - `the profile is gone outside onboarding`: after `onboardingDone()` and after sign-out, `onboardingProfile() == null`.
  - `saved answers survive an offline relaunch`: Onboarding, `answersSaved()` → phase still `Onboarding`; a new manager on the same store with the remote failing (`Network`) opens `SignedIn`.
  - `done opens the tabs on the same account`: `onboardingDone()` → `SignedIn`, `account.value == "u1"`, no extra `/me` call.
  - `done does nothing outside onboarding`: from `SignedIn` or `SignedOut`, `onboardingDone()` leaves the phase.
- [x] **Step 2:** Run: `./gradlew :core:session:testDebugUnitTest`. Expect FAIL (no such members).
- [x] **Step 3:** Implement. `SessionRemoteImpl.account()` maps `/me` with `apiCall(map = { AccountCheck(!it.user.needsOnboarding, AccountProfile(it.user.id, it.user.displayName)) })`. `settle` keeps the profile when it moves to `Onboarding` and drops it on any other phase. `moveTo` clears the profile for every phase but `Onboarding`. `answersSaved` and `onboardingDone` run under the lock only when the phase is `Onboarding` and `session?.userId == userId` (a call left over from a previous account is dropped); both `remember(onboarded = true)`, and `onboardingDone` then moves to `SignedIn`.
- [x] **Step 4:** Run the session tests and `./gradlew check`; expect PASS.
- [x] **Step 5:** Commit, push, check CI, Fable review of the task, fix.

Done 2026-12-12 (c7ec949, CI green). Deviation: a new `OnboardingGateway` instead of growing `SessionGateway`. Fable review fixed: both calls take the user id and drop a call for another account; `onboardingDone` also remembers the account as onboarded (iOS `finish()`); the profile is set only with `Onboarding` and cleared by `moveTo` for any other phase; tests for the sent-back path, a save behind a sign-out, a failed flag write, Locked and SignedIn guards.

### Task 2: `:feature:onboarding` domain and data

**Files:**
- Modify: `settings.gradle.kts`, `app/build.gradle.kts` (follow `docs/feature-template.md` section 1); module `README.md`s (replace the placeholders).
- Create in `feature/onboarding/domain`: `model/WizardStep.kt`, `FocusArea.kt`, `CoachingStyle.kt`, `WizardDraft.kt` (with `canContinue` and `previous`/`next`), `repository/OnboardingRepository.kt`, `usecase/LoadWizardDraft.kt`, `SaveWizardDraft.kt`, `SubmitOnboarding.kt`, `FinishOnboarding.kt`.
- Create in `feature/onboarding/data`: `remote/OnboardingMappers.kt`, `local/WizardDraftStore.kt` (DataStore Preferences file `onboarding_drafts`, JSON per key), `repository/OnboardingRepositoryImpl.kt`, `di/OnboardingDataModule.kt` (binds the repository and `@IntoSet SignOutCleaner` that clears the file).
- Test: `domain/src/test/.../WizardDraftTest.kt`, `SubmitOnboardingTest.kt`; `data/src/test/.../OnboardingRepositoryImplTest.kt` (MockWebServer), `WizardDraftStoreTest.kt`.

**Interfaces:**
- Consumes: Task 1's `OnboardingGateway`; `AccountWrites`; generated `OnboardingApi.completeOnboarding(OnboardingRequestDto)`.
- Produces: `OnboardingRepository` (fixed above); `SubmitOnboarding(userId, draft): Outcome<Unit>` runs `repository.submit` through `AccountWrites` and on `Ok`, inside it, emits `DataScope.Goals` and `DataScope.Profile` (the server made the first goal and set the coaching style; an Onboarding that interrupted an open app has a cached Today behind it) and calls `gateway.answersSaved(userId)`; `FinishOnboarding(userId)` clears the draft then calls `gateway.onboardingDone(userId)`.

- [x] **Step 1:** `WizardDraftTest`: Welcome always continues; FocusAreas needs one area; CoachingStyle needs a style, and `Custom` needs `customStyle.trim()` of 8+ characters ("short" no, "blunt, but ask first" yes); FirstGoal needs `goal.trim()` not empty; `previous` of Health is null once `submitted` (iOS `goBack` rule); `stepFor("focus_areas") == FocusAreas`, `"coaching_style"` → CoachingStyle, `"goal_title"` → FirstGoal, unknown → null.
- [x] **Step 2:** `OnboardingRepositoryImplTest`: the request body is exactly `{"focusAreas":["fitness"],"coachingStyle":"direct","nearTermGoal":"Run a half marathon"}` for a preset (no `coachingStyleCustom`, no `firstWeekTemplate`); for `Custom` it adds `"coachingStyleCustom":"blunt, but ask first"` with `coachingStyle:"custom"`; goal and custom text are trimmed; focus areas go in `FocusArea.entries` order; a 422 with `fields.focus_areas` comes back as `AppError.FieldValidation` with that key.
- [x] **Step 3:** `WizardDraftStoreTest` (temp-file DataStore, as `SessionStoreTest`): save then read per user; two users do not see each other's draft; `clearAll` empties both; an unreadable value reads as null.
- [x] **Step 4:** `SubmitOnboardingTest`: `Ok` calls `answersSaved()` once and emits `Goals` and `Profile`; `Err` does neither; `FinishOnboardingTest`: clears the draft before `onboardingDone()`.
- [x] **Step 5:** Implement; run the module tests; expect PASS. `./gradlew check` (module graph, `buildHealth`).
- [x] **Step 6:** Commit, push, check CI, Fable review, fix.

Done 2026-12-12 (a8df8a1). Fable review fixed: focus areas are a list in the order picked and sent that way (the plan's `Set` and `FocusArea.entries` order were wrong); the draft store is best effort (a full disk never throws into the wizard) and writes only while its account is the one in onboarding (`Provider<OnboardingGateway>`), so a late save cannot undo sign-out or finish; custom words go only with Custom; `canContinue` checks the server's minimums, its byte maximums come back as field errors as on iOS; `HiltGraphTest` expects `WizardDraftStore` among the cleaners. Accepted: a draft left by a kill after the answers were saved stays on disk until sign-out (the next wizard for that account starts over).

### Task 3: Wizard ViewModel

**Files:**
- Create in `feature/onboarding/ui`: `wizard/WizardViewModel.kt`, `WizardUiState.kt`, `WizardEvent.kt`.
- Test: `ui/src/test/.../WizardViewModelTest.kt`.

**Interfaces:**
- Consumes: Task 2 use cases; `OnboardingGateway.onboardingProfile()`.
- Produces:

```kotlin
data class WizardUiState(
    val loaded: Boolean = false,            // false until the draft is read: the screen draws its background only
    val draft: WizardDraft = WizardDraft(),
    val displayName: String? = null,
    val working: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    val submitError: AppError? = null,      // set only when fieldErrors is empty; never for SignedOut
) { val canContinue: Boolean; val canGoBack: Boolean; val progress: Float /* (ordinal + 1) / 6 */ }
sealed interface WizardEvent { Continue, Back, Toggle(area), Choose(style), CustomStyle(text), Goal(text), NotificationsAnswered }   // an idea sends Goal(text)
sealed interface WizardEffect { data object AskNotifications : WizardEffect }
```

- [x] **Step 1:** Port the four iOS tests: `each step waits for its answer`, `leaving the goal step sends the answers once` (step becomes Health, one submit with `["fitness"]` and the goal, `canGoBack == false`; Health and Notifications send nothing more; finishing calls `FinishOnboarding`), `a server field error returns to its step` (`focus_areas` → step FocusAreas, `fieldErrors["focus_areas"] == "Pick at least one focus area."`), `quitting halfway resumes where it stopped` (a second ViewModel on the same repository fake starts at CoachingStyle with `{Learning}`).
- [x] **Step 2:** Add: `Continue while working does nothing` (one submit for two taps); `a failed submit stays on the goal step` (`Network` → step FirstGoal, `submitError` set, `working == false`); `a submitted draft the server sent back starts over` (draft `submitted = true` at Health → state starts at Welcome with an empty draft); `nothing is drawn before the draft is read` (`loaded == false` until the fake answers); `the welcome uses the profile's name` (`displayName == "Alex"`; null when the profile is null or its name is blank: `User.displayName` is required but may be empty, and iOS falls back on `isEmpty`); `every change is saved` (a toggle saves the draft once); `Continue on Notifications asks for the permission` (effect `AskNotifications`, then `NotificationsAnswered` finishes; finishing does not wait for a grant).
- [x] **Step 3:** Implement as the template's form pattern (private `MutableStateFlow`, draft read once on init on the injected IO dispatcher, `onEvent`, effects channel). The profile is read once at init too. Never re-read the draft from disk mid-session: after `answersSaved` a re-read would find `submitted = true` and take the "sent back, start over" branch. Run; expect PASS.
- [x] **Step 4:** `./gradlew check`; commit, push, CI, Fable review, fix.

Done 2026-12-12 (6a639f3). Fable review fixed: a wizard opened again in the same process after the answers were saved resumes at the primers (`OnboardingGateway.answersKept`, from the session's `onboarded`), not at Welcome; draft writes go through one conflated writer on io (ordered, the in-flight write never cancelled), and finishing waits for it before the draft is cleared; a dropped finish lets the person try again; one `AskNotifications` per answer; a refusal naming no wizard field shows `submitError`; `SignedOut` and a 401 show and save nothing. `submitError` is an `AppError?` (the screen words it), not a `String?`.

### Task 4: Wizard screens and the Onboarding phase

**Files:**
- Create in `feature/onboarding/ui`: `wizard/WizardScreen.kt` (top bar, transition, step switch), `WizardChrome.kt`, `steps/WelcomeStep.kt`, `FocusStep.kt`, `StyleStep.kt`, `GoalStep.kt`, `HealthStep.kt`, `NotificationsStep.kt`, `components/FieldError.kt`, `components/PrimerItem.kt`, `WizardScreenPreviews.kt`; `src/main/AndroidManifest.xml` with `POST_NOTIFICATIONS`.
- Modify: `app/.../RootContent.kt` (`AppPhase.Onboarding -> WizardScreen(onSignOut)`, its ViewModel in its own store as the consent screen's), delete `OnboardingPlaceholder` from `shell/PhaseScreens.kt`; `tools/strings-android.json`; `feature/onboarding/ui/build.gradle.kts` (`libs.activity.compose`).
- Test: `ui/src/test/.../WizardScreenTest.kt`, `WizardScreenScreenshotTest.kt`, `NotificationsStepTest.kt`; `app/src/test/.../RootContentTest.kt` (Onboarding case).

- [x] **Step 1:** Android copy in `tools/strings-android.json`, four locales: `wizard_health_title` "Bring in Health Connect", `wizard_health_subtitle` (iOS sentence unchanged), items "Workouts and activity" / "Steps, active energy and every workout you log.", "Sleep and recovery" / "Resting heart rate and HRV, read only.", "Yours" / "Choose exactly what to share on the next screen; change it any time in Settings." (iOS keys reused where the catalog has them; only the title is Android-only). Run `python3 tools/convert_strings.py`.
- [x] **Step 2:** Screens as iOS: back arrow hidden when `!canGoBack`, progress bar, overflow menu with destructive "Sign Out"; steps slide in from the end (snap under reduce motion); headline, subhead, scrolling content, primary button pinned above the keyboard with a spinner while `working`. Welcome: "Welcome, %1$s" or "Welcome to Khepri", subhead, `KhepriEmblem` (owner gate 1), "Get Started". Focus: check rows with each area's icon. Style: four rows with `displayDetail`; the custom field appears under Custom (3 to 6 lines, placeholder "For example: blunt, but ask before you push"). Goal: field "A goal you are working toward" focused on entry, "Ideas" from the chosen areas' examples (all when none). Field errors under their field with the error icon. System Back does `Back` when `canGoBack`, else falls through.
- [x] **Step 3:** Notifications: Continue sends the event; on `AskNotifications` the screen launches `RequestPermission(POST_NOTIFICATIONS)` on API 33+ and answers `NotificationsAnswered` with any result; below 33, or already granted, it answers at once. `NotificationsStepTest` (Robolectric, API 33 and 32): granted, denied and pre-33 each finish once.
- [x] **Step 4:** `WizardScreenTest`: the six steps in order with a fake ViewModel state; Continue disabled per `canContinue`; Sign Out calls `onSignOut`; nothing but the background before `loaded`. `RootContentTest`: Onboarding draws `wizard-screen`; the consent gate still covers it.
- [x] **Step 5:** Screenshots for each step, plus field error, submit error and working: dark, font scale 2.0, pt-PT. Previews per step.
- [x] **Step 6:** `maestro/flows/onboarding.yaml`, wizard half; `maestro/run.sh` seeds it with `--not-onboarded --consented`. Launch with `permissions: { notifications: unset }` so the real system dialog shows. Welcome shows "Welcome, Alex"; pick Fitness; Direct; type a goal; Continue; Health Continue; Notifications Continue; tap the system dialog's allow button; Today is shown. Second part: a fresh account, quit on CoachingStyle (`stopApp`, `launchApp`), CoachingStyle shows with Fitness still checked; Sign Out from the menu lands on sign-in. Run it on `debug` and `minified`, plus the existing flows (the tour does not exist yet, so they are unchanged).
- [ ] **Step 7:** `./gradlew check`; commit, push, CI, Fable review, fix.

Steps 1 to 5 done 2026-12-12 (01286f5); step 6's flows are written (`onboarding`, `onboarding-resume`) and still to run on a device. Deviations: no dictation button (Android keyboards carry voice typing); the goal field has a floating label rather than iOS's placeholder, so it keeps its name once typed. Fable review fixed: no step takes input until its slide settles (the step coming in is drawn over the one leaving, so a double tap reached its button: the notification question with the primer unread, the Health primer skipped) and `WizardEvent.Continue` carries its step; an answer to the permission arriving before the draft is read is kept; Continue spins while the system question is open; Back waits during the submit; under the consent cover the wizard takes no Back and opens no keyboard (`WizardScreen(covered)`); the custom field takes focus on a tap on Custom only; IME Done on a blank goal closes the keyboard; `adjustResize` for API 28 and 29; the button bar runs to the screen's edges; the hidden Back is silent to TalkBack, each step is a pane title, a failed send does not outline the goal red; slides mirror right to left. Open: an `AppRoot` test with a fake session that sees the real wizard and a new `WizardViewModel` for a second account, and a `WizardScreen` test with a real ViewModel driving the permission chain (Maestro covers both meanwhile).

### Task 5: Guided tour

**Files:**
- Create in `core/navigation`: `tour/TourStep.kt`, `tour/GuidedTour.kt`, `tour/TourFlagStore.kt`, `tour/TourAnchors.kt` (`LocalTourAnchors`, `Modifier.tourAnchor`).
- Create in `app`: `shell/TourOverlay.kt` (dim layer with an even-odd cut-out, callout), `di/TourBindings.kt` (`TourFlagStore` on a DataStore file `device`, `GuidedTour` singleton on `@ApplicationScope`, loaded at start).
- Modify: `app/.../shell/MainTabs.kt` (overlay over the whole `Scaffold`, provides `LocalTourAnchors`, selects the step's tab, starts the tour once it is allowed), `app/.../RootContent.kt` (passes `covered = gated`), `feature/today/ui/.../TodayScreen.kt` (anchor on the next-step card, else `StatGrid`).
- Test: `core/navigation/src/test/.../GuidedTourTest.kt`; `app/src/test/.../TourOverlayTest.kt`, screenshot test for the callout.

**Interfaces:** as fixed above. The overlay selects a step's tab only when it differs from the selected one (`NavigationState.select` on the selected tab pops to its root and asks for a reload). System Back while the tour runs skips it, as the escape action does. `skip()` and the last `advance()` hide the callout only after `setFinished(true)` has returned. `GuidedTour.startIfNeeded()` waits for the flag read if it has not finished and starts only when the flag is false. The tour draws only when `!covered`, no sheet is open and the selected stack is at its root; it starts at the first moment all three hold.

- [x] **Step 1:** `GuidedTourTest`, iOS's two: `runs three steps then stays finished` (start → Today, `progress == 1 to 3`; three advances → null; a new instance on the same store does not start); `skipping ends it and restart brings it back` (skip → finished; `restart()` → Today). Add: `start waits for the stored flag` (a slow store: no step before it answers, Today after).
- [x] **Step 2:** `TourOverlayTest` (Robolectric): the callout shows "1 of 3", the title and message, "Skip tour" and "Next" ("Done" on the last step); a tap on `tab-coach` under the dim layer does not change the tab; the content beneath has no semantics nodes while the tour runs; each step selects its tab, and the first step on the already-selected Today fires no `ReloadRoot`; system Back skips; the callout stays until the flag is written (a store that holds the write keeps the callout); no overlay while `covered`, with a sheet open, or with a full-screen route on top; a step with no anchor (Coach, Training until Lanes A and B) dims the whole screen with no cut-out. TalkBack: the callout is a pane with a custom Escape action that skips.
- [x] **Step 3:** Implement. The anchor reports `boundsInWindow()` on placement and removes itself on dispose; the overlay converts with its own `positionInWindow()`. Cut-out: rounded rect inset −8 dp, radius 10 dp; dim black 0.55 (0.8 with high contrast text). Callout bottom-aligned, 16 dp padding, above the tab bar.
- [x] **Step 4:** Screenshot the callout over Today: dark, font scale 2.0, pt-PT.
- [x] **Step 5:** `maestro/flows/common/skip-tour.yaml`: `assertVisible: tour-skip`, `tapOn: tour-skip`, `assertNotVisible: tour-callout`. Not conditional: every flow signs in on a device that has not finished the tour (`pm clear` per flow). Every flow that reaches the tabs runs it once, right after sign-in and the consent answer; the kill flows (`check-in-draft`, `offline-today`) skip before the kill, so the flag is on disk. `onboarding.yaml` gains the tour half: the first callout over Today, Next, Next, Done, and the tabs take touches.
- [x] **Step 6:** Run every flow on `debug` and `minified`; all pass.
- [ ] **Step 7:** `./gradlew check`; commit, push, CI, Fable review, fix.

Steps 1 to 5 done 2026-12-12; step 6 waits for a host quiet enough to run the device flows. Deviations: `advance(from: TourStep)` acts only while `from` is on screen, so a second tap on Next does not skip a step (the wizard's mid-slide fix, applied here); the overlay logic is `GuidedTourHost(tour, selected, atRoot, covered, onSelect)` in `shell/TourOverlay.kt`, which `MainTabs` wraps around its scaffold, so it is tested without a `NavigationState`; `covered` comes from `asksConsent` in `AppRoot`, as the wizard's does, not from `RootContent`; "at its root" is the selected tab's stack holding only its `TabRoot`, which covers sheets and full-screen routes alike. Steps swap in place and only the tour starting and ending fades (iOS 0.25 s). The callout sets its own text colour: it sits over the scaffold, where nothing provides one. While the tour runs the tabs are out of the accessibility tree, so Maestro cannot see `tab-today` either: every flow runs `skip-tour.yaml` before it looks for anything on the tabs. `skip-tour.yaml` lives in `maestro/common/` with the other shared steps, and `TourFlagStore` sits in `TourStep.kt`. Fable review fixed: Back on Coach or Training selected Today under the callout (TabHost's Back registered later and won), so the tour's Back now lives in the overlay, composed after the tabs and again on each tab change; the tour no longer starts while the consent answer is still loading (`ConsentGate.settled`, `covered = asksConsent || !settled`); whenever the selected tab and the step part ways (a link, a sheet closed on another tab) the step's tab wins; the fade no longer grows from a corner (`using null`); a scrolled-away anchor gives no hole, and an anchor below the middle puts the callout at the top; the callout's words scroll so its buttons always show (landscape, large text); keyboard focus stays out of the covered tabs. Left as is: `TourFlags` catches `IOException` only, as the other stores do (DataStore's corruption is handled by its handler; anything else is a bug worth a crash).

### Task 6: Parity and docs

**Files:**
- Modify: `docs/parity-checklist.md`; `docs/feature-specs/onboarding.md` (the draft cleared at sign-out, unlike iOS; the tour rules); `docs/plans/phase-3-feature-lanes.md` (Lane F items 4-5 done); `docs/feature-template.md` and `CLAUDE.md` if a rule changed (the tour anchor, the phase-screen ViewModel store).

- [x] **Step 1:** Parity rows ticked with how they were proved: "Onboarding phase shows the wizard", "Six wizard steps in order", "Draft resumes after the app is quit", "Sign Out available in the wizard". "Notification primer leads to the permission request" is `D` (a real device): note the emulator dialog run and Robolectric cases, and leave the tick for the owner's device check. Left open, with reasons: "Health primer leads to the permission request" (Phase 4), "3D mascot" (Phase 5, owner gate 1), "Three-step tour with spotlight" (`S`, side by side with iOS), "Show Me Around restarts the tour" (`GuidedTour.restart()` is tested; the Settings row lands with Lane D, which also closes Settings before restarting, as iOS dismisses it), "Invite and crew-join codes survive sign-up and onboarding" (Lane E).
- [x] **Step 2:** Commit, push, CI, Fable review of the whole lane, fix.

Docs half done 2026-12-12: the onboarding spec's "Where Android differs", Lane F items 4 and 5 in the lanes plan, `CLAUDE.md` (the `tourAnchor` rule, onboarding under `ScopedViewModels`, the Maestro tour trap, the `Session.onboarded` wording). Device run 2026-12-12: all eight flows (`onboarding`, `onboarding-resume`, `ai-consent`, `check-in-draft`, `daily-loop`, `my-day`, `offline-today`, `smoke-sign-in`) pass on `debug` and `minified`. It found one bug, fixed: the wizard's More menu is a popup window the activity's `testTagsAsResourceId` does not reach, so Maestro could not tap Sign Out. The four `M` rows are ticked. Task 5 step 6 is done.

Fable's whole-lane review (2026-12-12, `eb8bb0e..HEAD`): nothing blocking. Fixed: a phase screen's ViewModel store left behind by a rotation as the screen leaves (sign-out in the background, the phase fade) reached the next account's wizard, login or consent screen; `AppViewModel` now empties each store as its phase begins (`clearsOnEntry`). Also: sign-out takes the tour's step away (`GuidedTour.dismiss`, a `SignOutCleaner`; the flag stays); the tour starts over Today only; Back during its fade-out reaches the screen; the early permission answer cannot be lost (set before `loaded` is read, claimed in one update); no one-frame callout at the top; the Health step's promise listed in the spec. Left to the owner: two literal `CLAUDE.md` deviations (UI-only state in `StyleStep`/`WizardScreen`; `GuidedTour` on `@ApplicationScope`, as `LinkBindings`). For Phase 4: the wizard is the only notification ask; accounts onboarded elsewhere never see it.

## Not done in this lane

- The Settings row "Show Me Around" (Lane D). The Health step's "Choose exactly what to share on the next screen" is not true until Phase 4 wires the Health Connect request; Continue goes to Notifications meanwhile. The Training anchor (Lane B). Hiding the coach orb while the tour runs (`K/.../TodayScreen.swift:59`, Lane A). The Health Connect request on the Health step (Phase 4). Using `threadId` to open the first conversation (Lane A).

## Done when

- A `--not-onboarded` account on a device goes through all six steps, lands on Today with the tour, and finishes it; the draft resumes after a quit; every existing flow still passes on `debug` and `minified`.
- `./gradlew check` and CI are green; each task had its Fable review and its findings are fixed.
