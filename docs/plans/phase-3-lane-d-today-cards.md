# Phase 3, Lane D: Today's Missing Cards and the Body Sheet Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The first week with its review, the coach's outreach, the lighter day, recovery, goals and news on Today, and the body sheet under My Day, at iOS parity.

**Architecture:** All of it belongs to `:feature:today`. One repository reads and answers the five live cards; one holder in `TodayViewModel` keeps them, shows them together and runs their writes. Goals come from the Today snapshot already stored. The review and the body are navigation sheets with their own ViewModels.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated interfaces), Maestro. No new dependency.

**Spec:** `docs/feature-specs/today.md`; `K/khepri/Features/Today/{TodayScreen,TodayView,FirstWeekCard,FirstWeekReview,LighterDayCard,OutreachCard,NewsSection}.swift`, `K/khepri/Features/Day/DaySheets.swift` (`BodySheet`), the body card in `DayViews.swift` and the recovery card in `RecoveryViews.swift`, read at iOS `cba9b46`. Server: `internal/{firstweek,outreach,lighterday,news,soreness,health,settings,insights}` at the contract's pin.

Branch `feat/phase-3-lane-d-today-cards`, from `main`.

## Global Constraints

- Everything in the repo's `CLAUDE.md`.
- **Do not run `tools/convert_strings.py`.** The iOS catalogs on `main` now say Rumosol, so it would bring the rename into this branch and change resource names. Every string needed is already in `core/ui`; this lane adds none.
- Recovery, blood pressure, outreach, the lighter day, the first week and news are never written to disk. `DayResponseDto.forCache()` keeps removing blood pressure.
- `trigger`, `action`, `status`, `source`, `category` and `region` are open strings. One this build does not know never fails the response.
- Body writes go to the server's today, whatever day Today is showing.
- Ranges: target weight 20 to 400 kg or empty; systolic 60 to 260; diastolic 30 to 160 and lower than systolic.

## Decisions

1. **The five live cards appear together**: when all have answered, or 2 s after the first read began. Later ones join as they arrive. The stored page does not wait for them, so a cold start stays as fast as now. iOS stores nothing and holds only the cards too.
2. **A failed read keeps a card; an empty answer removes it.** On a new day the old day's cards go before the read.
3. **An answer is shown from the write's own response**, and it cancels a read that began before it.
4. **One write at a time on a card.** The other cards stay usable.
5. **An outreach answered elsewhere** (409) says so and is read again, as iOS.
6. **The lighter day hides while the outreach covers recovery** (`trigger == "low_recovery"`), as iOS.
7. **Only the server's `reason` explains a low morning.** iOS also words the raw numbers, for servers older than the one deployed.
8. **Shared pieces move, they are not copied.** `UsualState`, `Recovery` and `RecoverySignal` go to `:core:model`; `UsualText`, `InlineIcon`, `healthIcon` and `categoryName` go to `:core:ui`. The 12-line `InsightsRecoveryDto` mapper is repeated in Today's data module: no core module should know that response.
9. **The body sheet reads today for itself**, as Quick Add does, and stays open after a save.
10. **Left out:**
    - The fitness-week card. It opens the Fitness screen (Lane C item 7) and reads Health Connect (Phase 4, Track H). It lands with them.
    - The 3D figure, the soreness strip and a tap on a muscle (Phase 5).
    - "Recently". iOS shows it only while the day is loading; here the stored day or its error is there instead.
    - The answer buttons on push notifications (Phase 4).
    - The body sheet opened on a chosen region. On iOS only the figure and the strip do that (Phase 5).

## Review Focus

- A read that began before an answer lands after it: the answer stays (Task 2, `a read that began before an answer does not undo it`).
- Midnight passes with Today open and no network: yesterday's message and offer are gone, not answerable (Task 2, `a new day drops the old day's cards`).
- Done or an answer tapped twice on a slow connection: one request (Task 2, `a double tap answers once`).
- The review rotated or opened again: the week is finished once, and a refusal shows the review already written (Task 3, `rotating finishes once`, `a refused finish falls back to the stored review`).
- Soreness changed while Today shows another day: the sheet lists and changes today (Task 5, `the sheet is about today, not the day on screen`).

---

### Task 1: The data

**Files:**
- Create: domain `model/TodayCards.kt`, `model/BodyEntry.kt`, `repository/{TodayCardsRepository,BodyRepository}.kt`, `usecase/{TodayCardReads,TodayCardWrites,LogBody}.kt`; data `remote/CardMappers.kt`, `repository/{TodayCardsRepositoryImpl,BodyRepositoryImpl}.kt`
- Modify: domain `model/{Today,Day}.kt`; data `remote/{TodayMappers,DayMappers}.kt`, `di/TodayDataModule.kt`; `core/network` `di/SharedApiModule.kt`; `feature/{progress,settings}/data` `di/*DataModule.kt`; `core/model`; `feature/progress/{domain,data,ui}` imports
- Test: data `TodayCardsRepositoryTest.kt`, `BodyRepositoryTest.kt`, `DayMappersTest.kt`, `TodayRepositoryImplTest.kt`; domain `FirstWeekTest.kt`, `CardWritesTest.kt`

**Interfaces produced:**
- `FirstWeek(status: String, day: Int, totalDays: Int, days: List<FirstWeekDay>, doneToday: Boolean, doneCount: Int, action: String?, review: FirstWeekReview?)` with `isUnderWay`, `reviewReady`, `isOver`, `showsCard`, `threeForThree`; `FirstWeekDay(day: Int, done: Boolean)`; `FirstWeekReview(text: String, daysDone: Int)`
- `Outreach(id: String, trigger: String, body: String, actions: List<String>, outcome: String?)` with `coversRecovery`
- `LighterDay(offered: Boolean, session: String?, reason: String?, lighter: Boolean, byCoach: Boolean)`
- `Headline(title: String, source: String, url: String)`
- `TodayGoal(id: String, title: String, category: String, progress: Int?, milestonesDone: Int, milestonesTotal: Int)`; `Today.goals: List<TodayGoal>`
- `SoreArea(region: String, severity: Int)`, `BloodPressure(systolic: Int, diastolic: Int)`; `Body.soreness: List<SoreArea>`, `Body.bloodPressure: BloodPressure?`
- `sealed interface BodyEntry`: `Sore(region: String, severity: Int)`, `ClearSore(region: String)`, `TargetWeight(kg: Double?)`, `Pressure(systolic: Int, diastolic: Int)`
- `TodayCardsRepository`: `firstWeek()`, `markDayDone()`, `finishWeek(): Outcome<FirstWeek>`; `outreach(): Outcome<Outreach?>`, `answer(id: String, action: String): Outcome<Outreach>`; `lighterDay()`, `chooseLighter(lighter: Boolean): Outcome<LighterDay>`; `recovery(): Outcome<Recovery?>`; `news(): Outcome<List<Headline>>`. All suspend.
- `BodyRepository`: `suspend fun log(entry: BodyEntry): Outcome<Unit>`
- `TodayCardReads` has the five reads by the same names; `MarkFirstWeekDay()`, `FinishFirstWeek()`, `AnswerOutreach(id, action)`, `ChooseLighterDay(lighter)`, `LogBody(entry)` are `suspend operator fun invoke`.

Rules: `isUnderWay` = `status == "active" && day in 1..totalDays`; `reviewReady` = `active && day >= totalDays`; `isOver` = `active && day > totalDays`; `showsCard` = `isUnderWay || reviewReady`; `threeForThree` = `day == 3` with days 1, 2 and 3 done.

- [ ] Port the first-week model tests of `FirstWeekTests.swift`: `only days one to seven of a running week show`, `the review is ready from day seven while the week runs`, `three for three only on day three with every day done`.
- [ ] Failing repository tests against the goldens and a stub server:
  - `first_week_active` is day 3 of 7 with 2 done and `doneToday`; `first_week_none` shows no card; `first_week_finished` has the review with 5 days done.
  - `outreach_open` offers `["today", "let_go"]`; `outreach_answered` offers nothing and says "Moved: it's on today."; `{}` is no message.
  - `today-lighter` is offered for "Lower body" with the server's reason.
  - `insights-recovery` has 0 points, "Under your usual", strained; `hasData: false` is null.
  - `news` has one headline; `enabled: false` with items is empty; an item whose link is not `http` or `https` is dropped.
  - `day` has quads at 2 and 122 over 79; `today` has its goals.
  - `blood pressure is not in the stored day`, by reading the snapshot table.
- [ ] Failing write tests, on the recorded request:
  - `chooseLighter(false)` sends `{"choice":"keep"}`; `Sore("quads", 2)` is `PUT soreness/quads {"severity":2}`; `ClearSore("quads")` is a DELETE.
  - `TargetWeight(null)` sends `{}`, which the server reads as clear.
  - `Pressure(122, 79)` sends the two numbers and no `at`.
- [ ] Failing scope tests: `AnswerOutreach` and `ChooseLighterDay` emit `Training` and `Day`; `MarkFirstWeekDay` and `FinishFirstWeek` emit `Day`; `LogBody` emits `Day`, and `Nutrition` too for a target weight (Body & Goal shows it). A refusal emits nothing.
- [ ] Run them and see them fail: `./gradlew :feature:today:domain:test :feature:today:data:testDebugUnitTest`.
- [ ] Implement. Move the `InsightsApi` and `SettingsApi` providers to `SharedApiModule`; provide `FirstWeekApi`, `OutreachApi`, `NewsApi`, `SorenessApi` and `HealthApi` in `TodayDataModule`. Move `UsualState`, `Recovery` and `RecoverySignal` to `:core:model`.
- [ ] The same tests pass, Progress's tests pass, and `./gradlew :app:assembleDebug assertModuleGraph` builds: only the app build shows a duplicate binding. Commit.

### Task 2: The holder, and the cards that are answered

**Files:**
- Create: ui `today/CardsHolder.kt`, `components/{FirstWeekCard,OutreachCard,LighterDayCard}.kt`
- Modify: ui `today/{TodayViewModel,TodayUiState,TodayEvent,TodayScreen}.kt`
- Test: ui `today/CardsHolderTest.kt`, `today/TodayViewModelTest.kt`, `today/TodayCardsScreenshotTest.kt`, `Fakes.kt`

**Interfaces:**
- Consumes: Task 1's reads, writes and models.
- Produces: `enum class AnsweredCard { FirstWeek, Outreach, LighterDay }`; `CardsState(firstWeek: FirstWeek?, outreach: Outreach?, lighterDay: LighterDay?, recovery: Recovery?, news: List<Headline>, sending: Set<AnsweredCard>, errors: Map<AnsweredCard, AppError>)`; `TodayUiState.cards: CardsState`; `CardsHolder.Factory` (`@Inject`, takes the use cases) with `create(scope: CoroutineScope): CardsHolder`; `CardsHolder.state: StateFlow<CardsState>`, `refresh(today: LocalDate)`, `markDone()`, `answer(action: String)`, `chooseLighter(lighter: Boolean)`; events `MarkFirstWeekDone`, `AnswerOutreach(action)`, `ChooseLighter(lighter)`, `OpenFirstWeekReview`.

- [ ] Failing holder tests: `the cards appear together once all have answered`; `after two seconds the ones that answered appear`; `a failed read keeps the card`; `an empty answer removes it`; `a new day drops the old day's cards`; `a read that began before an answer does not undo it`; `a double tap answers once`; `a failed Done keeps the week and says why`; `a message answered elsewhere is read again and says why`; `signed out shows nothing`; `an outreach about recovery hides the lighter day`, and one about a missed session does not.
- [ ] Failing ViewModel tests: `the stored page does not wait for the cards`; `a write anywhere reads the cards again`; `opening the review pushes its sheet`.
- [ ] Implement the holder. `TodayViewModel.launchRefresh` calls `refresh(today())` beside `week.refresh()` and does not wait for it.
- [ ] The first-week card (`first-week-card`): "Day 3 of 7", or "Your first week is done" once over; the action unless over; on day 7 "Last day. Your week's review comes next."; seven dots read as "2 of 7 days done"; the three-for-three line; the error; "See your week" (`first-week-open-review`) from day 7; prominent Done (`first-week-done`), or "Done for today".
- [ ] The outreach card (`outreach-card`): "From Your Coach", the body, the buttons in the server's order with the first one prominent (`outreach-<action>`). Titles: undo "Undo", lighter "Take It Lighter", keep "Keep the Plan", today "Do It Today", tomorrow "Tomorrow", let_go "Let It Go", done "Done"; any other as the server wrote it. Once answered, a check and the outcome instead.
- [ ] The lighter-day card (`lighter-day-card`): the offer with or without the session's name, the reason, Take It Lighter (prominent, `lighter-take`) and Keep the Plan (`lighter-keep`). Once lighter, the coach's or the person's line with Undo (`lighter-undo`), which keeps the plan. Nothing after Keep. Unlike iOS, a failed Undo shows its error.
- [ ] Order in `TodayColumn`: header, first week, stat grid, next step, recovery, outreach, lighter day, your week, My Day, goals, news. The buttons stack from font scale 1.5.
- [ ] Screenshots of every state above; dark, font scale 2.0, pt-PT. `./gradlew :feature:today:ui:check`. Commit.

### Task 3: The first-week review

**Files:**
- Create: ui `firstweek/{FirstWeekReviewViewModel,FirstWeekReviewScreen}.kt`
- Modify: ui `navigation/TodayEntries.kt` (`Sheet.FirstWeekReview`, title `your_first_week`)
- Test: ui `firstweek/{FirstWeekReviewViewModelTest,FirstWeekReviewScreenshotTest}.kt`

**Interfaces:** Consumes `FinishFirstWeek`, `TodayCardReads.firstWeek()`, `Navigator`. The route, its deep link and its planner rule exist already.

- [ ] Port and extend the iOS tests: `opening finishes once and shows the review`; `rotating finishes once`; `a refused finish falls back to the stored review`; `no review anywhere is an error` with Try Again; `signed out shows nothing`; `a link closes the sheet, then opens its screen`.
- [ ] Finish from the ViewModel's `init`, not from `onStart`, so a second collector sends nothing. Any failed finish reads `firstWeek()` and shows its `review` when there is one.
- [ ] The sheet (`first-week-review`): "5 of 7 days done" and the text; "What next?" with its line and three rows: Build a habit → `AppDestination.Section("care")`, Pick a training plan → `Tab(AppTab.Training)`, Join a crew → `Section("crews")`, which is the placeholder until Lane E5.
- [ ] Screenshots: loading, content, failed; dark, font scale 2.0, pt-PT. Module gate; commit.

### Task 4: Recovery, goals and news

**Files:**
- Create: ui `components/{RecoveryCard,GoalsCard,NewsCard}.kt`; `core/ui` `{Usual,InlineIcon,HealthIcon,GoalArea}.kt`
- Move: `UsualText`, `InlineIcon`, `healthIcon` and `categoryName` from `feature/progress/ui` to `:core:ui`, with `ic_arrow_up`, `ic_arrow_down` and the eleven drawables of `healthIcon`. `QuietText` stays in Progress: the moved `UsualText` draws the same `Text` (`bodySmall`, `mutedForeground`) itself
- Modify: `feature/progress/ui` imports, and the drawable references in `insights/AreaLinks.kt`, `area/{SleepArea,CardioArea}.kt`, `activity/ActivityYearScreen.kt`, `components/Trends.kt` and `stats/{LoadSection,ChangesSection}.kt`; ui `today/TodayScreen.kt`
- Test: ui `components/TodayReadCardsTest.kt`, `today/TodayCardsScreenshotTest.kt`; `InsightsCopyTest`'s icon cases move to `core/ui`

**Interfaces:** Consumes `CardsState.recovery`, `CardsState.news`, `Today.goals`. Produces, public in `:core:ui`: `UsualText(usual: UsualState?, modifier)`, `InlineIcon(icon, modifier, tint)`, `healthIcon(key: String): Int`, `goalAreaName(category: String): String` (the new name of `categoryName`).

- [ ] Move the shared pieces first. Progress's goldens must not change: `./gradlew :feature:progress:ui:verifyRoborazziDebug :core:ui:check`. Commit on its own.
- [ ] Failing tests: `recovery reads as one sentence` ("Recovery 0 out of 100, Under your usual"); `no recovery, no card`; `goals count and show progress, or milestones without it`; `no goals says so`; `at most four headlines`; `a headline opens its link, and no browser does nothing`; `no headlines, no card`.
- [ ] The recovery card (`recovery-card`): points and label, in the signal colour when strained; a row per signal with icon, name, latest and usual. Goals (`goals-card`): "2 active", then title, area and a ring with the percentage, or done/total. News (`news-card`): title and source, opened through `openOrIgnore`. Recovery and goals are not tappable, as iOS.
- [ ] Screenshots: strained and steady recovery, goals with both kinds and none, news; dark, font scale 2.0, pt-PT. The goals card is on every Today, so the existing `today_*` goldens change: re-record them (`:feature:today:ui:recordRoborazziDebug`) and look at each one. Module gate; commit.

### Task 5: The body sheet

**Files:**
- Create: ui `body/{BodyViewModel,BodyScreen,BodyUiState,BodyRegions}.kt`
- Modify: `core/navigation` `Route.kt` (`Sheet.Body`, `survivesProcessDeath = true`); ui `myday/{BodyCard,MyDaySection}.kt`, `navigation/TodayEntries.kt`, `today/{TodayEvent,TodayViewModel}.kt`
- Test: ui `body/{BodyViewModelTest,BodyScreenshotTest}.kt`, `myday/MyDayScreenshotTest.kt`; `core/navigation` route serialization test

**Interfaces:**
- Consumes: `LogBody`, `ObserveDay`, `RefreshDay`, `BodyEntry`, `Body.soreness`, `Body.bloodPressure`.
- Produces: `enum class BodySection { Soreness, Target, Pressure }`; `BodyNote` (`Sending`, `Saved`, `Refused(error: AppError)`); `BodyUiState(today: LocalDate, body: Body?, region: String, target: String, systolic: Int, diastolic: Int, notes: Map<BodySection, BodyNote>)` with `canSaveTarget`, `canSavePressure`; `TodayEvent.OpenBody`.

- [ ] Failing tests: `the sheet is about today, not the day on screen`; `past midnight it turns to the new day`; `an empty target clears it`; `a target of 19.9 or 400.1 cannot be saved`; `a comma is a decimal point`; `diastolic equal to systolic cannot be saved`; `one write at a time in a section`; `a refused save keeps what was typed and says why`; `a read does not overwrite a target being typed`; `what is typed survives process death`; `weight and height opens over the sheet`; `signed out shows nothing`.
- [ ] The sheet (`body-sheet`, `sheetTitle = R.string.body`): "Weight and height" with the weight → `navigator.push(Route.BodyAndGoal)`, and Back returns to the sheet. "Where is it sore?": the region (`body-region`, neck when it opens; neck, shoulders, chest, upper_back, lower_back, abs, biceps, triceps, forearms, hips, glutes, quads, hamstrings, knees, calves, feet), Stiff 1, Sore 2, Painful 3 (`body-severity-<n>`), then today's list with Clear on each (`body-clear-<region>`). "Target weight", one decimal, with Save target. "Blood pressure": steppers from 120 and 80, Save reading. A saved section says "Logged." (`R.string.logged_2`), spoken by TalkBack. A region this build does not know shows as the server wrote it.
- [ ] The body card: "Update body" (`body-update`), "Add height" when there is a weight and no height, "122/79 mmHg", and a tag for each sore area ("Quads · Sore").
- [ ] Screenshots of the sheet (filled, empty, refused) and of the card with and without each part; dark, font scale 2.0, pt-PT. "Update body" changes the existing My Day and Today goldens: re-record and look at each one. Module gate; commit.

### Task 6: Close it

- [ ] New seeds in `maestro/new-account.py`, all on the local backend. None has been tried yet. After writing each one the script reads it back through the API and stops if it is not there:
  - `--first-week N`: a `first_week_programmes` row (`template 'sleep'`, `started_on` N days ago) with days 1 to N-1 done by tap. Read back: `GET /first-week` says active, day N. No server switch is needed for a week already running.
  - `--missed-session`: a `coach_outreach` row for today (`missed_session`, facts with `session`, `weekday`, `todayFree`). Read back: `today` and `let_go` are offered.
  - `--low-morning`: 28 past days of `hrv_sdnn` near 55 ms and `resting_heart_rate` near 53 bpm through `/health/samples`, and today at 38 and 62. Needs `--plan`. **The day's `coach_outreach` row goes in first** (`--missed-session`): between 07:00 and 12:00 the worker lightens a low morning by itself when the day has no message yet, and then nothing is offered. Read back: recovery `hasData` and the lighter day `offered`.
  - `--news`: two `news_ticker_items`. The backend needs `FEEDS_BASE_URL` set to a closed local port, or it has no news at all. Read back: `enabled` with items. Add this to `maestro/README.md`.
- [ ] If a seed cannot be made to read back, leave it out, keep that behaviour on its ViewModel and screenshot tests, and say so in the parity row.
- [ ] `maestro/run.sh` passes them, and three flows:
  - `first-week` (`--first-week 7`): Done, See your week, the review, Build a habit opens Care; back on Today the card is gone. Between 08:00 and 11:00 the worker may add its own day 7 message, so the flow finds the card by its tag and scrolls.
  - `today-cards` (`--plan --low-morning --missed-session --news --goals`): every card is there; Let It Go shows its outcome; Take It Lighter, then `common/close-award.yaml` (it earns a badge), then Undo.
  - `body`: quads sore and cleared, a target saved, a reading saved, all three on the card.
- [ ] The three flows on `debug` and `minified`, API 37 and 28. Then the whole suite on 37: every flow sees the new cards on Today.
- [ ] The READMEs of `feature/today/{domain,data,ui}` say what is new. `docs/feature-specs/today.md` gets "The cards and the body sheet: where Android differs from iOS". Tick these rows in `docs/parity-checklist.md`: first-week card, review sheet, recovery, outreach, lighter day, goals, news, body sheet, and "Cards appear together". Fitness week stays open with its reason. `docs/plans/phase-3-feature-lanes.md` points here.
- [ ] `./gradlew check`, a review by a fresh reviewer and its fixes, then ask before pushing and opening the PR.
