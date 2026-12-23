# Phase 3, Lane D (items 5–7): More and Settings Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The More tab and Settings at iOS parity: every More row; Settings with Account, Coaching Style, Units, Diets, Notifications, AI provider, assistants (MCP agents), Telegram, Calendar, Strava, language, appearance, AI data sharing, Show Me Around, review rows, Discord, acknowledgements, Sign Out and Delete Account.

**Architecture:** `:feature:settings` (domain, data, ui) per `docs/feature-template.md`. The More root is this feature's `EntryInstaller.roots[More]`; its sections stay with their own features (`sections`), and the ones not ported yet land on the existing placeholder. Settings is a stack of pages pushed on More, not a sheet (see Owner gates, decision 1). The review prompter lives in core, because other features use it; the per-device appearance lives in this feature's domain, which the shell reads.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated `SettingsApi`-group operations listed under Facts), DataStore (catalog), Maestro.

**Spec:** `docs/feature-specs/settings.md` and the Swift files it lists, read at iOS `origin/main` (`fc74f66`): the local checkout is 13 commits behind and lacks #111 (`AssistantSetup.swift`, the new Connections copy). Also `docs/plans/phase-3-feature-lanes.md` Lane D items 5–7 and `docs/design.md` 10.15.

Branch `feat/phase-3-lane-d-settings`, cut from `main` at `4c6bb9e`. PR #6 (Lane A review fixes) is open and waits for the owner; this lane changes no file it touches until it is merged or closed.

Three PRs, in order:
- **D1:** navigation, the More root, Settings root, the load-edit-save pattern, Account, Coaching Style, Units, Diets, Notifications, AI Data Sharing, Sign Out, Delete Account, Show Me Around, the review prompter and its switch, Discord, Acknowledgements (Tasks 1–7).
- **D2:** AI provider, assistants (agents, activity), Telegram, Calendar, Strava (Tasks 8–10).
- **D3:** appearance, language, export, and the review successes in coach and workout (Tasks 11–13).

## Owner gates and decisions

1. **Decision (owner confirmed 2026-12-19): Settings is pushed pages on More, not a sheet.** iOS presents Settings as a sheet holding its own `NavigationStack`. Here a sheet shows only the top entry (`BottomSheetSceneStrategy`), so pages pushed above it would replace it, and three of its pages belong to other features: AI Data Sharing (`:feature:auth`), Body & Goal (`:feature:nutrition`) and Health (Phase 4). No feature may draw another's screen. Pushed routes give each page its own ViewModel, `SavedStateHandle`, predictive Back and deep link, the way Android settings work. `Sheet.Settings` becomes `Route.Settings`; `docs/design.md` 10.15 and the feature spec record the change.
2. **Custom Tabs (`androidx.browser`): approved by the owner 2026-12-19.** Strava's sign-in opens in a Custom Tab, added to the catalog at its current stable version in Task 10. The text below was the fallback. Strava's sign-in, the connect guide, Discord and the acknowledgement links open in the browser (`ACTION_VIEW`) by default. Strava returns on `khepri://fitness/strava`, which `DeepLinkParser` already maps. A Custom Tab instead is a new dependency and needs the owner's yes.
3. **Export.** iOS writes the zip to a temporary file and hands it to the share sheet, which needs a `FileProvider` (pending approval). By default, "Export My Data" asks where to save it (`ACTION_CREATE_DOCUMENT`, `application/zip`, `khepri-export.zip`) and streams the response into the chosen file. No dependency is needed. The share sheet waits for the FileProvider decision.
4. **Language on API 28–32: `appcompat` approved by the owner 2026-12-19.** Task 12 uses `AppCompatDelegate.setApplicationLocales` (with `autoStoreLocales`), current stable version. The text below was the fallback. The platform per-app locale API (`LocaleManager`) is API 33+, and `appcompat` (whose `AppCompatDelegate.setApplicationLocales` backports it) is not in the catalog. By default, API 33+ uses `LocaleManager`. API 28–32 uses this build's own copy: the tag in DataStore, applied in `MainActivity.attachBaseContext`, with the activity recreated. `appcompat` instead needs the owner's yes. A `locales_config.xml` (en, es, pt-PT, pt-BR) lists the app in the system's per-app language screen on 33+.
5. **Play In-App Review (not approved).** Port `ReviewPrompter`, its tests and the "Ask me to rate Khepri" switch. Requesting the review waits for approval. Like iOS, which hides the link until the app has a store ID, the "Rate Khepri" link stays hidden until the app is on Play.

## Facts checked against the code (2026-12-19)

- **More tab today.** The More root is `PlaceholderScreen`, which also carries Sign Out (`sign-out`, `sign-out-confirm`). `maestro/flows/smoke-sign-in.yaml`, `ai-consent.yaml` and `onboarding-resume.yaml` sign out through it after `openLink: khepri://more`. `smoke-sign-in` also still expects the Coach tab's placeholder, which is stale since Lane A; Task 2 fixes all four.
- **Routes.**
  - `Sheet.Settings`, `AppDestination.Settings` (`khepri://settings`), `NavPlanner` (pushes `Sheet.Settings` on More) and `NavPlannerTest:93` exist.
  - `AppDestination.WeeklyReview` → `Sheet.WeeklyReview` and `Horizon` → `Sheet.Horizon` exist; Lane C draws them, so they show the sheet placeholder until then.
  - `Route.Section(id)` with `NavPlanner.sectionStack`.
  - `CoachEntries.kt:79` opens `AppDestination.Settings` for "Review AI Data Sharing". It is left as is, landing on the Settings root, until PR #6 is settled.
- **Sections drawn today.** `check-ins` (`:feature:checkins`), `memories` and `decisions` (`:feature:coach`). Every other More row lands on `TabHost`'s `unported` placeholder.
- **Generated operations.** `getProfile`/`updateProfile`, `getPreferences`/`updatePreferences`, `getNotificationSettings`/`updateNotificationSettings`, `getAISettings`/`saveAIProvider`/`removeAIProvider`, `listConnections`/`createConnection`/`revokeConnection`, `listActivity`, `getTelegramSettings`/`issueTelegramCode`/`unlinkTelegram`, `getDiets`/`updateDiets`, `getCalendarSettings`/`connectCalendar`/`disconnectCalendar`, `getStravaStatus`/`connectStrava`/`syncStrava`/`disconnectStrava`, `exportAccount`, `deleteAccount`. Confirm each name in `core/api/build/generated` at the task that uses it.
- **DTO facts at the pin.**
  - `ProfileDto(email, displayName, timezone, locale, coachingStyle, coachingTone: CoachingTone, appearance: String?)`.
  - `NotificationSettingsDto` has 16 required fields, plus `coachCheckIns: Boolean?` and `coachAdjustsTraining: Boolean?` (absent from older servers: shown on; on iOS, sent back only once changed).
  - `PreferencesDto(unitsSystem, defaultGoal, defaultMacroSplit)`.
  - `ConnectionListDto(connections, connectorUrl, previews)` has no `museMessage`, so the assistant message is always the template (iOS `AssistantSetup`'s fallback, word for word).
  - `StravaStatusDto(configured, connected, syncPending, unavailable?, lastSyncedAt?, lastSyncAttemptedAt?, lastSyncError?)`.
- **Profile save.** iOS `SettingsService.save(profile)` sets `appearance = nil`, so a page holding an older profile cannot undo a newer appearance choice. Only `saveAppearance` sends it. Check in Task 3 that the request leaves out a null (kotlinx `explicitNulls = false`); if it sends `null`, map to a copy that leaves it out without adding a field.
- **Coaching style.** The profile stores iOS `CoachingStyle.wireDetail`, the English instruction ("Be direct. Skip pep talks. Challenge me."), not onboarding's preset key (`feature/onboarding/domain/.../CoachingStyle.kt` sends `direct`). Settings keeps its own `CoachingPreset` with the three wire texts copied verbatim from iOS `WizardModel.swift`. Never show a wire text; show `displayDetail`.
- **Already in place.**
  - `Appearance` (`System, Light, Dark`) and `KhepriTheme(appearance)` exist, but nothing stores or chooses an appearance (always `System`).
  - `GuidedTour.restart()` and `SessionManager.signOut(reason)` exist.
  - The AI consent pieces are in `feature/auth/ui/consent`: `AiConsentDisclosure`, `AiConsentViewModel` and the repository.
- **Toolchain.** `minSdk` is 28. DataStore 1.3.0 is in the catalog; `appcompat` and `androidx.browser` are not.
- **Sheets inside a page** are `ModalBottomSheet`s owned by the page's state, as in `NewDecisionSheet.kt` and `MemoryEditorSheet.kt`. Their forms are kept in the page's `SavedStateHandle`. The one-time token is never kept: process death loses it, as on iOS.
- **Icons.** Material shapes standing in for SF Symbols, one vector drawable per icon in the module's `res/drawable`, as in Phase 2.
- **Copy.** The strings were generated from the stale local iOS checkout, so #111's copy is missing ("Connect your AI assistant": 0 hits in `strings.xml`). Task 1 regenerates from `origin/main` through a detached iOS worktree in the scratchpad, passed as `convert_strings.py`'s path argument; the shared checkout is never moved. Android-only copy goes in `tools/strings-android.json`: the language footers (Android applies the language at once), "Use This Phone's" and "Save to…" for export.
- **Device zone.** The injected `Clock` is `SystemZoneClock`, which reads the device's zone on every call, so "Use This Phone's" reads `clock.zone`, never `ZoneId.systemDefault()`.
- **Consent gate.** `ConsentGate` covers the app only while the choice is `Unknown` (`ConsentGate.kt:30,42`), so turning sharing off in Settings does not throw the full-screen question over it. Task 6 confirms this with a test.
- **Strava return.** `khepri://fitness/...` lands on the Progress tab today (`DeepLinkParser.kt:188`). Task 10 maps `fitness/strava` to `SettingsPage(Strava)`, carrying the result.

## Fixed interfaces

```kotlin
// :core:navigation (Route.kt), replacing Sheet.Settings
@Serializable data object Settings : Route
@Serializable data class SettingsPage(val page: SettingsPageId) : Route
enum class SettingsPageId { Account, CoachingStyle, AiProvider, Assistants, AssistantActivity, Telegram, Calendar, Strava,
    Language, Notifications, Units, Diets, Acknowledgements }
@Serializable data object AiDataSharing : Route      // drawn by :feature:auth
@Serializable data object BodyAndGoal : Route        // drawn by :feature:nutrition (Lane D item 1); placeholder until then
// AppDestination.Settings -> pushed over what More shows (trailing sheets dropped); kept if already open. khepri://settings unchanged.

// :feature:settings:domain
data class Profile(val email: String, val displayName: String, val timezone: String, val locale: String,
    val coachingStyle: String, val coachingTone: CoachingTone)          // appearance is not part of it
enum class CoachingTone { Direct, Warm, Analytical, ToughLove, Unknown }  // Unknown: sent back as received
enum class CoachingPreset(val wireDetail: String) { Direct(...), Supportive(...), Socratic(...) }
data class Preferences(val units: UnitsSystem, val raw: PreferencesSnapshot)
data class NotificationSettings(/* the 16 fields as iOS */, val coachCheckIns: Boolean?, val coachAdjustsTraining: Boolean?)
data class Diet(val id: String, val name: String, val description: String, val selected: Boolean)
interface SettingsRepository {
    suspend fun profile(): Outcome<Profile>
    suspend fun saveProfile(profile: Profile): Outcome<Profile>
    suspend fun preferences(): Outcome<Preferences>
    suspend fun savePreferences(preferences: Preferences): Outcome<Preferences>
    suspend fun notifications(): Outcome<NotificationSettings>
    suspend fun saveNotifications(settings: NotificationSettings): Outcome<NotificationSettings>
    suspend fun diets(): Outcome<List<Diet>>
    suspend fun saveDiets(ids: List<String>): Outcome<List<Diet>>
    suspend fun deleteAccount(confirmEmail: String): Outcome<Unit>
    // D2: ai, saveAi, removeAi, connections, createConnection, revokeConnection, activity,
    //     telegram, telegramCode, unlinkTelegram, calendar, connectCalendar, disconnectCalendar,
    //     stravaStatus, stravaAuthorizeUrl, stravaSync, stravaDisconnect
    // D3: export(target: OutputStream sink)
}

// :feature:settings:ui: iOS Editable, one per page ViewModel
class Editable<T>(/* value, saved, error, isSaving */) { val hasChanges: Boolean }

// :core:common (logic) + :core:datastore (storage)
interface ReviewStore { /* enabled, firstSeenAt, successCount, lastCountedDay, lastPromptAt, milestones */ }
class ReviewPrompter(store: ReviewStore, clock: Clock) {
    val isEnabled: StateFlow<Boolean>; fun setEnabled(on: Boolean)
    val isPromptDue: StateFlow<Boolean>
    fun recordSuccess(); fun recordMilestone(once: String? = null)
    val shouldPrompt: Boolean; fun didPrompt(); fun skipPrompt()
}

// D3, :feature:settings:domain; its AppearanceStore port is implemented in :app
class AppearanceChoice { val stored: StateFlow<StoredAppearance?>; suspend fun choose(setting: AppearanceSetting): Outcome<Unit> }
```

## Global Constraints

- **Every task** ends with: gate, scan, commit, push, CI green, then Fable's review of that task with its findings fixed. PRs open at D1, D2 and D3.
- Every rule in `CLAUDE.md` applies: architecture, scopes, `Outcome`, `AccountWrites`, screenshots, strings in four languages, no em dashes, tags in kebab-case, detekt zero.
- Writes run through `AccountWrites`. A profile save emits `DataScope.Profile` (name, time zone and locale show elsewhere). A units save also emits `DataScope.Profile`, and a diets save `DataScope.Nutrition`. Notifications, AI, assistants, Telegram, Calendar and Strava emit nothing; their page reloads itself.
- A page that has loaded keeps its content when a later load fails. A refused save keeps the edit and shows the server's reason in an error row (iOS `SettingsTests.aRefusedSaveKeepsTheEditAndSaysWhy`).
- Save appears in the top bar only when there are changes (iOS `saveToolbar`). Units and each diet toggle save as they change.
- Hours follow the device's 24 h setting and the app's language (`timeOfDay`). Quiet hours are `HH:MM` on the wire.
- No secret is ever logged, cached or put in `SavedStateHandle`: AI keys, agent tokens, calendar tokens.
- Test tags: `more-screen`, `more-row-<id>`, `settings-screen`, `settings-row-<page>`, `settings-save`, `sign-out`, `sign-out-confirm`, `delete-account`, `delete-account-email`, `delete-account-confirm`, `show-me-around`.

## Review Focus

1. **A server value this build does not know.** A coaching tone, stats cadence or units value outside the generated enum must not stop the page. The generated `UNKNOWN` has lost the server's string, so it cannot be sent back: the repository sends nothing and answers `FieldValidation(UNKNOWN_VALUE)` naming the field (`UnknownField`), and the page shows the value unpicked and asks for a known one (Coaching Style keeps Save off; Account says so up front and links there). Repository and page tests cover it.
2. **`coachCheckIns` / `coachAdjustsTraining` missing.** The toggles show on; the lighten-a-session toggle is disabled while the first is off. A save that did not touch them sends them absent, as received. Unit test.
3. **Delete Account.**
   - The email matches case-insensitively, and Delete is off until it does.
   - A 204 signs out even when the logout call fails (the account is gone).
   - A refusal keeps the sheet and shows why.
4. **Quiet-hours round trip.** `00:00`, `07:05`, `22:00` and `23:59` survive picker → wire → picker. This ports iOS's argument test.
5. **Sign-out from Settings at sign-in with a stale stack.** Signing out from a pushed Settings page, then signing in, opens More at its root, not on a settings page of the previous account. `NavigationState` is reset at sign-out; one test proves it for `Route.Settings`.

---

### Task 1: Module and navigation

**Files:**
- Create `feature/settings/{domain,data,ui}/build.gradle.kts` and the Hilt module per `docs/feature-template.md`; register them in `settings.gradle.kts` and `app`.
- Modify `core/navigation`: `Route.kt` (interfaces above), `NavPlanner.kt:60`, `NavPlannerTest`, `DeepLinkParserTest` (`khepri://settings` → `AppDestination.Settings` → `[root(More), Route.Settings]`).

- [ ] Write the failing tests:
  - `open(AppDestination.Settings)` gives `listOf(root(More), Route.Settings)`.
  - Opening it again while a settings page is on top keeps the stack, as `sectionStack` does for a section already open.
  - `Route.SettingsPage` round-trips through the saved back stack.
- [ ] Replace `Sheet.Settings`, update the planner, and run `:core:navigation:test`.
- [ ] Regenerate strings from iOS `origin/main` (see Copy), with `--check` clean afterwards.
- [ ] Scaffold the three modules with one empty `SettingsEntries : EntryInstaller`, and run `buildHealth` and `:app:assembleDebug`.
- [ ] Gate, scan, commit: "Settings: module, and Settings as pages on More".

### Task 2: More root

**Files:** `feature/settings/ui/more/MoreScreen.kt`, `MoreRows.kt` (the row model), icons, previews, `MoreScreenTest`, `MoreScreenshotTest`; `app` PlaceholderScreen loses Sign Out; flows `smoke-sign-in`, `ai-consent`, `onboarding-resume`.

- [x] Rows as iOS `MoreScreen`:
  - Top: Plan the Week → `AppDestination.WeeklyReview`; Horizon → `AppDestination.Horizon`.
  - Growth: `daily, goals, check-ins, progress-check, reports, memories, knowledge, awards, friends, crews, inbox`.
  - Life: `nutrition, care, mind, decisions`.
  - Then Settings → `Route.Settings`.
  - Section ids are the web names (`Navigator.open(AppDestination.Section(id))`, or the existing equivalent). Headers are "Growth" and "Life".
- [ ] Crew badge slot: `MoreScreen(crewUnread: Int)` is built and tested; the optional `CrewUnreadSource` binding is left to Lane E, which adds it with the source (an empty optional binding has nothing to test here). Until then it is always 0 and no badge is drawn.
- [x] Tests:
  - every row opens its destination;
  - a section row lands on the placeholder for an unported section, and on the real screen for `check-ins`;
  - TalkBack reads each row as one button.
- [x] Screenshots: light, dark, 2.0, pt-PT.
- [x] Move `sign-out`/`sign-out-confirm` to the Settings root (built in Task 4, which lands with this task's PR). The flows reach them through `khepri://settings`. Fix `smoke-sign-in`'s stale Coach assertion: assert `coach-screen` or the tag Lane A uses.
- [x] Gate, scan, commit.

### Task 3: Settings data and the load-edit-save pattern

> Done with Task 2 (one commit): the domain, repository, mappers, use cases and their tests. buildHealth fails a ui module that does not use its domain, so the root loads the profile there. `Editable`, `EditableTest` and the quiet-hours test move to Task 4, with the first page that edits.

**Files:** domain models and `SettingsRepository` (D1 part), `SettingsRepositoryImpl`, mappers, `Editable.kt`; tests `SettingsRepositoryImplTest`, `EditableTest`, `SettingsMappersTest`.

- [ ] Port `SettingsTests`:
  - `tracksChangesAgainstWhatTheServerHas`;
  - `aRefusedSaveKeepsTheEditAndSaysWhy`;
  - the quiet-hours argument test (`ClockTime` as `clockTimeOf(String): LocalTime` and `wire(LocalTime): String`).
- [x] Repository with `apiCall(map = …)`:
  - The profile save never sends `appearance`.
  - An unknown enum value decodes to the generated `UNKNOWN`, which has lost the server's string. First check what the serializer writes for `UNKNOWN`. If the value cannot be sent back as received, the page shows it unselected and keeps Save off until the person picks a known value. That never writes a wrong value; iOS fails the whole response.
  - Nothing is cached: iOS loads every page fresh.
- [x] Use cases through `AccountWrites`, with the `DataScope`s listed in Global Constraints.
- [x] Gate, scan, commit.

### Task 4: Settings root, Account, Coaching Style, Units, Diets

> Done. `Editable` and `EditableTest` landed here; the quiet-hours `ClockTime` test moves to Task 5, the only page with times. Pages are drawn through a new `EntryInstaller.settingsPages` (`TabHost` registers `Route.SettingsPage`), so unbuilt pages still reach the placeholder. Units and Diets save through `EditableCard.change`, one save at a time with the latest copy, on the account's scope so leaving the page never drops one: iOS builds each diet save from a copy the previous save has not updated, so two quick toggles lose the first. Unsaved Account and Coaching Style edits are kept in `SavedStateHandle`. Account with an unknown tone answers "Choose a tone in Coaching Style first, then save again."

**Files:** `ui/settings/SettingsScreen.kt` (+ViewModel), `ui/account/AccountPage.kt`, `ui/coaching/CoachingStylePage.kt`, `ui/units/UnitsPage.kt`, `ui/diets/DietsPage.kt`, each with ViewModel, previews, tests, screenshots.

- [x] **Root.**
  - Rows in iOS order: Account (display name or "Account", email as value); Coach (Coaching Style, AI Provider, AI Data Sharing); Connections (Strava, assistants, Telegram, Calendar; Health hidden until Phase 4); App (Language, Appearance, Notifications, Units, Diets, Body & Goal, Export, Show Me Around, review rows, Discord, Acknowledgements); then Sign Out and Delete Account, with "Version x (n)" in the footer.
  - D2 and D3 rows not built yet land on the placeholder through their routes.
  - ~~The root shows the `/me` user it already has, with no load of its own.~~ `AccountProfile` holds no email, so the root loads `/settings/profile` (`LoadProfile`) and reloads on `DataScope.Profile`; until it loads, or if it fails, the row reads "Account". The email sits under the name as its detail line.
- [x] **Account.**
  - Name field; email shown read-only.
  - Time zone shown, with "Use This Phone's (zone)" when it differs from the device's (Android-only copy, from iOS "Use This iPhone's"). The device zone is read through the injected clock.
  - Footer copy as iOS.
- [x] **Coaching Style.**
  - Three presets as choices: the check mark is tinted, the row is not, and the row is selected for TalkBack.
  - A free text field, 2 to 6 lines; no dictation button until Phase 4.
  - Tone as four radio rows.
  - Save in the top bar.
- [x] **Sign Out** on the root, from this task: a confirmation dialog, "Sign out of Khepri?", with Sign Out, then `SessionManager.signOut`. Tags as in Global Constraints. Task 2's flows depend on it.
- [x] **Units.** Metric/Imperial segmented, saves on change. **Diets:** toggles with name and description, each saving on change with the footer.
- [x] Each page shows loading, content, the failed state ("Could not load", with the reason) and inline error rows.
- [x] Gate, scan, commit.

### Task 5: Notifications

**Files:** `ui/notifications/NotificationsPage.kt` (+ViewModel), `NotificationRows.kt` (`MenuRow`, `HourRow`, `TimeRow`, `TimeDialog`, `StepperRow`), `ClockTime.kt`, tests, screenshots.

- [x] Sections and copy as iOS:
  - Nudges.
  - Your Coach: the two nullable toggles, the second disabled while the first is off.
  - Written for you: briefing, with "Arrives at" when on; weekly report; stats digest Off/Daily/Weekly/Monthly.
  - Evening reflection, with "At" when on.
  - Quiet hours: From/Until with the Material time picker in the device's 24 h mode.
  - Progress photos, with two steppers when on: 1–90 days and 0–30 days.
- [x] iOS's "On this iPhone" workout reminders section is left out; it lands with the workout reminders (Lane B item 10). The plan's "Not done" list records it.
- [x] `HourPicker`: 0–23, each labelled `timeOfDay` of that hour.
- [x] Gate, scan, commit.

Done as planned, with these choices: the hour and stats-digest pickers are menus anchored to the row's value (scrolled to the chosen hour, read as drop-down lists); quiet hours use Material 3's `TimePickerDialog` with the switch to typing; the steppers repeat while held and read as one adjustable element. A reload keeps unsaved edits; which picker is open is not kept across process death. A digest cadence this build does not know shows blank and keeps Save off, with "Choose a stats digest to save your changes." in the footer. `ClockTime` writes the wire with Latin digits whatever the language. `NavigationRow` values now right-align (they floated mid-row when short).

### Task 6: Delete Account, AI Data Sharing, Show Me Around, Acknowledgements, Discord

**Files:** `ui/settings/DeleteAccountSheet.kt`, `SignOutDialog`, `ui/acknowledgements/AcknowledgementsPage.kt`; `feature/auth/ui/consent/AiDataSharingPage.kt` registered by auth's installer for `Route.AiDataSharing`.

- [x] **Delete Account.**
  - A sheet: the warning text and an email field, with "Type your email to confirm" as the label.
  - Delete is enabled only when the typed email matches, case-insensitive. On 204 the sheet closes and the app signs out; a refusal shows inline.
  - Covered by Review Focus 3.
- [x] Point Coach's "Review AI Data Sharing" (`CoachEntries.kt:79`) at `Route.AiDataSharing` (PR #6 is merged), so it never lands on whatever settings page was open.
- [x] **AI Data Sharing.** `AiConsentDisclosure` with the server's recipients, an "Allow AI data sharing" switch (disabled while saving or unknown), and the footer, or the save error in its place. This is iOS `AIConsentSettings`, using the existing consent repository.
- [x] **Show Me Around.** `GuidedTour.restart()`, then pop Settings to the More root.
- [x] **Acknowledgements.** The body-figure credit and four links, as iOS. iOS has the credit in English only, so `convert_strings.py` leaves it out: add it to `tools/strings-android.json` in all four languages, keeping the licence names and work titles as they are. **Discord:** `https://discord.gg/FHHhFUk9e` in the browser.
- [x] Gate, scan, commit.

Done with these choices: the sheet is `Sheet.DeleteAccount` (its typed email survives process death), loads the email from the profile card (Try Again if that fails) and sends the typed email without surrounding spaces; `DeleteAccount` signs out inside the same write. `SwitchRow` moved to `:core:ui` so auth can use it. Coach's "Review AI Data Sharing" pushes `Route.AiDataSharing` on the Coach tab, so Back returns there. AI Data Sharing adds a Try Again under the error when the answer never loaded (iOS leaves the switch disabled with no reason). Show Me Around and Discord were already in place.

### Task 7: Review prompter, flows, docs (closes D1)

**Files:** `core/common/review/ReviewPrompter.kt`, `ReviewStore.kt`; `core/datastore/DataStoreReviewStore.kt` (+Hilt binding; one DataStore file, not cleared at sign-out: per device, as iOS `UserDefaults`); the settings switch row; `ReviewPrompterTest`; `maestro/flows/settings.yaml`; `docs/feature-specs/settings.md`, `docs/design.md` 10.15, `docs/parity-checklist.md`, `phase-3-feature-lanes.md`.

- [x] Port all 16 `ReviewPrompterTests` with the clock injected (3 successes on 3 days, 24 h guard, 120-day cooldown, milestones).
- [x] The switch row "Ask me to rate Khepri", on by default. The "Rate Khepri" link stays hidden (gate 5).
- [x] **Flow `settings`.** Port iOS `SettingsUITests`:
  - More → Settings → Coaching Style → Warm → Save → Back;
  - Delete Account with the seeded email → signed out → login screen.
  - The agent token step joins in D2.
- [x] Run `smoke-sign-in`, `ai-consent`, `onboarding-resume` and `settings` on debug and minified.
- [x] Docs: the Settings-as-pages decision, what is held, and the parity rows ticked.
- [x] Gate, scan, CI, then Fable's review of D1. Fix its findings, open PR D1 and report to the owner.

Done 2026-12-20, with these choices: the store is `ReviewFlags` in `:app` on the device file the tour and the orb already use (not a new file in `:core:datastore`), since that file is already the one kept across sign-out; an unreadable file reads as switched off and an unwritable one asks nothing. The flow checks the saved style by opening the page again, which loads from the server, rather than calling the API as iOS does. The four flows passed on `minified` and `settings` and `smoke-sign-in` on `debug`, on the build with the review fixes (2026-12-20). Fable reviewed D1 on 2026-12-20 (no blocker) and its six findings are fixed: the delete sheet's keyboard Done no longer deletes; a reload after a change made elsewhere replaces a load still running and says so if it fails (Account no longer sits on "choose a tone" after Coaching Style saved); the stepper's ripple lets go at the end of its range; a delete cut short by its own sign-out keeps the button busy; AI Data Sharing keeps its footer when a refresh fails once the answer is known; and the spec lists dictation and the workout reminders as not yet done. Known flakes, not D1's: the `notifications_loading` golden sometimes records blank locally (restore it; CI is green), and `TodayRepositoryImplTest` "a day observed across midnight" failed once on CI around 23:17 UTC.

### Task 8 (D2): AI provider

- [x] Read `ConnectionSettings.swift` 1–151 again.
- [x] Port `AIProviderSettings` and `AIKeySheet`:
  - States: off, current, none.
  - Coach tools: Supported, Not supported (orange), or Checking.
  - Last problem; Change Key; "Use Khepri's Providers" (destructive).
  - In the sheet: provider picker, a password field for the key, optional model and base URL (blank is sent absent), and Save, disabled until a provider and key are given.
- [x] Tests:
  - the key never reaches `SavedStateHandle` or a log;
  - a refusal keeps the sheet.

Done 2026-12-20 on `feat/phase-3-lane-d2-connections`, with these choices: the calls live in their own `AiProviderRepository` (the settings repository was at detekt's function limit, and the rest of D2 adds more). The base URL field shows only for a provider that requires one (recorded in the spec's "Where Android differs"). The local backend runs without `ENCRYPTION_KEY`, so the `settings` flow checks only the "off" page on the device; the key sheet, Save and removal are covered by unit and screenshot tests against stubs. Fable reviewed Task 8 (2026-12-20); fixed: a refusal's reason shows under the field the server names, with focus there; the sheet holds still while saving (a new `HoldSheet` in `:core:navigation`, which Task 9's token sheet also uses) and ignores the provider rows then; another provider starts without the model in use; a key of spaces keeps Save off; the key field tells autofill it holds nothing to fill or save; the page's reload after a save replaces a load still running and says so if it fails; the spinners are labelled. Not changed, recorded in the spec: the page loads again after a save rather than taking its answer, and the generated request type would print the key in a `toString` that nothing calls. Still to check on a device with Google Password Manager on: no offer to save the key.

### Task 9 (D2): Assistants, Telegram, Calendar

- [x] **Assistants.** Port `AgentConnections` with `AssistantExamples`, `ConnectAssistantSections` (copy URL, copy message, share message with `ACTION_SEND` text, never a key), `NewConnectionSheet` and `TokenSheet` (cannot be dismissed until Copy Token; not kept across process death), plus revoke and `ActivityList`.
  - Port `AssistantSetupTests` (5). The message is always the template at this pin.
  - The guide link is `https://kheprios.com/connect?from=app`.
  - Relative times use the app clock and the app's language.
- [x] **Telegram.**
  - States: not set up, linked (status, bot, last message), not linked.
  - Link: issue the code, then open the deep link when there is one; otherwise show "Send /start CODE".
  - Reload when the app comes back to the front, as iOS's `scenePhase`.
- [x] **Calendar.** Not available, connected (server, status, last problem, Disconnect), or connect (URL and an optional token; Connect, disabled while working).
- [x] Extend the `settings` flow with the agent token step: Connect an Agent → Create → Copy Token → Done.

Done 2026-12-20 on `feat/phase-3-lane-d2-connections`. Agents, Telegram and Calendar each have their own repository (`AgentsRepository` with activity, `TelegramRepository`, `CalendarRepository`), mapped in `ConnectionMappers.kt`; only connecting and revoking an agent emit `DataScope.Profile` (the Assistants page reloads on it), since no other screen shows Telegram or the calendar. Connect an Agent and its token are one sheet (`Sheet.NewAgent(kind)`) whose ViewModel holds the token in memory only; `HoldSheet` keeps it open until Copy Token. The clipboard and share helpers are new in `:core:ui` (`Clipboard.copy(text, sensitive)`, `Context.shareText`). Differences from iOS are in the spec. The `settings` flow now connects an agent, checks Back does not close the token, copies it, reopens the sheet on an empty form, revokes the agent, opens Activity, and checks Telegram is off and the calendar form is on. Known flake, unchanged: in a whole-project `check` under parallel load, a first capture in `feature:settings:ui` (`notifications_loading`, `delete_account`) can come out blank; the module's own verification passes alone, and CI is green.

Fable review of Task 9 (fixed): the new-agent and AI key sheets stay on More when a link opens another tab (`Sheet.staysOnItsTab`); the token and the setup snippet are no longer selectable, since the selection toolbar copies without the sensitive mark, and that mark is now set on every Android version; a reload asked for during a save runs when the save ends (`EditableCard`); Copied shows only once the clipboard has the text; Telegram and Calendar rows are disabled while a write runs (`NavigationRow(enabled)`); TalkBack hears the form turn into the token, "Copied", and which agent a More button belongs to. Left as it is: connecting or revoking an agent emits `DataScope.Profile`, which also reloads the Settings account row (one extra GET).

### Task 10 (D2): Strava

- [x] Read `FitnessSettings.swift` 1–143 and `StravaConnectResult`.
- [x] Status, Sync Now, and Disconnect with its confirmation ("Activities already imported stay in your history.").
- [x] Connect: fetch `authorizeUrl` and open it in the browser (gate 2). The return on `khepri://fitness/strava?...` is parsed by a port of `StravaConnectResult` into its message, then the page reloads. Port its tests if iOS has them.
- [x] Close D2 as Task 7 closes D1: flows, docs, Fable's review, PR, report.

Built with an Auth Tab (`AuthTabIntent`, stable since `androidx.browser` 1.9.0), not a plain Custom Tab: it is Android's counterpart of `ASWebAuthenticationSession`, closes itself on the `khepri` scheme, and falls back to a Custom Tab by itself. The result therefore arrives in one of two ways, through the launcher or as the deep link (`AppDestination.StravaReturn`, `ScreenAsk.StravaReturned`), and both reach the same event. `rememberSignInTab` is in `:core:ui` for Facebook (Lane C). Web links to `/app/fitness/strava` still open Progress.

Fable review of Task 10 (no blocker; fixed): a sign-in address that arrives once the page is left is dropped; Connect waits while its sign-in opens; a Disconnect confirmation brought back after process death waits for a connected status; the sign-in's message shows only while not connected, and one reason at a time; the launcher reads the address through `DeepLinkParser`; the link back keeps a form or a secret More shows (`staysOnItsTab`) and is dropped for another account; a reload overtaken by a save runs again, and a pull during a save spins until that reload ends (`EditableCard`); coming back to the front moves "Last sync" on. New `StravaPageTest` drives Connect and both ways back through the page. Not done: reloading by itself while a sync runs, and a message on a phone with no browser; iOS has neither.

Checked on the emulator (2026-12-22): Connect opens Strava's page in Chrome, asked for by name, over the app; Back returns to the page; Recents keeps the sign-in and the app's icon closes it (recorded in the spec). Still to check by hand: a real Strava sign-in from start to finish, and Connect on a phone with the Strava app.

### Task 11 (D3): Appearance

- [x] `AppearanceStore` (see "As built" for where it lives): per device, kept across sign-out, starting at `System`. The `MainActivity` theme reads it.
- [x] Settings row: a picker with System/Light/Dark that applies at once. The account save runs one at a time, and each sends the choice current when it runs. A failure marks it pending and shows "Saved on this phone, but not to your account: reason" (Android-only copy from iOS's "this iPhone").
- [x] Sync after `/me`:
  - a pending choice is sent and wins;
  - otherwise the account's value is adopted, unless the person chose while the profile loaded;
  - an account that never chose keeps this phone's choice.
- [x] Port `AppearanceSettingTests` (11).

**As built (2026-12-22):**

- `AppearanceChoice` in `:feature:settings:domain` holds iOS `AppModel`'s logic (choose, save, sync). Its port `AppearanceStore` is `AppearanceFlags` in `:app`, over the `device` DataStore beside `ReviewFlags`, not in `:core:datastore`.
- It syncs whenever `SignedInState.account` becomes known. Onboarding at launch does not sync: nobody can open Settings there, and the account is known once the wizard is done.
- An unsent choice names its account (`unsentFor`), so the next person to sign in never gets it.
- `AccountSettingsRepository.accountSettings()` reads the language and the appearance in one call; Task 12's sync uses the same one.
- The domain's `AppearanceSetting` is mapped once, in `AppWindow.kt`, to the theme's `Appearance`, so `:core:designsystem` still depends on nothing.
- `AppCompatDelegate.setDefaultNightMode` is not used: the theme parameter applies without recreating the activity.

### Task 12 (D3): Language and export

- [x] **Language page.**
  - The four tags, each named in itself.
  - Save sends the profile's `locale` and applies the app language. This uses gate 4's default, `LocaleManager` on API 33+ or this build's own copy below it, and the app switches at once.
  - Android-only footer.
- [x] **Language sync after `/me`.** The account's locale is applied if it differs.
- [x] **Language tests.** Port `AppLanguageTests`: apply ignores a tag the app does not ship, and every account language has a translation. Add a `locales_config.xml` test that the four tags are listed.
- [x] **Export.**
  - "Export My Data", then "Preparing…" while it runs.
  - The save destination is chosen first (gate 3). The zip is streamed to the chosen file through `exportAccount`, and an error shows under the row.

As built:

- `LanguageSwitch` is the domain's port and `AppCompatLanguageSwitch` in `:app` the only place that touches AppCompat. `MainActivity` is an `AppCompatActivity` with the dark AppCompat theme.
- `AccountSettingsSync` reads the profile once per sign-in and hands it to `LanguageChoice` and `AppearanceChoice`.
- What the app shows is asked of the resources (`shown_language`, one per translation), so nothing is set, and the activity not recreated, when it already shows the account's language.
- From API 33 the language is set through `LocaleManager`, off the main thread: Android writes it to disk before it answers, and AppCompat sets nothing while no activity is alive.
- `localeFilters` keeps only the app's four languages. With a library's French in the app, a phone set to French, then Spanish, would show English.
- `ExportApi` is hand-written with `@Streaming`: the generated call would hold the whole archive, photos included, in memory.
- Robolectric shares one `Resources` between app and activity under AppCompat, so going back to the phone's own language is proved by the `language` flow on an API 28 emulator, not by a unit test.

### Task 13 (D3): Review successes, then close

- [x] A coach reply that ends well on screen counts as a success (`ThreadViewModel`), as iOS.
- [x] `checkApiLevel` in every plain Kotlin module's `check`: the flows on Android 9 found `LocalDate.ofInstant` (Android 14) in `ReviewPrompter`, which ended the app after a coach reply on an older phone. Lint does not read those modules.
- A saved workout, a logged activity and the first saved workout as a milestone move to Lane B, where those screens are built.
- The presenter that asks Play stays held (gate 5).
- [x] Close D3 (2026-12-22): the flows on API 37 and, for the first time, all 18 on API 28 (`minified`), docs, Fable's review, PR #11.

## Risks recorded now

- **Language on API 28–32 (gate 4's default).** Reading DataStore in `attachBaseContext` is disk I/O on the main thread, which StrictMode reports and the flows fail on. The emulator is API 37, so that path has no device proof. Before Task 12, recommend `appcompat` to the owner. Without it, keep the tag in a `SharedPreferences` read inside an explicit `StrictMode` allowance with a reason, and test on an API 28 AVD.
- **Appearance before the first frame.** The theme must have this phone's choice before anything draws, or a dark-choosing person sees a light flash. Task 11 reads it synchronously at activity creation, the same way.

## Not done in this lane

- Health Connect row and page (Phase 4).
- Dictation in Coaching Style (Phase 4).
- "On this phone" workout reminders (Lane B item 10).
- Body & Goal page (Lane D item 1; the row lands on the placeholder).
- Play review request, Custom Tabs and the export share sheet (owner gates 2, 3 and 5).
- More's crew deep-link handling (`MorePath`, `CrewLinkLanding`) and the unread badge's source (Lane E).

## Done when

- D1, D2 and D3 are merged, with CI green on each.
- Every page has loading, content, failed and (where it lists) empty states, with goldens in dark, font scale 2.0 and pt-PT.
- These iOS tests are ported: `ReviewPrompterTests` (16), `SettingsTests` (3), `AssistantSetupTests` (5), `AppearanceSettingTests` (11), `AppLanguageTests` (the cases that apply).
- The `settings` flow passes on debug and minified.
- The settings rows in `docs/parity-checklist.md` are ticked, or marked with the lane that holds them.
