# Phase 3, Lane D: Nutrition Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The Nutrition section and Body & Goal at iOS parity: today's food against the goal, logging food, ingredients, meal plans with every sheet, a typed Say a Meal, and Build with AI.

**Architecture:** `:feature:nutrition` (domain, data, ui) per `docs/feature-template.md`. One plan on screen and every edit of it live in one account-bound repository (iOS `MealPlanStore`), because the plan page and its four sheets are separate stack entries over the same plan. Build with AI produces the draft plan import already reviews and saves, so it is a start page of `:feature:planimport`'s sheet, not a second review.

**Tech Stack:** Kotlin, Compose, Hilt, Retrofit (generated `NutritionApi`, `CalculatorApi`, `CaptureApi`), Maestro. No new dependency.

**Spec:** `docs/feature-specs/nutrition.md` and the Swift files it lists, read at iOS `f6d0a21`, with `PlanImport/MealGenerateForm.swift` and `MealImportSheet.swift`. Also `docs/plans/phase-3-feature-lanes.md` Lane D items 0 and 1, and `docs/design.md` 10.8.

Branch `feat/phase-3-lane-d-nutrition`, stacked on `feat/phase-3-lane-b2-workout`.

## Global Constraints

- Everything in the repo's `CLAUDE.md`; in particular: no feature sees another, no device clock or zone in features, strings in four languages, screens never blank on a failed save or refresh.
- The target is the server's. The app never works out a target, a day's status or a carb share; it only subtracts a portion being chosen from the day's `remaining`.
- A write that puts a day over its target answers 409 with `MacroOverage`. Only `canConfirm` offers Save Anyway, which sends the same write again with `confirmOverage`.
- Only a meal's first option counts. Alternatives are never drawn as part of a day's numbers.
- Food, plans, measurements and goals are never written to disk (`docs/design.md` 6.5 lists none of them); they are held in memory until sign-out.
- Writes run through `AccountWrites` and emit `DataScope.Nutrition`; the food log and the goal also emit `DataScope.Day`, which Today shows.

## Decisions

1. **Shared pieces move, they are not copied.** `NumberField` and its text helpers, `ChoiceField`, `carbTypeName`, the page scaffold (`SectionPage`, `LoadedPage`), `SearchField` and the question dialog move to `:core:ui` in a commit of their own, with their tests. So does the overage: plan import's `PlanMacros` and `PlanOverage` go to `:core:model`, its sentence and its question to `:core:ui`, because a day over its target is refused in the same words wherever the plan is written. A moved field takes its test tag, so the flows keep theirs.
2. **`NutritionApi` is provided once**, by `SharedApiModule`, as `TrainingApi` is.
3. **Row actions.** iOS uses swipe and touch-and-hold. As in Training, a row has swipe to delete and an overflow button with the same actions, which TalkBack can reach.
4. **Describe what you ate** in Log Food is the capture composer, which Android does not have yet. It comes with the capture lane; until then the sheet has the plans and ingredients.
5. **Dictation** in Say a Meal is Phase 4, as in coach. The sheet takes typed text.
6. **Say a Meal is not a stream.** `parseMealFoods` is an ordinary generated call; the lane plan says it copies the stream recipe, which was wrong.
7. **`GET /nutrition/log/meal-options` is not used.** It answers finished English labels ("Mon", "(optional)") with no calories; iOS builds the list from the plans, and so does this. Today is the account's day (`@AccountClock`), not the phone's.
8. **AI off.** Say a Meal and Build with AI answer with the server's sentence and keep what was typed, as plan import does and as iOS does. Neither is hidden.

## Review Focus

- A write refused as over target: the sheet stays with what was typed, and Save Anyway sends the write that was refused, once (Task 2, `a refused write is sent again as it was, once`; Task 4, `a refused save keeps the sheet and its question`).
- The plan changed or was deleted elsewhere: an edit that answers 404 shows why and reloads; nothing else on screen disappears (Task 2, `an edit of a plan that is gone keeps it on screen`).
- Today crossing midnight while the section is open: the log shown is the new day's (Task 3, `a new day reads its own log`).
- No macro target yet: every place that needs one links to Body & Goal, and the plan is still readable (Task 4, `without a target the plan is read only`).
- Pounds and inches: saving measurements that were not touched does not change them by rounding (Task 5, `measurements that were not touched are sent as they came`).

---

### Task 1: Shared pieces and modules

**Files:** move from `feature/planimport/{domain,ui}` and `feature/training/ui/.../components` to `core/model` and `core/ui`; `SharedApiModule.kt`; create the three `feature/nutrition` modules; `settings.gradle.kts`, `app/build.gradle.kts`.

- [x] Move with their tests; plan import and training use the moved ones; no screenshot changes.
- [x] `NutritionApi` provided by `SharedApiModule`.
- [x] Gate, scan, commit.

### Task 2: Domain and data

**Files:** `feature/nutrition/domain/.../{model,repository,usecase}/*.kt`; `feature/nutrition/data/.../{remote,repository,di}/*.kt`.

**Interfaces produced:**
- `Ingredient`, `FoodLog`, `LoggedFood`, `MealPlanSummary`, `MealPlan`, `PlanDay`, `DayStatus`, `PlanMeal`, `MealOption`, `Portion`, `PlanOptions`, `CarbType`, `LoggableMeal`; amounts are the shared `PlanMacros` and refusals the shared `PlanOverage`.
- `sealed interface PlanWrite { Saved; Over(overage) }`: what every write that can pass a target answers.
- `FoodLogRepository`: `observe()`, `refresh()`, `logIngredient(id, grams)`, `logMeal(optionId)`, `delete(entryId)`, `loggableMeals()`. `IngredientRepository`: `search(query)`, `create(NewIngredient)`, `delete(id)`.
- `MealPlansRepository`: `observe()`, `refresh()`, `options()`, `create(NewMealPlan): Outcome<String>`, `delete(id)`.
- `MealPlanRepository`: `observe(id)`, `refresh(id)`, `edit(id, MealPlanEdit, confirm): Outcome<PlanWrite>`.
- `sealed interface MealPlanEdit`: `Settings`, `ToAdvanced`, `ToEasy`, `AddDay`, `ChangeDay`, `RemoveDay`, `AddMeal`, `RemoveMeal`, `AddOption`, `AddPortions`, `RemovePortion`, `PortionOptional`, `MealOptional`.
- `CalculatorRepository`: `observe()`, `refresh()`, `saveMeasurements`, `workOut`. `MealReader.read(text): Outcome<ReadMeal>`.

- [x] Port `MealPlanTests` and `SpeakMealTests` by name (the store's to the domain and data, the sheet's to its ViewModel in Task 6).
- [x] Add: each golden response maps through the real client; an edit that answers 404 keeps the plan on screen; a read that began before an edit does not bring the old plan back; sign-out clears what is held; nothing is written to disk; a 409 whose body is not an overage is an ordinary failure.
- [x] Gate, scan, commit.

### Task 3: The section: Today, Log Food, Ingredients

**Files:** `feature/nutrition/ui/.../{root,today,log,ingredients}/*`, `navigation/NutritionEntries.kt`; `Sheet.LogFood`, `Sheet.NewIngredient`; delete `PlanImportEntries.sections["nutrition"]`, planimport's `root` package and `SavedPlans` (its binding, `HiltGraphTest`'s list, the use cases and their tests); `PlanImportTabTest` draws a section of its own.

- [x] Segments Today, Plans, Ingredients, kept across process death. Today: calories of the goal with a gauge, three macros, the summary, the recommendation or the way to Body & Goal; Eaten with delete; Log Food; Import Plan.
- [x] Log Food: search after 250 ms; From Your Plans only while the search is empty; a picked ingredient has a stepper 5 to 2,000 g by 5, starting at its serving or 100, with its calories; Log It.
- [x] Ingredients: search, YOURS, per 100 g, delete for own only, New Ingredient (name and calories required).
- [x] Reloads on `DataScope.Nutrition`, on return to the foreground, and when the account's day changes.
- [x] Screenshots per the definition of done. Gate, scan, commit.

### Task 4: Meal plans

**Files:** `feature/nutrition/ui/.../{plans,plan,sheets}/*`; `Route.MealPlan(id)`; sheets `NewMealPlan`, `MealPortion(planId, mealId)`, `MealDayTarget(planId, dayId)`, `MealPlanSettings(planId)`.

- [x] Plans: rows, delete, New Plan, Import Plan (Build with AI comes with Task 6). New Plan: target or the way to Body & Goal; Easy with days, Advanced with weekdays and a custom share of 0 to 100% by 5; going back to Easy drops a custom share for mid carb.
- [x] A plan: target and settings, the plan's notes, each day with its status, meals, options and portions; optional foods and meals say they are not counted; add and remove days, meals, options, portions; Switch to Easy asks first, because it resets every day.
- [x] The overage question, with a line for each day. The refused write is held in the state of the page or sheet that made it, which draws the question over itself; a sheet is held open while it saves.
- [x] Portion: the day's remaining, before and after. An alternative has none, and says why. Day target: follow the plan, a carb band, or exact grams up to the target.
- [x] Screenshots. Gate, scan, commit.

### Task 5: Body & Goal

**Files:** `feature/nutrition/ui/.../goal/*`; `Route.BodyAndGoal`.

- [x] Measurements in the account's units, born, sex; activity, goal and split from the server's options (one it does not know keeps its own name); Work Out My Goal, then the result and maintenance.
- [x] A birth date can be before 2000. An untouched weight or height is sent as it came.
- [x] Screenshots. Gate, scan, commit.

### Task 6: Say a Meal, and Build with AI

**Files:** `feature/nutrition/ui/.../speak/*`, `Sheet.SpeakMeal(planId, mealId)`; `feature/planimport/{domain,data,ui}/.../generate/*`, `Sheet.BuildMealPlan`.

- [x] Say a Meal: text, Find Ingredients, rows ticked only for a lone match, choosing ticks, 1 to 5,000 g by 5, Not added, Add N in one batch; a refused batch keeps its rows, a failed read keeps the words.
- [x] Build with AI: the form opens with the last answers, never replacing what was typed meanwhile; exclusions split on commas, semicolons and lines; `generateMealPlan` runs in `AccountWrites` under a `BackgroundGrace`; its draft opens the meal review; a failure keeps the answers.
- [x] Screenshots. Gate, scan, commit.

### Task 7: Close the lane

- [x] `maestro/stub-ai.py` answers a meal plan and a spoken meal (it knows neither yet; the shapes come from the backend's prompts at the pin).
- [ ] (Android 17 passes on both builds; Android 9 still to pass at Build with AI) `maestro/flows/nutrition.yaml`: Body & Goal, a plan, a portion, an overage refused and then allowed, a logged food, the other sheets; the port of `MealPlanUITests` with the stub AI. On `debug` and `minified`, API 37 and 28.
- [x] Parity rows, `docs/feature-specs/nutrition.md` (what differs), the lines in the lane plan and the template that call `parseMealFoods` a stream, Fable's review and its fixes, PR.
