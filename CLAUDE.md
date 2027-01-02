# Khepri Android

Kotlin + Jetpack Compose port of the iOS app in `../north-ios-app/khepri` (abbreviated `K/`). Design: `docs/design.md`. Plans: `docs/plans/`.

## Sources of truth

- Behaviour: the iOS Swift code. Read the file before porting a screen; `docs/feature-specs/<module>.md` lists them.
- Contract: `../north-client/docs/api/openapi.yaml` at the SHA in `core/api/contract.sha` (the newest commit deployed to production), copied into `core/api/contract/` and committed. The local `north-client` checkout may be on a stale branch; read backend code with `git -C ../north-client show origin/main:<path>`.
- Do not trust `../docs/ios/*.md`, `../ARCHITECTURE.md`, or `../.planning/`. They are out of date.
- How a feature is built: `docs/feature-template.md`, written from `feature/today` and `feature/checkins`. Copy it for every new feature; if the code moves on, fix the template.

## Architecture rules

- `feature:x:domain` is pure Kotlin and sees only `:core:model` and `:core:common`.
- `feature:x:ui` never sees `feature:x:data` or `:core:api`.
- No feature depends on another feature. Reach other screens through `Navigator.open(destination)`.
- One immutable `UiState` per screen as `StateFlow`; user intents through one `onEvent`; one-shot outcomes through an `Effect` channel.
- A failed refresh keeps what is on screen. A failed save never blanks the screen.
- Every write use case runs through `AccountWrites` (so a closed sheet does not cancel the save) and emits its `DataScope` on `DataChangeBus` inside it. A write that no other screen shows (memories) emits nothing; the screen reloads itself. A screen never emits from its own load. A `204` is `apiCallUnit`, never `apiCall`.
- Nothing throws across a layer boundary; repositories return `Outcome<T>`. Map a response with `apiCall(map = { it.toX() }) { ... }` so a mapper that throws becomes `InvalidResponse`; never `apiCall { }.map { }`.
- Coroutine scopes: a screen's work on `viewModelScope`; work that outlives a screen but belongs to the account on `@AccountScope` (cancelled at sign-out and at the next sign-in); only sign-out and retry on `@ApplicationScope`.
- Account-bound state held in a singleton (a cache, an in-memory `StateFlow`) registers a `SignOutCleaner` that clears it. Cancelling `@AccountScope` stops work; it does not clear memory.
- A screen collects its `Effect` channel with `CollectEffects` and reloads on `bus.reloads(scope, ...)`, never on raw `DataChangeBus.changes`.
- `UiState` lives in a private `MutableStateFlow` (or is combined from the repository's flows). A screen that loads exposes it with `onStart { launchRefresh() }.stateIn(viewModelScope, WhileSubscribed(5_000), initial)`, where `launchRefresh` launches and returns at once (never await in `onStart`: stored content must reach the screen before the network answers); a form with no load (sign-in) exposes it as is.
- A tab root is drawn by its feature's `EntryInstaller.roots`, never by registering `Route.TabRoot`. A screen takes its `ScreenAsk`s (`ReloadRoot`, payloads) with `ConsumeAsks`.
- What a feature draws outside its screens goes through `EntryInstaller`: `floats` over a tab root (which leaves `FloatClearance` under its last row), `shell` around the whole signed-in app (one feature at most: the quick coach).
- A More section root is drawn by its feature's `EntryInstaller.sections`, never by registering `Route.Section`; a Settings page by `EntryInstaller.settingsPages`, never by registering `Route.SettingsPage`.
- A `Sheet` route is registered with `screen<Sheet.X>(sheetTitle = ...)` (the pane title TalkBack reads). Its Done calls `Navigator.close(route)`, never `pop()`. A sheet closed by state slides away through `hideFully()` before it leaves composition. Only a sheet holding a form sets `survivesProcessDeath`. One holding a secret sets only `staysOnItsTab`: kept when a link opens another tab, never saved.
- State that must survive process death goes in the screen's `SavedStateHandle`: a tab stack entry's is saved with the back stack; one under `ScopedViewModels` (signed-out, consent, onboarding) is not.
- A screen marks what a guided tour step lights up with `Modifier.tourAnchor(step)` (`:core:navigation`); only `GuidedTourHost` in `:app` draws the tour.
- Screens show nothing for `AppError.SignedOut` (a refresh dropped by sign-out).
- Screenshot tests draw through `ScreenshotHarness` (`:core:screenshot`, test-only): one `show` per test, then change settings or state and `capture`; a sheet's own window needs `captureScreen`.

<!-- ui-rules:shared -->

## UI/UX rules

These rules override default template patterns and win over this repo's `DESIGN.md`, except where a rule allows the repo's own choice. Prefer calm, restrained, utility-first interfaces over decorative chrome.

- **Tokens only:** Use semantic design tokens for color, spacing and type. NEVER hardcode hex values, arbitrary paddings or unapproved font weights in components.
- **No starter-kit look:** Do NOT default to purple-pink/blue gradients, Inter/Roboto/Manrope/DM Sans unless configured by this repo, or one corner radius on every element. Define distinct surface, border and interactive radii.
- **Stop boxing everything:** NEVER nest bordered boxes inside bordered cards. Use whitespace, typography and hairline dividers first. Keep thick single-sided colored borders for real alerts and callouts.
- **Cut badge and icon noise:** No decorative tinted pills, static "LIVE" dots, or "NEW"/"BETA"/"AI" chips on headings. No icons in translucent tinted squares on every row or card. No emojis in headings, nav labels or buttons.
- **Typography discipline:** Use sentence case for headings, buttons and tabs. NEVER add tiny all-caps eyebrow labels above headings, monospace fonts on non-developer labels, or bold sans headlines with one italic serif accent word.
- **Tight, specific copy:** Use concrete verbs on buttons ("Save invoice", "Delete account"), never "Submit" or "Continue". No subtitles under obvious nav items, no paragraphs explaining self-evident charts or tables, no strings of `·` separators.
- **No gratuitous gamification:** No confetti, streak shaming, points or celebratory banners unless explicitly requested.
- **Contrast:** At least 4.5:1 for normal text and 3:1 for large text, icons and control borders, in every theme the app has.

Before finishing UI work:

- Confirm no new hardcoded colors, arbitrary spacing or mixed-era APIs.
- Confirm empty, loading, error, offline (mobile) and long-text states exist.
- Confirm icon-only controls have accessibility labels and targets meet the platform minimum.
- Report which states and breakpoints you could not verify visually.

<!-- /ui-rules:shared -->

<!-- ui-rules:android -->

## Android UI rules

- **Native navigation:** Use a navigation bar (3–5 destinations) and this repo's Compose navigation. NEVER put a web-style top-left logo on every screen, hide primary routes in a hamburger menu, or show tutorial tooltips on first tap.
- **Platform fidelity:** Use bottom sheets for mid-flow choices, not top-anchored web modals. Never swallow or block system back, predictive back included.
- **Safe areas and gestures:** Draw edge to edge and respect the system bar, cutout and gesture insets on every scroll container and sticky bar. Inset horizontal carousels and sliders, or yield at the edges, so they do not hijack the back gesture.
- **Ergonomics and targets:** Minimum touch target **48×48 dp**; the drawn icon may be smaller. Keep primary actions in the lower thumb zone. Never put a destructive action where the thumb rests, or a primary action in an unreachable top corner.
- **Font scale:** Use `sp` for text, never fixed heights that clip it at 200% font scale. Use lazy lists for long content, not a `Column` over unbounded lists. Verify the keyboard never covers the focused input or the submit button.
- **True dark mode:** Do NOT invert the light palette. Use stepped dark gray surfaces, not pure `#000` everywhere, and lower accent saturation.
- **Offline states:** Never answer a dropped connection with a generic "Something went wrong". Show an offline indicator, keep cached content, and offer an explicit retry.
- **Single framework era:** Match the repo's API generation. NEVER mix deprecated and current patterns, such as `LiveData` with `StateFlow`, or Material 2 with Material 3 components.

<!-- /ui-rules:android -->

## Handoff

Any laptop or session must be able to continue from GitHub alone. Nothing may depend on resuming an old chat.

**When you start:** run `git fetch`, read `docs/BACKLOG.md` (what is left, taken and next) and `docs/HANDOFF.md`, then look for work that is not on `main` yet: `gh pr list` (drafts are included) and `git branch -r --sort=-committerdate | head`. For work on a branch, that branch's `docs/HANDOFF.md` is newer than the one on `main`.

**While you work:**

- Push your branch after each finished step, and update your section of `docs/HANDOFF.md` in the same push. Do not leave it for the end: a session can stop without warning.
- Open a draft pull request at the first push, so the next session finds the branch.
- You may push your own feature branch and open its draft pull request without asking (owner, 2026-12-29). That covers nothing else: never force-push, never push to `main`, and ask before you merge, release or deploy.
- Unfinished work is pushed too. Say in the handoff what is unfinished and which tests did not run.
- Edit only your own section. Remove it once the work is merged and nothing is left.
- This repo is public: no secrets, personal details or private infrastructure.

**Android parity:** `docs/parity-checklist.md` lists what the iPhone app does. Tick a row only when a named test or flow asserts it, or a recorded side-by-side check with the iPhone passed. A change to the iPhone app that someone would notice adds a row or opens one again. The iPhone app is in `north-ios`, so compare with its `main` before you call a module done.

## Traps

- The server rejects unknown request fields. Never add a field to a request type by hand.
- Dates are RFC 3339 with or without fractional seconds. Use `java.time` types and the shared `Instant` serializer (writes millisecond precision).
- A 401 signs the user out only if a token was sent. An unreadable token stops the request and does not sign out.
- Only GET and HEAD are retried, once. Never retry writes or event streams.
- Push category strings (`CHECKIN`, `COACH_LIGHTER`, `COACH_MISSED`, `COACH_FIRST_WEEK`, `CREW_MESSAGE`) must match the server exactly: the first four are `nudges.Category*` constants in `internal/nudges/nudges.go`; `CREW_MESSAGE` is a literal in `internal/crews/push.go`.
- Never add a value to an existing response enum in the spec: shipped iOS builds fail the whole response. Deploy the backend before the client.
- Infrastructure changes go only in `../../../platform/infra` (the `LuminaVaultInfra` repo); merging there deploys.
- No paid speech API. Use on-device recognition or the backend's `/voice/transcribe`.
- Tests never use a real API key; use stub servers.
- Room is Room 3 (`androidx.room3`): `ColumnTypeConverter`, not `TypeConverter`, and a driver is required (`AndroidSQLiteDriver`). Every table holds account data; `DatabaseCleaner` empties them all at sign-out.
- `SignedInState.account` stays set through a `Locked` or `Onboarding` that interrupts an open app (stacks, drafts and cached screens survive it); it is null at sign-out and in those phases when reached at launch.
- A cached repository is built on `AccountSnapshots`, which captures `SignedInState.account` before the call and writes only if it is unchanged: on disk through `SnapshotCache.putIf` (checked inside the write transaction), in memory under the lock its `SignOutCleaner` clears under. Sign-out clears `account` before the cleaners run. A `SignOutCleaner` takes `Provider<SignedInState>`: the session holds the cleaner set, so a direct injection is a Hilt cycle.
- A ViewModel test that relies on `stateIn` or `viewModelScope.launch` runs as a plain test, not inside `runTest`: under `runTest` the test Main queues those launches and they never run before the assertions.
- While the guided tour runs, the tabs are out of the accessibility tree, so Maestro cannot see them either: a flow runs `maestro/common/skip-tour.yaml` before it looks for anything on the tabs. Every flow starts from a cleared app, so the tour is always there the first time.
- `SnapshotCache.putIf` throws `SQLException` on a full disk: a repository answers `AppError.Storage`.
- R8: an endpoint interface whose every call is still unreachable (wired ahead of its screen) loses its Retrofit annotations and is treated as never instantiated, so injecting it throws `ClassCastException` in `minified` only. `app/proguard-rules.pro` keeps every `core.api.endpoint` interface; do not drop that rule.
- Never on disk (design 6.5): blood pressure, sleep stages and blocks (`DayResponseDto.forCache()` strips them), health samples, trends. Map a response before `putIf`, so one this build cannot map is never cached.

## Code style

- Spotless + ktfmt, width 120, indent 4. detekt with Compose rules, zero issues, no baseline. Android Lint warnings are errors.
- Name by role, not type. Document public declarations whose behaviour is not obvious from the name; no other comments.
- No `!!`. No `GlobalScope`. Inject dispatchers. `collectAsStateWithLifecycle` in screens.
- Composables below screen level are stateless. Every screen has previews and screenshot tests for loading, content, empty and failed, and goldens in dark, font scale 2.0 and pt-PT.
- Numbers and times follow the app's language (`LocalConfiguration.current.locales[0]`) and the device's 24 h setting (`DateFormat.is24HourFormat`). Dates and zones come from the injected `Clock` through state, never `LocalDate.now()`, `ZoneId.systemDefault()`, `Clock.systemDefaultZone()` or `Locale.getDefault()`; detekt's `UseAppClock` fails these and the other device reads in its KDoc in `feature/**` and `core/ui/**`. Times read as iOS `time: .shortened` through `timeOfDay(at, zone)`. Shared formatters (`appLocale`, `wholeNumber`, `oneDecimal`, `timeOfDay`, `clockTime`, `ShrinkingText`) live in `:core:ui`.
- Text shrinks (`TextAutoSize`) before it ellipsizes; from font scale 1.5 grids drop to one column. A tile or card reads as one element (`mergeDescendants`).
- Strings in en, es, pt-PT and pt-BR; a missing translation fails the build. No em dashes in copy.
- No version outside the version catalog. Look up the current stable version when adding a dependency, and vet it first.
- Test tags are kebab-case (`coach-orb`, `rest-countdown`).

## Commands

- `./gradlew check` runs everything CI runs, including `checkTranslations`, the `tools/` tests, Roborazzi verification, `buildHealth` and `verifyReleaseManifest`. CI runs on Linux and can still differ (screenshots): check `gh run list --branch <branch>` before calling a task done.
- `./gradlew syncContract [--check]` copies the spec, medals and golden fixtures at `core/api/contract.sha` from `../north-client`; `--check` fails if the committed copies differ.
- `./gradlew :<module>:recordRoborazziDebug` re-records a module's screenshots after an intended visual change.
- `./gradlew :app:assembleDebug`, `:app:assembleMinified` (release code under R8, debug-signed, local backend) and `:app:assembleRelease`.
- `maestro/run.sh <debug|minified> <flow>...`: the device flows against a local backend at the pinned SHA (setup in `maestro/README.md`), on `debug` and `minified` before a phase closes. Never with real credentials or production.
- `python3 tools/convert_strings.py [--check]` regenerates `core/ui` strings from the iOS catalogs. Never edit the generated `strings.xml`; Android-only copy goes in `tools/strings-android.json`.
- `python3 tools/sync_theme.py` copies colours from the iOS asset catalog; `python3 tools/emblem_to_vector.py` regenerates the emblem drawables from the web's SVGs, and with `--launcher <kit>/android` the launcher icon's layers from the brand kit (`marketing/assets/rumosol-orbit-kit` in the workspace).

## Known limitations

- A launch with no connection opens on what is stored only for an account the server once said finished onboarding, or whose wizard answers this app has sent (`Session.onboarded`, sealed with the token); `/me` is checked behind it. Any other launch waits for `/me` and shows `Failed` (Try Again, Sign Out).
- An explicit sign-out gives the server steps (push unregister, logout) 5 s, then signs out locally; on a dead network the token stays valid on the server until it expires. iOS waits for the request instead.
- Local builds (`debug`, `minified`) need `ACCESS_LOCAL_NETWORK` granted on API 37+ to reach `10.0.2.2`; without it calls time out silently.
