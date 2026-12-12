# Phase 2: Reference Slice Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** one real daily loop (see Today, check in, see Today update) built exactly to the feature template, so every later feature copies a working example.

**Architecture:** the AI consent gate joins `:feature:auth` and the app root. `:core:database` (Room) brings the snapshot cache used by the new `:feature:today` (Today and My Day, read path, cached) and `:feature:checkins` (today's check-in, write path). Writes emit on `DataChangeBus`; screens reload through `bus.reloads(...)`. `:core:charts` wraps Vico for the trends chart. Phase 2 ends by writing `docs/feature-template.md` from the code.

**Tech Stack:** Phase 1's stack plus Room (with KSP) and Vico. Both are new dependencies and need the owner's approval (see "Owner gates").

**Spec:** `docs/design.md` sections 6.3–6.5, 10.1, 10.3, 10.9, 13 (Phase 2). Feature specs: `docs/feature-specs/today.md`, `checkins.md`, `auth.md`. Rows tagged `2` in `docs/parity-checklist.md`. iOS is the source of truth for behaviour and copy (`K/` = `../north-ios-app/khepri`).

**Depends on:** Phase 1 (PR #1). Backend B4 (north-client #179, `android` check-in source) went live in production on 2026-12-03 (`3378f9d3`).

## Owner gates

Ask once, at plan handoff:

1. **Room:** 2.8.5 (`androidx.room`, the plain reading of "Room" in the design; recommended) or Room 3.0.3 (`androidx.room3`, the new line). Task 2's first step compiles a one-entity database against the pinned Kotlin 2.4.21 + KSP 2.3.14 and falls back to the other line if it fails.
2. **Vico 3.3.1** (`com.patrykandpatrick.vico:compose-m3`) for `:core:charts`. Blocks Task 6 only.
3. **B4 promotion**: done 2026-12-03, production runs `3378f9d3`.

Task 1 needs no new dependency.

**Answered 2026-11-26:** Room **3.0.3** (`androidx.room3`), Vico **3.3.1** approved, plan approved as written. If Room 3 fails Task 2's compile check, stop and ask before falling back to 2.8.5.

## Fixed interfaces

```kotlin
// :core:database
@Entity data class CachedSnapshot(val accountId: String, val key: String, val json: String, val fetchedAt: Instant)  // PK (accountId, key)
interface SnapshotDao { fun observe(accountId: String, key: String): Flow<CachedSnapshot?>; suspend fun put(s: CachedSnapshot); suspend fun clearAll() }

// :core:common
data class Cached<T>(val value: T, val fetchedAt: Instant, val refreshError: AppError?)   // refreshError != null → show the staleness line

// feature repositories that cache
fun observeToday(): Flow<Cached<Today>?>          // emits cache first, then the refreshed value
suspend fun refreshToday(): Outcome<Unit>
```

Cache keys: `today`, `day:<yyyy-MM-dd>` (today and yesterday only).

## Global Constraints

- Everything in Phase 1's Global Constraints still holds (ids, SDK levels, `java.time`, catalog-only versions, ktfmt 120, detekt and Lint with no baseline, explicit API in `core/*`, no `!!`, injected dispatchers and `Clock`, four locales, MockWebServer or fakes only).
- Rules in `CLAUDE.md` "Architecture rules" apply verbatim: `apiCall(map = …)`, scope tiers, `SignOutCleaner` for account-bound singleton state, `CollectEffects`, `bus.reloads(...)`.
- Never cached (design 6.5): blood pressure, sleep stages and blocks, health samples, trends. The cache strips `body.bloodPressure`, `sleep.stages` and `sleep.blocks` from `DayResponseDto` before `put`; a sheet that needs them shows them only from a live response.
- Copy comes from the iOS string catalogs through `tools/convert_strings.py`; Android-only copy goes in `tools/strings-android.json` with all four locales.
- Check-ins send `source: "android"`.
- Test tags match iOS accessibility identifiers where iOS has one (`ai-consent-allow`, `ai-consent-decline`), else kebab-case.
- Reduce motion is honoured by every animation added here (`LocalReduceMotion`).
- Every screen: previews and screenshot tests for loading, content, empty and failed, through the shared harness from Task 4.
- Commit after each task; Fable reviews at the end of each task (owner rule).

## Review Focus

- **Yesterday's cache after midnight:** offline at 00:30 with Today cached at 23:10 must not read as today's numbers. The staleness line shows the weekday when `fetchedAt` is not today ("Offline, showing Tue 23:10"). Test in Task 4.
- **Cached JSON that no longer decodes** (a contract pin bump changed a DTO): treated as a miss and the row deleted, never a crash or a stuck spinner. Test in Task 2.
- **Account switch during a refresh:** a refresh started for account A that answers after A signs out writes nothing, and B never sees A's row. Test in Task 3.
- **Declined consent and an AI call:** a 403 `ai_consent_required` reloads consent from the server; the gate shows only if the status comes back `unset`. A declined user's check-in saves with no reply bubble, no error and no gate. Tests in Tasks 1 and 7.
- **Failed or repeated save:** a failed check-in keeps the form filled and Today's content on screen; a double tap on Save sends one request. Test in Task 7.

---

### Task 1: AI consent gate

**Files:**
- Create in `core/common`: `ConsentSignal.kt` (interface + `SharedFlowConsentSignal`).
- Create in `core/network`: `ConsentRefusalInterceptor.kt`; register it in the OkHttp stack after the bearer interceptor.
- Create in `feature/auth/domain`: `model/AiConsent.kt`, `repository/AiConsentRepository.kt`, `usecase/LoadAiConsent.kt`, `DecideAiConsent.kt`, `ObserveAiConsent.kt`.
- Create in `feature/auth/data`: `repository/AiConsentRepositoryImpl.kt`, `remote/AiConsentMappers.kt`; bind in `di/AuthDataModule.kt` (also `@IntoSet SignOutCleaner`).
- Create in `feature/auth/ui`: `consent/AiConsentScreen.kt`, `AiConsentViewModel.kt`, `AiConsentUiState.kt`, `AiConsentDisclosure.kt`.
- Modify: `app/…/MainActivity.kt` (`AppRoot` overlays the gate), `app/…/shell/AppViewModel.kt` (loads consent on entering `SignedIn`/`Onboarding`), `maestro/flows/smoke-sign-in.yaml`.
- Create: `maestro/flows/ai-consent.yaml`.
- Test: `core/network/src/test/…/ConsentRefusalInterceptorTest.kt`, `feature/auth/data/src/test/…/AiConsentRepositoryImplTest.kt`, `feature/auth/ui/src/test/…/AiConsentViewModelTest.kt`, `AiConsentScreenScreenshotTest.kt`, `app/src/test/…/RootContentTest.kt` (gate cases).

**Interfaces:**
- Consumes: generated `AiConsentApi.getAIConsent()`, `setAIConsent(SetAIConsentRequestDto(decision))`, `apiCall(map)`, `SignOutCleaner`, `@ApplicationScope`.
- Produces:

```kotlin
// :core:common
public interface ConsentSignal { public val required: Flow<Unit>; public fun post() }

// feature:auth:domain
enum class ConsentChoice { Unknown, Unanswered, Allowed, Declined }   // status unset/granted/declined; anything else Unknown
data class AiConsent(val choice: ConsentChoice, val recipients: List<String>)
interface AiConsentRepository {
    val consent: StateFlow<AiConsent>            // starts AiConsent(Unknown, emptyList())
    suspend fun load(): Outcome<Unit>            // no call unless choice is Unknown (iOS load())
    suspend fun decide(allow: Boolean): Outcome<Unit>   // PUT decision "granted"/"declined"
    fun reset()                                  // back to Unknown, recipients cleared
}
```

- `ConsentRefusalInterceptor` posts `ConsentSignal` on a 403 whose body (`peekBody`, 16 KiB) has `error.code == "ai_consent_required"`. It never changes the response.
- `AiConsentRepositoryImpl` collects `ConsentSignal.required` on `@ApplicationScope` and runs `reset()` then `load()`; it is a `SignOutCleaner` whose `afterLogout` calls `reset()`.
- The gate shows when the phase is `SignedIn` or `Onboarding` and the choice is `Unanswered`. It covers the tabs, cannot be dismissed with Back, and has its own `testTagsAsResourceId`.
- Read first: `K/khepri/Features/AIConsent/AIConsent.swift`, `AIConsentViews.swift`, `K/khepri/khepriApp.swift` (`RootView.asksAIConsent`, load on phase change, reset on sign-out), `K/khepriTests/AIConsentTests.swift`.

- [x] **Step 1:** `AiConsentRepositoryImplTest` (MockWebServer), the four iOS tests plus three: `unanswered account is asked` (`status: "unset"` → `Unanswered`, recipients kept); `deciding stops the question` (PUT body is exactly `{"decision":"granted"}` → `Allowed`); `a status this build does not know does not ask` (`"paused"` → `Unknown`); `a failed save keeps the question open` (500 → `Err`, still `Unanswered`); `load does nothing once known` (one request for two loads); `a consent refusal reloads and asks only when unset` (signal posted with server `declined` → `Declined`, no gate; with `unset` → `Unanswered`); `sign-out forgets the answer` (`afterLogout` → `Unknown`).
- [x] **Step 2:** `ConsentRefusalInterceptorTest`: 403 with the code posts once; 403 with another code, 403 with no body and 200 do not; the response body is still readable by the caller.
- [x] **Step 3:** `AiConsentViewModelTest`: Allow and Don't Allow call `DecideAiConsent` once each; buttons disabled while saving; a failed save shows the server message (`AppError.description()`) above the buttons and keeps the screen.
- [x] **Step 4:** Implement signal, interceptor, domain, data, ViewModel. Run the three tests; expect PASS.
- [x] **Step 5:** `AiConsentScreen` as iOS: title "Share your data with AI?", `AiConsentDisclosure` (intro, "What is sent", "Who receives it" with the server's recipients, own-provider line), bottom bar with Allow (prominent), Don't Allow, footnote. Strings through `convert_strings.py`.
- [x] **Step 6:** `AppRoot` overlays the gate; `AppViewModel` calls `LoadAiConsent` when the phase becomes `SignedIn` or `Onboarding`. `RootContentTest`: gate shown over `SignedIn` when `Unanswered`; not shown when `Declined`, `Allowed`, `Unknown` or `SignedOut`; Back does not dismiss it.
- [x] **Step 7:** Screenshots: gate light/dark, font scale 2.0, pt-PT, saving, failed save.
- [x] **Step 8:** Maestro. `smoke-sign-in.yaml`: after sign-in, `runFlow` when `ai-consent-allow` is visible, tap it. New `ai-consent.yaml`: sign up a fresh account (`smoke+${Date.now()}@example.com`), assert the gate covers the onboarding screen, tap Don't Allow, assert the gate is gone. Run both against the local backend.
- [x] **Step 9:** `./gradlew check`; commit.

---

Done 2026-11-26. Deviation from Step 8: `ai-consent.yaml` signs in a freshly seeded account rather than signing up in the flow, since a new sign-up lands on the Onboarding placeholder until Phase 4; `maestro/README.md` says to seed one per run. The gate swallows Back in `RootContent` (`:app` has activity-compose), not in the screen.

Fable review of Task 1 (fixed): a consent refusal re-reads the answer without passing through Unknown (`reset() then load()` in the Interfaces above is superseded: a declined account never flickers, and a failed re-read keeps the open question); requests run one at a time so a re-read cannot overwrite a save; the cover takes every touch and hides the app from TalkBack; the answer is re-read on every activity start (iOS reads on `scenePhase == .active`); the screen's ViewModel lives in its own store, cleared when the question leaves; the privacy link survives a phone with no browser.

### Task 2: `:core:database` and the snapshot cache

**Files:**
- Create: `build-logic/convention/…/RoomPlugin.kt` (`khepri.room`: KSP, Room Gradle plugin, schema dir `$projectDir/schemas`, `room.generateKotlin=true`), register it in `build-logic/convention/build.gradle.kts`.
- Create `core/database`: `build.gradle.kts`, `KhepriDatabase.kt` (version 1, `exportSchema = true`), `snapshot/CachedSnapshot.kt`, `SnapshotDao.kt`, `SnapshotCache.kt`, `DatabaseCleaner.kt`, `di/DatabaseModule.kt`, `schemas/` (committed).
- Create in `core/common`: `Cached.kt`.
- Modify: `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`.
- Test: `core/database/src/test/…/SnapshotDaoTest.kt`, `SnapshotCacheTest.kt`, `DatabaseCleanerTest.kt` (Robolectric, in-memory Room).

**Interfaces:**
- Consumes: `SignOutCleaner`, `Clock`, the network `Json` instance (`:core:network`'s qualifier, or move the shared `Json` provider to `:core:common` if `:core:database` must not see `:core:network`; follow design 6.1).
- Produces: the fixed `CachedSnapshot`, `SnapshotDao`, `Cached<T>`, plus:

```kotlin
public class SnapshotCache @Inject constructor(dao: SnapshotDao, json: Json, clock: Clock) {
    public fun <T> observe(accountId: String, key: String, serializer: KSerializer<T>): Flow<StoredValue<T>?>
    public suspend fun <T> put(accountId: String, key: String, value: T, serializer: KSerializer<T>)
    public suspend fun keepOnly(accountId: String, prefix: String, keys: Set<String>)   // prunes day:<date> rows
}
public data class StoredValue<T>(val value: T, val fetchedAt: Instant)
```

- `SnapshotDao` also gets `deleteKey(accountId, key)` and `deleteWithPrefixExcept(accountId, prefix, keep: List<String>)`.
- A row that fails to decode is deleted and observed as `null`.
- `DatabaseCleaner.afterLogout` clears every table for both reasons (only the snapshot table exists in Phase 2).
- Database file `khepri.db`; backup rules already exclude the `database` domain.

- [x] **Step 1:** Add the owner-approved Room line to the catalog and a throwaway one-entity build of `:core:database`; run `./gradlew :core:database:assembleDebug`. If KSP fails against Kotlin 2.4.21, switch to the other approved line and record why in this task's Done notes.
- [x] **Step 2:** `SnapshotDaoTest`: put then observe; same `(account, key)` replaces; another account's row is invisible; `clearAll` empties; `deleteWithPrefixExcept` keeps exactly the listed keys.
- [x] **Step 3:** `SnapshotCacheTest`: round-trips a serializable value with `fetchedAt` from the injected clock; an undecodable row observes `null` and is gone afterwards; `keepOnly("day:", {today, yesterday})` drops older days and touches no other prefix.
- [x] **Step 4:** `DatabaseCleanerTest`: rows are gone after `afterLogout(Explicit)` and after `afterLogout(Unauthorized)`.
- [x] **Step 5:** Implement. Run; expect PASS. Schema JSON committed under `core/database/schemas`.
- [x] **Step 6:** `HiltGraphTest`: `SnapshotCache` resolves; the cleaner set contains `DatabaseCleaner`.
- [x] **Step 7:** `./gradlew check`; commit.

Done 2026-11-26. Room 3.0.3 compiles with KSP 2.3.14 and Kotlin 2.4.21, so the 2.8.5 fallback was not needed. Notes: Room 3 lives in `androidx.room3` and renames `TypeConverter` to `ColumnTypeConverter`; it needs a driver, `AndroidSQLiteDriver` from `androidx.sqlite:sqlite-framework` (the version Room 3 is built against, 2.7.1); `room.generateKotlin` is gone (Kotlin is the only output). The cache gets the API's `Json` through `@WireJson` (in `:core:common`, provided by `:app` as `ApiJson.default`), since `:core:database` may not see `:core:api`. `DatabaseCleaner` calls `clearAllTables()`, so a table added later is emptied too. The prefix delete uses `substr`, not `LIKE`, so `_` and `%` in a prefix are literal.

---

### Task 3: `:feature:today` domain and data, and the account-state guard

**Files:**
- Create `feature/today/domain`: `model/Today.kt`, `model/Day.kt` (and card value types), `repository/TodayRepository.kt`, `usecase/ObserveToday.kt`, `RefreshToday.kt`, `ObserveDay.kt`, `RefreshDay.kt`, `StartFast.kt`, `StopFast.kt`.
- Create `feature/today/data`: `remote/TodayMappers.kt`, `remote/DayMappers.kt`, `local/CacheKeys.kt`, `repository/TodayRepositoryImpl.kt`, `di/TodayDataModule.kt`.
- Create in `build-logic/detekt-rules`: `AccountStateNeedsCleaner.kt`, registered in `KhepriRuleSetProvider`, enabled in the detekt config.
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`.
- Test: `feature/today/data/src/test/…/TodayRepositoryImplTest.kt` (MockWebServer + in-memory Room), `DayMappersTest.kt`, `feature/today/domain/src/test/…/StartFastTest.kt`, `build-logic/detekt-rules/src/test/…/AccountStateNeedsCleanerTest.kt`.

**Interfaces:**
- Consumes: `getToday()`, `getDay(date)`, fasting start/stop operations, `SnapshotCache`, `SignedInState.account`, `@AccountScope`, `DataChangeBus`, `Clock`.
- Produces:

```kotlin
interface TodayRepository {
    fun observeToday(): Flow<Cached<Today>?>
    suspend fun refreshToday(): Outcome<Unit>
    fun observeDay(date: LocalDate): Flow<Cached<Day>?>   // today and yesterday from the cache; other dates in memory only
    suspend fun refreshDay(date: LocalDate): Outcome<Unit>
    suspend fun startFast(hours: Int): Outcome<Unit>
    suspend fun stopFast(): Outcome<Unit>
}
class StartFast(repo: TodayRepository, bus: DataChangeBus) { suspend operator fun invoke(hours: Int): Outcome<Unit> }   // emits DataScope.Day on Ok
```

- Domain models hold what Phase 2 screens read: `Today(briefing, streak, checkedInToday, checkIn: TodayCheckIn?, hydration, sleep, nextStep: NextStep?)`; `Day(date, isToday, now, vitals, food, water, activity, workouts, body (no blood pressure), streak, level, caffeine, nutrients, sleep: DaySleep?, fast: DayFast?, timeline, checkIn)`. Read `K/khepri/Features/Today/TodayView.swift` and `Day/DayViews.swift`, `DayMath.swift` for which fields each card shows; leave out fields only Phase 3 cards read.
- The cache stores the response DTO (generated `@Serializable` types) and maps on read. Before `put`, `DayResponseDto` loses `body.bloodPressure`, `sleep.stages`, `sleep.blocks`.
- `refreshError` comes from an in-memory `MutableStateFlow<Map<String, AppError>>` keyed by cache key, combined with the cached flow; it clears on the next successful refresh. Days other than today and yesterday live in an in-memory map. Both are cleared by the repository's `SignOutCleaner`.
- Refreshes run as `accountScope.async { … }.await()`, capture the account id before the call, and write only if `SignedInState.account` still equals it.
- The repository does not subscribe to the bus; screens reload on `bus.reloads(DataScope.Day)` (CLAUDE.md rule; this supersedes the earlier task-list wording).
- `AccountStateNeedsCleaner`: in main sources, a class annotated `@Singleton` that declares a property initialised with `MutableStateFlow(` or `mutableMapOf(` must implement `SignOutCleaner`, or carry `@Suppress("AccountStateNeedsCleaner")` with a comment saying why the state is not account-bound. Add those suppressions to existing singletons that need them (session, navigation) in this task.

- [x] **Step 1:** `TodayRepositoryImplTest`: `observeToday` emits the cached value first, then the refreshed one; a refresh replaces the row; a failed refresh keeps the cached value and sets `refreshError`, which the next success clears; nothing cached + failure emits `null` and returns `Err`; the stored day JSON has no `bloodPressure`, `stages` or `blocks`; refreshing today keeps only today's and yesterday's `day:` rows; a date three days back is served from memory and never written; a refresh whose account signed out mid-flight writes nothing (MockWebServer delays the body, sign-out happens, the account changes); `afterLogout` clears the in-memory errors and days.
- [x] **Step 2:** `DayMappersTest`: a golden `DayResponse` maps every field Phase 2 reads; unknown open-string values (`bmiCategory`, timeline `kind`) map without failing.
- [x] **Step 3:** `StartFastTest`: Ok emits `DataScope.Day` once; Err emits nothing.
- [x] **Step 4:** `AccountStateNeedsCleanerTest`: flags a `@Singleton` with a `MutableStateFlow` and no cleaner; passes with `SignOutCleaner`; passes a non-singleton; passes with the suppression.
- [x] **Step 5:** Implement. Run; expect PASS. `./gradlew detekt` passes on the whole project.
- [x] **Step 6:** `./gradlew check`; commit.

Done 2026-11-26. Fable's Task 2 review led here: `SessionManager.endSession` now clears `account` just before the `afterLogout` cleaners (not at the top, which would reset navigation under the signed-in screen during the server steps), and `SnapshotCache` has one write, `putIf(stillCurrent, …, prune)`, which checks the account and upserts and prunes inside one write transaction; `clearAllTables` also takes the write lock, so a write lands before the wipe or is dropped. The unguarded `put` and `keepOnly` are gone, and `SnapshotCache` takes `KhepriDatabase`. Deviations: `sleep.stages` and `sleep.blocks` are required fields, so the cache stores them empty rather than absent; `bloodPressure` is absent. A cancelled refresh (sign-out) returns `Err(Unauthorized)` rather than throwing into the caller. A fetched response is mapped before it is stored, so a response this build cannot map is never cached. The data tests read the contract goldens as resources. After Fable's Task 3 review: a cached day's `isToday` is recomputed on read; today is requested without a date (the server picks the day in the profile's zone, as iOS); `observeDay` reads disk and memory and takes the newer, so a flow that crosses midnight keeps updating; the app `Clock` is `SystemZoneClock`, which follows a time zone change; a dropped refresh returns `AppError.SignedOut`, which screens ignore; `AccountStateNeedsCleaner` also catches `var`s, declared `MutableStateFlow`/`MutableMap` types and `by lazy` delegates (`NavigationRegistry` suppressed). Left open: a storage failure in `putIf` propagates out of `refresh` (rare; revisit if it shows). The repository takes `Provider<SignedInState>`, since `SessionManager` holds the cleaner set and a direct injection is a Hilt cycle (`HiltGraphTest` caught it); its in-memory errors and days live in `TodayMemory`, which writes only for the current account under the lock it clears under. `AccountStateNeedsCleaner` needed suppressions on `SessionManager` and `QueuedNavigator` only; the plan's Step 3 test also covers `StopFast`. Tests: 4 in `DayMappersTest` (with Today), 9 in `TodayRepositoryImplTest`, 3 in `StartFastTest`, 5 in `AccountStateNeedsCleanerTest`, and the `SessionManagerTest` ordering case.

---

### Task 4: Today screen and the shared screenshot harness

**Files:**
- Create in `core/testing`: `ScreenshotHarness.kt` (moved from `LoginScreenScreenshotTest`: locale, font scale, appearance, the Light-first Dark workaround, `captureRoboImage` path).
- Modify: `feature/auth/ui/src/test/…/LoginScreenScreenshotTest.kt` and `AiConsentScreenScreenshotTest.kt` to use it (screenshots must not change).
- Create `feature/today/ui`: `today/TodayScreen.kt`, `TodayViewModel.kt`, `TodayUiState.kt`, `TodayEvent.kt`, `components/TodayHeader.kt`, `StatGrid.kt`, `NextStepCard.kt`, `DateToolbar.kt`, `StalenessLine.kt`, `navigation/TodayEntries.kt` (installs the Today tab root).
- Modify: `app/…` (installer registered), `CLAUDE.md` (the `stateIn` line, see Step 3).
- Test: `feature/today/ui/src/test/…/TodayViewModelTest.kt`, `StalenessLineTest.kt`, `TodayScreenScreenshotTest.kt`, `StatGridTest.kt`.

**Interfaces:**
- Consumes: Task 3 use cases, `Navigator`, `DataChangeBus.reloads`, `CollectEffects`, `ScreenAsk.ReloadRoot(AppTab.Today)`, `Loadable`, `Clock`.
- Produces: `TodayUiState(today: Loadable<Today>, day: Loadable<Day>, date: LocalDate, stale: Staleness?)` where `Staleness(fetchedAt: Instant, showDay: Boolean)`; `TodayEvent` = `Refresh`, `PreviousDay`, `NextDay`, `GoToToday`, `OpenNextStep`, `OpenCheckIn`. Task 5 adds the My Day section to this screen.

Phase 2 subset of the column (parity rows tagged 2): date eyebrow and coach briefing; stat grid (streak, check-in, water, sleep); next-step card with the one prominent button; then the My Day section (Task 5). The first-week, recovery, outreach, lighter-day, your-week, fitness-week, goals and news cards, the nudges bell and Quick Add are Phase 3 and are not rendered.

- [x] **Step 1:** `TodayViewModelTest`: content waits for both Today and the day, or 2 s, whichever comes first (`StandardTestDispatcher`, advance 1999 ms → Loading, 2000 ms → Content with the day still `Loading`); a failed refresh with content keeps the content and sets `stale`; nothing cached and failed → `Failed`; `PreviousDay` / `NextDay` / `GoToToday` change `date` and observe that day; `NextDay` is a no-op on today; a `DataScope.Day` change, `ScreenAsk.ReloadRoot(Today)` and returning to the foreground each refresh once.
- [x] **Step 2:** `StalenessLineTest`: `fetchedAt` today → "Offline, showing 23:10"; yesterday → "Offline, showing Tue 23:10" (locale-aware weekday, 24 h or 12 h from the device setting).
- [x] **Step 3:** Implement. State: private `MutableStateFlow`, exposed with `onStart { launchRefresh() }.stateIn(viewModelScope, WhileSubscribed(5_000), initial)` where `launchRefresh` launches and returns at once, so cached content reaches the screen before the network answers. Correct the `CLAUDE.md` line to say "launch, do not await". Run; expect PASS.
- [x] **Step 4:** UI: `PullToRefreshBox`; header; `StatGrid` is two columns, one column at font scale ≥ 1.5 (`StatGridTest` asserts both); next-step card routes its action through `Navigator.open`; date toolbar (previous, next, Today) with the iOS labels. Tags: `today-screen`, `stat-streak`, `stat-check-in`, `stat-water`, `stat-sleep`, `next-step`, `day-previous`, `day-next`, `day-today`, `staleness-line`.
- [x] **Step 5:** Harness: move the setup, migrate the two auth screenshot tests, run `verifyRoborazziDebug` on `:feature:auth:ui`; the images must not change.
- [x] **Step 6:** Today screenshots through the harness: loading, content, empty (new account), failed, stale (yesterday); content also dark, font scale 2.0 and pt-PT.
- [x] **Step 7:** `./gradlew check`; commit.

From the Task 3 review: derive `Staleness.showDay` from `fetchedAt` against `LocalDate.now(clock)`, not from `refreshError` (cold and offline at 00:30, yesterday's Today is otherwise unmarked until the refresh fails); `refreshError` lives in memory only. An error with nothing cached is invisible in the flow, so the ViewModel keeps the refresh `Outcome` for the failed state. `AppError.SignedOut` (a refresh dropped by sign-out) shows nothing. Refreshes of the same key are not deduplicated (bus, foreground and pull can overlap); dedupe in the ViewModel if it shows.

Done (Task 4): the harness lives in a new test-only `:core:screenshot` module, not `:core:testing` (pure Kotlin, used by domain tests); the auth images did not change. `Route.TabRoot` is one route for all tabs, so `TabHost` registers it and draws `EntryInstaller.roots[tab]` (a tab with no root shows `unported` and drops its reload asks); `ScreenAsks` / `LocalScreenAsks` / `ConsumeAsks` in `:core:navigation` deliver asks. Refreshes are single-flight with one trailing rerun; the screen follows today across midnight (selection null = today, re-read on every refresh); a refresh dropped by sign-out with nothing stored stays Loading; Today reloads on every `DataScope`, as iOS reloads on any write. `TodayEvent` adds `Reload` (foreground, re-select; no indicator) beside `Refresh` (pull). `TodayUiState` adds `isToday` and `calendarDay` (the header's date from the app clock, so screenshots are stable); `stale` is the one staleness signal. Next is disabled on today. Copy "Offline, showing %1$s" is Android-only (`tools/strings-android.json`). After Fable's Task 4 review: `Staleness(fetchedAt, offline)` replaces `showDay`; Today from an earlier day is marked ("Showing Wed 23:10") while its refresh runs, and "Offline, showing ..." after a failed one. Only writes ask a running refresh for one more round; an appear, a pull, a foreground return or a tab return joins it, and the screen sends `Reload` on every start (iOS reloads on every selection of Today). Day steps re-read today first, and the state re-renders on every tick, so a screen that crossed midnight turns over. Stat tiles format numbers and the check-in time in the app's language and the device's 24 h setting. Two features drawing one tab root fail fast. Left for Task 5: value shrink instead of a one-line clip, merged tile semantics (iOS `.combine`), a refresh that throws (storage failure) is still uncaught, check on a device that a pull answered without suspending clears its indicator. Owner call: Next is off on today here; iOS steps on to tomorrow.

---

### Task 5: My Day cards and detail sheets

**Files:**
- Create in `feature/today/ui`: `myday/MyDaySection.kt`, `VitalsStrip.kt`, `DayCard.kt` (the shared card), `DayCardKind.kt`, `DayCardDetailSheet.kt`, `BodyCard.kt` (flat image), `DayFormat.kt` (port of the `DayMath` text the cards show).
- Modify: `TodayScreen.kt`, `TodayViewModel.kt` (events `OpenCard(kind)`, `StartFast(hours)`, `StopFast`), `TodayUiState.kt` (`openCard: DayCardKind?`, `fastAction: ActionState`).
- Test: `DayFormatTest.kt`, `TodayViewModelTest.kt` (fast cases), `MyDayScreenshotTest.kt`.

**Interfaces:**
- Consumes: Task 3 `Day`, `StartFast`, `StopFast`; `AppDestination.CheckInFlow`.
- Produces: `enum class DayCardKind { Fast, Food, Water, Activity, Sleep, Workouts, Nutrients, Streak }`, keyed by ordinal for `rememberSaveable` (never by class).
- Read first: `K/khepri/Features/Day/DayViews.swift` (cards, `DayCardDetail` lines 300–420), `DayMath.swift`, `DayStore.swift`.

- [x] **Step 1:** `DayFormatTest`: port the `DayMath` functions the cards and sheets use, with iOS's values (durations, ml, kcal, macro split, caffeine active/limit, fast elapsed and remaining). Values come from `K/khepriTests` where a DayMath test exists.
- [x] **Step 2:** `TodayViewModelTest` additions: `StartFast(16)` calls the use case once and the sheet shows `Running` then closes on Ok; a failed start shows the error inside the sheet and leaves the day on screen; `StopFast` likewise.
- [x] **Step 3:** Implement: vitals strip (energy, daylight, screen time; hidden when all null), eight cards in iOS order, each opening `DayCardDetailSheet` (a `ModalBottomSheet` with its own `testTagsAsResourceId`). The fast sheet offers End the fast or the iOS presets; the streak sheet's Check in opens `AppDestination.CheckInFlow`; the others are read-only. The body card shows the flat body image (3D in Phase 5) with weight and BMI; the body sheet is Phase 3.
- [x] **Step 4:** Run tests; expect PASS. Tags: `day-card-<kind>`, `day-sheet-<kind>`, `fast-start-<hours>`, `fast-stop`.
- [x] **Step 5:** Screenshots: My Day with data, an empty day, each sheet once in light; content in dark and font scale 2.0.
- [ ] **Step 6:** `./gradlew check`; commit. (`check` passes; the commit is the owner's.)

From the Task 3 review: `Day` has no sleep stages or blocks, so the sleep sheet's hypnogram (`DayViews.swift` sleep detail) needs a live call (`sleepDetail(date): Outcome<SleepDetail>` on `TodayRepository`, never cached or held in memory). **Deferred:** Task 5 adds no repository call; the sleep sheet shows the summary only (see below). `Day.isToday` is recomputed on read, so yesterday's cached day never offers End the fast.

Done (Task 5, not committed): cards, sheets and the body card live in `feature/today/ui/.../myday/` (`MyDaySection`, `VitalsStrip`, `DayCard` + `DayCardBodies`, `DayCardKind`, `DayCardDetailSheet` + `DayDetails`, `BodyCard`, `DayRings`, `DayFormat` + `DayNames`, `DayStrings`). `TodayViewModel` takes `StartFast`, `StopFast` and `SavedStateHandle`; `DaySheets` (today package) holds the open card (saved by ordinal under `open-card`) and the fast write, so the ViewModel stays under detekt's function limit. Decisions and deviations:
- Vitals strip: as iOS, always five tiles: caffeine (active mg, gauge total/limit), energy, sunlight, screen, then the first milestone tracker (`Day.milestones`, months since, gauge colour move when due) or else the streak (gauge `streak % 7 / 7`). A vital not sent shows "–" over an empty gauge. Values shrink to 45 % before ellipsizing (iOS 70 %, but five tiles at font scale 2.0 need it); each tile is one merged element.
- Sleep: `DaySleep` carries `stages` and `blocks`; the card draws the hypnogram (32 dp) and the sheet the hypnogram (64 dp) plus minutes per stage in iOS order, as `DayViews`; a manual log draws neither. Quality is gone from the sheet (iOS does not show it) and stays as the card's meta. `DayMath.hypnogram`/`stageRow`/`stageColor`/`stageName`/`stageOrder` are ported in `SleepStages.kt`. This supersedes the `sleepDetail` plan above: the disk copy still has no stages or blocks (design 6.5), but every fetched day is also held in `TodayMemory` (cleared at sign-out; memory wins a `fetchedAt` tie), so the hypnogram shows from the live response and is gone after process death until the next refresh.
- Fast sheet: as iOS, End the fast on today's running fast and the presets (12, 16, 18, 24 h) otherwise, past days included. One rule, `fastControls(day)`, drives the sheet and the ViewModel's guard. A running fast's elapsed minutes and fraction are worked out from `startedAt` and the app clock (`DayFast.at`, re-rendered once a minute while the screen is watched); the phase stays the server's, as iOS (the server's thresholds are 4/12/18 h in `fast.PhaseAt`). iOS has no "remaining" figure, so none was added.
- Next steps into future days, as iOS `step(1)`; stepping onto today follows today again. The stepped-to day is kept in `SavedStateHandle` (`selected-day`, ISO date) beside the open card, so a restored sheet comes back over its day.
- Check in from the streak sheet closes the sheet first, so the check-in is not drawn under it.
- Body card: weight (and kg to goal) and BMI with its category only; no flat figure asset exists, so no image, and no Update body / Add height (the body sheet is Phase 3).
- Cards: one column from font scale 1.5 (equal heights only side by side: intrinsics undersized shrinking text); values shrink (material3 `Text` `autoSize`, down to 60 %) and ellipsize only below that; the title wins the header line and the meta shrinks; each card is one merged, clickable element. Ring and glass drawings have no semantics.
- New icons (`ic_fast`, `ic_food`, `ic_activity`, `ic_workout`, `ic_nutrients`) are Material shapes standing in for iOS's SF Symbols. No new strings: all copy was in the iOS catalog.
- Screenshots: a `ModalBottomSheet` is a second window the harness cannot capture, so `MyDayScreenshotTest` draws each sheet's content (`DayCardDetail`) on the sheet colours; `MyDaySectionTest` drives the real sheet (tags, presets, End, Check in, past day). The Today goldens with content changed because My Day now draws under the next-step card.
- Tests: 14 in `DayFormatTest`, 31 in `TodayViewModelTest`, 7 in `MyDaySectionTest`, 4 in `MyDayScreenshotTest` (28 images), 4 in `DayMappersTest`, 14 in `TodayRepositoryImplTest`.

From Fable's Task 5 review: a failed fast write still reloads the day (iOS `perform`), except one dropped by sign-out. Ok stays Running until the refresh round that read the write has finished (`RefreshRounds` counts the bus's reload asks; a round covers the asks made before it started), then closes the fast sheet if it is still open, so the card never shows the old state and a re-tap cannot hit a 409. A failure is cleared only by closing the fast sheet or by the next write, so one that lands after the sheet was dismissed shows when it is reopened, whatever other sheet opened meanwhile. A card's meta that does not fit beside the title moves under it at full size (a `FlowRow`) instead of shrinking or ellipsizing ("A queimar gordura", "Nível 2" at 1.3). The water sheet groups its target ("of 2,500 ml", Android-only `of_amount_ml`). The preset row is a `FlowRow`, two per row from font scale 1.5, and the preset being started spins in place while every button is off. The food meta rounds half up as iOS `rounded()`. `timeOfDay` takes the zone (`DaySheet.zone`, from the app clock), and the sheet inputs travel as one `DaySheet`. New goldens: My Day at 1.3 and in pt-PT (four-digit numbers, also at 1.3), the fast sheet starting and at 2.0, the sleep sheet tracked (dark) and manual. Inline and file-header comments in the My Day files are gone. Item 9 (the sheet's hide animation) moves to Task 8. Milestones need no cache migration: the cache stores `DayResponseDto`, which already carried `milestones`, so old snapshots decode unchanged.

### Task 6: Day timeline, trends and `:core:charts`

**Files:**
- Create `core/charts`: `build.gradle.kts`, `TrendLineChart.kt` (one Vico line chart themed from `KhepriTheme` tokens), `ChartPreviews.kt`.
- Create in `feature/today` domain/data: `model/DayTrends.kt`, `usecase/LoadDayTrends.kt`, repository `trends(): Outcome<DayTrends>` (never cached).
- Create in `feature/today/ui`: `myday/DayTimeline.kt`, `TrendsSection.kt`.
- Modify: `settings.gradle.kts`, catalog (Vico, owner-approved), `TodayViewModel.kt` (`trends: Loadable<DayTrends>`, loaded with the day, kept on a failed refresh).
- Test: `core/charts/src/test/…/TrendLineChartScreenshotTest.kt`, `feature/today/data/src/test/…/TrendsTest.kt`, `DayTimelineScreenshotTest.kt`.

**Interfaces:**
- Consumes: `getDayTrends()`, `Day.timeline`.
- Produces: `@Composable fun TrendLineChart(points: List<TrendPoint>, rangeLabel: (low: String, high: String) -> String, modifier: Modifier = Modifier, unit: String? = null, color: Color = signal)` with `TrendPoint(at: Instant, value: Double)`; the only chart API later phases use until they need another.
- Read first: `K/khepri/Features/Day/TrendsSection.swift`, the timeline part of `DayViews.swift`.

- [x] **Step 1:** `TrendsTest` (MockWebServer): golden trends map; a failure is `Err` and nothing is written to the database (assert the snapshot table is unchanged).
- [x] **Step 2:** Implement `:core:charts` and the two sections. Timeline rows with an `href` open it through `Navigator.open`; rows without one are not clickable. Trends render only the series the response has.
- [x] **Step 3:** Screenshots: chart light/dark; timeline with five kinds; trends with one and with all series.
- [ ] **Step 4:** `./gradlew check`; commit. (`check` passes; the commit is the owner's.)

Done (Task 6, not committed): Vico 3.4.0 (`com.patrykandpatrick.vico:compose`; the newest stable on Maven Central on 2026-12-02, built against Kotlin 2.4.21 and coroutines 1.11.0 like the catalog; the owner approved 3.3.1). Only `:core:charts` depends on it; the existing module rule already allowed `:feature:today:ui -> :core:charts`. Decisions and deviations:
- `TrendLineChart` takes a `color` after `unit` (default `signal`), since each iOS trend card draws its own colour. It draws through Vico's static-model host (no producer, no animation), scroll and zoom off and zoomed to fit, no axes (iOS hides both), a cubic line (iOS `.monotone`), and a y range from the values' span with 8 % room (iOS `includesZero: false`); one day draws a dot in the middle, none draws nothing. `unit` is read with the range by accessibility ("118–122 mmHg").
- Data: `TodayRepository.trends()` maps through `apiCall(map = …)`; never written to disk or memory (`TrendsTest` checks the snapshot table after Ok and after a failure). A series under a key this build does not know is dropped (the generated enum's `UNKNOWN`), where iOS would fail the whole response. `Day` gains `markers` (the cache stores the DTO, so no migration).
- ViewModel: `TrendsHolder` loads trends beside the day in every refresh round and the round waits for it, as iOS `DayStore.load`; a failure keeps what loaded, a failure with nothing loaded is `Failed` and the section is left out (iOS `try?`), a load dropped by sign-out changes nothing. Trends are not per day (the operation takes no date), and stepping days does not reload them (iOS does, harmlessly). They stay `Loading` until the screen reveals, like the day.
- Timeline: rows, ids and order as iOS `DayMath.timeline` (`TimelineRows.kt`, iOS `DayTests` values). On today the timeline's now (the now row, an open fast's band end and "so far") is the app clock, not when the day was fetched, so it moves with the fast card; past days keep the server's. Rows with an `href` open it through `TodayEvent.OpenLink` → `Navigator.open` (iOS rows are not tappable; the plan asked for it); other rows are not buttons. Each row is one accessibility element (iOS merges only the entry pill). The time column is as wide as its widest time (iOS fixes 40 pt), in the app's language and the device's 24 h setting. Entry titles and details wrap to two lines (iOS one) so font scale 2.0 reads. Kind icons are Material shapes standing in for SF Symbols (new `ic_run`, `ic_mood`, `ic_journal`, `ic_flag`, `ic_coffee`, `ic_pill`, `ic_dot`).
- Trends: cards two by two in the server's order (one column from font scale 1.5), titles, colours, units, decimals and "N readings" / "N days" as iOS; a title that does not fit beside its meta moves the meta under it. A day with several readings (two weigh-ins) keeps its latest on the chart, in the device zone (`chartPoints`). Recent fasts: day ("EEE d MMM" by locale), a bar of hours against the target, hours green when met; the day and hours columns size to their widest entry instead of iOS's 80/44 pt.
- No new strings: every label was in the iOS catalog.
- Tests: 3 in `TrendsTest`, the markers case in `DayMappersTest`, 5 in `TimelineRowsTest` (one is `chartPoints`), 5 new in `TodayViewModelTest` (36), 4 in `DayTimelineTest`, 3 in `DayTimelineScreenshotTest` (12 images: timeline light, dark, 2.0 top and end, pt-PT, empty; trends all light, dark, 2.0 top and end, pt-PT, one series), 2 in `RangeDescriptionTest` and 1 in `TrendLineChartScreenshotTest` (light, dark) in `:core:charts`. Existing goldens did not change: My Day's captures end at the body card.

From Fable's Task 6 review (supersedes "keeps its latest on the chart" and "a cubic line" above; Vico stays on 3.4.0, the current stable): `TrendPoint` carries an `Instant` and the chart's x is hours since the first point with a one-day x step and the zoom pinned to fit, so readings are spaced by time; weight and systolic plot every reading at its instant as iOS (`chartPoints(key, …)`), the daily series (energy, sleep, caffeine) keep one point a day. Vico's cubic, which flattens at every point and drew a steady loss as stairs, is replaced by a Fritsch–Carlson monotone cubic in `:core:charts` (`MonotoneCurve.kt`, a `LineCartesianLayer.Interpolator`). Accessibility reads a localised range ("Range 71.4 to 72.9 kg", Android-only `range_x_to_y`, the noun from iOS's "Range") passed in by the caller as `rangeLabel`. A timeline row is a button only when `DeepLinkParser` maps its href somewhere other than the Today tab: the server sends `/app` for caffeine, supplements and fasts, which read as buttons and did nothing (`TimelineRowKind.Entry.link`). A rule dims when the server marked it passed or, on today, once the live now has reached it (`TimelineRowKind.Marker.passed`, from the same now as the now row). From font scale 1.5 the time sits above each row instead of in a side column (`TimelineRowLayout`), which had taken ~40 % of the width and truncated titles at 2.0. A minute tick that crosses midnight moves the screen to the new day and runs a refresh, so yesterday's timeline does not keep a live now row. `TrendsHolder` lost its dead sign-out guard (`trends()` never returns `SignedOut`). Tests: 5 in `MonotoneCurveTest`, 2 in `RangeDescriptionTest`, 1 in `TrendLineChartScreenshotTest` (now with a steady fall and readings spaced by time), 7 in `TimelineRowsTest` (marker dimming, links, chart points), 5 in `DayTimelineTest` (the `/app` row, the range read aloud), 2 new in `TodayViewModelTest` (38; the sign-out half of the trends test is gone). Changed goldens: `trend_line_chart_light`/`dark`, `day_timeline_2x`/`2x_end`, and every `trends_*` (weight now has two readings on one day).

---

### Task 7: `:feature:checkins` write path

**Files:**
- Create `feature/checkins/domain`: `model/CheckInForm.kt`, `SavedCheckIn.kt`, `CheckInReply.kt`, `repository/CheckInRepository.kt`, `usecase/SaveTodayCheckIn.kt`, `LoadTodayCheckIn.kt`, `AskForReply.kt`, `LoadCheckInGoals.kt`.
- Create `feature/checkins/data`: `remote/CheckInMappers.kt`, `repository/CheckInRepositoryImpl.kt`, `di/CheckInsDataModule.kt`.
- Create `feature/checkins/ui`: `today/CheckInScreen.kt`, `CheckInViewModel.kt`, `CheckInUiState.kt`, `CheckInEvent.kt`, `components/MoodPicker.kt`, `EnergyPicker.kt`, `OptionalScale.kt`, `TagChips.kt`, `GoalLink.kt`, `CheckInCelebration.kt`, `CheckInReplyBubble.kt`, `navigation/CheckInsEntries.kt` (the More › Check-ins section root).
- Test: `feature/checkins/data/src/test/…/CheckInRepositoryImplTest.kt`, `feature/checkins/domain/src/test/…/SaveTodayCheckInTest.kt`, `feature/checkins/ui/src/test/…/CheckInViewModelTest.kt`, `CheckInScreenScreenshotTest.kt`.

**Interfaces:**
- Consumes: `saveTodayCheckIn(CheckInRequestDto)`, `replyToTodayCheckIn()`, the today check-in read and goals list operations iOS uses, `DataChangeBus`, `ScreenAsk.CheckInMood(mood)`.
- Produces:

```kotlin
data class GoalOption(val id: String, val title: String)
data class CheckInForm(val mood: Int, val energy: Int, val stress: Int?, val sleepQuality: Int?, val tags: List<String>, val relatedGoalId: String?, val notes: String?)
interface CheckInRepository {
    suspend fun today(): Outcome<TodayCheckIns>                       // today's check-in (null before one is filed) and the streak
    suspend fun saveToday(form: CheckInForm): Outcome<SavedCheckIn>   // sends source = "android"
    suspend fun reply(): Outcome<CheckInReply?>                       // 403 ai_consent_required → Ok(null)
    suspend fun goals(): Outcome<List<GoalOption>>
}
class SaveTodayCheckIn(repo: CheckInRepository, bus: DataChangeBus) { suspend operator fun invoke(form: CheckInForm): Outcome<SavedCheckIn> }   // emits DataScope.Day on Ok
```

- Read first: `K/khepri/Features/CheckIns/CheckInsScreen.swift`, `CheckInCelebration.swift`, `CheckInPresentation.swift`, `CheckInsService.swift`.

- [x] **Step 1:** `CheckInRepositoryImplTest` (MockWebServer): the request body has exactly the form's keys plus `"source":"android"` (no nulls for unset optionals unless iOS sends them); `RequestSchemaTest` key check passes; 422 maps to `FieldValidation`; reply 200 maps `kind`/`text`; reply 403 with `ai_consent_required` → `Ok(null)`; reply with blank text → `Ok(null)` (iOS `CheckInReplyNote`).
- [x] **Step 2:** `SaveTodayCheckInTest`: Ok emits `DataScope.Day` once; Err emits nothing.
- [x] **Step 3:** `CheckInViewModelTest`: prefills from today's existing check-in; `ScreenAsk.CheckInMood(4)` presets mood 4 and is consumed; Save is disabled until mood and energy are set; a double Save sends one request; a failed save keeps every field, shows the error inline and plays the error haptic; Ok shows the celebration (success haptic) then asks for the reply, showing the pending bubble, then the text or nothing; a declined user (`reply` → `Ok(null)`) sees no bubble and no error.
- [x] **Step 4:** Implement. Run; expect PASS.
- [x] **Step 5:** UI as iOS: mood and energy 1–5, optional stress and sleep quality, tag chips, goal link picker, notes, Save; celebration respects reduce motion. Tags: `check-in-mood-<n>`, `check-in-energy-<n>`, `check-in-save`, `check-in-celebration`, `check-in-reply`.
- [x] **Step 6:** Screenshots: empty form, filled, saving, failed, celebration with reply, celebration pending; dark, font scale 2.0, pt-PT for the filled form.
- [x] **Step 7:** `./gradlew check`; commit.

Done 2026-12-02, committed as 08d0d96. Tests: 10 in `CheckInRepositoryImplTest`, 2 in `SaveTodayCheckInTest`, 2 in `CheckInPresentationTest` (tags, edited), 16 in `CheckInViewModelTest`, 3 in `CheckInFormTest` (selectable groups, 48 dp, goal picker, events), 3 in `CheckInScreenScreenshotTest` (17 images), and a new `TabHostTest` case; previews for loading, empty, failed, saving, summary and both celebration states in `CheckInScreenPreviews.kt`. `ConsumeAsks(CheckInMood)` is tested only at the ViewModel (`PresetMood`); `RequestSchemaTest` covers `CheckInRequest`.

Source: neither the pinned contract nor `origin/main` of north-client knows `android`. The deployed server's `input()` stores anything outside siri/widget/notification/web as `ios`, so `"source":"android"` is accepted (never rejected) and recorded as `ios` until B4 (north-client #179) ships. The summary labels sources as iOS `CheckInSource` does, plus `android` as "Android" (`check_in_source_android`, Android-only, untranslated); an unknown source reads "Elsewhere". Until B4 an Android check-in reads "iPhone". Release gate: B4 must be live before any release (Phase 6 "Done when"); no code change here.

Deviations from the plan or iOS:
- `CheckInForm` also carries `wins` and `challenges`, as non-null strings, and always sends them with `notes`, `tags` and `source`: `PUT /check-ins/today` overwrites every content field, so leaving one out would erase it. Unset stress and sleep quality are omitted, as iOS does.
- Mood and energy start at 3 (iOS `ScalePicker` defaults), so Save is never disabled; the plan's "disabled until set" does not exist on iOS.
- `MoodPicker` and `EnergyPicker` are one `ScalePicker` (Material segmented row, a selectable group, 48 dp numbers). Tags are a comma-separated text field; `TagChips` draws them in the summary. Added `CheckInFormSections.kt` and `CheckInSummary.kt` to keep files under detekt's size limits.
- Only the save that creates today's check-in celebrates and asks for the coach's note (iOS shows the moment from the create response); an edit saves quietly. The note waits at most 8 s; a failure, a timeout, a consent refusal or blank text show nothing. Tapping a written note opens the Coach tab.
- Today's check-in shows as a summary with Edit, as iOS; Edit fills the form and clears the celebration. The week dots and the Earlier list are Phase 3.
- The KhepriEmblem stands in for the mascot in the celebration until the mascot art is ported.
- `EntryInstaller` gained `sections` (More › section id → screen) and `TabHost` draws `Route.Section` from it, falling back to the unported screen; `ErrorState` gained an optional `title` ("Check-ins did not load").
- `SaveTodayCheckIn` emits only `DataScope.Day`. A load that started before a save never undoes it; goals that fail keep the ones shown; a linked goal that is no longer active stays in the picker while editing.
- `check_in_reply_pending` came from the stale iOS catalog entry into `tools/strings-android.json`.

From Fable's Task 7 review (2026-12-02):
- The half-filled form and `editing` survive process death: `CheckInDraftStore` keeps them in the screen's `SavedStateHandle`, which the per-tab store saves with the back stack (the Phase 1 `am kill` check proved this path; `ScopedViewModels` handles are not involved). Each write stamps the day; a form kept on another day is dropped. A save clears it.
- Keyboard: the check-ins column has `imePadding`, and `MainTabs` consumes the scaffold's insets so the padding is only what the keyboard covers beyond the tab bar (by inference, not checked on a device, the top app bar should no longer pad the status bar twice). Tags is the one single-line field: Done closes the keyboard; once the keyboard has risen for it, Check In scrolls into view. The multi-line fields keep the newline key.
- The streak section is ported as iOS draws it: shown only when the headline has words, the moment card inside it, the flame lit while a run is on, the headline and the rest days in hand (`CheckInStreakSection`, `GET /check-ins` now maps `TodayCheckIns(today, streak)`). A save reloads by itself, as iOS `didWrite`, and skips its own bus announcement, so the first save shows the streak after one reload.
- The screen reloads on `DataScope.Day` and `DataScope.Goals` only. A preset mood is ignored once today's check-in exists (iOS), not only while editing.
- Each scale number reads "Mood, 3 of 5" (`check_in_scale_value`, Android-only) with its selected state; the row's unspoken state description is gone. The tags hint is a floating label, a caption above the field from font scale 1.5. `GoalLink`'s menu state is hoisted into `CheckInUiState.goalMenuOpen`.
- Past midnight while editing, the form keeps its words, the button turns to Check In and the save files the new day with its celebration, as iOS.
- Tests: 22 in `CheckInViewModelTest` (real bus path, reload while editing, rollover, process death, goal menu), 4 in `CheckInFormTest` (scale semantics, tags IME), 3 in `CheckInStreakTest` and 1 in `CheckInSourceTest` (iOS values), 4 in `CheckInScreenScreenshotTest` (18 images, adds `check_in_editing_end`), a `TabHostTest` case for two features drawing one section.
- Not checked on a device: `am kill` on this screen (tested at the store and ViewModel level; the Phase 1 emulator check proved the same `SavedStateHandle` path), the keyboard behaviour and the `MainTabs` inset change, which touches every tab.
- Not changed: fields stay editable while a save runs, as iOS. Task 8's sheet will not restore a draft after process death: sheets are never saved.


---

### Task 8: Check-in flow as a sheet

**Files:**
- Modify: `feature/checkins/ui/…/navigation/CheckInsEntries.kt` (install `Sheet.CheckInFlow`), `CheckInScreen.kt` (`presentation: Section | Sheet`; the sheet closes itself after the celebration as iOS does).
- Modify: `feature/today/ui/…/TodayViewModel.kt` (`OpenCheckIn` → `Navigator.open(AppDestination.CheckInFlow)`; the stat-grid check-in tile and the streak sheet use it).
- Test: `feature/checkins/ui/src/test/…/CheckInFlowTest.kt` (Robolectric), `core/navigation` tests unchanged.

**Interfaces:**
- Consumes: Task 7 screen, `Sheet.CheckInFlow` (already in `:core:navigation`), `AppDestination.CheckIn(mood)` → `ScreenAsk.CheckInMood`.
- Produces: nothing new for later tasks.

Carried from Fable's Task 5 review (item 9): the My Day sheet's hide animation, deferred. As the code reads, a sheet closed by state (Done, a saved fast, Check in) leaves composition without `ModalBottomSheet`'s hide animation; look at it with the check-in sheet's presentation.

- [x] **Step 1:** `CheckInFlowTest`: opening `CheckInFlow` from Today shows the sheet over the Today tab; saving shows the celebration in the sheet, which stays up until Done (as iOS; see the Done note); Back closes it without saving; `khepri://check-ins?mood=2` (deep link) opens More › Check-ins with mood 2 preset.
- [x] **Step 2:** Implement. Run; expect PASS. The sheet modifier sets `testTagsAsResourceId`.
- [ ] **Step 3:** `./gradlew check`; commit. (`check` passes; the commit is the owner's.)

Done (Task 8, not committed). Decisions and deviations:
- **Saving does not close the sheet**, a deviation from this plan, not from iOS: `MainTabView` sets `showsCheckInFlow = false` only from the sheet's Done and from the reply bubble (which then opens Coach); no timer or `dismiss()` exists in `Features/CheckIns`. The sheet stays up with the celebration, streak and the coach's note until Done, Back or a swipe; tapping the note leaves for Coach and the sheet goes with the tab (`leaveSheets`). `CheckInFlowTest` asserts this. Task 9's flow taps Done.
- Presentation: `CheckInScreen(presentation: CheckInPresentation)` (`Section` | `Sheet`). The sheet is the same screen with Done (right, as the My Day sheets; iOS puts it left as `cancellationAction`) in place of Back, the top bar with no insets of its own, `paneTitle` "Check-ins" and the tag `check-in-sheet` (the section keeps `check-ins-screen`). Pull to refresh stays, as iOS's `.refreshable` in its sheet: a pull on the form at the top refreshes, and the handle and header drag the sheet down (tested), so dragging the form never throws away what was typed. Deviation from iOS: only the section takes `ScreenAsk.CheckInMood` (iOS lets either screen take `checkInMood`); `AppDestination.CheckIn` always lands on the section, so a sheet being dropped never swallows a nudge's mood. `CheckInsEntries` installs `Sheet.CheckInFlow` and takes the ViewModel as a lambda (Hilt's `@Inject` constructor passes `hiltViewModel()`), so tests drive the real registration.
- Nav sheets (`BottomSheetSceneStrategy`, every `Sheet` route): open fully (`skipPartiallyExpanded`, as an iOS sheet, and Back no longer stops half way), on the screens' background (`colorScheme.background`), and set `testTagsAsResourceId`. Popped by state (Done, any pop), the scene's `onRemove` runs `SheetState.hide()` and `NavDisplay` keeps it composed until that returns, so it slides away; Back and swipe hide first, then pop. Deviation from iOS: a tab switch (the reply bubble) drops it with the tab at once, without the slide, as `TabHost` composes one tab.
- My Day sheets (Task 5 item 9): `DayCardDetailSheet` takes the open card or null and keeps the last card composed while it hides, then lets it go; a card reopened while sliding away is shown again (`show()`).
- Draft: the sheet's half-filled form survives process death. `Sheet.survivesProcessDeath` (true only for `CheckInFlow`) keeps that sheet in the saved stacks; the entry's saved state, and so `CheckInDraftStore`, comes back with it, as Android restores a dialog. Other sheets stay unsaved (iOS restores none; `FirstWeekReview` acts on opening). This replaces Task 7's "the sheet will not restore a draft". Back, swipe or Done drop the form, as iOS.
- Focus: the sheet is its own window, so TalkBack moves into it and reads the pane title. On close Compose keeps the Today window's focused node; `CheckInFlowTest` checks keyboard focus is back on the opener. TalkBack's own return to the opener is not testable off a device.
- Keyboard, by inference from the androidx-main source (not the pinned material3 1.5.0): `ModalBottomSheet` pads its content by `safeDrawing` (the IME included), so the form and Check In stay above the keyboard; the column's own `imePadding` then adds nothing.
- iOS's "closing refreshes the tab under it" (`router.dataChanged()` on close) is not ported: a save already announces `DataScope.Day`, which Today reloads on; a close without a save changed nothing.
- Today's three openers (check-in tile, streak sheet's Check in, `check_in` next step) were already wired in Task 5 and are covered by `TodayViewModelTest`.
- Tests: 7 in `CheckInFlowTest` (over Today with pane title and resource ids, save celebrates and stays until Done, Back without saving with focus back on the opener, a pull on the form refreshes while a swipe on the header closes without saving, the slide-away frame by frame with the screen's ViewModel kept, process death with the form, `khepri://check-ins?mood=2`), a `NavigationStateTest` case (the check-in sheet is saved), a `MyDaySectionTest` case (slides away; reopened mid-slide comes back to its place), and `check_in_sheet_*` goldens (light, celebration light and dark, 2.0) plus two sheet previews. Breaking either the restore flag or `onRemove` fails its test.
- Not checked on a device: the IME inside the sheet window, the slide-away and the restored sheet after `am kill`, TalkBack focus on open and close, and the streak sheet's Check in, where the streak sheet now slides away while the check-in sheet rises, so two sheet windows overlap for a moment (Task 5 relied on the first leaving at once; no test drives both, `CheckInFlowTest` uses a stand-in Today root).

From Fable's Task 8 review:
- Leaving always completes: `SheetState.hide()` throws `CancellationException` when a drag, scrim tap or Back takes the sheet, and `NavDisplay` runs `onRemove()` and the removal in one `LaunchedEffect`, so the scene (and its invisible window over Today) stayed. `hideFully()` (`:core:navigation`, `SheetHiding.kt`) rethrows only if the caller's scope is cancelled, otherwise hides again on the next frame until hidden (material3 1.5.0 has no public snap; a held finger makes `hide()` throw at once, hence the frame wait). The scene's `onRemove` and `DayCardDetailSheet` use it. `DayCardDetailSheet` clears its card after `hideFully()` rather than in a `finally`: a `finally` also runs when the card is reopened mid-slide, which would skip `show()`.
- Item 2: `leaveSheets` keeps a `survivesProcessDeath` sheet (the check-in) on the tab it was opened on, so `khepri://check-ins?mood=2` no longer throws the half-filled form away; it is back, form and all, when Today shows again. Deviation from iOS, where the sheet stays visible over the new tab: `TabHost` composes one tab's stack, and moving the sheet to the new tab would lose its per-tab ViewModel and form. The reply bubble now closes the sheet first, then opens Coach, as iOS.
- Item 3: `NavCommand.Close(route)` / `Navigator.close` pops only if the selected tab's top is that route. The sheet's Done sends `CheckInEvent.Done` (`close(Sheet.CheckInFlow)`); the section's Back still pops. The scene also ignores a dismiss once its removal has started.
- Item 4: `CheckInDraftStore.revived()` marks the screen in its `SavedStateHandle`; a screen back after process death with no form kept for today (saved, never touched, or typed on another day) sends `CheckInEffect.NothingKept`, and the sheet closes itself (the section stays). It may show its slide up and down once; the ViewModel cannot know earlier.
- Item 5: reopening the same sheet mid-slide cancels `onRemove` (`NavDisplay` keeps the hiding instance and skips the new one); the scene then resets its removal flag and calls `show()`.
- Item 6: the pane title travels in the entry metadata (`screen<T>(sheetTitle = ...)`) and the scene sets it on Material's sheet node, replacing "Bottom sheet"; one `PaneTitle` node, asserted.
- Item 7: `ScreenshotHarness.captureScreen` (Roborazzi `captureScreenRoboImage`) draws every window; `check_in_sheet_chrome_light/_dark` show Material's handle and corners through the real `TabHost` (Robolectric has no system bars, so the status bar inset is not in the golden). `DayCardSheetLeavingTest` drives the streak sheet's Check in into a stand-in check-in sheet in the real `TabHost`: the streak sheet goes and one sheet window is left.
- Tests: `BottomSheetSceneTest` (4: a drag mid-slide leaves no window and Today takes taps; a swipe and Back mid-slide pop nothing under; reopen mid-slide comes back up and Back still closes; one pane title), `DayCardSheetLeavingTest` (2), 4 more in `CheckInFlowTest` (11: link leaves the form waiting on Today; reply closes then opens Coach; Done twice keeps the section; saved or untouched sheets do not come back) and the pane-title count, 2 in `NavPlannerTest`, 1 in `NavigationStateTest`, 2 more in `CheckInViewModelTest` (24), and the `CheckInSheetChromeScreenshotTest` golden. With the old `onRemove`/`hide()` the drag and reopen tests fail; the swipe-and-Back test passes either way once `hideFully` is in (the dismiss guard is a backstop).

---

### Task 9: Daily loop on a device

**Files:**
- Create: `maestro/flows/daily-loop.yaml`, `maestro/flows/offline-today.yaml`.
- Modify: `maestro/README.md` (consent step, fake AI provider note: the local backend replies with canned text when no provider key is set, which is enough for the reply bubble), `docs/parity-checklist.md`.

- [x] **Step 1:** `daily-loop.yaml`: sign in (consent handled), Today shows the check-in tile as not done, open the check-in flow, pick mood and energy, save, see the celebration and a reply bubble, tap Done (the sheet stays up after a save, as iOS), sheet closes, Today's check-in tile shows done without a manual refresh.
- [x] **Step 2:** `offline-today.yaml` (or a scripted adb sequence if Maestro cannot toggle the network on API 37): load Today online, `adb shell cmd connectivity airplane-mode enable`, `am kill` the app, relaunch, assert Today's content and `staleness-line`; re-enable the network, pull to refresh, the line disappears.
- [x] **Step 3:** Run both, plus `smoke-sign-in.yaml` and `ai-consent.yaml`, on the `minified` build (R8) and the debug build against the local backend at the pinned SHA. Zero StrictMode lines and no crashes in logcat.
- [x] **Step 4:** Tick the parity rows this phase proves (rows tagged 2 in Root and shell, Today and My Day, Check-ins), each with the flow or test that proves it. (B4 went live before this step, so its row is ticked too.)
- [x] **Step 5:** Commit.

Done (Task 9), on the API 37 emulator against north-client `3378f9d3` (production since 2026-12-03, now the contract pin), debug and `minified`, no StrictMode line, crash or ANR of the app:

- Flows: `daily-loop`, `my-day` (day steps, a fast started and ended, every card's sheet, the streak sheet into the check-in, the tab tapped again), `check-in-draft` (`am kill` with the sheet half filled) and `offline-today`, beside `smoke-sign-in` and `ai-consent`. Shared steps are in `maestro/common`.
- **The canned reply is not enough for the note**, against this plan: with no provider the server answers the check-in reply with 204. `maestro/stub-ai.py` stands in for the model. `maestro/new-account.py` makes the accounts (the seed script files today's check-in, so its account cannot check in), and writes earlier check-ins and a briefing to the local database, as no API can.
- **A cold offline launch showed `Failed`**: design section 4 promised the cached Today, and no task had built it. `Session.onboarded`, sealed with the token, is set once `/me` says onboarding is complete; a launch with it opens at once and checks `/me` behind. A flag, not the profile cache the design named: the phase needs nothing else from `/me`. It also takes the wait for `/me` off every launch.
- Also found on the device: the tab bar had no icons; a failed save's message appeared below the fold; the Today tab tapped again did not go back to the top. All three are fixed with tests, except the icons.
- B4 is live, so "Check-in recorded with source `android`" is ticked: `daily-loop` reads "Android" back from the server.
- What proves each ticked row: `smoke-sign-in` (signed out, every tab drawn); `ai-consent` (AI consent gate); `daily-loop` (header and briefing, stat grid, form, celebration and note, streak headline, rest day and moment card, source, reload after a write); `my-day` (day steps, eight cards and sheets); `offline-today` (offline line, reload on pull); `check-in-draft` (draft after process death: the row asked for a device check, the flow kills the process on the emulator). By test: `TodayReselectTest` and `TodayViewModelTest` (tab tapped again, foreground), the Today goldens at font scale 2.0 (stacked grid), `CheckInViewModelTest`, `CheckInFlowTest` and `DeepLinkParserTest` (mood preset).
- **CI was red from Task 5 to here** while the local gate was green: Linux antialiases curves up to 2 levels in 255 apart from macOS, over Roborazzi's 0.007 colour distance. `ScreenshotHarness` now allows 0.016 per pixel and still no changed pixel beyond it. A task is closed on CI's result, not only the local gate.
- **A full disk crashed the app**: the SQLite exception from storing a refresh went through to `viewModelScope`. It is now `AppError.Storage`; a read that fails is nothing stored and is tried again.
- Parity rows tagged `S` (cards appear together, next step, vitals strip, timeline and trends) stay open: they need a side-by-side look against the iOS app. They are drawn by `my-day`'s screenshots and the goldens.
- Not checked: TalkBack on a real device (focus on opening and closing a sheet).

---

### Task 10: Freeze the template

**Files:**
- Create: `docs/feature-template.md`.
- Modify: `CLAUDE.md` (point at the template; any rule that changed in this phase).

- [x] **Step 1:** Write the template from the code, not from the design: module and package layout (`today` and `checkins` as the examples), naming, the cache-then-refresh repository (`SnapshotCache`, account check, `refreshError`, what is never cached), the uncached repository (`trends`, `reply`), the ViewModel skeleton (private `MutableStateFlow`, `onStart { launchRefresh() }`, `stateIn`, `onEvent`, effects channel, `CollectEffects`, `bus.reloads`), write use cases emitting `DataScope`, entry installers, test file names and what each covers, the screenshot harness call.
- [x] **Step 2:** Check every code path the template names exists (`rg` each symbol); fix the template or the code until they agree.
- [x] **Step 3:** Commit.

Done (Task 10): `docs/feature-template.md` covers modules, naming, domain, data (cached and live), the ViewModel, the screen and navigation (tab roots, sections, asks, sheets), formatting and layout, strings, tests and a porting checklist. Every backticked token was checked by a script: paths with `test -e`, identifiers and kebab strings with `rg -F -w` over the sources (`build/`, `docs/` and `*.md` excluded). The only words not found are name fragments (`<X>DataModule`, `<Screen>UiState`, `Observe*`), golden suffixes, `5_000L` split at its underscore, and `./gradlew`; 44 paths and 458 identifiers or strings checked. Known gap the template states: `StalenessLine`, `StatGrid` and `CheckInSummary` still read `ZoneId.systemDefault()` in a composable (their goldens pin the default zone); new code takes the zone from the app clock through state. `CLAUDE.md` points at the template and gained the sheet, process-death, `SignedOut`, never-cached, formatting and large-text rules.

## Done when

- [x] The daily loop (`daily-loop.yaml`) passes on the emulator against the seeded local backend, on debug and `minified`.
- [x] Offline shows cached Today with the staleness line; a failed check-in save shows inline without blanking either screen.
- [x] `docs/feature-template.md` exists and every symbol it names exists.
- [ ] Parity rows tagged 2 for Root and shell (consent), Today and My Day (except 3D), and Check-ins are ticked. Open: the `S` rows, which need a side-by-side look against the iOS app.
- [x] `./gradlew check` is green locally and in CI (`b6b6ad5`, again after the Fable fixes).
- [x] Fable review of Task 9, Task 10 and the whole phase (2026-12-09), findings fixed below.

### Fable review of Tasks 9, 10 and the phase (2026-12-09)

Fixed:

- **A write died with its screen.** Closing the check-in sheet or the fast sheet mid-save cancelled the request. Writes now run through `AccountWrites` on `@AccountScope`; a sign-out answers `AppError.SignedOut`.
- **The cache plumbing lived in Today.** `AccountSnapshots` in `:core:database` now owns the account check, the disk-or-memory choice and the storage failure; `TodayRepositoryImpl` is a few lines over it. It is the one `SignOutCleaner` for held values, and `HiltGraphTest` lists every cleaner so a missing binding fails.
- **A full disk lost a fresh Today.** It is shown from memory with `AppError.Storage`, and the staleness line names its reason: Offline, Not updated, or nothing for storage (the answer is current). The line reads the app clock's zone.
- **A background `Locked` or `Onboarding` answer reset navigation** (stacks and a half-filled check-in). The account now stays through either when it interrupts an open app; reached at launch, there is still none. Links queued meanwhile land once the app is back.
- **The template** had a 204 recipe that decoded a body, an unguarded `ConsumeAsks`, helpers presented as shared that are internal to `:feature:today:ui`, and no traps. Fixed, with a Traps section and the recipes Phase 2 never built.
- **The flows proved less than the proof list said.** `maestro/run.sh` runs them with a fresh account each, fails StrictMode, crash and ANR lines, checks the second start of the process-death flows, and refuses a build that is not local. `smoke-sign-in`, `daily-loop` and `my-day` assert what they claimed. All six pass on debug and `minified`; the kill flows show two app starts, the others one.
- **Phase 3's plan** now opens with the work before the lanes (shared helpers and a zone lint, seeding inventory, a scripted AI stub, turn-taking on shared files) and states what counts as proof.

Noted, not fixed:

- After a cold offline open, AI consent is read once the network is back (on the next activity start), not while offline; the gate cannot show without the server's answer.
- A full disk at sign-in, when the session cannot be stored, answers `Locked`, as an unreadable Keystore does.
- Roborazzi's colour distance (`com.dropbox.differ` 0.3.0) is Euclidean over RGBA scaled to 0 to 1: 0.016 allows about 4 levels in 255 on one channel, or about 2.3 on each of R, G and B together. A change smaller than that passes unseen.
- The flows assume the emulator's zone and English; `new-account.py` dates past check-ins in `Europe/London`. A different zone near midnight can put a seeded check-in on the wrong day.
- `my-day` asserts the previous day's own data (its timeline), not the next day's: a new account's tomorrow has nothing to tell apart from an empty today.
- `Day.checkIn` (the day's check-in tile) is mapped but not drawn; the `S` pass decides whether iOS shows it in My Day.
