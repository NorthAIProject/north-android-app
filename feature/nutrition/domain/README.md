# :feature:nutrition:domain

Food eaten today, meal plans, ingredients, measurements and the macro goal. Pure Kotlin.

- `model/`: `FoodLog`, `Ingredient`, `MealPlan` with its days, meals and their options, `BodyAndGoal`, `ReadMeal`.
  `MealPlanEdit` is every change a plan takes; `PlanWrite` is how one ended, saved or over a day's target.
- `repository/`: what the data layer answers. Nothing here is kept on disk.
- `usecase/`: one-line reads, and the writes, which run through `AccountWrites` and say what changed once they did.

Spec: `docs/feature-specs/nutrition.md`.
