# Feature spec: nutrition

> Modules `:feature:nutrition:domain`, `:data`, `:ui`. Template: `docs/design.md` section 6.3. `K/` = `north-ios-app/khepri/`.
> Read the Swift files listed below before porting; they are the specification.

## What it does

- Segmented sections: eaten today against the goal, delete entry, Log Food sheet (ingredient by grams, or a meal from a plan); ingredients with New Ingredient sheet; meal plans and one plan (day targets, portions, alternatives, portion sheet, day target sheet, plan settings sheet); Say a Meal sheet (a meal in a sentence, `POST /capture/foods`); Body & Goal (macro calculator, also linked from Settings and Fitness).
- **API:** ingredients search/create/delete, plan options, meal plans (15 operations), food log get/log/log meal/delete, calculator get/biometrics/plan.


## iOS source files

| File | Lines |
|---|---|
| `K/khepri/Features/Nutrition/BodyAndGoalScreen.swift` | 165 |
| `K/khepri/Features/Nutrition/MealPlanOptionViews.swift` | 120 |
| `K/khepri/Features/Nutrition/MealPlanSheets.swift` | 212 |
| `K/khepri/Features/Nutrition/MealPlanStore.swift` | 270 |
| `K/khepri/Features/Nutrition/MealPlansView.swift` | 212 |
| `K/khepri/Features/Nutrition/MealPlanView.swift` | 355 |
| `K/khepri/Features/Nutrition/NutritionScreen.swift` | 332 |
| `K/khepri/Features/Nutrition/NutritionService.swift` | 172 |
| `K/khepri/Features/Nutrition/SpeakMealSheet.swift` | 174 |

`PlanImport/MealGenerateForm.swift` (Build with AI) is built in `:feature:planimport`, whose review it ends in; see `planimport.md`.

## Not built

- **Describe What You Ate** in Log Food opens the capture composer, which comes with the capture lane.
- **Dictation** in Say a Meal is Phase 4, as in the coach. The sheet takes typed text.

## Where Android differs

- **Row actions** are a visible menu as well as a swipe; iOS has a touch-and-hold menu.
- **Deleting a plan asks first.** iOS deletes it at once, with every day in it.
- **"After this"** is not shown for a portion that does not count: an alternative, or one in an optional meal.
- **Work Out My Goal saves the measurements on screen first**, so the goal is worked out from what the person sees. iOS uses the last saved ones.
- **Body & Goal** keeps the date of birth and sex the server has until they are changed, and measurements that were not touched are sent as they came, so pounds and inches never drift.
- **"This day has left"** has its own translation; the iOS catalogue's reads as "this day has gone away" in Spanish and Portuguese.
- **After midnight** yesterday's log is never shown as today's: a screen left open drops it and reads the new day.
- **A change to something deleted elsewhere** has the screens read again, so it does not stay there and fail at every tap.
- **Plan Settings and Day Target** show nothing to change until their plan is read, which after process death can be a moment later.
- **From font scale 1.5** the pairs and macros stack.

## Done when

- Every screen above exists with loading, content, empty and failed states.
- The iOS tests named above are ported (see `docs/ios-test-inventory.md`).
- Screenshots recorded: light/dark, font scale 1.0 and 2.0, en and pt-PT.
- A Maestro flow covers the main path.
- The rows for this module in `docs/parity-checklist.md` are ticked.
- Strings exist in en, es, pt-PT, pt-BR.
