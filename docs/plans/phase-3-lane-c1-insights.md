# Phase 3, Lane C1: Insights Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Insights as the Progress tab's root, with its range picker and every page behind it, at iOS parity.

**Architecture:** Everything lives in `:feature:progress`. Live repositories (`Insights`, `AreaPage`) over the generated clients, one ViewModel for the root, one for the ten area pages, and small ones for the metric, areas, consistency, timeline, activity and exercise pages. Each block of a page loads, fails and retries on its own through the existing `BlockLoader`. Training Stats stops being the root and becomes a page.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated interfaces), Canvas and Vico in `:core:charts`, Maestro. No new dependency.

**Spec:** `docs/feature-specs/progress.md`; `K/khepri/Features/Progress/*.swift` and `K/khepriTests/InsightsTests.swift`, read at iOS `f6d0a21`. Contract: `/insights*`, `/stats/*`, `/lifts/stats`.

Branch `feat/phase-3-lane-c1-insights`, from `main`. Lane C is five pull requests: C1 Insights, C2 Goals, C3 Horizon, C4 Progress check, C5 Weekly review, Recap and Reports.

## Global Constraints

- Everything in the repo's `CLAUDE.md`.
- Keys, verdicts, states, units and stage names from the server are open strings. An unknown one gets the generic icon, no chip, or its own text; it never fails the page.
- Labels, sentences, verdicts and highlights are shown as the server wrote them.
- Nothing here is written to disk (`docs/design.md` 6.5).
- The first window is `week`; the server's own default is today.
- A value the server sends as 0 for "none" (`bestE1rmKg`, paces, `avgHeartRate`, `elevationM`) reads as a dash or is left out, never as a measurement.

## Decisions

1. **The range travels in the route** (`Route.InsightsPage(area, range)`), so a page restored after process death keeps its window. The root keeps its own in `SavedStateHandle`.
2. **The awards card waits for Lane E**, which draws the coins and the profile it opens. **The Horizon row waits for C3** (added there): until then it would open a placeholder.
3. **Weight trend and measurements move to the Body page**, as on iOS, and follow its window. The server answers a day's window with a quarter, so the note naming the window shows whenever it is not the one picked.
4. **"Apple Health" reads "Health Connect"** in the seven sentences that name it, as elsewhere in the Android app.
5. **Health and recovery are sections, not the screen**: when they fail the rest shows and the last list stays, as iOS.
6. **A range change keeps the old numbers on screen, dimmed by nothing, until the new ones arrive**, as iOS; an answer for a window no longer picked is dropped.
7. **Pages show Try Again** where iOS shows only the text.
8. **Donut charts carry their legend as the rows under them**, with a colour mark on each row. iOS repeats a legend and the rows.
9. **Times and numbers use the app's language**, where iOS formats some with `String(format:)` and always writes a point.

## Review Focus

- The range changed twice quickly: the window on screen is the last one picked (Task 2, `a late answer for an old window is dropped`).
- A new account with nothing logged: every page has words, no empty chart (Task 4 and 5, one `empty` test per page).
- Font scale 2.0 and pt-PT on the summary: ring, verdict and reason stay readable (Task 2, screenshots).
- A health metric this build does not know: a row with the generic heart that opens its page (Task 2, `a metric from a later server still gets a row`).
- Mood chart gaps: a day without a check-in is a gap, not a zero (Task 1, `a missing value breaks the line`).

---

### Task 1: The charts

**Files:** `core/charts` `SeriesBars.kt`, `SeriesLines.kt`, `DonutChart.kt`, `Sparkline.kt`, `SeriesAxis.kt`; tests beside the others.

**Interfaces produced:**
- `data class ChartSeries(val label: String, val values: List<Double?>, val color: Color)`
- `SeriesBars(labels: List<String>, series: List<ChartSeries>, description: String, valueLabel: (Double) -> String, modifier, band: ValueBand? = null, target: Double? = null, faded: Set<Int> = emptySet())`
- `SeriesLines(labels, series, description, valueLabel, modifier, scale: ClosedFloatingPointRange<Double>? = null, dots: Boolean = false, reversed: Boolean = false)`
- `DonutChart(slices: List<DonutSlice>, description, modifier)`; `DonutSlice(value: Double, color: Color)`
- `Sparkline(values: List<Double?>, modifier, color, scale = null, dots = false)`, decorative, no semantics

- [x] Failing tests: `a missing value breaks the line`; `at most five labels, the first always there`; `a reversed scale puts the smallest value on top`; `bars start at zero`; `the band never goes under zero`; `no values draws nothing`; semantics read the description.
- [x] Implement on Canvas with `ValueScale`. Legend for more than one series. RTL mirrored.
- [x] Screenshots: light, dark, font scale 2.0. Commit.

### Task 2: Data and the root screen

**Files:** domain `model/{Insights,InsightsPages,DailyStats,Lifting}.kt`, `repository/{InsightsRepository,AreaPageRepository}.kt`, `usecase/`; data `remote/{InsightsMappers,InsightsPageMappers,DailyStatsMappers,LiftingMappers}.kt`, `repository/`, `di/`; ui `insights/{InsightsViewModel,InsightsUiState,InsightsScreen,SummarySections,ScoreRow}.kt`, `components/HealthIcon.kt`, `navigation/ProgressEntries.kt`; `core/navigation` routes.

**Interfaces produced:**
- `Route.InsightsPage(area: InsightsArea, range: String)`, `Route.InsightMetric(key, range)`, `Route.InsightsAreas`, `Route.Consistency`, `Route.TrainingStats`, `Route.InsightsTimeline(range)`, `Route.ActivityYear(name)`, `Route.LiftedExercise(key, name, range)`
- `enum class InsightsArea { Body, Mind, Progress, Training, Nutrition, Sleep, Cardio, Patterns, Coach, Spend }` in `:core:model`; the timeline has a filter of its own, so it is a page and not an area
- one suspend function per operation, returning `Outcome<Model>`

- [x] Port the four iOS `InsightsStoreTests` first: `the health list is the server's`; `a health failure leaves the rest of the screen`; `no fresh readings means no recovery section`; `an unknown key still gets an icon`.
- [x] Mapper tests against every `insights-*`, `stats_*` and `lift_stats` golden; each repository call asserts its path and `range`.
- [x] ViewModel tests: `it opens on the last seven days`; `a late answer for an old window is dropped`; `a failed refresh keeps the summary`; `the window survives process death`; `signed out shows nothing`; `a metric from a later server still gets a row`.
- [x] The screen in iOS's order: on track, Recovery Today, Areas, Worth Watching, Health, Highlights, More. The range menu in the top bar.
- [x] Training Stats gets a back button and loses the two body sections; `ProgressTabTest` updated.
- [x] Screenshots: content, empty, failed, loading; dark, font scale 2.0, pt-PT. Commit.

### Task 3: Metric, Areas by Week, Consistency, Timeline

**Files:** ui `metric/`, `areas/`, `consistency/`, `timeline/`.

- [x] Port iOS `ConsistencyPageTests`: `day counts read naturally`; `the week line names the usual once there is one`.
- [x] Failing tests: `a week with nothing logged is a gap`; `the grid keeps a partial week at full height`; `a filter asks again and keeps the window`; `a health metric with no data points to Settings`.
- [x] Metric: headline, trend word, chart with the usual band, Against Your Usual, comparison, highlights. Areas: focus, a row each with eight weeks. Consistency: this week, twelve-week grid with its key, the streaks. Timeline: filter menu, entries, the overflow line.
- [x] Screenshots per page: content, empty, failed; dark, font scale 2.0, pt-PT. Commit.

### Task 4: The area pages

**Files:** ui `area/{AreaScreen,AreaViewModel}.kt` and a file per page: Body, Mind, Goals, Training, Nutrition, Coach, Spend.

- [x] Failing tests: `each area asks its own endpoint with the window`; `a failed trend leaves the page`; an `empty` test per page.
- [x] Each page as iOS draws it. Body holds the weight trend and measurements; Training the plan's week, the last workout and the lifting sections; Nutrition the eating sections.
- [x] Screenshots per page: content and empty; dark, font scale 2.0, pt-PT for the busiest two. Commit.

### Task 5: Sleep, Cardio, Patterns, activity and exercise pages

**Files:** ui `area/`: Sleep, Cardio, Patterns, the lifting and eating sections; `activity/`; `lifted/`.

- [x] Failing tests: `pace and speed read as the activity measures them`; `half a second rounds before the minute`; `an estimate of zero is a dash`; `the habit line drops the hour it does not have`; `a pattern in minutes reads as hours`; an `empty` test per page.
- [x] Each page as iOS draws it. An activity row opens its year; an exercise row opens its estimated max by day.
- [x] Screenshots as Task 4. Commit.

### Task 6: Close it

- [x] `maestro/flows/insights.yaml` on `--history 14 --past-days 6 --checked-in --plan --biometrics`: root shows a score and a health row; the window changes; Steps opens with a chart; Body, Sleep, Cardio and one activity, Consistency, Areas and Training Stats open and go back. Both builds, API 37 and 28; then the whole suite on 37.
- [x] `docs/feature-specs/progress.md` (where Android differs), module READMEs, the parity rows, Fable's review and its fixes, PR.
