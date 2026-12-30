# Phase 3, Lane C7: The Fitness Screen Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** The Fitness screen and the week card on Today that opens it, at iOS parity, behind an interface that Health Connect fills in Phase 4. Until then only the local builds have data for it, made up and only when asked.

**Architecture:** The types live in `:core:model` and the source interface in `:core:common`, because Today, Progress and later `:core:health` all need them and no feature may see another. The screen belongs to `:feature:progress`, the card is drawn once in `:core:ui`. `:app` binds the source.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated interfaces), Maestro. No new dependency.

**Spec:** `docs/feature-specs/progress.md`; iOS `K/khepri/Features/Fitness/*.swift`, `TodayView.swift`, `khepriTests/FitnessTests.swift`, read at iOS `623f945`. What Health Connect can deliver: `docs/spikes/S4-health-connect.md`.

Branch `feat/fitness-screen`, from `main`.

## Global Constraints

- Everything in the repo's `CLAUDE.md`.
- **A release build never holds demo data.** It is compiled into `debug` and `minified` only.
- Steps, workouts, distance and VO2 max are never written to disk, saved state included.
- **A day and a week are the phone's** (`Clock`, not `@AccountClock`), as S4's decision 3 and iOS.
- Do not run `tools/convert_strings.py`: it would bring in whatever changed in the iOS catalogs. New strings go into `tools/strings-android.json` and the four `strings.xml` files.

## Decisions

1. **The week card on Today comes now, not after Health Connect.** It is the only way into the screen, on iOS too, so without it nothing could open or prove the screen. It shows only when the source is available, as iOS's `isHealthAvailable`. In a release build the source is not available until Track H, so **a release build shows neither the card nor the screen**.
2. **"min active" is the time spent in workouts.** iOS shows Apple's exercise minutes; Health Connect 1.1.0 has none (S4). The interface has no such field, so Track H cannot get stuck on it.
3. **Demo data is asked for**, as iOS's `-uitest-demo-health`: the launch extra `demo-health`, which Maestro passes as an argument. Without it a local build behaves like a release build, and the other flows see the Today they know.
4. **A failed read says so.** iOS swallows it and shows "nothing yet". Here a first read that fails shows an error with Try Again in place of the health cards, and a later one keeps what is shown. The weight card does not depend on it.
5. **The week starts on the day the language's calendars do**, and its days carry two letters, as iOS.
6. **Weight is in kilograms**, as everywhere else in this app but the workout.
7. **The calculator is read live by Progress** through its own small model. `CalculatorApi` moves to `SharedApiModule`, since two features call it now.
8. **Left out until Track H**, because nothing stands behind them yet: the Sync button, the "synced 5 minutes ago" row that opens the Health settings, and the Connect button on the empty card. Pulling down reads again.

## Review Focus

- A release build with any launch extra: no demo data, and none of its classes in the APK (Task 5).
- The phone's zone is not the account's: a workout at 23:30 on the phone counts on that day (Task 1, `a workout counts on the phone's day`).
- Midnight, or a new week, with the screen open: today's mark and the week move on at the next read (Task 3).
- The weight is changed over the screen: the card has the new one on return, also when the write ends after the page closed (Task 3).
- The clock change: a week with a 23 or 25-hour day still has seven days (Task 1).

---

### Task 1: The types and the source

**Files:**
- Create: `core/model/.../core/model/Fitness.kt`, `core/common/.../core/common/FitnessSource.kt`
- Test: `core/model/.../FitnessWeekTest.kt`

**Interfaces produced:**
- `DailyAmount(day: LocalDate, value: Double)`
- `enum class WorkoutKind { Walk, Run, Ride, Hike, Swim, Row, Elliptical, Strength, Core, Hiit, Yoga, Pilates, Stretching, Dance, Stairs, Cardio, Other }` with `hasPace` (walk, run, hike)
- `FitnessWorkout(id: String, kind: WorkoutKind, start: Instant, duration: Duration, meters: Double?)` with `km`, `paceSecondsPerKm`
- `FitnessSnapshot(steps, distanceKm, vo2Max: List<DailyAmount>, workouts: List<FitnessWorkout>)`, days oldest first, workouts newest first; `isEmpty`, `averageSteps`
- `FitnessWeek(days: List<FitnessDay>, steps, activeMinutes: Int, distanceKm, workouts: Int)` with `stepsPerDay`; `FitnessDay(date, steps, active, isToday, isFuture)`; `FitnessSnapshot.week(today: LocalDate, zone: ZoneId, firstDay: DayOfWeek)`
- `StepDay(day, steps, change: Double?)`; `List<DailyAmount>.recentSteps(limit: Int = 5)`
- `interface FitnessSource { val isAvailable: Boolean; suspend fun read(today: LocalDate): Outcome<FitnessSnapshot> }`: steps and distance for 14 days, workouts for 30, VO2 max for 90

- [x] Port `FitnessWeekTests`, `StepDayTests` and the pace cases of `FitnessFormatTests`; add `a workout counts on the phone's day` and `a week across the clock change has seven days`. See them fail, implement, see them pass. Commit.

### Task 2: The card, the numbers and the chart

**Files:**
- Create: `core/ui/.../core/ui/fitness/{FitnessWeekCard,FitnessText}.kt`, `core/charts/.../AreaTrendChart.kt`
- Modify: `tools/strings-android.json`, the four `strings.xml`
- Test: `core/ui` `FitnessTextTest.kt`, `FitnessWeekCardScreenshotTest.kt`; `core/charts` screenshot test

**Interfaces produced:**
- `FitnessWeekCard(week: FitnessWeek, modifier, compact: Boolean = false)`, tag `fitness-week`
- `compactNumber(value: Double, locale: Locale): String` ("325", "6.5k", "10k"), `signedNumber(value, locale)` ("+2.8k", "-1.6k", "0")
- `AreaTrendChart(points: List<TrendPoint>, description: String, modifier, color, fromZero: Boolean = true)`: straight lines, a soft fill, a dot on the last value

- [x] Port the rest of `FitnessFormatTests` (en-US and pt-PT).
- [x] The card: "This week", steps with "X / day" under them (not when compact), min active, km; a bar a day in `train` on a day with a workout and grey on the others, a thin track where there are no steps, two letters under each, a dot under today. TalkBack hears the three figures and one sentence for the bars: "Friday 3,000 steps, workout; ...", future days left out. The three figures stack at large text.
- [x] Screenshots: full, compact, empty week; dark, font scale 2.0, pt-PT. Module gates; commit.

### Task 3: The screen

**Files:**
- Create: `feature/progress/domain` `model/{FitnessBody,Vo2Rating}.kt`, `repository/FitnessBodyRepository.kt`, `usecase/LoadFitnessBody.kt`; `data` `remote/FitnessBodyMappers.kt`, `repository/FitnessBodyRepositoryImpl.kt`; `ui` `fitness/{FitnessScreen,FitnessViewModel,FitnessCards,TrendCards,WorkoutRows}.kt` and the workout icons
- Modify: `Route.kt` (`Route.Fitness`), `ProgressEntries.kt`, `ProgressDataModule.kt`, `SharedApiModule.kt`, `NutritionDataModule.kt`
- Test: domain `Vo2RatingTest.kt`; data `FitnessBodyRepositoryImplTest.kt`; ui `FitnessViewModelTest.kt`, `FitnessScreenshotTest.kt`

**Interfaces produced:**
- `FitnessBody(weightKg: Double?, born: LocalDate?, sex: String?, goal: CalorieGoal?)`, `CalorieGoal(kind: String, calories: Double, proteinG: Double)`
- `enum class Vo2Rating { Poor, Fair, Good, Excellent }` with `vo2Rating(value: Double, age: Int?, sex: String?)`
- `LoadFitnessBody()`; movement is read through `FitnessReader` (`:core:common`), which Today uses too

- [x] Port `VO2RatingTests` and `FitnessStoreTests`, less its sync test. Add: `a failed first read shows the error and still the weight`; `a failed later read keeps what is shown`; `a failed weight read keeps the last one`; `coming back reads again`; `a new weight is read when its write ends`; `past midnight the week moves on`; `an unavailable source says so`; `signed out shows nothing`.
- [x] The screen (`fitness-screen`), in iOS's order: the empty card, the week, Recent with "2 this week" and See all → `Route.ActivityHistory` (five workouts at most), Weight and Goal → `Route.BodyAndGoal`, Steps with its chart and the last five days against the day before, VO2 max with its rating, chart and an About note that names no Apple Watch.
- [x] Screenshots: full, empty, unavailable, failed, no weight and no goal; dark, font scale 2.0, pt-PT. Module gates; commit.

### Task 4: Today's card

**Files:**
- Modify: `feature/today/ui` `today/{TodayViewModel,TodayUiState,TodayEvent,TodayScreen}.kt`, `Fakes.kt`
- Create: `feature/today/ui` `today/FitnessHolder.kt`
- Test: `TodayLiveCardsTest.kt`

- [x] Failing tests: `an unavailable source shows no card and is never read`; `the card opens Fitness`; `a failed read keeps the week`; `the page does not wait for it`; `a pull is over however long it takes`.
- [x] The compact card (`fitness-week`) after Your Week and before My Day, as iOS; an available source with nothing read yet shows an empty week. The existing Today goldens do not change.
- [x] Module gate; commit.

### Task 5: The two sources, the flow, and closing

**Files:**
- Create: `app/src/release/kotlin/.../di/FitnessBindings.kt`; `app/src/local/kotlin/.../{di/FitnessBindings,demo/DemoFitnessSource,demo/DemoHealthProvider}.kt`; `maestro/flows/fitness.yaml`
- Modify: `app/build.gradle.kts` (`src/local/kotlin` in `debug` and `minified`), the two local manifests, `maestro/README.md`, `maestro/run.sh`
- Test: `app/src/testDebug/kotlin/.../demo/DemoFitnessSourceTest.kt`

- [x] `DemoFitnessSource` is iOS's data plus a few VO2 max readings, which iOS's demo lacks and the card needs. `DemoHealthProvider` is a content provider that is not exported and serves nothing: it is how a local build hears of the first activity's extras without a line in `main`.
- [x] `./gradlew check :app:assembleRelease`, then look for `DemoFitness` and `demo-health` in the release APK: none.
- [x] The flow `fitness` (`--consented --biometrics`): Today's card, the screen, a workout, See all and back, Log weight and back, the steps and VO2 max. Then `daily-loop`, which asks for no demo data: no `fitness-week` on Today. Both on `debug` and `minified`, API 37 and 28.
- [x] READMEs of the modules touched, the spec's "where Android differs", `docs/navigation.md`. Tick "Fitness-week card opens Fitness"; "Fitness screen from Health Connect" stays open, since demo data is not Health Connect. In the handoff: the trial is merged, the order of step 2, what Track H has to connect (decision 8).
- [ ] A review by a fresh reviewer and its fixes; push, open the draft pull request, CI green, then ask before merging.
