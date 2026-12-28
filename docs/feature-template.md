# Feature template

How a feature is built, written from the code of Phase 2. Two worked examples:

- `feature/today`: a cached read path (Today and My Day), one write (fasts), a tab root, sheets drawn by the screen.
- `feature/checkins`: an uncached read and write path, a More section and a navigation sheet (`Sheet.CheckInFlow`).

Copy what they do. Where this file and the code disagree, the code wins and this file is fixed.

## 1. Modules

```
feature/<x>/domain   plugins { id("khepri.feature.domain") }   pure Kotlin
feature/<x>/data     plugins { id("khepri.feature.data") }     Android library + Hilt
feature/<x>/ui       plugins { id("khepri.feature.ui") }       Android library + Compose + Hilt + Roborazzi
```

The plugins live in `build-logic/convention/.../FeaturePlugins.kt` and add the fixed edges: domain gets `:core:model` and `:core:common`; data gets its `domain`, `:core:model`, `:core:api`, `:core:network` and Retrofit; ui gets its `domain`, `:core:ui` and `:core:designsystem`. Add the rest per module, as used: data adds `:core:common`, `:core:database` (cached features only); ui adds `:core:common`, `:core:navigation`, `:core:charts`. Test-only: `:core:testing` (domain, ui), `:core:screenshot` (ui), `libs.mockwebserver` (data). A cached data module also tests on Robolectric with Room and Turbine: copy the test block of `feature/today/data/build.gradle.kts` (Robolectric, the vintage engine, androidx test, Room, Turbine). A data module whose tests read the contract goldens adds:

```kotlin
android { sourceSets.getByName("test").resources.srcDir(rootProject.file("core/api/contract/golden")) }
```

`ModuleGraphPlugin` (`assertModuleGraph`, part of `check`) enforces `docs/design.md` 6.1: ui may reach only its own domain and `:core:(model|common|ui|designsystem|navigation|charts|scene3d|speech)`, and no ui reaches any `data`, `:core:api`, `:core:network` or `:core:session` by any path. A new edge that fails here is a design question, not a regex to widen.

Register the three modules in `settings.gradle.kts` (`include(":feature:<x>:domain", ":feature:<x>:data", ":feature:<x>:ui")`) and add `data` and `ui` to `app/build.gradle.kts`. Hilt finds the rest.

Each module has a `README.md`: one line of what the module holds, then a paragraph naming the main types and behaviour, then the spec (`docs/feature-specs/<x>.md`) and the iOS files it ports. Keep it current when the module changes.

Packages, under `com.fernandocorreia.khepri.feature.<x>`:

| Module | Package | Today | Check-ins |
|---|---|---|---|
| domain | `.domain.model` | `Today.kt`, `Day.kt`, `DayTrends.kt` | `CheckInForm.kt`, `SavedCheckIn.kt`, `CheckInReply.kt`, `CheckInStreak.kt` |
| domain | `.domain.repository` | `TodayRepository.kt` | `CheckInRepository.kt` |
| domain | `.domain.usecase` | `ObserveToday`, `RefreshToday`, `ObserveDay`, `RefreshDay`, `LoadDayTrends`, `StartFast`, `StopFast` | `LoadCheckIns`, `LoadCheckInGoals`, `AskForReply`, `SaveTodayCheckIn`, `UpdateCheckIn`, `DeleteCheckIn` |
| data | `.data.remote` | `TodayMappers.kt`, `DayMappers.kt`, `TrendMappers.kt` | `CheckInMappers.kt` |
| data | `.data.local` | `CacheKeys.kt` (its `Snapshot`s) | none (nothing stored) |
| data | `.data.repository` | `TodayRepositoryImpl.kt` | `CheckInRepositoryImpl.kt` |
| data | `.data.di` | `TodayDataModule.kt` | `CheckInsDataModule.kt` |
| ui | `.ui.<screen>` | `today/`: `TodayScreen`, `TodayViewModel`, `TodayUiState`, `TodayEvent`, helpers (`DaySheets`, `TrendsHolder`) | `today/`: `CheckInScreen`, `CheckInViewModel`, `CheckInUiState` (holds `CheckInEffect`), `CheckInEvent`, `CheckInDraftStore`, `CheckInScreenPreviews.kt` |
| ui | `.ui.components` | `StatGrid`, `StalenessLine`, `DateToolbar`, ... | `ScalePicker`, `GoalLink`, `CheckInCelebration`, ... |
| ui | `.ui.<section>` | `myday/`: cards, sheets, `DayFormat.kt`, `TimelineRows.kt` | |
| ui | `.ui.navigation` | `TodayEntries.kt` | `CheckInsEntries.kt` |

## 2. Naming

- Name by role, not type: `AccountSnapshots`, `CacheKeys`, `DaySheets`, `RefreshRounds`, not a Manager or Helper suffix.
- Use cases are verb phrases: `Observe*` returns a `Flow`, `Refresh*` returns `Outcome<Unit>` and only writes the cache, `Load*` returns `Outcome<T>` live, and a write is named for what it does (`StartFast`, `SaveTodayCheckIn`).
- A small screen keeps its `UiState` and `Event` at the top of its ViewModel's file (`nudges/`, `dailypost/`); a larger one gives each its own.
- Screen types: `<Screen>Screen` (stateful, takes the ViewModel), `<Screen>Content` (stateless, takes state and `onEvent`), `<Screen>ViewModel`, `<Screen>UiState`, `<Screen>Event`, `<Screen>Effect`.
- Repository implementations are `internal`; Hilt modules are `internal abstract class <X>DataModule` / `<X>EntriesModule`.
- Test tags are kebab-case and match iOS accessibility identifiers where iOS has one: `today-screen`, `day-card-<kind>`, `fast-start-<hours>`, `check-in-save`, `check-in-sheet`.
- `SavedStateHandle` keys are kebab-case constants: `selected-day`, `open-card`, `check-in-opened`.

## 3. Domain

- Models hold only what this phase's screens read (read the iOS view first). Enums from the server stay open: a value this build does not know maps to a default, never fails the response.
- The repository interface returns `Outcome<T>` or `Flow<Cached<T>?>`; nothing throws. Document what is live and what is stored on the interface (see `TodayRepository`, `CheckInRepository`).
- A read use case is a one-line pass-through with `@Inject constructor`:

```kotlin
class ObserveToday @Inject constructor(private val repository: TodayRepository) {
    operator fun invoke(): Flow<Cached<Today>?> = repository.observeToday()
}
```

### Write use cases

Every write runs through `AccountWrites` and emits its `DataScope` on `DataChangeBus` on `Ok`, and nothing on `Err`. Reads never emit.

```kotlin
class SaveTodayCheckIn @Inject constructor(
    private val repository: CheckInRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(form: CheckInForm): Outcome<SavedCheckIn> =
        writes.run { repository.saveToday(form).also { if (it is Outcome.Ok) bus.changed(DataScope.Day) } }
}
```

`AccountWrites` runs the write on `@AccountScope`: a sheet swiped away or a Back during the save cancels the screen, not the write, so the server's change is still announced and Today does not keep the old value (iOS reloads when any sheet closes). A sign-out cancels it and the caller gets `AppError.SignedOut`. The emit sits inside `run`, so it happens even when the screen is gone. Tests pass `immediateAccountWrites()` from `:core:testing`, or `AccountWrites(scope)` with a test scope to cancel the caller mid-write (`SaveTodayCheckInTest`).

Emit the scope of what changed on the server (a check-in and a fast both change the day: `DataScope.Day`), not of the screen that saved.

## 4. Data

### Mapping

Map every response with `apiCall(map = { it.to<X>() }) { api.call() }`: a mapper that throws becomes `AppError.InvalidResponse`. Never `apiCall { }.map { }`. A write whose answer has a body the screen does not need uses `apiCall(map = {}) { ... }`; a `204` (no body; about 60 operations in the spec, most deletes) uses `apiCallUnit { ... }`, because `apiCall` answers `InvalidResponse` to a missing body. Mappers are `internal fun <X>Dto.to<X>()` in `remote/`. A request is built by a mapper too (`CheckInForm.toRequest()`); never add a request field by hand (the server rejects unknown fields).

APIs come from `ApiServices` in the feature's Hilt module:

```kotlin
@Module @InstallIn(SingletonComponent::class)
internal abstract class CheckInsDataModule {
    @Binds internal abstract fun repository(impl: CheckInRepositoryImpl): CheckInRepository
    internal companion object {
        @Provides internal fun checkInsApi(services: ApiServices): CheckInsApi = services.create()
    }
}
```

An interface another feature provides already (`grep -rn '<X>Api = services' feature`) moves to `SharedApiModule` in `:core:network`: two providers are a duplicate binding, and only building `:app` shows it.

### The uncached repository (check-ins, trends)

Live calls only, no account state, so no `SignOutCleaner` and no `@Singleton`:

```kotlin
internal class CheckInRepositoryImpl @Inject constructor(private val checkInsApi: CheckInsApi, private val goalsApi: GoalsApi) : CheckInRepository {
    override suspend fun checkIns(): Outcome<CheckIns> = apiCall(map = { it.toCheckIns() }) { checkInsApi.listCheckIns() }
}
```

- A `PUT` that overwrites the resource sends every content field, empty or not (`CheckInForm` always sends wins, challenges, notes and tags), or a save from Android erases what another device wrote. Optional scores iOS leaves out stay out.
- An expected refusal becomes a value, not an error: `reply()` maps 403 `ai_consent_required` (`AppError.Refused` with that `code`) and blank text to `Ok(null)`.
- `TodayRepository.trends()` is a live call inside a cached repository: `apiCall(map = { it.toTrends() }) { dayApi.getDayTrends() }`, never written to disk or memory. `TrendsTest` asserts the snapshot table is unchanged after `Ok` and after a failure.

### The cache-then-refresh repository (Today)

Build it on `AccountSnapshots` (`:core:database`), never by hand: it holds the account capture, the account-scope refresh, the write guard, the errors and the memory, and it is the `SignOutCleaner` for all of them. `TodayRepositoryImpl` is the model; it is not `@Singleton` and holds no state:

```kotlin
internal object CacheKeys {
    val TODAY: Snapshot<TodayResponseDto, Today> = Snapshot("today", TodayResponseDto.serializer(), TodayResponseDto::toToday)
    fun day(date: LocalDate): Snapshot<DayResponseDto, Day> = Snapshot("day:$date", DayResponseDto.serializer(), DayResponseDto::toDay)
}

internal class TodayRepositoryImpl @Inject constructor(..., private val snapshots: AccountSnapshots, private val clock: Clock) : TodayRepository {
    override fun observeToday() = snapshots.observe(CacheKeys.TODAY)
    override fun observeDay(date: LocalDate) = snapshots.observe(CacheKeys.day(date)) { it.copy(isToday = date == today) }
    override suspend fun refreshToday() =
        snapshots.refresh(CacheKeys.TODAY, fetch = { apiCall(map = { it.also(TodayResponseDto::toToday) }) { todayApi.getToday() } })
    override suspend fun refreshDay(date: LocalDate) = snapshots.refresh(
        CacheKeys.day(date),
        fetch = { apiCall(map = { it.also(DayResponseDto::toDay) }) { dayApi.getDay(...) } },
        toDisk = { response -> response.forCache().takeIf { date in kept } },
        prune = Prune(CacheKeys.DAY_PREFIX, keptKeys),
        hold = true,
    )
}
```

- A `Snapshot` is a key, the response's serializer and the mapper. The cache stores the response DTO as JSON and maps on read: a row this build cannot decode or map is nothing stored, never a crash.
- `observe(snapshot, onRead)` emits `Cached(value, fetchedAt, refreshError)`: the newer of disk and memory, memory on a tie, and the last refresh failure. Values that depend on the clock are worked out in `onRead` (`Day.isToday`), since a stored day stops being today at midnight.
- `refresh(snapshot, fetch, toDisk, prune, hold)` captures the account, runs on `@AccountScope` (leaving the screen does not cancel it), and writes only while that account is signed in: on disk inside the write transaction, in memory under the lock sign-out takes. A sign-out answers `AppError.SignedOut`, which screens ignore.
- `fetch` maps once inside `apiCall` (`it.also(TodayResponseDto::toToday)`), so a response this build cannot map is never stored.
- `toDisk` returns what goes on disk (stripped, or `null` for nothing); `hold = true` also keeps the full mapped value in memory (a day with its sleep stages). A full or broken disk answers `AppError.Storage` and holds the value in memory, so the screen still shows what the server sent.
- A feature that keeps other account state in a singleton (a map, a `MutableStateFlow`) implements `SignOutCleaner` **and** binds it with `@Binds @IntoSet` in its data module, and adds its class to `HiltGraphTest`'s list: an unbound cleaner compiles and passes detekt, and the next account sees the last one's data.

Never stored on disk: blood pressure, sleep stages and blocks (`DayResponseDto.forCache()` strips them before `putIf`), health samples, trends. Design 6.5 lists them without giving a reason; trends are live as iOS `DayService.trends` is. Sleep stages reach the screen only from memory (`hold = true`, the newer of disk and memory wins, memory on a tie), so they are gone after process death until the next refresh. Trends are never held at all.

## 5. ViewModel

```kotlin
@HiltViewModel
class CheckInViewModel @Inject constructor(
    private val loadCheckIns: LoadCheckIns, ..., private val navigator: Navigator,
    bus: DataChangeBus, clock: Clock, saved: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow(CheckInUiState())
    val state: StateFlow<CheckInUiState> =
        mutableState
            .onStart { launchRefresh(pull = false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), mutableState.value)

    private val effectChannel = Channel<CheckInEffect>(Channel.BUFFERED)
    val effects: Flow<CheckInEffect> = effectChannel.receiveAsFlow()

    init { viewModelScope.launch { bus.reloads(DataScope.Day, DataScope.Goals).collect { ... launchRefresh(pull = false) } } }

    fun onEvent(event: CheckInEvent) { when (event) { ... } }
}
```

- State: a private `MutableStateFlow`, or `combine(...)` of the repository flows and local flows (`TodayViewModel` combines `observeToday()`, the day, errors, `pulling`, `trends.state`, `revealed`, `tick`, `sheets.state`, `minutes`). `STOP_TIMEOUT_MS = 5_000L`.
- `onStart { launchRefresh() }`: `launchRefresh` launches and returns at once, so stored content reaches the screen before the network answers. Never await in `onStart`.
- Inject `Clock` (the app's is `SystemZoneClock`) and use `LocalDate.now(clock)`, `clock.instant()`, `clock.zone`.
- One `onEvent(event)`; events are a `sealed interface <Screen>Event` with a KDoc line on each that is not obvious.
- Nothing stored emits `null` with no error, so the ViewModel keeps the refresh `Outcome`'s failure itself (`todayError`, `dayErrors`); without it an empty screen that failed stays `Loading` forever.
- Failure: a failed refresh with content keeps the content (`Loadable.Content`, staleness through `Cached.refreshError`, or `loadError` beside the content); only an empty screen is `Loadable.Failed`. A failed save is `ActionState.Failed` inline and never blanks the screen. `AppError.SignedOut` shows nothing.
- A screen with more than one concern splits helpers out of the ViewModel to stay under detekt's limits: `DaySheets` (open sheet and the fast write), `TrendsHolder` (live trends), `RefreshRounds`, `CheckInDraftStore`.

### Refresh, two patterns

1. Single flight with one rerun (Today, several sources and writes from other screens): `launchRefresh(rerun: Boolean)` returns if one is running, setting `again = true` only when `rerun` (a bus reload); appear, pull, foreground and tab return join the running round. The round loops `do { ... } while (again)`. A write waiting for its own result waits on `RefreshRounds.awaitAfter(mark)`.
2. Latest wins (check-ins, one source, edits on screen): `refreshing?.cancel()` then launch; a `saves` counter stops a load that started before a save from putting back what the save replaced.

### Bus reloads

Collect `bus.reloads(scopes)` in `init`, never `DataChangeBus.changes`, limited to the scopes the screen shows: check-ins uses `DataScope.Day, DataScope.Goals`. Today passes every `DataScope.entries`, deliberately, as iOS reloads Today on any write.

Own save skips its echo: a screen that reloads by itself after its own save sets `ownEcho = true` before calling the use case and drops the next reload it hears (`if (ownEcho) ownEcho = false else launchRefresh(...)`); on `Err` nothing was announced, so it clears the flag and reloads if a foreign write took it meanwhile.

### Effects

One-shot outcomes (haptics, close a sheet) go through `Channel<Effect>(Channel.BUFFERED)` exposed with `receiveAsFlow()`, collected in the screen with `CollectEffects`. Navigation is not an effect: the ViewModel calls `Navigator` (`open`, `pop`, `close`). A screen with no one-shot outcome (Today) has no channel.

### SavedStateHandle and process death

State that must survive process death goes in the screen's `SavedStateHandle`: the stepped-to day (`selected-day`, ISO string), the open My Day card (`open-card`, by enum ordinal, never by class), the half-filled check-in (`CheckInDraftStore`, stamped with its day and dropped on another day). These survive because a tab stack entry's ViewModel store is saved with the back stack. A `SavedStateHandle` under `ScopedViewModels` (signed-out and consent screens) is not saved across process death. A sheet entry survives only if its route says `survivesProcessDeath`. A restored sheet with nothing kept closes itself: `CheckInDraftStore.revived()` marks the handle on first open, and a revived screen with no form for today sends `CheckInEffect.NothingKept`, which the sheet answers with Done.

## 6. Screen

```kotlin
@Composable
fun CheckInScreen(presentation: CheckInPresentation, modifier: Modifier = Modifier, viewModel: CheckInViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (presentation == CheckInPresentation.Section) {
        ConsumeAsks(pick = { (it as? ScreenAsk.CheckInMood)?.mood }) { viewModel.onEvent(CheckInEvent.PresetMood(it)) }
    }
    CollectEffects(viewModel.effects) { effect -> ... }
    CheckInContent(state, viewModel::onEvent, modifier, presentation)
}
```

- `<Screen>Content(state, onEvent, modifier)` is stateless and is what previews and screenshot tests draw. Composables below it are stateless.
- `Loadable.Loading` / `Failed` (`ErrorState(error, onRetry)`) / `Content` inside `PullToRefreshBox(isRefreshing = content.refreshing)`.
- A tab root that should reload on every start uses `LifecycleStartEffect(viewModel) { viewModel.onEvent(TodayEvent.Reload); onStopOrDispose {} }`.
- A form: the scrolling column takes `imePadding()`; a single-line field uses `ImeAction.Done` to close the keyboard; multi-line fields keep the newline key.
- Previews for loading, content, empty and failed (`CheckInScreenPreviews.kt`, or at the end of the screen file). A screen with no empty state says so in a KDoc on its previews (Today).

### Tab roots, More sections, asks

```kotlin
class TodayEntries @Inject constructor() : EntryInstaller {
    override val roots: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Today to { TodayScreen() })
}
@Module @InstallIn(SingletonComponent::class)
internal abstract class TodayEntriesModule { @Binds @IntoSet abstract fun entries(entries: TodayEntries): EntryInstaller }
```

- A tab root comes from `EntryInstaller.roots`; a More section from `EntryInstaller.sections` (by web name: `check-ins`). Never register `Route.TabRoot` or `Route.Section`; `TabHost` does, and fails fast if two features draw the same one.
- What a feature shows at the top of a tab root another feature draws comes from `EntryInstaller.headers`; the root places it with `TabHeader(tab)`, inside its scrolling rows (the awards card on Progress).
- What a feature draws over the whole signed-in app, in a window of its own, comes from `EntryInstaller.cover`: `MainTabs` tells it whether something else holds the person (a sheet, a full-screen route, the tour, the consent question). One feature at most: the award celebration.
- Other screens register in `EntryProviderScope<Route>.install()` with `screen<T> { ... }`.
- An installer whose tests drive the real registration takes its ViewModel as a lambda: `CheckInsEntries internal constructor(private val model: @Composable () -> CheckInViewModel)` with `@Inject constructor() : this({ hiltViewModel() })`.
- A one-shot ask (`ScreenAsk.ReloadRoot(tab)`, `ScreenAsk.CheckInMood(mood)`) is taken with `ConsumeAsks(pick) { ... }`, which removes it so it runs once. Only the screen meant for it picks it (the check-in section takes `CheckInMood`, the sheet does not).

### Sheets

Two kinds:

1. A navigation sheet: a `Sheet` route in `:core:navigation` (`Sheet.CheckInFlow`), opened with `Navigator.open(AppDestination.CheckInFlow)`, registered with `screen<Sheet.CheckInFlow>(sheetTitle = R.string.check_ins) { ... }`. `screen` puts `BottomSheetSceneStrategy.bottomSheet(paneTitle)` in the entry metadata; the scene opens fully, on `colorScheme.background`, sets `testTagsAsResourceId` (its own window), names itself to TalkBack with the pane title, and on `onRemove` slides away with `hideFully()`. Done sends `Navigator.close(route)`, which pops only if that route is on top, never the screen under it. `Sheet.survivesProcessDeath` is true only for a sheet holding a form, and keeps it on its tab when a link selects another (`NavPlanner.leaveSheets`).
2. A screen-owned sheet (My Day's `DayCardDetailSheet`): a `ModalBottomSheet` driven by state (`open: DayCardKind?`), with `Modifier.semantics { testTagsAsResourceId = true }`. Closed by state, it keeps its last content composed, calls `sheetState.hideFully()`, then lets the content go; reopened while sliding, it calls `show()`.

## 7. Formatting, layout, accessibility

- Locale: `appLocale()` (`:core:ui`, `LocalConfiguration.current.locales[0]`), the app's language, so numbers read as the copy around them ("1,5" in pt-PT). Never `Locale.getDefault()`.
- Numbers: `NumberFormat.getNumberInstance(locale)`; whole numbers group (`wholeNumber`: "2,500"), one decimal is `oneDecimal`.
- Times: `timeOfDay(at, zone)`, iOS `time: .shortened`: the language's own short style from `DateFormat.getBestDateTimePattern` with the device's 24 h setting ("8:15" in es). `clockTime(locale, use24Hour)` is a fixed "HH:mm" / "h:mm a", only for a column of times that must line up (the timeline) and for plain JVM code (the staleness line). Weekdays and dates from the locale.
- Dates and zones: never `LocalDate.now()` or `ZoneId.systemDefault()` in a composable. The ViewModel reads the app `Clock` and passes the date (`TodayUiState.calendarDay`) and the zone in state, re-read on every emission so a device zone change reaches the screen. The screen's `UiState.zone` is the source (`TodayUiState.zone`, `CheckInUiState.zone`; default UTC so previews read the same everywhere); Today also copies it into `DaySheet.zone` and `Staleness.zone` from the same `clock.zone`. Formatters take it as a parameter (`timeOfDay(at, zone)`, `stalenessTime(..., zone, ...)`). Screenshot tests set the device default to Asia/Tokyo, so a screen that reads the device zone changes its goldens. detekt's `UseAppClock` (KDoc lists every call) fails the device zone, the system clock, a `now()` without a clock and the default locale in `feature/**` and `core/ui/**`.
- Text that can be long shrinks before it clips: `ShrinkingText` (material3 `TextAutoSize.StepBased`, down to 60 %; the vitals strip 45 %), ellipsis only below that. A meta that does not fit beside its title moves under it at full size (`FlowRow`).
- Large text: from `LocalDensity.current.fontScale >= 1.5f` grids drop to one column (`StatGrid`, `MyDaySection`, `TrendsSection`), the timeline stacks time above the row, presets go two per row, a field hint moves above the field (`TagsField`). Every screen has a 2.0 golden.
- Accessibility: a tile or card reads as one element (`Modifier.semantics(mergeDescendants = true) {}`, as iOS `.combine`); decorative drawings (rings, gauges) have no semantics; a chart reads its range (`rangeLabel`); a scale is a selectable group whose 48 dp numbers read "Mood, 3 of 5" with their selected state.
- Reduce motion: every animation checks `LocalReduceMotion`.
- Where the helpers live: `appLocale`, `wholeNumber`, `oneDecimal`, `timeOfDay`, `clockTime` (`core/ui/Formats.kt`) and `ShrinkingText` (`core/ui/ShrinkingText.kt`). A feature-local helper a second feature needs moves to `:core:ui` first, in its own commit; never copy it.

## 8. Strings

- Copy comes from the iOS catalogs: `python3 tools/convert_strings.py` writes `core/ui/src/main/res/values*/strings.xml` (never edit those) and names keys through `tools/strings-keys.json`. Use the iOS key's resource (`R.string.check_ins`, `R.string.level_x`) from `com.fernandocorreia.khepri.core.ui.R`.
- Android-only copy goes in `tools/strings-android.json` with en, es, pt-PT and pt-BR (`offline_showing_x`, `of_amount_ml`, `range_x_to_y`, `check_in_scale_value`), then rerun the converter. It reads the iOS working copy unless it is given a path, and an older checkout silently drops every newer string: look at the diff of `values/strings.xml`, and if a line went away, give it a folder with the four catalogs (`CATALOGS` in the script) of the right iOS commit, taken with `git show <commit>:<path>`. That is `f6d0a21` as of 2026-12-24; in general, the one for which `--check` answers 0 before anything is changed. `checkTranslations` fails a missing locale. No em dashes; no hard-coded UI text (`NoHardcodedUiText`).

## 9. Tests

| File | Kind | Covers |
|---|---|---|
| `TodayRepositoryImplTest`, `CheckInRepositoryImplTest`, `TrendsTest` (data) | MockWebServer; a cached repository on Robolectric (JUnit 4) with an in-memory `KhepriDatabase`, an uncached one plain JUnit 5 with `runTest` | path and method; request body keys exactly (`body.keys`, `source = "android"`, no nulls for unset optionals); goldens from `core/api/contract/golden` map; 422 is `FieldValidation`; cache first then refreshed; failed refresh keeps value and sets `refreshError`; nothing stored for never-cached data; a refresh whose account signed out writes nothing; `afterLogout` clears memory |
| `DayMappersTest` (data) | plain | every field the screens read from a golden; unknown open values map |
| `StartFastTest`, `SaveTodayCheckInTest` (domain) | `runTest`, `FakeDataChangeBus` | `Ok` emits the scope once; `Err` emits nothing |
| `TodayViewModelTest`, `CheckInViewModelTest` (ui) | JUnit 5, plain (not `runTest`), `@JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())`, `settle()` = `main.dispatcher.scheduler.runCurrent()` | state transitions, single-flight and reruns, bus reloads, failures keep content, double save sends once, effects, `SavedStateHandle` restore (`afterProcessDeath()` copies the handle) |
| `DayFormatTest`, `StalenessLineTest`, `TimelineRowsTest`, `CheckInSourceTest` (ui) | pure (`CheckInStreakTest` is on Robolectric: it reads string resources) | formatting and presentation logic with iOS's test values |
| `StatGridTest`, `MyDaySectionTest`, `DayTimelineTest`, `CheckInFormTest` (ui) | Robolectric compose, `@Config(qualifiers = "w360dp-h800dp-xhdpi")` | layout at font scale 1.0 and 1.5+, semantics, tags, events sent |
| `CheckInFlowTest`, `DayCardSheetLeavingTest` (ui) | Robolectric, the real `TabHost` and `QueuedNavigator`, the feature's real installer beside a stand-in for the other feature's screen | opening a sheet over a tab, Done, Back, swipe, slide-away, process death, deep links |
| `TodayScreenScreenshotTest`, `MyDayScreenshotTest`, `DayTimelineScreenshotTest`, `CheckInScreenScreenshotTest`, `CheckInSheetChromeScreenshotTest` (ui) | Roborazzi through `ScreenshotHarness`, `@GraphicsMode(GraphicsMode.Mode.NATIVE)` | goldens |

Fakes live in each ui module's `src/test/.../Fakes.kt` (`FakeTodayRepository`, `FakeCheckInRepository`, `FakeNavigator`); `FakeDataChangeBus`, `MainDispatcherExtension` and `immediateAccountWrites()` in `:core:testing`. Two helpers exist in one feature each and are copied until a third needs them: `MovableClock` (`:feature:today:ui` `Fakes.kt`) and `afterProcessDeath()` (`CheckInViewModelTest`).

Screenshot tests: one `shots.show { <Screen>Content(state, onEvent = {}) }` per test, then change `shots.appearance`, `shots.fontScale`, `shots.language` or the `mutableStateOf` state and `shots.capture("<name>")`. A sheet's own window (handle, corners, scrim) needs `shots.captureScreen(name)`; `capture` sees only the first window. Goldens go to `src/test/screenshots/<name>.png`, named `<screen>_<state>` plus `_light`, `_dark`, `_2x`, `_1_3x`, `_pt_pt` or `_end` as needed (`today_content_2x`, `my_day_content_pt_pt_1_3x`). The matrix per screen: loading, content, empty, failed; content also dark, font scale 2.0 and pt-PT; `_end` captures after scrolling to the bottom. Re-record with `./gradlew :<module>:recordRoborazziDebug` only for an intended change.

## 10. Traps

- **A refresh must not overwrite a form.** Split the state into what the server sent and what the user is typing: `CheckInUiState.page` is replaced by every load, `draft` and `editing` never are (`loaded()` copies `page` and `loadError` only). An `onStart` refresh then cannot wipe edits, on return from the background or after process death.
- **`AppError.SignedOut` is not a failure.** A refresh cut by sign-out answers it; filter it out before choosing between content, `Failed` and a staleness line (`TodayViewModel.render`); `ErrorText` would show it as a generic error.
- **One staleness signal per screen, chosen by how it loads.** A cached screen shows `Cached.refreshError` through `StalenessLine` with a `StaleReason` (Offline for `AppError.Network`, Not updated for any other failure, nothing for `AppError.Storage`, Earlier for yesterday's value while it refreshes). An uncached screen with content shows `loadError` above it (check-ins). A section that is never cached and secondary (trends) keeps its last content and says nothing. Never two on one screen.
- **Patience before content.** A screen that loads two sources shows content when both arrive or after `PATIENCE_MS`, whichever comes first (`TodayViewModel.revealed`), so the layout does not jump card by card. A failure ends the wait at once.
- **Midnight.** "Today" is read from the `Clock` at render time, and something must make the screen render again: Today bumps `tick` on each refresh and its minute ticker refreshes when a minute crosses midnight. A screen that shows "today" without one stays on yesterday until reopened.
- **The tab tapped again.** The selected tab's re-tap pops to the root and sends `ScreenAsk.ReloadRoot(tab)`; the root takes it with `ConsumeAsks`, scrolls to the top and refreshes (`TodayReselectTest`). Coming back from another tab is `LifecycleStartEffect`, not the ask.

### Event streams (coach replies)

`replyInConversation` and `resumeConversation` are excluded from the generated client. `CoachStreams` (`:feature:coach:data`) is the model: it builds the `Request` from `@ApiBaseUrl` (`/api/v1/...` through `HttpUrl`, a body from the generated request DTO through `ApiJson`), runs it on `SseClient` (the streaming client: no read timeout; the retry interceptor never retries a POST), decodes each frame by its event name and skips names it does not know, ends the flow after the event the server always sends last (`transformWhile`, stopping after `done`), and turns `SseException` into the feature's own exception carrying the `AppError` (a frame it cannot read is `InvalidResponse`). A stream is cold and belongs to the screen that collects it; cancelling the collection closes the connection. `streamCrewLive` copies this.

### Multipart uploads (coach attachments)

The nine multipart operations are excluded from the generated client. Declare the operation by hand in the data module (`CoachUploadApi`: `@Multipart @POST` on the spec's path, a `MultipartBody.Part` for the spec's field name) and create it through `ApiServices`: its path is in the operation index, so the bearer token and a long read timeout apply as to a generated call. What the person picked is a `PickedFile` (`:core:model`), read through `PickedFiles` (`:core:common`): it names a document, and turns a photo into a JPEG of at most 2400 px in the cache; `release` it once the upload ends. Build the part with `PickedFileBodies.part(field, file)` (`:core:network`), which streams the content and sends the name and type the server reads it by (the extension first); tests replace `PickedFileBodies` with bytes. A photo from the camera is written to an address from `PhotoCaptures` (`:core:common`), read as any photo, then `discard`ed; its provider is `CapturedPhotoProvider`, so no feature needs `FileProvider`. Hold a `BackgroundGrace` around the call.

### A write on a version that may be stale

For a resource every edit replaces with a new version (a training plan), from `feature/training/data`:

- The edit names the version on screen. The network layer answers a `409` as `AppError.Conflict(message, newerVersionJson)`; the data layer decodes that body and answers it as a result marked superseded (`Edited.kt`), not as a failure. A body it cannot read stays a failure.
- The newer version is shown at once with a notice that the change may need doing again. It is never sent again by itself.
- Keep which version gave way to which (`replacedBy`), so a screen opened before an edit still finds its plan.
- One edit at a time: a second one while the first runs is not sent, and the controls are disabled meanwhile.
- A load that began before an edit is dropped, and an edit's answer is dropped when another plan was followed in the meantime.
- What is painted from disk may be old, so the first edit in a process reads the server first.

### No recipe yet

Phase 2 built none of these. The first feature that needs one writes the recipe here and has it reviewed before a second copies it:

- Relational tables and a write outbox (offline writes): only `snapshots` and the one-row `workout_snapshot` exist.
- Paged lists.

## 11. Porting checklist

1. Read the iOS files first (`docs/feature-specs/<x>.md` lists them; `K/khepri/Features/...`) and the contract operations in `core/api/contract/`.
2. Match iOS behaviour and copy. Where Android must differ, or the plan was wrong, record the deviation in the phase plan's "Done (Task N)" note, with the iOS file that says otherwise.
3. Domain and data first, with their tests; then the ViewModel test; then the UI, previews and goldens.
4. Decide per resource: cached (copy `TodayRepositoryImpl`) or live (copy `CheckInRepositoryImpl`); never cache what design 6.5 lists.
5. Each write use case runs through `AccountWrites` and emits its `DataScope`; each screen reloads on only the scopes it shows.
6. Strings from the iOS catalog; Android-only copy in `tools/strings-android.json` in four locales.
7. Update the module READMEs and `docs/parity-checklist.md`.
8. `./gradlew check` green, then a Fable review at the end of the task; fold its findings into the plan's Done note.
